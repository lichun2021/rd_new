package com.hawk.activity.type.impl.alliancerush.cfg;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import java.util.List;

/**
 * 联盟 Rush 抽卡配置
 *
 * @author XmlToJavaConverter Tool
 * @since 2025-09-09
 */
@HawkConfigManager.XmlResource(file = "activity/alliance_rush/alliance_rush_gacha.xml")
public class AllianceRushGachaCfg extends HawkConfigBase {
     // auto generated fields define begin
    @Id
    private final int id;
    private final String item;
    private final int rareItem;
    private final int weight1;
    private final int weight2;
    private final int weight3;
    /** 最大可抽取次数 */
    private final int maxNum;
    // auto generated fields define end

   // assemble fields define start
   private List<Reward.RewardItem.Builder> rewardList;
   // assemble fields define end

    public AllianceRushGachaCfg() {
        // auto generated fields init begin
        this.id = 0;
            
        this.item = "";    
        this.rareItem = 0;
            
        this.weight1 = 0;
        this.weight2 = 0;
        this.weight3 = 0;
        this.maxNum = 0;
        // auto generated fields init end

        // assemble fields init start

        // assemble fields init end
    }
    
    public int getId() {
        return id;
    }
    
    public String getItem() {
        return item;
    }
    
    public int getRareItem() {
        return rareItem;
    }
    
    public int getWeight1() {
        return weight1;
    }
    
    public int getWeight2() {
        return weight2;
    }
    

    @Override
    protected boolean assemble() {
        // TODO extra assemble
        rewardList = RewardHelper.toRewardItemImmutableList(item);

        return super.assemble();
    }

    @Override
    protected boolean checkValid() {
        // TODO extra checkValid
        return super.checkValid();
    }

    public List<Reward.RewardItem.Builder> getRewardList() {
        return rewardList;
    }

    public int getWeight3() {
        return weight3;
    }

    public int getMaxNum() {
        return maxNum;
    }
}