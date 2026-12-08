package com.hawk.activity.type.impl.starVoyage;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;
import com.hawk.activity.type.impl.starVoyage.cfg.StarVoyageKVCfg;
import com.hawk.activity.type.impl.starVoyage.cfg.StarVoyageTimeCfg;

/**
 * 活动 408（星轨溯源）时间控制器
 */
public class StarVoyageTimeController extends ExceptCurrentTermTimeController {

	@Override
	public long getServerDelay() {
		StarVoyageKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(StarVoyageKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0L;
	}

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return StarVoyageTimeCfg.class;
	}
}
