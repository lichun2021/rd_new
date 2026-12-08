package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.Map;
import com.hawk.game.module.plantsoldier.strengthen.PlantSoldierSchool;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.SoldierType;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantSwitchType;
import com.hawk.game.world.WorldPoint;
import com.hawk.game.world.robot.WORPlayer;
import com.hawk.game.world.service.WorldPlayerService;
import com.hawk.game.world.service.WorldPointService;
import org.hawk.os.HawkException;

/** General uses the same city switches and world projection as Colonel promotion. */
public final class GeneralRankService {
    private GeneralRankService() {}

    public static void defaultAppearance(Map<Integer, Integer> switches, SoldierType soldier, int rank) {
        if (switches == null || soldier == null || rank < 5) {
            return;
        }
        // Preserve explicit player choices, including a disabled appearance switch.
        int outShow = switches.getOrDefault(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_OUT_SHOW_VALUE, -1);
        if (outShow < 0) {
            switches.put(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_OUT_SHOW_VALUE, 1);
        }
        int inShow = switches.getOrDefault(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE, -1);
        if (inShow <= 0) {
            switches.put(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE, soldier.getNumber());
        }
    }

    /**
     * 当玩家任意兵种首次达到将官 5 阶时，若当前 IN_SHOW 展示的兵种尚未达到将官 5 阶，自动切为将官 5 阶品质展示。
     */
    public static void defaultAppearance(PlantSoldierSchool school, SoldierType soldier, int rank) {
        if (school == null || soldier == null || rank < 5) {
            return;
        }
        Map<Integer, Integer> switches = school.getSwitchMap();
        if (switches == null) {
            return;
        }
        // Preserve explicit player choice to disable outer display (0); only default when absent/-1.
        int outShow = switches.getOrDefault(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_OUT_SHOW_VALUE, -1);
        if (outShow < 0) {
            switches.put(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_OUT_SHOW_VALUE, 1);
        }
        int currentInShow = switches.getOrDefault(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE, -1);
        if (currentInShow <= 0) {
            switches.put(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE, soldier.getNumber());
            return;
        }
        SoldierType curType = SoldierType.valueOf(currentInShow);
        PlantSoldierGeneral curGeneral = curType == null ? null : school.getSoldierGeneralByType(curType);
        if (curGeneral == null || !curGeneral.isUnlock() || curGeneral.getRank() < 5) {
            switches.put(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE, soldier.getNumber());
        }
    }

    public static void onRankChanged(Player player, SoldierType soldier, int before, int after) {
        if (player == null || after == before) {
            return;
        }
        refreshWorldPoint(player);
    }

    public static void refreshWorldPoint(Player player) {
        if (player == null || player instanceof WORPlayer) {
            return;
        }
        // Progress has already been queued and synchronized by the caller. A missing world
        // projection must not turn a committed actor operation into an apparent failure.
        try {
            WorldPoint point = WorldPlayerService.getInstance().getPlayerWorldPoint(player.getId());
            // Some battle/cross maps have no home-world point. School still saves and synchronizes.
            if (point == null) {
                return;
            }
            int rank = player.getMaxSoldierPlantMilitaryLevel();
            int showState = player.getPlantSoldierSchool().getOutShowSwitchState();
            if (point.getPlantMilitaryLevel() != rank || point.getPlantMilitaryShow() != showState) {
                point.setPlantMilitaryLevel(rank);
                point.setPlantMilitaryShow(showState);
                WorldPointService.getInstance().notifyPointUpdate(point.getX(), point.getY());
                point.notifyUpdate();
            }
        } catch (Exception e) {
            HawkException.catchException(e, "General world rank refresh failed, playerId=" + player.getId());
        }
    }
}

