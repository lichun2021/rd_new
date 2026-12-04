package com.hawk.activity.type.impl.findStoreHouse.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

@HawkConfigManager.XmlResource(file = "activity/act_findStorehouse386/act_findStorehouse386_build.xml")
public class FindStoreHouseBuildCfg extends HawkConfigBase {
    @Id
    // 建筑ID
    protected final int buildId;
    // 建筑类型 1.藏宝点 2.军事宝库
    protected final int buildType;
    // 需要占领时间（秒）
    protected final int holdTime;
    // 建筑生命周期秒
    protected final int live;
    // 占领奖励
    protected final int award;
    // 联盟礼
    protected final int unionAward;
    // 品质
    protected final int buildQuality;
    protected final int thirdBuildId;

    public FindStoreHouseBuildCfg() {
        buildId = 0;
        buildType = 0;
        holdTime = 0;
        live = 0;
        unionAward = 0;
        award = 0;
        buildQuality = 0;
        thirdBuildId = 0;
    }

    @Override
    protected boolean assemble() {
        return true;
    }

    public int getBuildId() {
        return buildId;
    }

    public int getLive() {
        return live;
    }

    public int getHoldTime() {
        return holdTime;
    }

    public int getAward() {
        return award;
    }

    public int getUnionAward() {
        return unionAward;
    }

    public int getThirdBuildId() {
        return thirdBuildId;
    }
}
