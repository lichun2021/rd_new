package com.hawk.activity.type.impl.coinFestival.cfg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.type.impl.exchangeTip.AExchangeTipConfig;
import com.hawk.game.protocol.Reward.RewardItem;

/**
 * 活动409（币享周年）限时商城商品配置
 */
@HawkConfigManager.XmlResource(file = "activity/coin_festival/coin_festival_shop.xml")
public class CoinFestivalShopCfg extends AExchangeTipConfig {

	@Id
	private final int id;
	private final String needItem;
	private final int awardId;
	/** 安全可配的直发奖励字符串（当 award.xml 缺失对应 awardId 时留空不伪造掉落，待运营补齐） */
	private final String reward;
	private final String androidPayId;
	private final String iosPayId;
	private final int buyLimit;
	private final String showItem;
	private final String title;
	private final int boxLevel;

	private List<RewardItem.Builder> needItemList = Collections.emptyList();
	private List<RewardItem.Builder> rewardItemList = Collections.emptyList();

	public CoinFestivalShopCfg() {
		this.id = 0;
		this.needItem = "";
		this.awardId = 0;
		this.reward = "";
		this.androidPayId = "";
		this.iosPayId = "";
		this.buyLimit = 0;
		this.showItem = "";
		this.title = "";
		this.boxLevel = 0;
	}

	@Override
	protected boolean assemble() {
		if (!HawkOSOperator.isEmptyString(needItem)) {
			this.needItemList = RewardHelper.toRewardItemImmutableList(needItem);
		}
		if (!HawkOSOperator.isEmptyString(reward)) {
			this.rewardItemList = RewardHelper.toRewardItemImmutableList(reward);
		}
		return true;
	}

	@Override
	public int getId() {
		return id;
	}

	public String getNeedItem() {
		return needItem;
	}

	public int getAwardId() {
		return awardId;
	}

	public String getReward() {
		return reward;
	}

	public String getAndroidPayId() {
		return androidPayId;
	}

	public String getIosPayId() {
		return iosPayId;
	}

	public int getBuyLimit() {
		return buyLimit;
	}

	public String getShowItem() {
		return showItem;
	}

	public String getTitle() {
		return title;
	}

	public int getBoxLevel() {
		return boxLevel;
	}

	public boolean isDirectPayGoods() {
		return !HawkOSOperator.isEmptyString(androidPayId) || !HawkOSOperator.isEmptyString(iosPayId);
	}

	public boolean matchesPayGiftId(String payGiftId) {
		if (HawkOSOperator.isEmptyString(payGiftId)) {
			return false;
		}
		return payGiftId.equals(androidPayId) || payGiftId.equals(iosPayId);
	}

	public List<RewardItem.Builder> getNeedItemList() {
		List<RewardItem.Builder> copy = new ArrayList<>(needItemList.size());
		for (RewardItem.Builder item : needItemList) {
			copy.add(item.clone());
		}
		return copy;
	}

	public List<RewardItem.Builder> getRewardItemList() {
		List<RewardItem.Builder> copy = new ArrayList<>(rewardItemList.size());
		for (RewardItem.Builder item : rewardItemList) {
			copy.add(item.clone());
		}
		return copy;
	}

	public static CoinFestivalShopCfg getByPayGiftId(String payGiftId) {
		if (HawkOSOperator.isEmptyString(payGiftId)) {
			return null;
		}
		ConfigIterator<CoinFestivalShopCfg> iterator = HawkConfigManager.getInstance()
				.getConfigIterator(CoinFestivalShopCfg.class);
		if (iterator == null) {
			return null;
		}
		while (iterator.hasNext()) {
			CoinFestivalShopCfg cfg = iterator.next();
			if (cfg.matchesPayGiftId(payGiftId)) {
				return cfg;
			}
		}
		return null;
	}

	@Override
	protected boolean checkValid() {
		return id > 0 && buyLimit >= 0;
	}
}
