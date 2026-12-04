package com.hawk.activity.type.impl.alliancerush.cfg;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward;
import com.hawk.gamelib.activity.ConfigChecker;
import com.hawk.serialize.string.SerializeHelper;
import org.apache.commons.lang.StringUtils;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import java.security.InvalidParameterException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 联盟冲刺配置
 *
 * @author XmlToJavaConverter Tool
 * @since 2025-09-09
 */
@HawkConfigManager.KVResource(file = "activity/alliance_rush/alliance_rush_cfg.xml")
public class AllianceRushKVCfg extends HawkConfigBase {
    // auto generated fields define begin
    /** 服务器开服延时开启活动时间 */
    private final int serverDelay;
    private final String pointId;
    private final int luckMax;
    /** 大于多少可出稀有 */
    private final int luckX;
    /** 抽奖花费 */
    private final String lotteryCost;
    /** 特殊抽取结果 */
    private final String specialGachaResult;
    /** 活动结束回收道具信息 */
    private final String recover;
    // auto generated fields define end

    // assemble fields define start
    /** 积分道具id */
    private int pointItemId;
    /** 抽奖花费列表 */
    private List<Reward.RewardItem.Builder> lotteryCostItemList;
    /** 特殊抽取结果<次数， 奖池id> */
    private Map<Integer, Integer> specialGachaResultMap;
    /** 活动结束回收道具列表 */
    private List<Reward.RewardItem.Builder> recoverItemList;
    // assemble fields define end

    public AllianceRushKVCfg() {
        // auto generated fields init begin
        this.serverDelay = 0;

        this.pointId = "";
        this.luckMax = 0;

        this.luckX = 0;

        this.lotteryCost = "";
        this.specialGachaResult = "";
        this.recover = "";
        // auto generated fields init end

        // assemble fields init start

        // assemble fields init end
    }

    public long getServerDelay() {
        return serverDelay * 1000l;
    }

    public String getPointId() {
        return pointId;
    }

    public int getLuckMax() {
        return luckMax;
    }

    public int getLuckX() {
        return luckX;
    }

    public List<Reward.RewardItem.Builder> getLotteryCostItems() {
        return RewardHelper.toRewardItemImmutableList(this.lotteryCost);
    }

    @Override
    protected boolean assemble() {
        // TODO extra assemble
        ImmutableList<Reward.RewardItem.Builder> lotteryCostItems = RewardHelper.toRewardItemImmutableList(this.lotteryCost);
        if (lotteryCostItems == null || lotteryCostItems.isEmpty()) {
            return false;
        }
        this.lotteryCostItemList = lotteryCostItems;
//        RewardHelper.checkRewardItem(lotteryCostItems);

        Reward.RewardItem.Builder pointItem = RewardHelper.toRewardItem(this.pointId);
        if (pointItem == null) {
            return false;
        }
        this.pointItemId = pointItem.getItemId();
//        RewardHelper.checkRewardItem(pointItem.getItemType(), pointItem.getItemId(), pointItem.getItemCount());

        Map<Integer, Integer> specialMap = new HashMap<>();
        if (StringUtils.isNotEmpty(this.specialGachaResult)) {
            String[] specialResultArray = this.specialGachaResult.split(",");
            for (String specialResult : specialResultArray) {
                String[] specialCountId = specialResult.split("_");
                int count = Integer.parseInt(specialCountId[0]);
                int gachaId = Integer.parseInt(specialCountId[1]);
                specialMap.put(count, gachaId);
            }
        }
        this.specialGachaResultMap = ImmutableMap.copyOf(specialMap);

        assembleRecoverList();

        return super.assemble();
    }

    /**
     * 组装活动结束回收道具列表
     */
    private void assembleRecoverList() {
        List<Reward.RewardItem.Builder> recoverItemList = new ArrayList<>();
        String[] arr = this.recover.trim().split(SerializeHelper.BETWEEN_ITEMS);
        for (String str : arr) {
            Reward.RewardItem.Builder costItemBuilder = RewardHelper.toRewardItem(str);
            recoverItemList.add(costItemBuilder);
        }
        this.recoverItemList = ImmutableList.copyOf(recoverItemList);
    }

    @Override
    protected boolean checkValid() {
        // TODO extra checkValid
        if (this.luckMax <= 0 || this.luckX <= 0) {
            return false;
        }

        String[] arr = this.recover.trim().split("|");
        for (String str : arr) {
            if (!ConfigChecker.getDefaultChecker().checkAwardsValid(str)) {
                throw new InvalidParameterException(String.format("AllianceRushKVCfg recover error, recover: %s", recover));
            }
        }

        return super.checkValid();
    }

    public int getPointItemId() {
        return pointItemId;
    }

    /**
     * 活动结束回收道具列表
     *
     * @return
     */
    public List<Reward.RewardItem.Builder> getRecoverItemList() {
        return recoverItemList;
    }

    public List<Reward.RewardItem.Builder> getLotteryCostItemList() {
        return lotteryCostItemList;
    }

    public Map<Integer, Integer> getSpecialGachaResultMap() {
        return specialGachaResultMap;
    }

    public String getRecover() {
        return recover;
    }
}