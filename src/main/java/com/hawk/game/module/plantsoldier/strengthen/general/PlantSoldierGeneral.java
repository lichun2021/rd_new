package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.*;
import com.alibaba.fastjson.JSONObject;
import com.google.common.collect.ImmutableMap;
import com.hawk.game.module.PlayerHeroModule;
import com.hawk.game.module.plantsoldier.strengthen.PlantSoldierSchool;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.PlantSoldierMilitary;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.Const.SoldierType;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantGeneral;
import com.hawk.game.service.BuildingService;
import com.hawk.game.world.robot.WORPlayer;

/** Independent General, backed by the behavior-tested production core. */
public final class PlantSoldierGeneral {
    private final PlantSoldierSchool parent;
    private volatile GeneralState state;
    private volatile boolean efvalLoad;
    private volatile ImmutableMap<EffType, Integer> effValMap = ImmutableMap.of();
    private volatile int power;
    private volatile int baseAtk;
    private volatile int baseHp;
    private volatile int lastRank;

    public PlantSoldierGeneral(PlantSoldierSchool school, int soldier, String serialized) {
        this.parent = school;
        this.state = GeneralState.parse(soldier, serialized);
        this.lastRank = this.state.getRank();
    }

    public GeneralState getState() {
        return state;
    }

    public SoldierType getSoldierType() {
        return SoldierType.valueOf(state.getSoldierType());
    }

    public boolean isUnlock() {
        return state.isUnlock();
    }

    public int getLevel(int group) {
        return state.getLevel(group);
    }

    public int getRank() {
        return state.getRank();
    }

    public long getRevision() {
        return state.getRevision();
    }

    public String serializ() {
        return state.serialize();
    }

    public boolean isEfvalLoad() {
        return efvalLoad;
    }

    public void invalidateCache() {
        this.efvalLoad = false;
    }

    public void loadEffVal() {
        if (efvalLoad) {
            return;
        }
        synchronized (this) {
            if (efvalLoad) {
                return;
            }
            GeneralState cur = this.state;
            Map<EffType, Integer> effMap = new HashMap<>();
            int totalPower = 0;
            int totalAtk = 0;
            int totalHp = 0;
            if (cur.isUnlock()) {
                for (int g = 1; g <= 5; g++) {
                    PlantSoldierGeneralCfg cfg = PlantSoldierGeneralCfg.get(cur.getSoldierType(), g, cur.getLevel(g));
                    if (cfg == null || cfg.getRow() == null) {
                        continue;
                    }
                    GeneralState.Row row = cfg.getRow();
                    totalPower = Math.addExact(totalPower, row.power);
                    totalAtk = Math.addExact(totalAtk, row.baseAtk);
                    totalHp = Math.addExact(totalHp, row.baseHp);
                    if (row.effects != null) {
                        for (Map.Entry<Integer, Integer> entry : row.effects.entrySet()) {
                            EffType effType = EffType.valueOf(entry.getKey());
                            if (effType != null) {
                                effMap.merge(effType, entry.getValue(), Math::addExact);
                            }
                        }
                    }
                }
            }
            this.effValMap = ImmutableMap.copyOf(effMap);
            this.power = totalPower;
            this.baseAtk = totalAtk;
            this.baseHp = totalHp;
            this.efvalLoad = true;
        }
    }

    public Map<Integer, Integer> getEffects() {
        return state.effects(PlantSoldierGeneralCfg.CATALOG);
    }

    public int getEffVal(EffType eff) {
        if (eff == null) {
            return 0;
        }
        if (!efvalLoad) {
            loadEffVal();
        }
        return effValMap.getOrDefault(eff, 0);
    }

    public int getPower() {
        if (!efvalLoad) {
            loadEffVal();
        }
        return power;
    }

    public int getBaseAtk() {
        if (!efvalLoad) {
            loadEffVal();
        }
        return baseAtk;
    }

