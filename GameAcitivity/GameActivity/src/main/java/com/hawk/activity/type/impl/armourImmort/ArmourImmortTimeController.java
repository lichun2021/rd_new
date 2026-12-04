package com.hawk.activity.type.impl.armourImmort;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortKVCfg;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortTimeCfg;


/**
 * 
 * @author che
 *
 */
public class ArmourImmortTimeController extends ExceptCurrentTermTimeController {

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return ArmourImmortTimeCfg.class;
	}

	@Override
	public long getServerDelay() {
		ArmourImmortKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(ArmourImmortKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		return 0;
	}
	
	

}
