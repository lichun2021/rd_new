package com.hawk.activity.type.impl.findStoreHouse.cfg;

import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.serialize.string.SerializeHelper;
import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkException;

import java.util.Collections;
import java.util.List;

/**
 * 386活动任务配置
 */
@HawkConfigManager.XmlResource(file = "activity/act_findStorehouse386/act_findStorehouse386_achieve.xml")
public class FindStoreHouseAchieveCfg extends AchieveConfig {
    /**
     * 成就id
     */
    @Id
    private final int achieveId;
    /**
     * 条件类型
     */
    private final int conditionType;
    /**
     * 条件值
     */
    private final String conditionValue;
    /**
     * 奖励列表
     */
    private final int rewards;
    private final int refreshType;

    private AchieveType achieveType;
    private List<Integer> conditionValueList;

    public FindStoreHouseAchieveCfg() {
        achieveId = 0;
        conditionType = 0;
        refreshType = 0;
        rewards = 0;
        conditionValue = "";
    }

    @Override
    protected boolean assemble() {
        try {
            achieveType = AchieveType.getType(conditionType);
            if (achieveType == null) {
                HawkLog.errPrintln("achieve type not found! type: {}", conditionType);
                return false;
            }
            conditionValueList = SerializeHelper.stringToList(Integer.class, conditionValue, SerializeHelper.ATTRIBUTE_SPLIT);


        } catch (Exception e) {
            HawkException.catchException(e);
            return false;
        }
        return true;
    }

    @Override
    public int getAchieveId() {
        return achieveId;
    }

    @Override
    public AchieveType getAchieveType() {
        return achieveType;
    }

    @Override
    public List<Integer> getConditionValues() {
        return conditionValueList;
    }

    @Override
    public List<RewardItem.Builder> getRewardList() {
        return Collections.emptyList();
    }

    @Override
    public String getReward() {
        return "";
    }

    public int getRefreshType() {
        return refreshType;
    }

    public int getAwardId() {
        return rewards;
    }
}
