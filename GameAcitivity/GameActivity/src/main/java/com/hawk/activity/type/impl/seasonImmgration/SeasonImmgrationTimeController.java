package com.hawk.activity.type.impl.seasonImmgration;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.timeController.impl.JoinCurrentTermTimeController;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationKVCfg;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationTimeCfg;

/**
 * 活动410（赛季移民）时间控制器
 */
public class SeasonImmgrationTimeController extends JoinCurrentTermTimeController {

	@Override
	public long getServerDelay() {
		SeasonImmgrationKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(SeasonImmgrationKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0L;
	}

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return SeasonImmgrationTimeCfg.class;
	}
}
