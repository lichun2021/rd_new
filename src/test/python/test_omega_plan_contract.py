import os
from pathlib import Path
import re
import subprocess
import tempfile
import textwrap
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[3]

OMEGA_RUNTIME_HARNESS = textwrap.dedent(
    """
    import java.util.ArrayList;
    import java.util.HashMap;
    import java.util.HashSet;
    import java.util.List;
    import java.util.Map;
    import java.util.Set;

    import org.hawk.config.HawkConfigBase;
    import org.hawk.config.HawkConfigManager;
    import org.hawk.config.HawkConfigStorage;
    import org.hawk.xid.HawkXID;

    import com.hawk.game.battle.BattleSoldier;
    import com.hawk.game.battle.BattleSoldier_1;
    import com.hawk.game.battle.BattleTroop;
    import com.hawk.game.battle.effect.BattleConst.WarEff;
    import com.hawk.game.battle.effect.BattleTupleType;
    import com.hawk.game.battle.effect.CheckerFactory;
    import com.hawk.game.battle.effect.IChecker;
    import com.hawk.game.battle.effect.impl.manhattan.authored.ManhattanAuthoredRuntime;
    import com.hawk.game.config.DressCfg;
    import com.hawk.game.config.DressToolCfg;
    import com.hawk.game.config.EffectCfg;
    import com.hawk.game.config.ItemCfg;
    import com.hawk.game.config.ManhattanAuthoredBattleCfg;
    import com.hawk.game.config.ManhattanBaseStageCfg;
    import com.hawk.game.config.ManhattanOmegaLevelCfg;
    import com.hawk.game.config.ManhattanOmegaSkillCfg;
    import com.hawk.game.config.ManhattanSWCfg;
    import com.hawk.game.config.ManhattanSWLevelCfg;
    import com.hawk.game.config.ManhattanSWSkillCfg;
    import com.hawk.game.config.ManhattanSWStageCfg;
    import com.hawk.game.entity.ManhattanEntity;
    import com.hawk.game.player.Player;
    import com.hawk.game.player.PlayerEffect;
    import com.hawk.game.player.manhattan.ManhattanBase;
    import com.hawk.game.player.manhattan.ManhattanSW;
    import com.hawk.game.protocol.Const.EffType;
    import com.hawk.game.protocol.Const.SoldierType;
    import com.hawk.game.util.EffectParams;
    import com.hawk.serialize.string.SerializeHelper;

    public class OmegaRuntimeHarness {
        private static int failures;

        private static void check(boolean condition, String message) {
            if (!condition) {
                failures++;
                System.out.println("FAIL " + message);
            }
        }

        private static void loadConfig(Class<? extends HawkConfigBase> clazz) throws Exception {
            new HawkConfigStorage(clazz);
        }

        private static void expectChecker(BattleTupleType.Type tuple, EffType eff) {
            boolean found = false;
            for (IChecker checker : CheckerFactory.getInstance().checkersMap(tuple)) {
                if (checker.effType() == eff) {
                    found = true;
                    break;
                }
            }
            check(found, "checker not registered: " + tuple + ", " + eff);
        }

        private static final class RecordingEffect extends PlayerEffect {
            final Set<EffType> synced = new HashSet<>();
            boolean sawNull = false;

            RecordingEffect() {
                super(null);
            }

            @Override
            public void syncEffect(Player player, EffType... types) {
                if (types != null) {
                    for (EffType t : types) {
                        if (t == null) {
                            sawNull = true;
                        } else {
                            synced.add(t);
                        }
                    }
                }
            }
        }

        private static final class StubPlayer extends Player {
            private final RecordingEffect recEffect;

            StubPlayer(RecordingEffect effect) {
                super(HawkXID.valueOf(1, "stub_manhattan_player"));
                this.recEffect = effect;
            }

            @Override
            public void initModules() {
            }

            @Override
            public PlayerEffect getEffect() {
                return recEffect;
            }
        }

        private static final class StubTroop extends BattleTroop {
            private final List<BattleSoldier> soldiers = new ArrayList<>();
            private final WarEff warEff;
            private BattleTroop enemy;

            StubTroop(WarEff warEff, String leaderId) {
                super(null, null, null, leaderId);
                this.warEff = warEff;
            }

            void setEnemy(BattleTroop enemy) {
                this.enemy = enemy;
            }

            void addSoldier(BattleSoldier soldier) {
                soldiers.add(soldier);
            }

            @Override
            public List<BattleSoldier> getSoldierList() {
                return soldiers;
            }

            @Override
            public BattleTroop getEnemyTroop() {
                return enemy;
            }

            @Override
            public WarEff getWarEff() {
                return warEff;
            }
        }

        private static final class StubSoldier extends BattleSoldier_1 {
            private final String uid;
            private final String pid;
            private final SoldierType soldierType;
            private final int oriCnt;
            private final int freeCnt;
            private final int shadowCnt;
            private final int shadowDead;
            private final int lv;
            private final BattleTroop ownerTroop;
            private int round;
            private final Map<EffType, Integer> effs = new HashMap<>();
            final List<String> attackedTargets = new ArrayList<>();
            final List<Integer> attackedRates = new ArrayList<>();

            StubSoldier(String uid, String pid, SoldierType soldierType, int oriCnt, int freeCnt,
                        int shadowCnt, int shadowDead, int lv, BattleTroop ownerTroop, int round) {
                this.uid = uid;
                this.pid = pid;
                this.soldierType = soldierType;
                this.oriCnt = oriCnt;
                this.freeCnt = freeCnt;
                this.shadowCnt = shadowCnt;
                this.shadowDead = shadowDead;
                this.lv = lv;
                this.ownerTroop = ownerTroop;
                this.round = round;
            }

            StubSoldier withEff(EffType eff, int val) {
                effs.put(eff, val);
                return this;
            }

            void setRound(int round) {
                this.round = round;
            }

            @Override public String getUUID() { return uid; }
            @Override public String getPlayerId() { return pid; }
            @Override public SoldierType getType() { return soldierType; }
            @Override public int getOriCnt() { return oriCnt; }
            @Override public int getFreeCnt() { return freeCnt; }
            @Override public int getShadowCnt() { return shadowCnt; }
            @Override public int getShadowDead() { return shadowDead; }
            @Override public int getLevel() { return lv; }
            @Override public BattleTroop getTroop() { return ownerTroop; }
            @Override public int getBattleRound() { return round; }
            @Override public boolean isAlive() { return freeCnt > 0; }
            @Override public boolean canBeAttack() { return freeCnt > 0; }
            @Override public int getEffVal(EffType eff) { return effs.getOrDefault(eff, 0); }

            @Override
            public void additionalAttack(BattleSoldier defSoldier, int hurtRate, boolean atk, boolean atkfire, String logstr) {
                attackedTargets.add(defSoldier.getUUID());
                attackedRates.add(hurtRate);
            }
        }

        private static ManhattanEntity makeSwEntity(String playerId, int swId, int stage, int deployed) {
            ManhattanEntity entity = new ManhattanEntity();
            entity.setPlayerId(playerId);
            entity.setBase(0);
            entity.setSwId(swId);
            entity.setStage(stage);
            entity.setDeployed(deployed);
            return entity;
        }

        private static ManhattanEntity makeMaxOmegaBaseEntity(String playerId) {
            ManhattanEntity baseEntity = new ManhattanEntity();
            baseEntity.setPlayerId(playerId);
            baseEntity.setBase(1);
            baseEntity.setStage(60);
            Map<Integer, Integer> omegaMap = new HashMap<>();
            omegaMap.put(1, 150);
            omegaMap.put(2, 150);
            omegaMap.put(3, 150);
            baseEntity.setOmegaPosLevel(SerializeHelper.mapToString(omegaMap));
            return baseEntity;
        }

        public static void main(String[] args) throws Exception {
            new HawkConfigStorage((Class<? extends HawkConfigBase>) Class.forName("com.hawk.game.GsConfig"));
            HawkConfigManager.getInstance().setConfigRoot("");

            loadConfig(ManhattanOmegaLevelCfg.class);
            loadConfig(ManhattanOmegaSkillCfg.class);
            loadConfig(ManhattanSWCfg.class);
            loadConfig(ManhattanSWLevelCfg.class);
            loadConfig(ManhattanSWStageCfg.class);
            loadConfig(ManhattanSWSkillCfg.class);
            loadConfig(ManhattanBaseStageCfg.class);
            loadConfig(EffectCfg.class);
            loadConfig(ItemCfg.class);
            loadConfig(DressCfg.class);
            loadConfig(DressToolCfg.class);

            check(ManhattanOmegaLevelCfg.getConfig(1, 0) != null, "pos 1 level 0 missing");
            check(ManhattanOmegaLevelCfg.getConfig(3, 150) != null, "pos 3 level 150 missing");
            check(ManhattanOmegaSkillCfg.getSkills(1).size() == 5, "pos 1 skills size != 5");
            check(ManhattanOmegaSkillCfg.getSkills(1).get(0).getAttrMap().containsKey(2222), "101 should map to 2222");
            check(ManhattanOmegaSkillCfg.getSkills(2).get(0).getAttrMap().containsKey(2223), "201 should map to 2223");
            check(ManhattanOmegaSkillCfg.getSkills(3).get(0).getAttrMap().containsKey(2221), "301 should map to 2221");
            check(ManhattanSWSkillCfg.getConfig(1001, 30, false).getLevel() == 5, "1001 stage 30 normal skill level != 5");
            check(ManhattanSWSkillCfg.getConfig(1001, 30, true).getLevel() == 6, "1001 stage 30 omega skill level != 6");

            // SW1011 & SW2010 config loading and 5-stage vs omega 6-stage resolution
            check(ManhattanSWStageCfg.getConfig(1011, 1) != null && ManhattanSWStageCfg.getConfig(1011, 30) != null,
                    "SW1011 stage 1..30 missing");
            check(ManhattanSWStageCfg.getConfig(2010, 1) != null && ManhattanSWStageCfg.getConfig(2010, 30) != null,
                    "SW2010 stage 1..30 missing");
            check(ManhattanSWLevelCfg.getSwPos(1011).size() == 4
                    && ManhattanSWLevelCfg.getConfig(1011, 4, 60) != null, "SW1011 pos/level missing");
            check(ManhattanSWLevelCfg.getSwPos(2010).size() == 4
                    && ManhattanSWLevelCfg.getConfig(2010, 4, 60) != null, "SW2010 pos/level missing");

            ManhattanSWSkillCfg sw1011L5 = ManhattanSWSkillCfg.getConfig(1011, 30, false);
            ManhattanSWSkillCfg sw1011L6 = ManhattanSWSkillCfg.getConfig(1011, 30, true);
            check(sw1011L5 != null && sw1011L5.getLevel() == 5
                    && sw1011L5.getAttrMap().getOrDefault(13003, 0) == 5000
                    && sw1011L5.getAttrMap().getOrDefault(13004, 0) == 250, "SW1011 stage 30 normal skill mismatch");
            check(sw1011L6 != null && sw1011L6.getLevel() == 6
                    && sw1011L6.getAttrMap().getOrDefault(13003, 0) == 6000
                    && sw1011L6.getAttrMap().getOrDefault(13004, 0) == 300, "SW1011 stage 30 omega skill mismatch");

            ManhattanSWSkillCfg sw2010L5 = ManhattanSWSkillCfg.getConfig(2010, 30, false);
            ManhattanSWSkillCfg sw2010L6 = ManhattanSWSkillCfg.getConfig(2010, 30, true);
            check(sw2010L5 != null && sw2010L5.getLevel() == 5
                    && sw2010L5.getAttrMap().getOrDefault(13012, 0) == 500
                    && sw2010L5.getAttrMap().getOrDefault(13013, 0) == 500, "SW2010 stage 30 normal skill mismatch");
            check(sw2010L6 != null && sw2010L6.getLevel() == 6
                    && sw2010L6.getAttrMap().getOrDefault(13012, 0) == 600
                    && sw2010L6.getAttrMap().getOrDefault(13013, 0) == 600, "SW2010 stage 30 omega skill mismatch");

            ManhattanAuthoredBattleCfg authoredCfg = ManhattanAuthoredBattleCfg.reload();
            check(authoredCfg != null && authoredCfg.valid(), "manhattan_authored_battle.xml should load valid cfg");

            // Regression check: ManhattanSW.create() before ManhattanBase.create() must not call getParent()/LocalCache
            ManhattanEntity swEntity = makeSwEntity("test_player_omega", 1001, 30, 1);
            ManhattanSW.create(swEntity);
            check(swEntity.getManhattanObj().getUnlockedSkillCfg().getLevel() == 5, "SW read before Base should start at level 5");

            ManhattanBase.create(makeMaxOmegaBaseEntity("test_player_omega"));
            check(swEntity.getManhattanObj().getUnlockedSkillCfg().getLevel() == 6, "SW after Base(150/150/150) should resolve to level 6");
            check(!swEntity.getManhattanObj().getEffValMap().isEmpty(), "SW effValMap should refresh after Base is read");

            // High-severity Bug 1 regression: SW1011/SW2010 loaded BEFORE omega Base(150/150/150), then getEffVal() directly
            String swPlayerId = "test_player_omega_sw1011_2010";
            ManhattanSW sw1011 = ManhattanSW.create(makeSwEntity(swPlayerId, 1011, 30, 1));
            ManhattanSW sw2010 = ManhattanSW.create(makeSwEntity(swPlayerId, 2010, 30, 1));
            check(sw1011.getEffVal(13003, null) == 5000, "SW1011 before Base getEffVal(13003, null) != 5000");
            check(sw1011.getEffVal(13004, null) == 250, "SW1011 before Base getEffVal(13004, null) != 250");
            check(sw2010.getEffVal(13012, null) == 500, "SW2010 before Base getEffVal(13012, null) != 500");
            check(sw2010.getEffVal(13013, null) == 500, "SW2010 before Base getEffVal(13013, null) != 500");
            check(sw1011.getEffVal(13003, EffectParams.getDefaultVal()) == 5000, "SW1011 before Base default EffectParams != 5000");

            ManhattanBase.create(makeMaxOmegaBaseEntity(swPlayerId));
            // Call getEffVal() directly WITHOUT calling getEffValMap() first!
            check(sw1011.getEffVal(13003, null) == 6000, "SW1011 after omega Base getEffVal(13003, null) must return level-6 6000");
            check(sw1011.getEffVal(13004, null) == 300, "SW1011 after omega Base getEffVal(13004, null) must return level-6 300");
            check(sw2010.getEffVal(13012, null) == 600, "SW2010 after omega Base getEffVal(13012, null) must return level-6 600");
            check(sw2010.getEffVal(13013, null) == 600, "SW2010 after omega Base getEffVal(13013, null) must return level-6 600");
            check(sw1011.getEffVal(13003, EffectParams.getDefaultVal()) == 6000, "SW1011 after omega Base default EffectParams != 6000");
            check(sw2010.getEffVal(13012, EffectParams.getDefaultVal()) == 600, "SW2010 after omega Base default EffectParams != 600");

            // Edge case: preset-SW query right after Base creation must not leave default effValMap stale at level 5
            String presetPlayerId = "test_player_omega_preset_then_default";
            ManhattanSW presetSw1011 = ManhattanSW.create(makeSwEntity(presetPlayerId, 1011, 30, 1));
            ManhattanBase.create(makeMaxOmegaBaseEntity(presetPlayerId));
            EffectParams presetAtkParams = new EffectParams();
            presetAtkParams.setTroopEffType(WarEff.ATK_CITY);
            presetAtkParams.setManhattanAdkSwId(1011);
            check(presetSw1011.getEffVal(13003, presetAtkParams) == 6000, "SW1011 preset query after omega Base != 6000");
            check(presetSw1011.getEffVal(13003, null) == 6000, "SW1011 default query after preset query must not stay stale at 5000");

            // Bug 2 regression: notifyChange() must sync removed skill effects (13003/13004/13012/13013) back to zero
            RecordingEffect recEffect = new RecordingEffect();
            StubPlayer stubPlayer = new StubPlayer(recEffect);

            ManhattanEntity undeploy1011Entity = makeSwEntity(swPlayerId, 1011, 30, 1);
            ManhattanSW tracked1011 = new ManhattanSW() {
                @Override public Player getParent() { return stubPlayer; }
                @Override public void refreshPower() {}
            };
            tracked1011.init(undeploy1011Entity);
            check(tracked1011.getEffVal(13003, null) == 6000, "tracked SW1011 initial 13003 != 6000");
            undeploy1011Entity.setDeployed(0);
            recEffect.synced.clear();
            recEffect.sawNull = false;
            tracked1011.notifyChange();
            check(!recEffect.sawNull, "notifyChange must filter out null EffType");
            check(recEffect.synced.contains(EffType.SW_1011_DAMAGE_RATE), "undeploy SW1011 must sync 13003 to zero");
            check(recEffect.synced.contains(EffType.SW_1011_OUTGOING_REDUCTION), "undeploy SW1011 must sync 13004 to zero");
            check(tracked1011.getEffVal(13003, null) == 0 && tracked1011.getEffVal(13004, null) == 0,
                    "undeployed SW1011 must return 0 for 13003/13004");

            // Edge case: SW loaded before omega Base, then immediately undeployed + notifyChange()
            String racePlayerId = "test_player_omega_undeploy_race";
            ManhattanEntity raceEntity = makeSwEntity(racePlayerId, 2010, 30, 1);
            ManhattanSW tracked2010 = new ManhattanSW() {
                @Override public Player getParent() { return stubPlayer; }
                @Override public void refreshPower() {}
            };
            tracked2010.init(raceEntity);
            ManhattanBase.create(makeMaxOmegaBaseEntity(racePlayerId));
            raceEntity.setDeployed(0);
            recEffect.synced.clear();
            recEffect.sawNull = false;
            tracked2010.notifyChange();
            check(!recEffect.sawNull, "race undeploy notifyChange must filter out null EffType");
            check(recEffect.synced.contains(EffType.SW_2010_INCOMING_REDUCTION), "undeploy SW2010 must sync 13012 to zero");
            check(recEffect.synced.contains(EffType.SW_2010_ATTACKER_REDUCTION), "undeploy SW2010 must sync 13013 to zero");
            check(tracked2010.getEffVal(13012, null) == 0 && tracked2010.getEffVal(13013, null) == 0,
                    "undeployed SW2010 must return 0 for 13012/13013");

            // Bug 3 regression: ManhattanAuthoredRuntime real alive troop filter excludes shadow-only stacks
            StubTroop atkTroop = new StubTroop(WarEff.ATK_CITY, "atk_p1");
            StubTroop defTroop = new StubTroop(WarEff.DEF_CITY, "def_p1");
            atkTroop.setEnemy(defTroop);
            defTroop.setEnemy(atkTroop);

            StubSoldier attacker = new StubSoldier("atk_u1", "atk_p1", SoldierType.PLANE_SOLDIER_4, 100, 100, 0, 0, 10, atkTroop, 5)
                    .withEff(EffType.SW_1011_DAMAGE_RATE, 6000)
                    .withEff(EffType.SW_1011_OUTGOING_REDUCTION, 300);
            StubSoldier shadowOnlyEnemy = new StubSoldier("def_shadow_only", "def_p_shadow", SoldierType.TANK_SOLDIER_1, 120, 20, 20, 0, 10, defTroop, 5);
            StubSoldier realAliveEnemy = new StubSoldier("def_real_alive", "def_p_real", SoldierType.TANK_SOLDIER_1, 120, 50, 20, 0, 10, defTroop, 5);
            StubSoldier overDeadShadowEnemy = new StubSoldier("def_over_shadow_dead", "def_p_over", SoldierType.TANK_SOLDIER_1, 120, 5, 20, 25, 10, defTroop, 5);
            StubSoldier deadEnemy = new StubSoldier("def_dead", "def_p_dead", SoldierType.TANK_SOLDIER_1, 100, 0, 0, 0, 10, defTroop, 5);

            check(!ManhattanAuthoredRuntime.hasAliveRealTroop(null), "null soldier must not pass hasAliveRealTroop");
            check(!ManhattanAuthoredRuntime.hasAliveRealTroop(shadowOnlyEnemy), "shadow-only stack must be excluded");
            check(ManhattanAuthoredRuntime.hasAliveRealTroop(realAliveEnemy), "real+shadow alive stack must pass");
            check(ManhattanAuthoredRuntime.hasAliveRealTroop(overDeadShadowEnemy), "shadowDead > shadowCnt with alive real troops must pass");
            check(!ManhattanAuthoredRuntime.hasAliveRealTroop(deadEnemy), "dead stack must be excluded");

            atkTroop.addSoldier(attacker);
            defTroop.addSoldier(shadowOnlyEnemy);
            defTroop.addSoldier(realAliveEnemy);
            ManhattanAuthoredRuntime.roundStart(attacker);
            check(attacker.attackedTargets.size() == 1 && "def_real_alive".equals(attacker.attackedTargets.get(0)),
                    "SW1011 must skip shadow-only enemy commander and only hit real alive enemy");
            // Helicopter > 50% doubles 6000 -> 12000 and 300 -> 600
            check(attacker.attackedRates.size() == 1 && attacker.attackedRates.get(0) == 12000,
                    "SW1011 helicopter majority should double damage rate 6000 -> 12000");
            realAliveEnemy.setRound(6);
            shadowOnlyEnemy.setRound(6);
            check(Math.abs(ManhattanAuthoredRuntime.outgoingDamage(realAliveEnemy, 10000.0) - 9400.0) < 1e-6,
                    "SW1011 debuff should reduce real enemy outgoing damage by 6% in round 6");
            check(Math.abs(ManhattanAuthoredRuntime.outgoingDamage(shadowOnlyEnemy, 10000.0) - 10000.0) < 1e-6,
                    "shadow-only enemy must not receive SW1011 debuff");

            // Enemy troop with ONLY shadow-only stacks must not be targeted at all
            StubTroop atkTroop2 = new StubTroop(WarEff.ATK_CITY, "atk_p2");
            StubTroop defShadowTroop = new StubTroop(WarEff.DEF_CITY, "def_p_shadow2");
            atkTroop2.setEnemy(defShadowTroop);
            defShadowTroop.setEnemy(atkTroop2);
            StubSoldier attacker2 = new StubSoldier("atk_u2", "atk_p2", SoldierType.TANK_SOLDIER_1, 100, 100, 0, 0, 10, atkTroop2, 5)
                    .withEff(EffType.SW_1011_DAMAGE_RATE, 6000)
                    .withEff(EffType.SW_1011_OUTGOING_REDUCTION, 300);
            StubSoldier onlyShadowTarget = new StubSoldier("def_only_shadow", "def_p_shadow2", SoldierType.TANK_SOLDIER_1, 120, 15, 20, 5, 10, defShadowTroop, 5);
            atkTroop2.addSoldier(attacker2);
            defShadowTroop.addSoldier(onlyShadowTarget);
            ManhattanAuthoredRuntime.roundStart(attacker2);
            check(attacker2.attackedTargets.isEmpty(), "SW1011 must not attack when only shadow troops remain");

            // SW2010 incomingDamage double-factor reduction check (level-6 600 + 600)
            StubSoldier def2010 = new StubSoldier("def_2010", "def_p2010", SoldierType.TANK_SOLDIER_1, 100, 100, 0, 0, 10, defTroop, 5)
                    .withEff(EffType.SW_2010_INCOMING_REDUCTION, 600)
                    .withEff(EffType.SW_2010_ATTACKER_REDUCTION, 600);
            double reduced = ManhattanAuthoredRuntime.incomingDamage(def2010, attacker, 10000.0);
            check(Math.abs(reduced - 8836.0) < 1e-6, "SW2010 incomingDamage(600, 600) expected 8836.0, got " + reduced);

            CheckerFactory.getInstance().init();
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL, EffType.EFF_2221);
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL, EffType.EFF_2222);
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL, EffType.EFF_2223);
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.SW_1011_DAMAGE_RATE);
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.SW_1011_OUTGOING_REDUCTION);
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.SW_2010_INCOMING_REDUCTION);
            expectChecker(BattleTupleType.Type.SOLDIER_SKILL2, EffType.SW_2010_ATTACKER_REDUCTION);

            System.out.println(failures == 0 ? "RESULT OK" : "RESULT FAIL " + failures);
            System.exit(failures == 0 ? 0 : 1);
        }
    }
    """
)


