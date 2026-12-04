package com.hawk.game.battle.effect.impl.hero2002;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.hawk.game.battle.BattleSoldier;
import com.hawk.game.battle.BattleTroop;
import com.hawk.game.battle.effect.BattleConst.WarEff;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.EffType;

/** Local authored v1. Immutable initial deployment/ownership, dynamic real-unit liveness. */
public final class Hero2002Runtime {
    private static final String SOURCES = Hero2002Runtime.class.getName() + ".sources";
    private static final String OWNED = Hero2002Runtime.class.getName() + ".owned";
    private static final Comparator<BattleSoldier> CARRIER_ORDER = Comparator
        .comparingLong(Hero2002Runtime::initialCount).reversed()
        .thenComparing(Comparator.comparingInt(BattleSoldier::getLevel).reversed())
        .thenComparingInt(s -> s.getType().getNumber()).thenComparing(BattleSoldier::getUUID);
    private Hero2002Runtime() {}
    public static long initialCount(BattleSoldier s) { return Math.max(0L, (long) s.getOriCnt() - s.getShadowCnt()); }
    public static boolean realTroop(BattleSoldier s) {
        return s != null && s.isSoldier() && s.getPlayerId() != null && !s.getPlayerId().isEmpty()
            && !GuarderPlayer.isGuarderPlayer(s.getPlayerId()) && !(s instanceof ISSSSolomonPet) && initialCount(s) > 0;
    }
    public static boolean living(BattleSoldier s) {
        return realTroop(s) && s.canBeAttack()
            && (long) s.getFreeCnt() - Math.max(0L, (long) s.getShadowCnt() - s.getShadowDead()) > 0;
    }
    /** Actual Player API reads only owned2002, including cross-server Player delegates. No carried fallback. */
    public static void snapshotOwnership(BattleSoldier s, Player player) {
        if (!realTroop(s) || player == null || s.getExtryParam(OWNED).isPresent()) return;
        int stat = Hero2002Rules.nonnegative(player.getHeroEffectValue(2002, EffType.HERO_12906));
        int reduce = Hero2002Rules.reduction((long) player.getHeroEffectValue(2002, EffType.HERO_12907)
            + player.getHeroEffectValue(2002, EffType.HERO_12923));
        s.putExtryParam(OWNED, new int[] {stat, reduce});
    }
    public static int ownedValue(BattleSoldier s, boolean stat) {
        int[] values = (int[]) s.getExtryParam(OWNED).orElse(null);
        return values == null ? 0 : values[stat ? 0 : 1];
    }
    public static int willStatBonus(BattleSoldier s) {
        return realTroop(s) ? Hero2002Rules.decayed(ownedValue(s, true), s.getBattleRound()) : 0;
    }
    public static int statBonus(BattleSoldier s) {
        if (!realTroop(s)) return 0;
        long deployed = WarEff.ATK.check(s.getTroop().getWarEff())
            ? (long) Math.max(0, s.getEffVal(EffType.HERO_12902)) + Math.max(0, s.getEffVal(EffType.HERO_12905)) : 0;
        return Hero2002Rules.nonnegative(deployed + willStatBonus(s));
    }
    private static final class Source {
        BattleSoldier carrier;
        final List<BattleSoldier> units = new ArrayList<>();
        final Set<Integer> types = new HashSet<>();
        int damage, reduction, lastRound = -1;
        boolean alive() { return units.stream().anyMatch(Hero2002Runtime::living); }
    }
    @SuppressWarnings("unchecked")
    private static Map<String, Source> sources(BattleTroop troop) {
        Map<String, Source> result = (Map<String, Source>) troop.getExtryParam(SOURCES).orElse(null);
        if (result != null) return result;
        result = new HashMap<>();
        for (BattleSoldier s : troop.getSoldierList()) {
            if (!realTroop(s)) continue;
            Source source = result.computeIfAbsent(s.getPlayerId(), ignored -> new Source());
            source.units.add(s);source.types.add(s.getType().getNumber());
            source.damage = Math.max(source.damage, s.getEffVal(EffType.HERO_12903));
            source.reduction = Math.max(source.reduction, s.getEffVal(EffType.HERO_12904));
            if (source.carrier == null || CARRIER_ORDER.compare(s, source.carrier) < 0) source.carrier = s;
        }
        troop.putExtryParam(SOURCES, result);
        return result;
    }
    /** Before pre-battle damage, after complete troop assembly. Dead carriers are never reselected. */
    public static void prepare(BattleTroop troop) { sources(troop); }
    public static boolean isCarrier(BattleSoldier s) {
        if (!realTroop(s) || s.getTroop() == null) return false;
        Source source = sources(s.getTroop()).get(s.getPlayerId());
        return source != null && source.carrier == s;
    }
    /** Battle calls after both sides' roundStart1/2/3 AND the existing SW phase. */
    public static void roundStart(BattleSoldier s) {
        if (!realTroop(s) || !WarEff.ATK.check(s.getTroop().getWarEff()) || !Hero2002Rules.isHuntRound(s.getBattleRound())) return;
        Source source = sources(s.getTroop()).get(s.getPlayerId());
        if (source == null || source.carrier != s || !living(s) || source.lastRound == s.getBattleRound()) return;
        boolean doubled = Hero2002Rules.preferredTargetType(s.getType().getNumber()) != 0 && WarEff.MASS.check(s.getTroop().getWarEff());
        int rate = Hero2002Rules.huntDamage(s.getEffVal(EffType.HERO_12901), 0, doubled);
        if (rate <= 0) return;
        source.lastRound = s.getBattleRound();
        BattleTroop enemy = s.getTroop().getEnemyTroop();if (enemy == null) return;
        BattleSoldier target = preferredHuntTarget(s, enemy);
        if (target == null) target = s.getTargetSoldier(enemy);
        if (target != null && target.isAlive() && target.canBeAttack() && s.withinAtkDis(target))
            s.additionalAttack(target, rate, true, true, "### Glory2002 Hunt12901");
    }
    /** Dedicated extra-hit selection only; ordinary attacks keep their original target order. */
    public static BattleSoldier preferredHuntTarget(BattleSoldier attacker, BattleTroop enemy) {
        int preferred = Hero2002Rules.preferredTargetType(attacker.getType().getNumber());if (preferred == 0) return null;
        for (BattleSoldier target : enemy.getSoldierList())
            if (target.getType().getNumber() == preferred && target.canBeAttack() && attacker.withinAtkDis(target)) return target;
        boolean melee = attacker.getType().getNumber() == 2 || attacker.getType().getNumber() == 5;
        for (BattleSoldier target : enemy.getSoldierList())
            if (target.canBeAttack() && attacker.withinAtkDis(target) && target.isJinZhan() == melee) return target;
        return null;
    }
    private static int supportLayers(BattleSoldier beneficiary, int type) {
        if (!realTroop(beneficiary) || !WarEff.ATK.check(beneficiary.getTroop().getWarEff())
            || !Hero2002Rules.isHuntRound(beneficiary.getBattleRound())) return 0;
        int layers = 0;
        for (Source source : sources(beneficiary.getTroop()).values()) {
            BattleSoldier carrier = source.carrier;
            if (carrier.getType().getNumber() == type && living(carrier) && carrier.getEffVal(EffType.HERO_12901) > 0) layers++;
        }
        return Math.min(2, layers);
    }
    public static int huntDamageBonus(BattleSoldier attacker, BattleSoldier defender) { return supportLayers(attacker, 4) * 5000; }
    public static int huntIncomingReduction(BattleSoldier defender, BattleSoldier attacker) {
        long value = supportLayers(defender, 1) * 500L;
        if (defender.isJinZhan()) value += supportLayers(defender, 8) * 1000L;
        if (defender.isYuanCheng()) value += supportLayers(defender, 7) * 1000L;
        return Hero2002Rules.reduction(value);
    }
    public static int rallyBonus(BattleSoldier beneficiary, boolean damage) {
        if (!realTroop(beneficiary) || !WarEff.ATK.check(beneficiary.getTroop().getWarEff())
            || !WarEff.MASS.check(beneficiary.getTroop().getWarEff())) return 0;
        long[][] top = new long[9][2];
        for (Source source : sources(beneficiary.getTroop()).values()) {
            if (source.types.size() != 1 || !source.alive()) continue;
            int type = source.types.iterator().next();long value = damage ? source.damage : source.reduction;
            if (value > top[type][0]) {top[type][1] = top[type][0];top[type][0] = value;}
            else if (value > top[type][1]) top[type][1] = value;
        }
        long value = 0;for (long[] pair : top) value += pair[0] + pair[1];
        return damage ? Hero2002Rules.nonnegative(value) : Hero2002Rules.reduction(value);
    }
    public static double outgoingDamage(BattleSoldier s, double hurt) { return hurt * (1 + rallyBonus(s, true) * .0001); }
    public static double incomingDamage(BattleSoldier s, double hurt) {
        if (!realTroop(s)) return hurt;
        int will = Hero2002Rules.decayed(ownedValue(s, false), s.getBattleRound());
        int active = isCarrier(s) && living(s) ? Hero2002Rules.reduction(s.getEffVal(EffType.HERO_12911)) : 0;
        // Preserve inherited independent effect buckets, each bounded to avoid negative damage.
        return hurt * (1 - rallyBonus(s, false) * .0001) * (1 - will * .0001) * (1 - active * .0001);
    }
}
