package com.hawk.activity.type.impl.luxurydress;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import com.hawk.activity.timeController.impl.JoinCurrentTermTimeController;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressKVCfg;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressTimeCfg;

public class LuxuryDressTimeController extends JoinCurrentTermTimeController {

	@Override
	public long getServerDelay() {
		LuxuryDressKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(LuxuryDressKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0;
	}

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return LuxuryDressTimeCfg.class;
	}

}
