package com.hawk.activity.type.impl.soldierExchange389;

import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.IActivityTimeCfg;
import com.hawk.activity.timeController.impl.ServerOpenTimeController;
import com.hawk.activity.type.impl.soldierExchange389.cfg.SoldierExchange389ActivityTimeCfg;
import com.hawk.activity.type.impl.soldierExchange389.cfg.SoldierExchange389KVCfg;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import java.util.Optional;

public class SoldierExchange389TimeController extends ServerOpenTimeController {

    @Override
    public Class<? extends HawkConfigBase> getTimeCfgClass() {
        return SoldierExchange389ActivityTimeCfg.class;
    }


    @Override
    public long getServerDelay() {
        SoldierExchange389KVCfg cfg = HawkConfigManager.getInstance().getKVInstance(SoldierExchange389KVCfg.class);
        if (cfg != null) {
            return cfg.getServerDelay();
        }
        return 0;
    }

    @Override
    protected Optional<IActivityTimeCfg> getTimeCfg(long now) {
        SoldierExchange389KVCfg kvConfig = HawkConfigManager.getInstance().getKVInstance(SoldierExchange389KVCfg.class);
        long startTimeLimit = kvConfig.getStartTimeLimitValue();
//		long endTimeLimit = kvConfig.getEndTimeLimitValue();
        long serverOpenDate = ActivityManager.getInstance().getDataGeter().getServerOpenDate();
        if (serverOpenDate < startTimeLimit) {
            return Optional.empty();
        }
//		if(serverOpenDate > endTimeLimit){
//			return Optional.empty();
//		}
        return super.getTimeCfg(now);
    }
}
