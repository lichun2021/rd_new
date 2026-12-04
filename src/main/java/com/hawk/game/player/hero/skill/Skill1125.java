package com.hawk.game.player.hero.skill;

import com.hawk.game.config.HeroSkillCfg;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.util.EffectParams;

/** Both source proficiency entries; inherited per-map casts/CD/persistence are unchanged. */
@HeroSkill(skillID = {112501,112502,112503,112504,112505})
public class Skill1125 extends ISSSHeroSkill {
    private String parsed;
    private double reduceCoefficient, bonusCoefficient;
    private int durationSeconds;
    private void parse() {
        HeroSkillCfg cfg = getCfg();
        String value = cfg.getProficiencyEffect();
        if (value.equals(parsed)) return;
        double reduce = -1, bonus = -1; int duration = -1;
        for (String entry : value.split("\\|")) {
            String[] parts = entry.split("_");
            if (parts.length != 3) throw new IllegalArgumentException("Morning proficiency tuple: " + entry);
            int id = Integer.parseInt(parts[0]); double coefficient = Double.parseDouble(parts[1]); int seconds = Integer.parseInt(parts[2]);
            if (!Double.isFinite(coefficient) || coefficient < 0 || seconds < 0 || (duration >= 0 && duration != seconds))
                throw new IllegalArgumentException("Morning proficiency coefficient/duration: " + entry);
            if (id == 13008 && reduce < 0) reduce = coefficient;
            else if (id == 13009 && bonus < 0) bonus = coefficient;
            else throw new IllegalArgumentException("Morning unexpected/duplicate proficiency: " + entry);
            duration = seconds;
        }
        if (reduce < 0 || bonus < 0) throw new IllegalArgumentException("Morning requires both active effects");
        reduceCoefficient = reduce; bonusCoefficient = bonus; durationSeconds = duration; parsed = value;
    }
    @Override public int getShowProficiencyEffect() { return isEffecting() ? 13008 : 0; }
    @Override public int getProficiencyEffect(EffType effect, EffectParams params) {
        if (!isEffecting() || (effect.getNumber() != 13008 && effect.getNumber() != 13009)) return 0;
        parse();
        double coefficient = effect.getNumber() == 13008 ? reduceCoefficient : bonusCoefficient;
        // Existing ISSSHeroSkill contract: coefficient * military attr, NOT skillLevel.
        double value = Math.ceil(coefficient * Math.max(0, getParent().getParent().attrVale(101)));
        return (int) Math.min(Integer.MAX_VALUE, value);
    }
    @Override public int effectTime() {
        parse();
        long seconds = (long) durationSeconds + Math.max(0, getSoulEffVal(EffType.HERO_13015));
        return (int) Math.min(Integer.MAX_VALUE, seconds * 1000L);
    }
}
