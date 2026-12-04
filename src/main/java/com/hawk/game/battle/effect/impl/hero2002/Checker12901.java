package com.hawk.game.battle.effect.impl.hero2002;
import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.BattleTupleType.Type;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.protocol.Const.EffType;
/** Capture only; actual Glory stats/damage settle through Hero2002Runtime. */
@BattleTupleType(tuple = Type.SOLDIER_SKILL2)
@EffectChecker(effType = EffType.HERO_12901)
public class Checker12901 implements IChecker {
    @Override public CheckerKVResult value(CheckerParames parames) {
        if (!Hero2002Support.deployed(parames)) return CheckerKVResult.DefaultVal;
        int value = Hero2002Rules.nonnegative(Hero2002Support.effect(parames.unity, effType())
            + Hero2002Support.effect(parames.unity, EffType.HERO_12921));
        return new CheckerKVResult(value, 0);
    }
    @Override public boolean tarTypeSensitive() { return false; }
}
