package com.hawk.activity.type.impl.newYearStore;

import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;
import com.hawk.activity.type.impl.newYearStore.cfg.NewYearStoreKVCfg;
import com.hawk.activity.type.impl.newYearStore.cfg.NewYearStoreTimeCfg;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

public class NewYearStoreTimeController extends ExceptCurrentTermTimeController {

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return NewYearStoreTimeCfg.class;
	}

	@Override
	public long getServerDelay() {
		NewYearStoreKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(NewYearStoreKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0;
	}
}