package com.hawk.activity.type.impl.findStoreHouse;

import com.hawk.activity.timeController.impl.ExceptCurrentTermTimeController;
import com.hawk.activity.type.impl.findStoreHouse.cfg.FindStoreHouseActivityKVCfg;
import com.hawk.activity.type.impl.findStoreHouse.cfg.FindStoreHouseActivityTimeCfg;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

public class FindStoreHouseTimeController extends ExceptCurrentTermTimeController {
    @Override
    public long getServerDelay() {
        FindStoreHouseActivityKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(FindStoreHouseActivityKVCfg.class);
        if (cfg != null) {
            return cfg.getServerDelay();
        }
        return 0;
    }

    @Override
    public Class<? extends HawkConfigBase> getTimeCfgClass() {
        return FindStoreHouseActivityTimeCfg.class;
    }

}

