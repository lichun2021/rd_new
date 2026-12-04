package com.hawk.activity.type.impl.alliancerush.cfg;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import java.util.List;

/**
 * 联盟冲刺积分等级奖励
 *
 * @author XmlToJavaConverter Tool
 * @since 2025-09-09
 */
@HawkConfigManager.XmlResource(file = "activity/alliance_rush/alliance_rush_level.xml")
public class AllianceRushLevelCfg extends HawkConfigBase {
     // auto generated fields define begin
    @Id
    private final int level;
    private final int levelUpExp;
    private final int allianceLevelUpExp;
    private final String normalReward;
    private final String allianceReward;
    private final String advReward;
    // auto generated fields define end

   // assemble fields define start
    private List<Reward.RewardItem.Builder> normalRewardList;
    private List<Reward.RewardItem.Builder> allianceRewardList;
    private List<Reward.RewardItem.Builder> advRewardList;
    // assemble fields define end

    public AllianceRushLevelCfg() {
        // auto generated fields init begin
        this.level = 0;
            
        this.levelUpExp = 0;
            
        this.allianceLevelUpExp = 0;
            
        this.normalReward = "";    
        this.allianceReward = "";    
        this.advReward = "";    
        // auto generated fields init end

        // assemble fields init start

        // assemble fields init end
    }
    
    public int getLevel() {
        return level;
    }
    
    public int getLevelUpExp() {
        return levelUpExp;
    }
    
    public int getAllianceLevelUpExp() {
        return allianceLevelUpExp;
    }
    
    public String getNormalReward() {
        return normalReward;
    }
    
    public String getAllianceReward() {
        return allianceReward;
    }
    
    public String getAdvReward() {
        return advReward;
    }

    public List<Reward.RewardItem.Builder> getAdvRewardList() {
        return advRewardList;
    }

    public List<Reward.RewardItem.Builder> getAllianceRewardList() {
        return allianceRewardList;
    }

    public List<Reward.RewardItem.Builder> getNormalRewardList() {
        return normalRewardList;
    }

    @Override
    protected boolean assemble() {
        // TODO extra assemble
        normalRewardList = RewardHelper.toRewardItemImmutableList(normalReward);
        allianceRewardList = RewardHelper.toRewardItemImmutableList(allianceReward);
        advRewardList = RewardHelper.toRewardItemImmutableList(advReward);
        return super.assemble();
    }

    @Override
    protected boolean checkValid() {
        // TODO extra checkValid
        /*if (normalRewardList == null || normalRewardList.isEmpty()) {
            return false;
        }
        if (allianceRewardList == null || allianceRewardList.isEmpty()) {
            return false;
        }
        if (advRewardList == null || advRewardList.isEmpty()) {
            return false;
        }*/
//        RewardHelper.checkRewardItem(normalRewardList);
//        RewardHelper.checkRewardItem(allianceRewardList);
//        RewardHelper.checkRewardItem(advRewardList);

        return super.checkValid();
    }

}