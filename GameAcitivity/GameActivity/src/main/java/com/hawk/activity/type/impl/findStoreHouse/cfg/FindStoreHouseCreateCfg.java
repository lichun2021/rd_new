package com.hawk.activity.type.impl.findStoreHouse.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkWeightFactor;

import java.util.Comparator;
import java.util.TreeMap;

@HawkConfigManager.XmlResource(file = "activity/act_findStorehouse386/act_findStorehouse386_create.xml")
public class FindStoreHouseCreateCfg extends HawkConfigBase {
    @Id
    protected final int id;
    protected final int createTreasurePointArea;
    protected final String buildPoolId;
    protected final int maxVipLimit;
    protected final int maxBaseLimit;
    /**
     * 随机建筑池
     */
    private HawkWeightFactor<Integer> randomPool;

    private static final TreeMap<Integer, TreeMap<Integer, FindStoreHouseCreateCfg>> configMap = new TreeMap<>(Comparator.reverseOrder());

    public FindStoreHouseCreateCfg() {
        id = 0;
        createTreasurePointArea = 0;
        maxVipLimit = 0;
        maxBaseLimit = 0;
        buildPoolId = "";
    }

    @Override
    protected boolean assemble() {
        TreeMap<Integer, FindStoreHouseCreateCfg> vipLimitMap = configMap.computeIfAbsent(maxVipLimit, k -> new TreeMap<>(Comparator.reverseOrder()));
        vipLimitMap.put(maxBaseLimit, this);

        HawkWeightFactor<Integer> randomAwardObj = new HawkWeightFactor<>();
        if (!HawkOSOperator.isEmptyString(buildPoolId)) {
            String[] reward = buildPoolId.split(",");
            for (String single : reward) {
                String[] split = single.split("_");
                randomAwardObj.addWeightObj(Integer.parseInt(split[1]), Integer.parseInt(split[0]));
            }
        }
        this.randomPool = randomAwardObj;
        return true;
    }

    public static FindStoreHouseCreateCfg getTreasurePool(int castleLevel, int vipLevel) {
        if (configMap.isEmpty()) {
            return null;
        }

        Integer vipKey = configMap.floorKey(vipLevel);
        if (vipKey == null) {
            vipKey = configMap.firstKey();
        }

        TreeMap<Integer, FindStoreHouseCreateCfg> innerMap = configMap.get(vipKey);
        if (innerMap.isEmpty()) {
            return null;
        }

        Integer castleKey = innerMap.floorKey(castleLevel);
        if (castleKey == null) {
            castleKey = innerMap.firstKey();
        }

        return innerMap.get(castleKey);
    }

    public HawkWeightFactor<Integer> getRandomPool() {
        return randomPool;
    }

    public int getCreateTreasurePointArea() {
        return createTreasurePointArea;
    }
}
