package com.hawk.activity.type.impl.soldierExchange389.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

@HawkConfigManager.XmlResource(file = "activity/new_soldier_exchange/%s/new_soldier_exchange_shop.xml", autoLoad = false, loadParams = "389")
public class SoldierExchange389ShopCfg extends HawkConfigBase {
    @Id
    private final int id;
    private final int soldierType;
    private final String pay;
    private final String gain;
    private final int exchangeCount;

    public SoldierExchange389ShopCfg() {
        id = 0;
        soldierType = 0;
        exchangeCount = 0;
        pay = "";
        gain = "";
    }

    public int getId() {
        return id;
    }

    public int getSoldierType() {
        return soldierType;
    }

    public String getPay() {
        return pay;
    }

    public String getGain() {
        return gain;
    }

    public int getExchangeCount() {
        return exchangeCount;
    }

}
