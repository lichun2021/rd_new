package com.hawk.activity.type.impl.dreamBuild;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;
import com.hawk.activity.type.impl.dreamBuild.cfg.DreamBuildActivityTimeCfg;
import com.hawk.activity.type.impl.dreamBuild.cfg.DreamyConstructionActivityKVCfg;

public class DreamyConstructionController extends ExceptCurrentTermTimeController {

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return DreamBuildActivityTimeCfg.class;
	}

	@Override
	public long getServerDelay() {
		DreamyConstructionActivityKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(DreamyConstructionActivityKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0;
	}
}
