package com.hawk.game.battle.effect.impl.hero1124;

import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.BattleTupleType.Type;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.Const.SoldierType;

@BattleTupleType(tuple = Type.REDUCE_HURT_PCT)
@EffectChecker(effType = EffType.HERO_12884)
public class Checker12884 implements IChecker {
	@Override
	public CheckerKVResult value(CheckerParames parames) {
		if (parames.type != SoldierType.TANK_SOLDIER_2) return CheckerKVResult.DefaultVal;
		long count = parames.unitStatic.getArmyCountMapMarch().get(SoldierType.TANK_SOLDIER_2);
		return new CheckerKVResult(Hero1124Rules.scaleReduction(count, parames.unity.getEffVal(effType())), 0);
	}
}
