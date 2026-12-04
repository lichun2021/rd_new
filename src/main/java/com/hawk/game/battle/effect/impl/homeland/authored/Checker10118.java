package com.hawk.game.battle.effect.impl.homeland.authored;

import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.protocol.Const.EffType;

@BattleTupleType(tuple = BattleTupleType.Type.SOLDIER_SKILL2)
@EffectChecker(effType = EffType.HOME_10118_NO_SHIELD_DAMAGE)
public final class Checker10118 implements IChecker {
    @Override public CheckerKVResult value(CheckerParames p) { return HomelandAuthoredRuntime.source(p, effType()); }
    @Override public boolean tarTypeSensitive() { return false; }
}
