package com.hawk.game.battle.effect.impl.hero1124;

import java.util.HashMap;
import java.util.Map;

import com.hawk.game.battle.BattleUnity;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.Const.SoldierType;

final class Hero1124Support {
	private static final SoldierType[] COMBAT_TYPES = {
			SoldierType.TANK_SOLDIER_1, SoldierType.TANK_SOLDIER_2,
			SoldierType.PLANE_SOLDIER_3, SoldierType.PLANE_SOLDIER_4,
			SoldierType.FOOT_SOLDIER_5, SoldierType.FOOT_SOLDIER_6,
			SoldierType.CANNON_SOLDIER_7, SoldierType.CANNON_SOLDIER_8,
	};
	private Hero1124Support() {
	}

	static boolean isMelee(SoldierType type) {
		return type == SoldierType.TANK_SOLDIER_1 || type == SoldierType.TANK_SOLDIER_2
				|| type == SoldierType.PLANE_SOLDIER_3 || type == SoldierType.CANNON_SOLDIER_8;
	}

	static boolean rallyHasTenPercentTanks(CheckerParames parames) {
		long tanks = parames.unitStatic.getArmyCountMapMarch().get(SoldierType.TANK_SOLDIER_1)
				+ parames.unitStatic.getArmyCountMapMarch().get(SoldierType.TANK_SOLDIER_2);
		return Hero1124Rules.qualifiesRally(tanks, (long) parames.unitStatic.getTotalCountMarch());
	}

	static int sourceCount(CheckerParames parames, EffType effect) {
		Map<String, Integer> sources = new HashMap<>();
		for (BattleUnity unity : parames.unityList) {
			int value = unity.getEffVal(effect);
			if (value > 0) {
			sources.merge(unity.getPlayerId(), value, Math::max);
			}
		}
		return Hero1124Rules.stackCount(sources.size());
	}

	static boolean isLockedEnemyType(CheckerParames parames) {
		long[] counts = new long[COMBAT_TYPES.length];
		for (int index = 0; index < COMBAT_TYPES.length; index++) {
			counts[index] = parames.tarStatic.getArmyCountMapMarch().get(COMBAT_TYPES[index]);
		}
		int selected = Hero1124Rules.lockedTargetType(counts);
		return selected > 0 && parames.tarType == COMBAT_TYPES[selected - 1];
	}

	static int topSourceSum(CheckerParames parames, EffType effect, int fixedBase) {
		Map<String, Integer> sources = new HashMap<>();
		for (BattleUnity unity : parames.unityList) {
			int value = unity.getEffVal(effect);
			if (value > 0) {
			sources.merge(unity.getPlayerId(), value, Math::max);
			}
		}
		return sources.values().stream().sorted((a, b) -> Integer.compare(b, a))
				.limit(Hero1124Rules.MAX_SOURCES).mapToInt(value -> fixedBase + value).sum();
	}
}
