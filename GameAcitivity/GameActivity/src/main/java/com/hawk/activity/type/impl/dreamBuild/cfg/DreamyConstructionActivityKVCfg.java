package com.hawk.activity.type.impl.dreamBuild.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;


@HawkConfigManager.KVResource(file = "activity/dreamyConstruction387/dreamyConstruction387_const.xml")
public class DreamyConstructionActivityKVCfg extends HawkConfigBase {
	
	/** 服务器开服延时开启活动时间 单位:s*/
	private final int serverDelay;
	
	private final int unlockLevelLimit;
	
	public DreamyConstructionActivityKVCfg() {
		serverDelay = 0;
		unlockLevelLimit = 0;
	}
	
	public long getServerDelay() {
		return serverDelay * 1000l;
	}

	@Override
	protected boolean assemble() {
		return true;
	}
	
	public int getUnlockLevelLimit() {
		return unlockLevelLimit;
	}

}
