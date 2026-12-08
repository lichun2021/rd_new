package com.hawk.game.battle.effect.impl.manhattan.authored;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.hawk.os.HawkRand;
import com.hawk.game.battle.BattleSoldier;
import com.hawk.game.battle.BattleTroop;
import com.hawk.game.battle.effect.BattleConst.WarEff;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;
import com.hawk.game.config.ManhattanAuthoredBattleCfg;
import com.hawk.game.protocol.Const.EffType;

/** Battle-local cache only. 1011 timing/selection and 2010 defensive interpretation are authored v1. */
public final class ManhattanAuthoredRuntime {
    private static final String SOURCES = ManhattanAuthoredRuntime.class.getName() + ".sources";
    private static final String DEBUFFS = ManhattanAuthoredRuntime.class.getName() + ".debuffs";
    private static final Comparator<BattleSoldier> CARRIER_ORDER = Comparator
        .comparingLong(ManhattanAuthoredRuntime::initialCount).reversed()
        .thenComparing(Comparator.comparingInt(BattleSoldier::getLevel).reversed())
        .thenComparingInt(s -> s.getType().getNumber()).thenComparing(BattleSoldier::getUUID);
    private ManhattanAuthoredRuntime() {}
    private static long initialCount(BattleSoldier s) { return Math.max(0L, (long) s.getOriCnt() - s.getShadowCnt()); }
    public static boolean realTroop(BattleSoldier s) {
        return s != null && s.getType().getNumber() >= 1 && s.getType().getNumber() <= 8
            && !(s instanceof ISSSSolomonPet) && !GuarderPlayer.isGuarderPlayer(s.getPlayerId()) && initialCount(s) > 0;
    }
    public static boolean hasAliveRealTroop(BattleSoldier target) {
        return target != null
            && (long) target.getFreeCnt() - Math.max(0L, (long) target.getShadowCnt() - target.getShadowDead()) > 0;
    }
    private static final class Source {
        BattleSoldier carrier;
        long total, helicopters;
        int lastRound = -1;
        boolean doubled() { return helicopters > total - helicopters; }
    }
    @SuppressWarnings("unchecked")
    private static Map<String, Source> sources(BattleTroop troop) {
        Map<String, Source> result = (Map<String, Source>) troop.getExtryParam(SOURCES).orElse(null);
        if (result != null) return result;
        result = new HashMap<>();
        for (BattleSoldier s : troop.getSoldierList()) {
            if (!realTroop(s)) continue;
            Source source = result.computeIfAbsent(s.getPlayerId(), ignored -> new Source());
            long count = initialCount(s);
            source.total += count;
            if (s.getType().getNumber() == 4) source.helicopters += count;
            if (source.carrier == null || CARRIER_ORDER.compare(s, source.carrier) < 0) source.carrier = s;
        }
        troop.putExtryParam(SOURCES, result);
        return result;
    }
    /** Called by Battle after both sides' existing roundStart1/2/3; before ordinary attacks, no frequency gate. */
    public static void roundStart(BattleSoldier s) {
        ManhattanAuthoredBattleCfg cfg = ManhattanAuthoredBattleCfg.get();
        if (cfg == null || !realTroop(s) || !WarEff.ATK.check(s.getTroop().getWarEff())) return;
        Source source = sources(s.getTroop()).get(s.getPlayerId());
        int round = s.getBattleRound();
        if (source == null || source.carrier != s || !s.isAlive() || source.lastRound == round
            || !ManhattanAuthoredRules.triggerRound(round, cfg)) return;
        int rate = ManhattanAuthoredRules.effect(s.getEffVal(EffType.SW_1011_DAMAGE_RATE), source.doubled(), cfg.getDamageRateCap());
        int reduction = ManhattanAuthoredRules.effect(s.getEffVal(EffType.SW_1011_OUTGOING_REDUCTION), source.doubled(), cfg.getDebuffReductionCap());
        if (rate == 0 && reduction == 0) return;
        source.lastRound = round;
        BattleTroop enemy = s.getTroop().getEnemyTroop();
        if (enemy == null) return;
        Map<String, List<BattleSoldier>> targets = new TreeMap<>();
        for (BattleSoldier target : enemy.getSoldierList()) {
            if (realTroop(target) && target.isAlive() && target.canBeAttack() && hasAliveRealTroop(target))
                targets.computeIfAbsent(target.getPlayerId(), ignored -> new ArrayList<>()).add(target);
        }
        if (targets.isEmpty()) return;
        List<String> commanders = new ArrayList<>(targets.keySet());
        String commander = commanders.get(HawkRand.randInt(0, commanders.size() - 1));
        List<BattleSoldier> stacks = targets.get(commander);
        stacks.sort(Comparator.comparing(BattleSoldier::getUUID));
        for (BattleSoldier target : stacks) {
            if (!target.isAlive() || !target.canBeAttack() || !hasAliveRealTroop(target)) continue;
            if (rate > 0) s.additionalAttack(target, rate, true, true, "### SW1011 13003");
            if (reduction > 0) applyDebuff(target, s.getPlayerId(), round, reduction);
        }
    }
    private static final class Window {
        final long start, end;
        final int value;
        Window(long start, long end, int value) { this.start = start; this.end = end; this.value = value; }
    }
    @SuppressWarnings("unchecked")
    private static Map<String, List<Window>> debuffs(BattleSoldier s, boolean create) {
        Map<String, List<Window>> records = (Map<String, List<Window>>) s.getExtryParam(DEBUFFS).orElse(null);
        if (records == null && create) { records = new HashMap<>(); s.putExtryParam(DEBUFFS, records); }
        return records;
    }
    /** Same-source refresh keeps the currently active window, avoiding a gap on the fifth round. */
    public static void applyDebuff(BattleSoldier target, String sourceId, int triggerRound, int value) {
        ManhattanAuthoredBattleCfg cfg = ManhattanAuthoredBattleCfg.get();
        if (cfg == null || !realTroop(target) || triggerRound < 0) return;
        value = ManhattanAuthoredRules.effect(value, false, cfg.getDebuffReductionCap());
        if (value == 0) return;
        List<Window> records = debuffs(target, true).computeIfAbsent(sourceId, ignored -> new ArrayList<>());
        long start = (long) triggerRound + 1;
        records.removeIf(w -> w.end < triggerRound || w.start >= start);
        records.add(new Window(start, (long) triggerRound + cfg.getDebuffDuration(), value));
    }
    public static double outgoingDamage(BattleSoldier source, double damage) {
        ManhattanAuthoredBattleCfg cfg = ManhattanAuthoredBattleCfg.get();
        if (cfg == null || !realTroop(source)) return damage;
        Map<String, List<Window>> all = debuffs(source, false);
        if (all == null) return damage;
        int round = source.getBattleRound(), reduction = 0;
        for (List<Window> records : all.values()) {
            records.removeIf(w -> w.end < round);
            for (Window w : records) if (w.start <= round && round <= w.end) reduction = Math.max(reduction, w.value);
        }
        return ManhattanAuthoredRules.reduce(damage, Math.min(reduction, cfg.getDebuffReductionCap()));
    }
    /** Authored2010: two independently bounded factors, restricted to this defensive incoming hit. */
    public static double incomingDamage(BattleSoldier target, BattleSoldier attacker, double damage) {
        ManhattanAuthoredBattleCfg cfg = ManhattanAuthoredBattleCfg.get();
        if (cfg == null || !realTroop(target) || !realTroop(attacker) || !WarEff.DEF.check(target.getTroop().getWarEff())) return damage;
        int self = ManhattanAuthoredRules.effect(target.getEffVal(EffType.SW_2010_INCOMING_REDUCTION), false, cfg.getSelfReductionCap());
        int enemy = ManhattanAuthoredRules.effect(target.getEffVal(EffType.SW_2010_ATTACKER_REDUCTION), false, cfg.getAttackerReductionCap());
        return ManhattanAuthoredRules.reduce(ManhattanAuthoredRules.reduce(damage, self), enemy);
    }
}
