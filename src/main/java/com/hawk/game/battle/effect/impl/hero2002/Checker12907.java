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
@EffectChecker(effType = EffType.HERO_12907)
public class Checker12907 implements IChecker {
    @Override public CheckerKVResult value(CheckerParames parames) {
        Hero2002Runtime.snapshotOwnership(parames.solider, parames.unity.getPlayer());
        return new CheckerKVResult(Hero2002Runtime.ownedValue(parames.solider, false), 0);
    }
    @Override public boolean tarTypeSensitive() { return false; }
}
