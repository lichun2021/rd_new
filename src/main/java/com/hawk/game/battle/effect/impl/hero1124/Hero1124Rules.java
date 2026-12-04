package com.hawk.game.battle.effect.impl.hero1124;

public final class Hero1124Rules {
	public static final int MAX_SOURCES = 7;
	public static final int UNIT_STEP = 50000;
	public static final int MAX_UNIT_LAYERS = 20;

	private Hero1124Rules() {
	}

	public static boolean qualifiesRally(long tankCount, long rallyTotal) {
		return rallyTotal > 0 && tankCount >= 0 && tankCount * 10L >= rallyTotal;
	}

	public static int stackCount(int sourceCount) {
		return Math.max(0, Math.min(MAX_SOURCES, sourceCount));
	}

	public static int lockedTargetBonus(int base, int perSource, int sourceCount) {
		long value = (long) base + (long) perSource * stackCount(sourceCount);
		return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(0, value);
	}

	/** Returns the one-based soldier type selected at battle start. */
	public static int lockedTargetType(long[] countsByType) {
		int selected = 0;
		long max = 0;
		for (int index = 0; index < countsByType.length; index++) {
			long count = Math.max(0L, countsByType[index]);
			if (count > max) {
				max = count;
				selected = index + 1;
			}
		}
		return selected;
	}

	public static int scaleReduction(long unitCount, int perLayer) {
		long layers = Math.min(MAX_UNIT_LAYERS, Math.max(0L, unitCount) / UNIT_STEP);
		long value = layers * Math.max(0, perLayer);
		return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
	}
}
