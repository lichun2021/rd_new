package com.hawk.game.battle.effect.impl.hero1125;

import com.hawk.game.config.HeroMorningBattleCfg;

/** AI-authored local v1. Independent damage factors, never additive reduction stacking. */
public final class Hero1125Rules {
    private Hero1125Rules() {}
    public static boolean planRound(int round, HeroMorningBattleCfg cfg) {
        return round >= cfg.getPlanFirstRound()
            && ((long) round - cfg.getPlanFirstRound()) % cfg.getPlanPeriod() == 0;
    }
    public static int clamp(long value, int cap) { return (int) Math.max(0L, Math.min(value, (long) cap)); }
    public static double bonus(double damage, int value, int cap) { return multiply(damage, 1D + clamp(value, cap) / 10000D); }
    public static double reduction(double damage, int value, int cap) { return multiply(damage, 1D - clamp(value, Math.min(10000, cap)) / 10000D); }
    private static double multiply(double damage, double factor) {
        if (Double.isNaN(damage) || damage <= 0D) return 0D;
        double result = damage * factor;
        return Double.isInfinite(result) ? Double.MAX_VALUE : Math.max(0D, result);
    }
}