class OmegaPlanContractTest(unittest.TestCase):
    def test_server_tables_are_complete_and_valid(self):
        level_path = ROOT / "xml" / "manhattan_omega_level.xml"
        skill_path = ROOT / "xml" / "manhattan_omega_skill.xml"
        effect_path = ROOT / "xml" / "effectid.xml"
        item_path = ROOT / "xml" / "item.xml"
        self.assertTrue(level_path.is_file())
        self.assertTrue(skill_path.is_file())

        levels = ET.parse(level_path).getroot().findall("data")
        self.assertEqual(453, len(levels))
        by_pos = {}
        for row in levels:
            by_pos.setdefault(int(row.attrib["posId"]), []).append(int(row.attrib["level"]))
        self.assertEqual({1, 2, 3}, set(by_pos))
        for values in by_pos.values():
            self.assertEqual(list(range(151)), sorted(values))

        skills = ET.parse(skill_path).getroot().findall("data")
        self.assertEqual(16, len(skills))
        skill_map = {int(row.attrib["id"]): row.attrib for row in skills}
        self.assertEqual(
            {101, 102, 103, 104, 105, 201, 202, 203, 204, 205,
             301, 302, 303, 304, 305, 901},
            set(skill_map),
        )
        # Ensure all unlockLevel values parse as int (including 901)
        for row in skills:
            self.assertIsInstance(int(row.attrib["unlockLevel"]), int)
        # Ensure 101~105 -> 2222, 201~205 -> 2223, 301~305 -> 2221
        for sid in range(101, 106):
            self.assertTrue(skill_map[sid]["attr"].startswith("2222_"))
        for sid in range(201, 206):
            self.assertTrue(skill_map[sid]["attr"].startswith("2223_"))
        for sid in range(301, 306):
            self.assertTrue(skill_map[sid]["attr"].startswith("2221_"))

        effect_ids = {int(r.attrib["id"]) for r in ET.parse(effect_path).getroot().findall("data")}
        self.assertTrue({2221, 2222, 2223} <= effect_ids)

        item_ids = {int(r.attrib["id"]) for r in ET.parse(item_path).getroot().findall("data")}
        self.assertIn(9990043, item_ids)

    def test_sw1011_and_sw2010_tables_and_authored_battle_cfg(self):
        sw_path = ROOT / "xml" / "manhattan_sw.xml"
        stage_path = ROOT / "xml" / "manhattan_sw_stage.xml"
        level_path = ROOT / "xml" / "manhattan_sw_level.xml"
        skill_path = ROOT / "xml" / "manhattan_sw_skill.xml"
        authored_path = ROOT / "xml" / "manhattan_authored_battle.xml"
        effect_path = ROOT / "xml" / "effectid.xml"
        item_path = ROOT / "xml" / "item.xml"
        for path in (sw_path, stage_path, level_path, skill_path, authored_path):
            self.assertTrue(path.is_file(), f"missing xml: {path}")

        sw_rows = {int(r.attrib["swId"]): r.attrib for r in ET.parse(sw_path).getroot().findall("data")}
        self.assertIn(1011, sw_rows)
        self.assertIn(2010, sw_rows)
        self.assertEqual("1", sw_rows[1011]["type"])
        self.assertEqual("2", sw_rows[2010]["type"])
        self.assertIn("9990080", sw_rows[1011]["unlockConsumption"])
        self.assertIn("9990081", sw_rows[2010]["unlockConsumption"])

        item_ids = {int(r.attrib["id"]) for r in ET.parse(item_path).getroot().findall("data")}
        self.assertTrue({9990080, 9990081} <= item_ids)
        effect_ids = {int(r.attrib["id"]) for r in ET.parse(effect_path).getroot().findall("data")}
        self.assertTrue({13003, 13004, 13012, 13013} <= effect_ids)

        stage_rows = ET.parse(stage_path).getroot().findall("data")
        level_rows = ET.parse(level_path).getroot().findall("data")
        skill_rows = ET.parse(skill_path).getroot().findall("data")

        expected_skill_attrs = {
            1011: {
                1: "13003_3000,13004_150",
                2: "13003_3500,13004_175",
                3: "13003_4000,13004_200",
                4: "13003_4500,13004_225",
                5: "13003_5000,13004_250",
                6: "13003_6000,13004_300",
            },
            2010: {
                1: "13012_300,13013_300",
                2: "13012_350,13013_350",
                3: "13012_400,13013_400",
                4: "13012_450,13013_450",
                5: "13012_500,13013_500",
                6: "13012_600,13013_600",
            },
        }

        for sw_id in (1011, 2010):
            stages = sorted(int(r.attrib["stage"]) for r in stage_rows if int(r.attrib["swId"]) == sw_id)
            self.assertEqual(list(range(1, 31)), stages, f"SW {sw_id} must have 30 contiguous stages")

            sw_levels = [r.attrib for r in level_rows if int(r.attrib["swId"]) == sw_id]
            self.assertEqual(244, len(sw_levels), f"SW {sw_id} must have 244 part level rows")
            by_pos = {}
            for row in sw_levels:
                by_pos.setdefault(int(row["posId"]), []).append(int(row["level"]))
            self.assertEqual({1, 2, 3, 4}, set(by_pos))
            for pos_levels in by_pos.values():
                self.assertEqual(list(range(61)), sorted(pos_levels))

            sw_skills = sorted(
                (r.attrib for r in skill_rows if int(r.attrib["swId"]) == sw_id),
                key=lambda item: int(item["level"]),
            )
            self.assertEqual(6, len(sw_skills), f"SW {sw_id} must have 6 skill levels")
            self.assertEqual([1, 2, 3, 4, 5, 6], [int(r["level"]) for r in sw_skills])
            self.assertEqual([10, 15, 20, 25, 30, -1], [int(r["unlockStage"]) for r in sw_skills])
            self.assertEqual([901] * 6, [int(r["unlockOmega"]) for r in sw_skills])
            self.assertEqual([0, 10, 15, 20, 25, 30], [int(r["unlockOmegaStage"]) for r in sw_skills])
            for row in sw_skills:
                self.assertEqual(expected_skill_attrs[sw_id][int(row["level"])], row["attr"])

        authored_rows = ET.parse(authored_path).getroot().findall("data")
        self.assertEqual(1, len(authored_rows))
        policy = {k: int(v) for k, v in authored_rows[0].attrib.items()}
        self.assertEqual(1, policy["id"])
        self.assertGreater(policy["firstRound"], 0)
        self.assertGreater(policy["period"], 0)
        self.assertGreater(policy["debuffDuration"], 0)
        self.assertGreater(policy["damageRateCap"], 0)
        self.assertLessEqual(policy["damageRateCap"], 20000)
        for key in ("debuffReductionCap", "selfReductionCap", "attackerReductionCap"):
            self.assertGreaterEqual(policy[key], 0)
            self.assertLessEqual(policy[key], 9000)

    def test_protocol_contract(self):
        proto_root = ROOT / "Code_Proto" / "1.4.109"
        if not proto_root.is_dir():
            proto_root = ROOT.parents[2] / "Code_Proto" / "1.4.109"
        manhattan = (proto_root / "Manhattan.proto").read_text(encoding="utf-8")
        hp = (proto_root / "HP.proto").read_text(encoding="utf-8")
        status = (proto_root / "Status.proto").read_text(encoding="utf-8")
        const = (proto_root / "Const.proto").read_text(encoding="utf-8")
        for token in ("omegaUnlocked", "omegaPosLevels", "ManhattanOmegaLevelUpReq"):
            self.assertIn(token, manhattan)
        self.assertRegex(hp, r"MANHATTAN_OMEGA_LEVEL_UP_C\s*=\s*203009")
        for token in ("MANHATTAN_OMEGA_NOT_EXIST", "MANHATTAN_OMEGA_MAX_LEVEL", "MANHATTAN_OMEGA_COND_LIMIT"):
            self.assertIn(token, status)
        for eff in (2221, 2222, 2223):
            self.assertRegex(const, rf"EFF_{eff}\s*=\s*{eff}")
        self.assertRegex(const, r"SW_1011_DAMAGE_RATE\s*=\s*13003")
        self.assertRegex(const, r"SW_1011_OUTGOING_REDUCTION\s*=\s*13004")
        self.assertRegex(const, r"SW_2010_INCOMING_REDUCTION\s*=\s*13012")
        self.assertRegex(const, r"SW_2010_ATTACKER_REDUCTION\s*=\s*13013")

    def test_runtime_and_persistence_contract(self):
        entity = (ROOT / "src/main/java/com/hawk/game/entity/ManhattanEntity.java").read_text(encoding="utf-8")
        module = (ROOT / "src/main/java/com/hawk/game/player/manhattan/PlayerManhattanModule.java").read_text(encoding="utf-8")
        base = (ROOT / "src/main/java/com/hawk/game/player/manhattan/ManhattanBase.java").read_text(encoding="utf-8")
        player_manhattan = (ROOT / "src/main/java/com/hawk/game/player/manhattan/PlayerManhattan.java").read_text(encoding="utf-8")
        sw_skill = (ROOT / "src/main/java/com/hawk/game/config/ManhattanSWSkillCfg.java").read_text(encoding="utf-8")
        authored_runtime = (ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/ManhattanAuthoredRuntime.java").read_text(encoding="utf-8")
        self.assertIn("omegaPosLevel", entity)
        self.assertIn("MANHATTAN_OMEGA_LEVEL_UP_C_VALUE", module)
        self.assertIn("point.getAtkSwSkillId() != deployedInfo.getAtkSwSkillId()", module)
        self.assertIn("point.getDefSwSkillId() != deployedInfo.getDefSwSkillId()", module)
        self.assertIn("omegaLevelUpgrade", base)
        self.assertIn("return getEffValMap().getOrDefault(effId, 0);", player_manhattan)
        self.assertNotIn("return effValMap.getOrDefault(effId, 0);", player_manhattan)
        self.assertIn("EffType.valueOf(effId)", player_manhattan)
        self.assertIn("unlockOmega", sw_skill)
        self.assertIn("unlockOmegaStage", sw_skill)
        self.assertIn("target.getShadowCnt() - target.getShadowDead()", authored_runtime)

    def test_battle_effects_have_checkers_and_soldier_round_hooks(self):
        checker_root = ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan"
        authored_root = checker_root / "authored"
        soldier_text = (ROOT / "src/main/java/com/hawk/game/battle/BattleSoldier.java").read_text(encoding="utf-8")
        for eff in (2221, 2222, 2223):
            text = (checker_root / f"Checker{eff}.java").read_text(encoding="utf-8")
            self.assertIn(f"EffType.EFF_{eff}", text)
            self.assertIn("Type.SOLDIER_SKILL", text)
            self.assertNotIn("getBattleRound()", text)
            self.assertIn(f"EffType.EFF_{eff}", soldier_text)

        authored_checkers = {
            13003: "EffType.SW_1011_DAMAGE_RATE",
            13004: "EffType.SW_1011_OUTGOING_REDUCTION",
            13012: "EffType.SW_2010_INCOMING_REDUCTION",
            13013: "EffType.SW_2010_ATTACKER_REDUCTION",
        }
        for eff, enum_ref in authored_checkers.items():
            text = (authored_root / f"Checker{eff}.java").read_text(encoding="utf-8")
            self.assertIn(enum_ref, text)
            self.assertIn("Type.SOLDIER_SKILL2", text)
        self.assertIn("ManhattanAuthoredRuntime", soldier_text)

    def test_database_schema_has_omega_column(self):
        schema = (ROOT / "sql/game_new.sql").read_text(encoding="utf-8", errors="replace")
        migration = ROOT / "sql/update/20261013_manhattan_omega.sql"
        self.assertRegex(schema, r"`omegaPosLevel`\s+varchar")
        self.assertTrue(migration.is_file())
        self.assertIn("omegaPosLevel", migration.read_text(encoding="utf-8"))

    def test_jvm_config_load_and_checker_registration(self):
        classpath = self._classpath()
        if classpath is None:
            self.skipTest("需要已编译的 GameServer（build/classes/java/main）与 gameprotocol.jar")

        sources = [
            ROOT / "src/main/java/com/hawk/game/config/ManhattanOmegaLevelCfg.java",
            ROOT / "src/main/java/com/hawk/game/config/ManhattanOmegaSkillCfg.java",
            ROOT / "src/main/java/com/hawk/game/config/ManhattanSWCfg.java",
            ROOT / "src/main/java/com/hawk/game/config/ManhattanSWLevelCfg.java",
            ROOT / "src/main/java/com/hawk/game/config/ManhattanSWStageCfg.java",
            ROOT / "src/main/java/com/hawk/game/config/ManhattanSWSkillCfg.java",
            ROOT / "src/main/java/com/hawk/game/config/ManhattanAuthoredBattleCfg.java",
            ROOT / "src/main/java/com/hawk/game/entity/ManhattanEntity.java",
            ROOT / "src/main/java/com/hawk/game/player/manhattan/PlayerManhattan.java",
            ROOT / "src/main/java/com/hawk/game/player/manhattan/PlayerManhattanModule.java",
            ROOT / "src/main/java/com/hawk/game/player/manhattan/ManhattanBase.java",
            ROOT / "src/main/java/com/hawk/game/player/manhattan/ManhattanSW.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/Checker2221.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/Checker2222.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/Checker2223.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/ManhattanAuthoredRules.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/ManhattanAuthoredRuntime.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/ManhattanAuthoredSourceChecker.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/Checker13003.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/Checker13004.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/Checker13012.java",
            ROOT / "src/main/java/com/hawk/game/battle/effect/impl/manhattan/authored/Checker13013.java",
        ]

        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            harness = tmp_path / "OmegaRuntimeHarness.java"
            harness.write_text(OMEGA_RUNTIME_HARNESS, encoding="utf-8")
            subprocess.run(
                ["javac", "-nowarn", "-encoding", "UTF-8", "-proc:none",
                 "-cp", classpath, "-d", str(tmp_path)] + [str(s) for s in sources] + [str(harness)],
                check=True, capture_output=True, text=True, encoding="utf-8", errors="replace",
            )
            result = subprocess.run(
                ["java", "-cp", str(tmp_path) + os.pathsep + classpath, "OmegaRuntimeHarness"],
                capture_output=True, text=True, encoding="utf-8", errors="replace", cwd=str(ROOT),
            )
            output = (result.stdout + "\n" + result.stderr).strip()
            self.assertEqual(0, result.returncode, "欧米伽配置与检查器加载失败:\n" + output)
            self.assertIn("RESULT OK", result.stdout)

    @staticmethod
    def _classpath():
        parts = []
        compiled = ROOT / "build/classes/java/main"
        protocol = ROOT / "lib/gameprotocol.jar"
        if not compiled.is_dir() or not protocol.is_file():
            return None
        parts.append(str(compiled))
        parts.append(str(protocol))
        for pattern in ("../HawkEngine/lib/*.jar", "../Publish/lib/gamelib.jar",
                        "../Publish/lib/gameactivity.jar", "../Publish/lib/gamelog.jar",
                        "lib/*.jar"):
            parts.extend(str(p) for p in sorted(ROOT.glob(pattern)))
        return os.pathsep.join(parts)


if __name__ == "__main__":
    unittest.main()
