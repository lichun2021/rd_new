package com.hawk.game.battle.effect.impl.hero1125;

import java.util.HashMap;
import java.util.Map;
import java.util.Comparator;
import org.hawk.os.HawkRand;
import com.hawk.game.battle.BattleSoldier;
import com.hawk.game.battle.BattleTroop;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;
import com.hawk.game.config.HeroMorningBattleCfg;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.Const.SoldierType;

/** Selected real main tank per player. All targeting and extra attacks remain in their original caller. */
public final class Hero1125Runtime {
    private static final String SOURCES = Hero1125Runtime.class.getName() + ".sources";
    private static final String PLAN = Hero1125Runtime.class.getName() + ".plan.";
    private static final Comparator<BattleSoldier> ORDER = Comparator
        .comparingLong((BattleSoldier s) -> Math.max(0L, (long) s.getOriCnt() - s.getShadowCnt())).reversed()
        .thenComparing(Comparator.comparingInt(BattleSoldier::getLevel).reversed())
        .thenComparing(BattleSoldier::getUUID);
    private Hero1125Runtime() {}
    public static boolean realSource(BattleSoldier s) {
        return s.getType() == SoldierType.TANK_SOLDIER_2 && !(s instanceof ISSSSolomonPet)
            && !GuarderPlayer.isGuarderPlayer(s.getPlayerId())
            && (long) s.getOriCnt() - s.getShadowCnt() > 0 && s.getHeros().contains(1125);
    }
    @SuppressWarnings("unchecked")
    private static boolean selected(BattleSoldier s) {
        if (!realSource(s) || !s.isAlive()) return false;
        BattleTroop troop = s.getTroop();
        Map<String, BattleSoldier> sources = (Map<String, BattleSoldier>) troop.getExtryParam(SOURCES).orElse(null);
        if (sources == null) {
            sources = new HashMap<>();
            for (BattleSoldier candidate : troop.getSoldierList()) {
                if (!realSource(candidate)) continue;
                BattleSoldier old = sources.get(candidate.getPlayerId());
                if (old == null || ORDER.compare(candidate, old) < 0) sources.put(candidate.getPlayerId(), candidate);
            }
            troop.putExtryParam(SOURCES, sources);
        }
        return sources.get(s.getPlayerId()) == s;
    }
    private static boolean plan(BattleSoldier s, HeroMorningBattleCfg cfg) {
        int round = s.getBattleRound();
        if (!Hero1125Rules.planRound(round, cfg)) return false;
        String key = PLAN + round;
        Boolean cached = (Boolean) s.getExtryParam(key).orElse(null);
        if (cached != null) return cached;
        int probability = Hero1125Rules.clamp(s.getEffVal(EffType.HERO_13005), cfg.getProbabilityCap());
        boolean triggered = probability > 0 && (probability >= 10000 || HawkRand.randInt(1, 10000) <= probability);
        s.putExtryParam(key, triggered);
        return triggered;
    }
    public static double outgoingDamage(BattleSoldier source, BattleSoldier target, double damage) {
        if (!selected(source)) return damage;
        HeroMorningBattleCfg cfg = HeroMorningBattleCfg.get();
        if (cfg == null) return damage;
        if (plan(source, cfg)) damage = Hero1125Rules.bonus(damage, source.getEffVal(EffType.HERO_13006), cfg.getImpactBonusCap());
        if (target.getType() == SoldierType.TANK_SOLDIER_1 || target.getType() == SoldierType.TANK_SOLDIER_2)
            damage = Hero1125Rules.bonus(damage, source.getEffVal(EffType.HERO_13014), cfg.getTankDuelBonusCap());
        damage = Hero1125Rules.bonus(damage, source.getEffVal(EffType.HERO_13009), cfg.getActiveBonusCap());
        return Hero1125Rules.bonus(damage, source.getEffVal(EffType.HERO_13011), cfg.getSoulBonusCap());
    }
    public static double incomingDamage(BattleSoldier source, double damage) {
        if (!selected(source)) return damage;
        HeroMorningBattleCfg cfg = HeroMorningBattleCfg.get();
        if (cfg == null) return damage;
        if (plan(source, cfg)) damage = Hero1125Rules.reduction(damage, source.getEffVal(EffType.HERO_13007), cfg.getPlanReductionCap());
        damage = Hero1125Rules.reduction(damage, source.getEffVal(EffType.HERO_13008), cfg.getActiveReductionCap());
        return Hero1125Rules.reduction(damage, source.getEffVal(EffType.HERO_13010), cfg.getSoulReductionCap());
    }
    /** Authored narrow adapter for Novya1116's 12722 light-track extra attack only. */
    public static int prismDamageRate(BattleSoldier target, int rate) {
        if (!selected(target)) return rate;
        HeroMorningBattleCfg cfg = HeroMorningBattleCfg.get();
        if (cfg == null) return rate;
        int reduction = Hero1125Rules.clamp(target.getEffVal(EffType.HERO_13022), cfg.getPrismReductionCap());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, (long) rate * (10000 - reduction) / 10000L));
    }
}
