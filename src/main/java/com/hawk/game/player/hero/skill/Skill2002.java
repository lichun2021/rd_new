package com.hawk.game.player.hero.skill;

import java.util.List;

import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.Hero.PBHeroEffect;
import com.hawk.game.util.EffectParams;

@HeroSkill(skillID = { 200201, 200202, 200203, 200204, 200205 })
public class Skill2002 extends ISSSHeroSkill {
	private double coefficient;
	private int durationSeconds;
	private String parsed;

	private void parse() {
		String value = getCfg().getProficiencyEffect();
		if (value.equals(parsed)) return;
		String[] values = value.split("_");
		if (values.length != 3 || Integer.parseInt(values[0]) != 12911)
			throw new IllegalArgumentException("Glory proficiency tuple: " + value);
		double rate = Double.parseDouble(values[1]);
		int seconds = Integer.parseInt(values[2]);
		if (!Double.isFinite(rate) || rate < 0 || seconds < 0)
			throw new IllegalArgumentException("Glory proficiency coefficient/duration: " + value);
		coefficient = rate; durationSeconds = seconds; parsed = value;
	}

	@Override
	public List<PBHeroEffect> effectVal() {
		parse();
		return super.effectVal();
	}

	@Override
	public int getShowProficiencyEffect() {
		return isEffecting() ? 12911 : 0;
	}

	@Override
	public int getProficiencyEffect(EffType effType, EffectParams effParams) {
		if (!isEffecting() || effType.getNumber() != 12911) return 0;
		parse();
		return (int) Math.min(Integer.MAX_VALUE, Math.ceil(coefficient * Math.max(0, getParent().getParent().attrVale(101))));
	}

	@Override
	public int effectTime() {
		parse();
		long seconds = (long) durationSeconds + Math.max(0, getSoulEffVal(EffType.HERO_12924));
		return (int) Math.min(Integer.MAX_VALUE, seconds * 1000L);
	}
}
