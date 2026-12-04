package com.hawk.game.battle.effect.impl.hero1124;

import com.hawk.game.battle.effect.BattleConst;
import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.BattleTupleType.Type;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.protocol.Const.EffType;

@BattleTupleType(tuple = Type.HURT_PCT)
@EffectChecker(effType = EffType.HERO_12882)
public class Checker12882 implements IChecker {
	@Override
	public CheckerKVResult value(CheckerParames parames) {
		if (!BattleConst.WarEff.MASS.check(parames.troopEffType) || !Hero1124Support.isMelee(parames.type)
				|| !Hero1124Support.isLockedEnemyType(parames)) {
			return CheckerKVResult.DefaultVal;
		}
		int count = Hero1124Support.sourceCount(parames, effType());
		return count == 0 ? CheckerKVResult.DefaultVal
				: new CheckerKVResult(Hero1124Rules.lockedTargetBonus(1960, parames.unity.getEffVal(effType()), count), 0);
	}
}
