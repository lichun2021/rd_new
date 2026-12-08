package com.hawk.game.battle.effect.impl.homeland.authored;

import java.util.HashSet;
import java.util.Set;
import com.hawk.game.battle.BattleSoldier;
import com.hawk.game.battle.BattleTroop;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;
import com.hawk.game.module.homeland.cfg.HomeLandAuthoredBattleCfg;
import com.hawk.game.protocol.Const.EffType;

/** No state cache: every attribute/hit sees current shield, targetability and living real owners. */
public final class HomelandAuthoredRuntime {
    private HomelandAuthoredRuntime() {}
    private static boolean owner(String id) { return id != null && !id.trim().isEmpty() && !GuarderPlayer.isGuarderPlayer(id); }
    private static int bounded(long value, int cap) { return (int) Math.max(0L, Math.min((long) cap, value)); }
    /** Static source resolution only; dynamic conditions belong to the real BattleSoldier settlement. */
    public static CheckerKVResult source(CheckerParames p, EffType effect) {
        HomeLandAuthoredBattleCfg cfg = HomeLandAuthoredBattleCfg.get();
        if (cfg == null || p == null || p.unity == null || p.type.getNumber() < 1 || p.type.getNumber() > 8
            || p.solider instanceof ISSSSolomonPet || !owner(p.unity.getPlayerId()) || p.unity.getMarchCnt() <= 0)
            return CheckerKVResult.DefaultVal;
        if (effect == EffType.HOME_10106_MECH_REDUCTION
            && (p.unity.getEffectParams() == null || p.unity.getEffectParams().getSuperSoliderId() <= 0))
            return CheckerKVResult.DefaultVal;
        // BattleUnity's same three sources, widened before addition to avoid signed int wraparound.
        long value = (long) p.unity.getEffectParams().getEffVal(p.unity.getPlayer(), effect)
            + p.solider.getHonor10EffVal(effect) + p.unity.getUnitStatic().getEffValSOType4(effect);
        int cap = effect == EffType.HOME_10106_MECH_REDUCTION ? cfg.getReductionCap()
            : effect == EffType.HOME_10101_DAMAGE_OUTNUMBER || effect == EffType.HOME_10118_NO_SHIELD_DAMAGE
                ? cfg.getDamageCap() : cfg.getStatCap();
        return new CheckerKVResult(bounded(value, cap), 0);
    }
    public static boolean livingReal(BattleSoldier s) {
        return s != null && s.getType() != null && s.getType().getNumber() >= 1 && s.getType().getNumber() <= 8
            && owner(s.getPlayerId()) && !(s instanceof ISSSSolomonPet)
            && (long) s.getFreeCnt() - Math.max(0L, (long) s.getShadowCnt() - s.getShadowDead()) > 0 && s.canBeAttack();
    }
    private static int livingOwners(BattleTroop troop) {
        Set<String> owners = new HashSet<>();
        if (troop != null) for (BattleSoldier s : troop.getSoldierList()) if (livingReal(s)) owners.add(s.getPlayerId());
        return owners.size();
    }
    private static boolean protectedByShield(BattleSoldier s) { return s.getTroop() != null && s.getTroop().getForceField() > 0; }
    private static boolean enemyWithoutShield(BattleSoldier s) {
        BattleTroop enemy = s.getTroop() == null ? null : s.getTroop().getEnemyTroop();
        return enemy != null && enemy.getForceField() <= 0;
    }
    public static double attackBonus(BattleSoldier s) {
        HomeLandAuthoredBattleCfg cfg = HomeLandAuthoredBattleCfg.get();
        if (cfg == null || !livingReal(s)) return 0;
        long result = 0;
        if (protectedByShield(s)) {
            result += bounded(s.getEffVal(EffType.HOME_10114_SHIELD_ATK), cfg.getStatCap());
            int team = 0;
            for (BattleSoldier source : s.getTroop().getSoldierList()) if (livingReal(source))
                team = Math.max(team, bounded(source.getEffVal(EffType.HOME_10116_SHIELD_TEAM_ATK), cfg.getStatCap()));
            result += team;
        }
        if (enemyWithoutShield(s)) result += bounded(s.getEffVal(EffType.HOME_10119_NO_SHIELD_ATK), cfg.getStatCap());
        return result;
    }
    public static int defenseHpBonus(BattleSoldier s) {
        HomeLandAuthoredBattleCfg cfg = HomeLandAuthoredBattleCfg.get();
        return cfg == null || !livingReal(s) || !protectedByShield(s) ? 0
            : bounded(s.getEffVal(EffType.HOME_10115_SHIELD_DEF_HP), cfg.getStatCap());
    }
    /** These two effects share the established additive peripheral damage term, including10084. */
    public static int damageBonus(BattleSoldier s, BattleSoldier target) {
        HomeLandAuthoredBattleCfg cfg = HomeLandAuthoredBattleCfg.get();
        if (cfg == null || !livingReal(s) || !livingReal(target) || s.getTroop() == null) return 0;
        long result = 0;
        int outnumber = bounded(s.getEffVal(EffType.HOME_10101_DAMAGE_OUTNUMBER), cfg.getDamageCap());
        if (outnumber > 0 && livingOwners(s.getTroop()) > livingOwners(target.getTroop())) result += outnumber;
        if (target.getTroop() != null && target.getTroop().getForceField() <= 0)
            result += bounded(s.getEffVal(EffType.HOME_10118_NO_SHIELD_DAMAGE), cfg.getDamageCap());
        return (int) result; // at most 2*20000; all preceding aggregation is widened
    }
    public static double incomingDamage(BattleSoldier target, BattleSoldier attacker, double damage) {
        HomeLandAuthoredBattleCfg cfg = HomeLandAuthoredBattleCfg.get();
        if (cfg == null || !livingReal(target) || !livingReal(attacker)) return damage;
        int reduction = bounded(target.getEffVal(EffType.HOME_10106_MECH_REDUCTION), cfg.getReductionCap());
        return reduction == 0 ? damage : damage * (1 - reduction * 0.0001);
    }
}