    public int getBaseHp() {
        if (!efvalLoad) {
            loadEffVal();
        }
        return baseHp;
    }

    public boolean canUnlock() {
        if (parent == null || parent.getParent() == null) {
            return false;
        }
        PlantSoldierMilitary colonel = parent.getSoldierMilitary3ByType(getSoldierType());
        PlantSoldierGeneralCfg zero = PlantSoldierGeneralCfg.get(state.getSoldierType(), 1, 0);
        return colonel != null && colonel.isUnlock() && zero != null && colonel.getMilitaryLevel() >= zero.getFrontRank()
                && BuildingService.getInstance().checkFrontCondition(parent.getParent(), new int[] { zero.getFrontBuild() }, null, 0);
    }

    public PBPlantGeneral toPBobj() {
        GeneralState cur = this.state;
        PBPlantGeneral.Builder b = PBPlantGeneral.newBuilder()
                .setSoldierType(getSoldierType())
                .setUnlock(cur.isUnlock())
                .setRevision(cur.getRevision())
                .setRank(cur.getRank());
        for (int level : cur.getLevels()) {
            b.addLevels(level);
        }
        return b.build();
    }

    public synchronized void resetState() {
        resetState(false, new int[5]);
    }

    public synchronized void resetState(String serialized) {
        int soldier = state.getSoldierType();
        this.state = GeneralState.parse(soldier, serialized);
        invalidateCache();
    }

    public synchronized void resetState(boolean unlock, int[] levels) {
        if (levels == null || levels.length != 5) {
            throw new IllegalArgumentException("General levels length must be 5");
        }
        int[] normalized = levels.clone();
        if (!unlock) {
            Arrays.fill(normalized, 0);
        }
        GeneralState cur = this.state;
        long nextRevision = cur.getRevision() < Long.MAX_VALUE ? cur.getRevision() + 1 : cur.getRevision();
        JSONObject obj = new JSONObject(true);
        obj.put("soldierType", cur.getSoldierType());
        obj.put("unlock", unlock);
        obj.put("levels", normalized);
        obj.put("revision", nextRevision);
        obj.put("receipts", Collections.emptyMap());
        this.state = GeneralState.parse(cur.getSoldierType(), obj.toJSONString());
        invalidateCache();
    }

    public void notifyChange() {
        int beforeRank = this.lastRank;
        invalidateCache();
        loadEffVal();
        int afterRank = getRank();
        this.lastRank = afterRank;
        if (parent == null) {
            return;
        }
        parent.setChanged(true);
        Player player = parent.getParent();
        if (player == null) {
            return;
        }
        // Include every General key, including keys removed by a soldier exchange or rollback.
        Set<EffType> keys = new HashSet<>(effValMap.keySet());
        for (int g = 1; g <= 5; g++) {
            PlantSoldierGeneralCfg cfg = PlantSoldierGeneralCfg.get(state.getSoldierType(), g, 100);
            if (cfg == null || cfg.getRow() == null || cfg.getRow().effects == null) {
                continue;
            }
            for (Integer key : cfg.getRow().effects.keySet()) {
                EffType effType = EffType.valueOf(key);
                if (effType != null) {
                    keys.add(effType);
                }
            }
        }
        if (!keys.isEmpty() && player.getEffect() != null) {
            player.getEffect().syncEffect(player, keys.toArray(new EffType[0]));
        }
        if (!(player instanceof WORPlayer) && beforeRank != afterRank) {
            GeneralRankService.onRankChanged(player, getSoldierType(), beforeRank, afterRank);
            PlayerHeroModule.recheckPlantMilitaryHeroOffices(player);
        }
    }

    public void exchangeProgress(PlantSoldierGeneral other) {
        if (other == null || other == this) {
            return;
        }
        state.exchangeProgress(other.state);
        invalidateCache();
        other.invalidateCache();
        notifyChange();
        other.notifyChange();
    }
}

