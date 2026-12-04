package com.hawk.activity.type.impl.ann7party384;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;
import com.hawk.activity.type.impl.ann7party384.cfg.Ann7Party384KVCfg;
import com.hawk.activity.type.impl.ann7party384.cfg.Ann7Party384TimeCfg;

public class Ann7Party384TimeController extends ExceptCurrentTermTimeController{

	@Override
	public long getServerDelay() {
		Ann7Party384KVCfg cfg = HawkConfigManager.getInstance().getKVInstance(Ann7Party384KVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0L;
	}

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return Ann7Party384TimeCfg.class;
	}

}
