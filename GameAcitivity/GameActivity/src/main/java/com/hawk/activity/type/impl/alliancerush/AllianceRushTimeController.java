package com.hawk.activity.type.impl.alliancerush;

import com.hawk.activity.type.impl.alliancerush.cfg.AllianceRushKVCfg;
import com.hawk.activity.type.impl.alliancerush.cfg.AllianceRushTimeCfg;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;

/**
 * 联盟冲刺活动时间控制器
 *
 * @author Frank
 * @date 2025/9/5
 */
public class AllianceRushTimeController extends ExceptCurrentTermTimeController {

	@Override
	public Class<? extends HawkConfigBase> getTimeCfgClass() {
		return AllianceRushTimeCfg.class;
	}

	public long getServerDelay() {
		AllianceRushKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(AllianceRushKVCfg.class);
		if (cfg != null) {
			return cfg.getServerDelay();
		}
		
		return 0;
	}

}
