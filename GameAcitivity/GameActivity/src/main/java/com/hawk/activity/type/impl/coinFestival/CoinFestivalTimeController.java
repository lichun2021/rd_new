package com.hawk.activity.type.impl.coinFestival;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.timeController.impl.JoinCurrentTermTimeController;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalKVCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalTimeCfg;

/**
 * 活动409（币享周年）时间控制器
 */
public class CoinFestivalTimeController extends JoinCurrentTermTimeController {

	@Override
	public long getServerDelay() {
		CoinFestivalKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(CoinFestivalKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0L;
	}

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return CoinFestivalTimeCfg.class;
	}
}
