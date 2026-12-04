package com.hawk.activity.type.impl.findStoreHouse.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkRand;
import org.hawk.os.HawkWeightFactor;

@HawkConfigManager.XmlResource(file = "activity/act_findStorehouse386/act_findStorehouse386_buildPool.xml")
public class FindStoreHouseBuildPoolCfg extends HawkConfigBase {
    @Id
    protected final int poolId;
    protected final int createTreasureBuildId;
    protected final int createTreasureBuildWeight;
    protected final int armoryTreasuryCreateMinLimit;
    protected final int armoryTreasuryCreateMaxLimit;
    protected final String armoryTreasuryBuildId;
    /**
     * 随机建筑池
     */
    private HawkWeightFactor<Integer> randomTreasuryBuild;

    public FindStoreHouseBuildPoolCfg() {
        poolId = 0;
        createTreasureBuildId = 0;
        createTreasureBuildWeight = 0;
        armoryTreasuryCreateMinLimit = 0;
        armoryTreasuryCreateMaxLimit = 0;
        armoryTreasuryBuildId = "";
    }

    @Override
    protected boolean assemble() {
        HawkWeightFactor<Integer> randomAwardObj = new HawkWeightFactor<>();
        if (!HawkOSOperator.isEmptyString(armoryTreasuryBuildId)) {
            String[] reward = armoryTreasuryBuildId.split(",");
            for (String single : reward) {
                String[] split = single.split("_");
                randomAwardObj.addWeightObj(Integer.parseInt(split[1]), Integer.parseInt(split[0]));
            }
        }
        this.randomTreasuryBuild = randomAwardObj;
        return true;
    }

    public int getCreateTreasureBuildId() {
        return createTreasureBuildId;
    }

    public int getCreateTreasureBuildWeight() {
        return createTreasureBuildWeight;
    }

    public int getArmoryTreasuryCreateMinLimit() {
        return armoryTreasuryCreateMinLimit;
    }

    public int getArmoryTreasuryCreateMaxLimit() {
        return armoryTreasuryCreateMaxLimit;
    }

    public String getArmoryTreasuryBuildId() {
        return armoryTreasuryBuildId;
    }

    public int getRandomOnce() {
        return HawkRand.randInt(this.armoryTreasuryCreateMinLimit, this.armoryTreasuryCreateMaxLimit);
    }

    public HawkWeightFactor<Integer> getRandomTreasuryBuild() {
        return randomTreasuryBuild;
    }
}
