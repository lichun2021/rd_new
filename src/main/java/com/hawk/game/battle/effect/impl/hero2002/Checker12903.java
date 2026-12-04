package com.hawk.game.battle.effect.impl.hero2002;
import com.hawk.game.battle.effect.BattleConst;
import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.BattleTupleType.Type;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.protocol.Const.EffType;
/** Capture only; actual Glory stats/damage settle through Hero2002Runtime. */
@BattleTupleType(tuple = Type.SOLDIER_SKILL2)
@EffectChecker(effType = EffType.HERO_12903)
public class Checker12903 implements IChecker {
    @Override public CheckerKVResult value(CheckerParames parames) {
        if (!Hero2002Support.deployed(parames) || !BattleConst.WarEff.MASS.check(parames.troopEffType)
            || Hero2002Support.distinctTypes(parames, parames.unity.getPlayerId()) != 1) return CheckerKVResult.DefaultVal;
        return new CheckerKVResult(Hero2002Rules.nonnegative(Hero2002Support.effect(parames.unity, effType())), 0);
    }
    @Override public boolean tarTypeSensitive() { return false; }
}
