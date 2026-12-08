package com.hawk.activity.type.impl.coinFestival.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;

/**
 * 活动409（币享周年）军火战令付费解锁权限配置
 */
@HawkConfigManager.XmlResource(file = "activity/coin_festival/coin_festival_war_pass_authority.xml")
public class CoinFestivalWarPassAuthorityCfg extends HawkConfigBase {

	@Id
	private final int id;
	private final String androidPayId;
	private final String iosPayId;
	private final int showRMB;
	private final int exp;

	public CoinFestivalWarPassAuthorityCfg() {
		this.id = 0;
		this.androidPayId = "";
		this.iosPayId = "";
		this.showRMB = 0;
		this.exp = 0;
	}

	public int getId() {
		return id;
	}

	public String getAndroidPayId() {
		return androidPayId;
	}

	public String getIosPayId() {
		return iosPayId;
	}

	public int getShowRMB() {
		return showRMB;
	}

	public int getExp() {
		return exp;
	}

	public boolean matchesPayGiftId(String payGiftId) {
		if (HawkOSOperator.isEmptyString(payGiftId)) {
			return false;
		}
		return payGiftId.equals(androidPayId) || payGiftId.equals(iosPayId);
	}

	public static CoinFestivalWarPassAuthorityCfg getByPayGiftId(String payGiftId) {
		if (HawkOSOperator.isEmptyString(payGiftId)) {
			return null;
		}
		ConfigIterator<CoinFestivalWarPassAuthorityCfg> iterator = HawkConfigManager.getInstance()
				.getConfigIterator(CoinFestivalWarPassAuthorityCfg.class);
		if (iterator == null) {
			return null;
		}
		while (iterator.hasNext()) {
			CoinFestivalWarPassAuthorityCfg cfg = iterator.next();
			if (cfg.matchesPayGiftId(payGiftId)) {
				return cfg;
			}
		}
		return null;
	}

	public static boolean isAuthorityPayGift(String payGiftId) {
		return getByPayGiftId(payGiftId) != null;
	}
}
