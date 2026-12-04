package com.hawk.game.battle.effect.impl.hero1124;

import com.hawk.game.battle.effect.BattleConst;
import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.BattleTupleType.Type;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.protocol.Const.EffType;

@BattleTupleType(tuple = { Type.ATK, Type.DEF, Type.HP })
@EffectChecker(effType = EffType.HERO_12881)
public class Checker12881 implements IChecker {
	@Override
	public CheckerKVResult value(CheckerParames parames) {
		if (!BattleConst.WarEff.MASS.check(parames.troopEffType) || !Hero1124Support.isMelee(parames.type)
				|| !Hero1124Support.rallyHasTenPercentTanks(parames)) {
			return CheckerKVResult.DefaultVal;
		}
		return new CheckerKVResult(Hero1124Support.topSourceSum(parames, effType(), 650), 0);
	}

	@Override
	public boolean tarTypeSensitive() { return false; }
}
