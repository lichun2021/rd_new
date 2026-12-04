package com.hawk.activity.type.impl.armourImmort.cfg;

import java.util.HashMap;
import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

/**
 * @author richard
 */
@HawkConfigManager.XmlResource(file = "activity/armourImmortAct388/armourImmortAct388_shop.xml", autoLoad=false, loadParams="378")
public class ArmourImmortShopCfg extends HawkConfigBase {
    @Id
    private final int id;

    /**
     * 0普通  1直购  2金条
     */
    private final int shopItemType;
    
    /**
     * 刷新   1是每天刷新
     */
    private final int refreshType;
    
    /**
     * 购买次数
     */
    private final int times;
    /**
     * 消耗
     */
    private final String payItem;
    
    /**
     * 获取
     */
    private final String getItem;
    
    
    private final String iosPayId;
    
    private final String androidPayId;
    
    private final int payQuota;

    private static Map<String, Integer> payGiftIdMap = new HashMap<String, Integer>();
   

    public ArmourImmortShopCfg() {
        id = 0;
        shopItemType = 0;
        refreshType = 0;
        payItem = "";
        getItem = "";
        iosPayId = "";
        androidPayId = "";
        payQuota = 0;
        times = 0;
    }

    @Override
    protected boolean assemble() {
    	if(!HawkOSOperator.isEmptyString(this.iosPayId)){
    		payGiftIdMap.put(iosPayId, id);
    	}
    	if(!HawkOSOperator.isEmptyString(this.androidPayId)){
    		payGiftIdMap.put(androidPayId, id);
    	}
    	return true;
    }
    
    
    @Override
    protected final boolean checkValid() {
        return super.checkValid();
    }
    
    
    public int getId() {
        return id;
    }

    public int getShopItemType() {
		return shopItemType;
	}
    
    public int getRefreshType() {
		return refreshType;
	}
    
    public String getPayItem() {
		return payItem;
	}
    
    public String getGetItem() {
		return getItem;
	}
    
    public String getIosPayId() {
		return iosPayId;
	}
    
    public String getAndroidPayId() {
		return androidPayId;
	}
    
    public int getPayQuota() {
		return payQuota;
	}
    
    public int getTimes() {
		return times;
	}
    
    
    
	public static int getGiftId(String payGiftId) {
		if (!payGiftIdMap.containsKey(payGiftId)) {
			return 0;
		}
		return payGiftIdMap.get(payGiftId);
	}

}
