package com.hawk.activity.type.impl.alliancerush.cfg;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.game.protocol.Reward;
import com.hawk.serialize.string.SerializeHelper;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkException;

import java.util.List;

/**
 * 联盟 Rush 成就配置
 *
 * @author XmlToJavaConverter Tool
 * @since 2025-09-09
 */
@HawkConfigManager.XmlResource(file = "activity/alliance_rush/alliance_rush_achieve.xml")
public class AllianceRushAchieveCfg extends AchieveConfig {
     // auto generated fields define begin
    /** 成就id*/
    @Id
    private final int achieveId;
    /** 条件类型*/
    private final int conditionType;
    /** 条件值*/
    private final String conditionValue;
    /** 奖励列表*/
    private final String rewards;
    private final int reset;
    private final int group;
    // auto generated fields define end

   // assemble fields define start
    private AchieveType achieveType;
    private List<Reward.RewardItem.Builder> rewardList;
    private List<Integer> conditionValueList;
   // assemble fields define end

    public AllianceRushAchieveCfg() {
        // auto generated fields init begin
        this.achieveId = 0;
            
        this.conditionType = 0;
            
        this.conditionValue = "";    
        this.rewards = "";    
        this.reset = 0;
            
        this.group = 0;
            
        // auto generated fields init end

        // assemble fields init start

        // assemble fields init end
    }
    
    public int getAchieveId() {
        return achieveId;
    }
    
    public int getConditionType() {
        return conditionType;
    }
    
    public String getConditionValue() {
        return conditionValue;
    }
    
    public String getReward() {
        return rewards;
    }
    
    public int getReset() {
        return reset;
    }
    
    public int getGroup() {
        return group;
    }
    

    @Override
    protected boolean assemble() {
        try {
            achieveType = AchieveType.getType(conditionType);
            if (achieveType == null) {
                HawkLog.errPrintln("achieve type not found! type: {}", conditionType);
                return false;
            }
            rewardList = RewardHelper.toRewardItemImmutableList(rewards);
            conditionValueList = SerializeHelper.stringToList(Integer.class, conditionValue, SerializeHelper.ATTRIBUTE_SPLIT);
        } catch (Exception e) {
            HawkException.catchException(e);
            return false;
        }
        return super.assemble();
    }

    @Override
    protected boolean checkValid() {
        if (conditionValueList == null || conditionValueList.isEmpty()) {
            HawkLog.errPrintln("conditionValueList is empty!");
            return false;
        }
        if (rewardList == null || rewardList.isEmpty()) {
            HawkLog.errPrintln("rewardList is empty!");
            return false;
        }
        if (reset != 0 && reset != 1) {
            HawkLog.errPrintln("reset must be 0 or 1!");
            return false;
        }
        AchieveType type = AchieveType.getType(conditionType);
        if (type == null) {
            HawkLog.errPrintln("achieve type not found! type: {}", conditionType);
            return false;
        }

        return super.checkValid();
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
    public List<Reward.RewardItem.Builder> getRewardList() {
        return rewardList;
    }
}