package com.hawk.activity.type.impl.luxurydress.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkOSOperator;

import com.hawk.gamelib.activity.ConfigChecker;
import java.security.InvalidParameterException;
import java.util.HashMap;
import java.util.Map;

@HawkConfigManager.XmlResource(file = "activity/act391/highend_dress_act391_package.xml")
public class LuxuryDressShopCfg extends HawkConfigBase {
	@Id
	private final int id;
	/**
	 * 付费形式：0免费领取，1人民币购买，2金条购买
	 */
	private final int shopItemType;
	/**
	 * 限购次数
	 */
	private final int times;
	/**
	 * 购买次数是否跨天重置：1是0否
	 */
	private final int refreshType;
	
	private final int payQuota;
	
	private final String iosPayId;
	private final String androidPayId;
	
	private final String payItem;
	private final String getItem;
	
	private static String freeAward;
	private static Map<String, LuxuryDressShopCfg> buyItemGoodsMap = new HashMap<>();
	
	public LuxuryDressShopCfg(){
		this.id = 0;
		this.shopItemType = 0;
		this.times = 0;
		this.refreshType = 0;
		this.payQuota = 0;
		this.iosPayId = "";
		this.androidPayId = "";
		this.payItem = "";
		this.getItem = "";
	}
	
	public boolean assemble() {
		if (shopItemType == 0) {
			freeAward = getItem;
		} else if (shopItemType == 1) {
			if (HawkOSOperator.isEmptyString(androidPayId) || HawkOSOperator.isEmptyString(iosPayId)) {
				HawkLog.errPrintln("LuxuryDressShopCfg config error, id: {}, androidPayId: {}, iosPayId: {}", id, androidPayId, iosPayId);
				return false;
			}
			buyItemGoodsMap.put(androidPayId, this);
			buyItemGoodsMap.put(iosPayId, this);
		} else if (!HawkOSOperator.isEmptyString(androidPayId) || !HawkOSOperator.isEmptyString(iosPayId)) {
			HawkLog.errPrintln("LuxuryDressShopCfg config error, id: {}", id);
			return false;
		}
		
		return true;
	}
	
	@Override
	protected final boolean checkValid() {
		boolean valid = ConfigChecker.getDefaultChecker().checkAwardsValid(getItem);
		if (!valid) {
			throw new InvalidParameterException(String.format("LuxuryDressShopCfg reward error, id: %s , reward: %s", id, getItem));
		}
		return super.checkValid();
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

	public int getPayQuota() {
		return payQuota;
	}

	public String getIosPayId() {
		return iosPayId;
	}

	public String getAndroidPayId() {
		return androidPayId;
	}

	public String getPayItem() {
		return payItem;
	}

	public String getGetItem() {
		return getItem;
	}

	public static LuxuryDressShopCfg getConfig(String goodsId) {
		return buyItemGoodsMap.get(goodsId);
	}
	
	public static String getFreeAward() {
		return freeAward;
	}
}
