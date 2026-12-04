package com.hawk.game.dress.luxury;

import java.util.HashSet;
import java.util.Set;
import org.apache.commons.lang.math.NumberUtils;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import com.hawk.game.config.DressCfg;
import com.hawk.game.config.DressWorldHighendCfg;
import com.hawk.game.config.SkillCfg;
import com.hawk.game.entity.item.DressItem;
import com.hawk.game.protocol.Const.EffType;

/** Owned luxury passives. The 90004 source text confirms +15% stamina recovery.
 * New source uiType=5,param1=3 uses param2 in ten-thousandths. This adapter does
 * not activate the still-unresolved param1=4 active skill or grant ownership.
 */
public final class LuxuryPassiveEffect {
    private LuxuryPassiveEffect() { }

    public static int getEffect(Iterable<DressItem> owned, int effectId, long now) {
        if (effectId != EffType.PLAYER_VIT_PER_VALUE || owned == null) {
            return 0;
        }
        HawkConfigManager configs = HawkConfigManager.getInstance();
        ConfigIterator<DressWorldHighendCfg> luxury = configs.getConfigIterator(DressWorldHighendCfg.class);
        Set<Integer> countedSkills = new HashSet<>();
        long value = 0;
        while (luxury.hasNext()) {
            DressWorldHighendCfg highend = luxury.next();
            DressCfg model = configs.getConfigByKey(DressCfg.class, highend.getDressId());
            if (model == null || !ownsActive(owned, model, now)) {
                continue;
            }
            for (int skillId : highend.getLuxuryPassSkillSet()) {
                SkillCfg skill = configs.getConfigByKey(SkillCfg.class, skillId);
                if (skill == null || skill.getUiType() != SkillCfg.LUXURY_SKILL || skill.getType() != 0
                        || NumberUtils.toInt(skill.getParam1()) != 3 || !countedSkills.add(skillId)) {
                    continue;
                }
                value += Math.max(0, NumberUtils.toInt(skill.getParam2()));
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    private static boolean ownsActive(Iterable<DressItem> owned, DressCfg model, long now) {
        for (DressItem item : owned) {
            if (item.getDressType() == model.getDressType() && item.getModelType() == model.getModelType()
                    && item.getStartTime() >= 0 && item.getStartTime() <= now
                    && item.getContinueTime() > 0 && now - item.getStartTime() < item.getContinueTime()) {
                return true;
            }
        }
        return false;
    }
}
