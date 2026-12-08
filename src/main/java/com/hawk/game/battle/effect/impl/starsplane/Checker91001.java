package com.hawk.game.battle.effect.impl.starsplane;

import com.hawk.game.battle.effect.BattleTupleType;
import com.hawk.game.battle.effect.EffectChecker;
import com.hawk.game.protocol.Const.EffType;

@BattleTupleType(tuple = BattleTupleType.Type.SOLDIER_SKILL2)
@EffectChecker(effType = EffType.EFF_91001)
public final class Checker91001 extends StarsPlaneSourceChecker {
}
