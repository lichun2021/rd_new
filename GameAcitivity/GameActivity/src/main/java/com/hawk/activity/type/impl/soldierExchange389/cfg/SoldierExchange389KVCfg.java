package com.hawk.activity.type.impl.soldierExchange389.cfg;

import com.hawk.serialize.string.SerializeHelper;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;

import java.util.HashMap;
import java.util.Map;

/** 新服兵种转换配置
 *
 * @author Jesse */
@HawkConfigManager.KVResource(file = "activity/new_soldier_exchange/%s/new_soldier_exchange_cfg.xml", autoLoad = false, loadParams = "389")
public class SoldierExchange389KVCfg extends HawkConfigBase {
    // # 服务器开服延时开启活动时间；单位：秒
    private final long serverDelay;// = 0
    // # 最小大本等级可见
    private final int buildMinLevel;
    // # 最小vip等级可见
    private final int vipMinLevel;
    // # 转换消耗
    private final String exchangeCost;// = 30000_9990001_1
    // # 活动期间总共转换次数
    private final int exchangeTotalTime;
    // # 转换CD；单位：秒
    private final int exchangeCD;
    private final String startTimeLimit;
    private long startTimeLimitValue;

    private final Map<Integer, String> exchangeItemMap = new HashMap<>();

    public SoldierExchange389KVCfg() {
        serverDelay = 0;
        buildMinLevel = 0;
        vipMinLevel = 0;
        exchangeTotalTime = 0;
        exchangeCD = 0;
        exchangeCost = "";
        startTimeLimit = "";
    }

    @Override
    protected boolean assemble() {
        startTimeLimitValue = HawkTime.parseTime(startTimeLimit);
        if (!HawkOSOperator.isEmptyString(exchangeCost)) {
            String[] cost = exchangeCost.split(SerializeHelper.ELEMENT_SPLIT);
            for (int i = 0; i < cost.length; i++) {
                exchangeItemMap.put(i, cost[i]);
            }
        }
        return super.assemble();
    }

    public long getServerDelay() {
        return serverDelay * 1000L;
    }

    public int getBuildMinLevel() {
        return buildMinLevel;
    }

    public String getExchangeCost(int index) {
        if (exchangeItemMap.containsKey(index)) {
            return exchangeItemMap.get(index);
        }
        return exchangeItemMap.values().stream().reduce((first,second)-> second).orElse(null);
    }

    public int getExchangeTotalTime() {
        return exchangeTotalTime;
    }

    public int getExchangeCD() {
        return exchangeCD;
    }

    public long getStartTimeLimitValue() {
        return startTimeLimitValue;
    }

    public int getVipMinLevel() {
        return vipMinLevel;
    }
}
