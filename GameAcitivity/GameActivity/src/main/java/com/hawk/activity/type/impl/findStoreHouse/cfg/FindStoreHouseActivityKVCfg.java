package com.hawk.activity.type.impl.findStoreHouse.cfg;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;
import org.hawk.os.HawkWeightFactor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@HawkConfigManager.KVResource(file = "activity/act_findStorehouse386/act_findStorehouse386_const.xml")
public class FindStoreHouseActivityKVCfg extends HawkConfigBase {
    /**
     * 单例
     */
    private static FindStoreHouseActivityKVCfg instance = null;

    /**
     * @return
     */
    public static FindStoreHouseActivityKVCfg getInstance() {
        return instance;
    }

    /**
     * 服务器开服延时开启活动时间
     */
    private final int serverDelay;
    private final String activityFindTime;
    private final String mapchipItems;
    private final int maxSearchRadius;
    private final int findTimesLimit;
    private final int getArmoryTreasuryAwardTimesLimit;
    private final int helpAwardTimesLimit;
    private final int helpTimesLimit;
    private final int getAwardTimesLimit;
    private final int findAwardBuildSpeed;
    private final int findPylonBuildSpeed;
    private final String helpAward;
    private final int helpCD;
    private List<Reward.RewardItem.Builder> mapchipItemList;
    private List<Reward.RewardItem.Builder> helpAwardList;
    private final Map<Integer, List<String>> searchOpenTime = new HashMap<>();

    public FindStoreHouseActivityKVCfg() {
        instance = this;
        serverDelay = 0;
        findAwardBuildSpeed = 0;
        findPylonBuildSpeed = 0;
        findTimesLimit = 0;
        getArmoryTreasuryAwardTimesLimit = 0;
        helpAwardTimesLimit = 0;
        maxSearchRadius = 10;
        mapchipItems = "";
        activityFindTime = "";
        helpAward = "";
        helpCD = 0;
        helpTimesLimit = 5;
        getAwardTimesLimit = 5;
    }

    @Override
    protected boolean assemble() {
        mapchipItemList = RewardHelper.toRewardItemImmutableList(mapchipItems);
        helpAwardList = RewardHelper.toRewardItemImmutableList(helpAward);
        if (!HawkOSOperator.isEmptyString(activityFindTime)) {
            String[] time = activityFindTime.split(",");
            for (String s : time) {
                String[] openTime = s.split("-");
                searchOpenTime.put(Arrays.hashCode(openTime), Arrays.asList(openTime[0], openTime[1]));
            }
        }
        return true;
    }

    public long getServerDelay() {
        return serverDelay * 1000L;
    }

    public List<Reward.RewardItem.Builder> getMapchipItemList() {
        return mapchipItemList;
    }

    public int getMaxSearchRadius() {
        return maxSearchRadius;
    }

    public int getFindTimesLimit() {
        return findTimesLimit;
    }

    public int getArmoryTreasuryAwardTimesLimit() {
        return getArmoryTreasuryAwardTimesLimit;
    }

    public int getFindAwardBuildSpeed() {
        return findAwardBuildSpeed;
    }

    public int getFindPylonBuildSpeed() {
        return findPylonBuildSpeed;
    }

    public boolean isOpen(long time) {
        LocalDateTime localDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), TimeZone.getDefault().toZoneId());
        String curTime = localDateTime.format(DateTimeFormatter.ofPattern("HH:mm"));
        for (List<String> openTime : searchOpenTime.values()) {
            String startTime = openTime.get(0);
            String endTime = openTime.get(1);
            if (startTime.compareTo(curTime) <= 0 && endTime.compareTo(curTime) >= 0) {
                return true;
            }
        }
        return false;
    }

    public String getHelpAward() {
        return helpAward;
    }

    public int getHelpCD() {
        return helpCD * 1000;
    }

    public int getHelpAwardTimesLimit() {
        return helpAwardTimesLimit;
    }

    public List<Reward.RewardItem.Builder> getHelpAwardList() {
        return helpAwardList;
    }

    public int getHelpTimesLimit() {
        return helpTimesLimit;
    }

    public int getGetAwardTimesLimit() {
        return getAwardTimesLimit;
    }
}
