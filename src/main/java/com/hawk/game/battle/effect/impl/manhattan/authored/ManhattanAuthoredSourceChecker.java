package com.hawk.game.battle.effect.impl.manhattan.authored;

import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.BattleConst.WarEff;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;

/** Own player's already resolved deployed Manhattan effect; never aggregate teammate weapons. */
public abstract class ManhattanAuthoredSourceChecker implements IChecker {
    @Override public CheckerKVResult value(CheckerParames p) {
        int type = p.type.getNumber(), id = effType().getNumber();
        if (type < 1 || type > 8 || p.solider instanceof ISSSSolomonPet
            || GuarderPlayer.isGuarderPlayer(p.unity.getPlayerId()) || p.unity.getMarchCnt() <= 0
            || !((id == 13003 || id == 13004) ? WarEff.ATK : WarEff.DEF).check(p.troopEffType)) return CheckerKVResult.DefaultVal;
        return new CheckerKVResult(Math.max(0, p.unity.getEffVal(effType())), 0);
    }
    @Override public boolean tarTypeSensitive() { return false; }
}
