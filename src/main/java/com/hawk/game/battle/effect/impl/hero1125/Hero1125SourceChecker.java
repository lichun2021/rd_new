package com.hawk.game.battle.effect.impl.hero1125;

import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;
import com.hawk.game.protocol.Const.SoldierType;

/** Local player's actual march/active/soul effect; runtime selects one stack, never rally sum. */
public abstract class Hero1125SourceChecker implements IChecker {
    @Override public CheckerKVResult value(CheckerParames p) {
        if (p.type != SoldierType.TANK_SOLDIER_2 || !p.heroId.contains(1125)
            || p.solider instanceof ISSSSolomonPet || GuarderPlayer.isGuarderPlayer(p.unity.getPlayerId())
            || p.unity.getMarchCnt() <= 0) return CheckerKVResult.DefaultVal;
        return new CheckerKVResult(Math.max(0, p.unity.getEffVal(effType())), 0);
    }
    @Override public boolean tarTypeSensitive() { return false; }
}
