package com.hawk.game.battle.effect.impl.starsplane;

import com.hawk.game.battle.effect.CheckerKVResult;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.battle.effect.IChecker;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;

/**
 * 星轨战机作用号采集基类：仅采集真实指挥官单位自身携带的星轨控制值与已部署战机技能作用号，不聚合队友。
 */
public abstract class StarsPlaneSourceChecker implements IChecker {
	@Override
	public CheckerKVResult value(CheckerParames p) {
		int type = p.type.getNumber();
		if (type < 1 || type > 8
				|| p.solider instanceof ISSSSolomonPet
				|| GuarderPlayer.isGuarderPlayer(p.unity.getPlayerId())
				|| p.unity.getMarchCnt() <= 0) {
			return CheckerKVResult.DefaultVal;
		}
		int val = Math.max(0, p.unity.getEffVal(effType()));
		return val > 0 ? new CheckerKVResult(val, 0) : CheckerKVResult.DefaultVal;
	}

	@Override
	public boolean tarTypeSensitive() {
		return false;
	}
}
