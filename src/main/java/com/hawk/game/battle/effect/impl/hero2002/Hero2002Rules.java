package com.hawk.game.battle.effect.impl.hero2002;

import java.math.BigDecimal;

public final class Hero2002Rules {
	private static final long MERIT_POWER_CAP = 200_000_000L;

	private Hero2002Rules() {
	}

	public static boolean isHuntRound(int round) {
		return round > 0 && round % 5 == 0;
	}

	public static int singleTypeBonus(int distinctTypes, int value) {
		return distinctTypes == 1 ? Math.max(0, value) : 0;
	}

	public static int rallyLayers(int[] sourceCountByType) {
		int result = 0;
		for (int count : sourceCountByType) {
			result += Math.min(2, Math.max(0, count));
		}
		return Math.min(16, result);
	}

	public static int meritBonus(long battlePower, int coefficient) {
		long capped = Math.min(MERIT_POWER_CAP, Math.max(0L, battlePower));
		long value = capped * Math.max(0, coefficient) / 1_000_000L;
		return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
	}

	/** Direct binary-double callers retain their exact input value; production passes an exact float sum. */
	public static int meritBonus(double battlePower, int coefficient) {
		if (!Double.isFinite(battlePower) || battlePower <= 0 || coefficient <= 0) return 0;
		return meritBonus(new BigDecimal(battlePower), coefficient);
	}

	/** Exact sum/cap/multiply followed by one final floor. Integral power retains the long fast path. */
	public static int meritBonus(BigDecimal battlePower, int coefficient) {
		if (battlePower == null || battlePower.signum() <= 0 || coefficient <= 0) return 0;
		BigDecimal capped = battlePower.min(BigDecimal.valueOf(MERIT_POWER_CAP));
		if (capped.stripTrailingZeros().scale() <= 0) return meritBonus(capped.longValueExact(), coefficient);
		BigDecimal value = capped.multiply(BigDecimal.valueOf(coefficient))
				.divideToIntegralValue(BigDecimal.valueOf(1_000_000L));
		return value.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) >= 0 ? Integer.MAX_VALUE : value.intValue();
	}

	public static int decayed(int value, int round) {
		if (round > 10 || value <= 0) return 0;
		if (round <= 0) return value;
		return (int) ((long) value * (11 - round) / 10L);
	}

	public static int nonnegative(long value) {
		return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, value));
	}

	public static int reduction(long value) {
		return (int) Math.min(10000L, Math.max(0L, value));
	}

	public static int huntDamage(int base, int soulBonus, boolean doubled) {
		long value = Math.max(0L, (long) base + soulBonus);
		if (doubled) value *= 2L;
		return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
	}

	/**
	 * Hunt Command's four explicit counter-picks.  Zero means that the unit
	 * keeps the normal soldier-config target order.
	 */
	public static int preferredTargetType(int attackerType) {
		switch (attackerType) {
		case 2: return 3; // main tank -> bomber
		case 3: return 6; // bomber -> sniper
		case 5: return 2; // assault infantry -> main tank
		case 6: return 5; // sniper -> assault infantry
		default: return 0;
		}
	}
}
