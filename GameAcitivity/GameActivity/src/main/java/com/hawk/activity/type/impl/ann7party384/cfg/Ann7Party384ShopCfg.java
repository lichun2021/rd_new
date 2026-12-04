
package com.hawk.activity.type.impl.ann7party384.cfg;

import java.util.HashMap;
import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

@HawkConfigManager.XmlResource(file = "activity/act_ann7party384/act_ann7party384_shop.xml")
public class Ann7Party384ShopCfg extends HawkConfigBase {
	@Id
	private final int id;
	
	/** 0.免费商店1.人民币直购 2.金条直购 */
	private final int shopItemType;
	
	private final int times;
	
	/** 不配置.活动期间不刷新  1.每日刷新 */
	private final int refreshType;

	private final String payItem;
	
	private final String getItem;

	private final int payQuota;
	
	private final String androidPayID;
	
	private final String iosPayId;
	
	private static Map<String, Ann7Party384ShopCfg> payGiftCfgMap = new HashMap<>(); 

	public Ann7Party384ShopCfg() {
		id = 0;
		shopItemType = 0;
		times = 0;
		refreshType = 0;
		payItem = "";
		getItem = "";
		payQuota = 0;
		androidPayID = "";
		iosPayId = "";
	}
	
	public boolean assemble() {
		if (!HawkOSOperator.isEmptyString(androidPayID)) {
			payGiftCfgMap.put(androidPayID, this);
		}
		
		if (!HawkOSOperator.isEmptyString(iosPayId)) {
			payGiftCfgMap.put(iosPayId, this);
		}
		
		return true;
	}

	public int getId() {
		return id;
	}

	public int getShopItemType() {
		return shopItemType;
	}

	public int getTimes() {
		return times;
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

	public int getPayQuota() {
		return payQuota;
	}

	public String getAndroidPayID() {
		return androidPayID;
	}

	public String getIosPayId() {
		return iosPayId;
	}
	
	public static Ann7Party384ShopCfg getCfgByGoodsId(String goodsId) {
		return payGiftCfgMap.get(goodsId);
	}

}
