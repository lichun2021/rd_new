package com.hawk.game.battle.effect.impl.manhattan.authored;

import com.hawk.game.config.ManhattanAuthoredBattleCfg;

/** Bounds shared by the actual combat consumers. Not an independent combat simulator. */
public final class ManhattanAuthoredRules {
    private ManhattanAuthoredRules() {}
    public static boolean triggerRound(int round, ManhattanAuthoredBattleCfg cfg) {
        return cfg != null && cfg.valid() && round >= cfg.getFirstRound()
            && ((long) round - cfg.getFirstRound()) % cfg.getPeriod() == 0;
    }
    public static int effect(int value, boolean doubled, int cap) {
        return (int) Math.min(cap, Math.max(0L, (long) value * (doubled ? 2 : 1)));
    }
    public static double reduce(double damage, int reduction) {
        if (reduction <= 0) return damage;
        if (!(damage > 0)) return 0;
        return Math.min(Double.MAX_VALUE, damage) * ((10000 - reduction) / 10000.0);
    }
}
