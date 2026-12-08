package com.hawk.activity.type.impl.coinFestival.cfg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward.RewardItem;

/**
 * 活动409（币享周年）军火战令等级奖励配置
 */
@HawkConfigManager.XmlResource(file = "activity/coin_festival/coin_festival_war_pass_level.xml")
public class CoinFestivalWarPassLevelCfg extends HawkConfigBase {

	@Id
	private final int level;
	private final String normalReward;
	private final String advReward;
	private final int needExp;
	private final int coreLevel;

	private List<RewardItem.Builder> normalRewardList = Collections.emptyList();
	private List<RewardItem.Builder> advRewardList = Collections.emptyList();

	public CoinFestivalWarPassLevelCfg() {
		this.level = 0;
		this.normalReward = "";
		this.advReward = "";
		this.needExp = 0;
		this.coreLevel = 0;
	}

	@Override
	protected boolean assemble() {
		if (!HawkOSOperator.isEmptyString(normalReward)) {
			this.normalRewardList = RewardHelper.toRewardItemImmutableList(normalReward);
		}
		if (!HawkOSOperator.isEmptyString(advReward)) {
			this.advRewardList = RewardHelper.toRewardItemImmutableList(advReward);
		}
		return true;
	}

	public int getLevel() {
		return level;
	}

	public String getNormalReward() {
		return normalReward;
	}

	public String getAdvReward() {
		return advReward;
	}

	public int getNeedExp() {
		return Math.max(0, needExp);
	}

	public int getCoreLevel() {
		return coreLevel;
	}

	public List<RewardItem.Builder> getNormalRewardList() {
		List<RewardItem.Builder> copy = new ArrayList<>(normalRewardList.size());
		for (RewardItem.Builder item : normalRewardList) {
			copy.add(item.clone());
		}
		return copy;
	}

	public List<RewardItem.Builder> getAdvRewardList() {
		List<RewardItem.Builder> copy = new ArrayList<>(advRewardList.size());
		for (RewardItem.Builder item : advRewardList) {
			copy.add(item.clone());
		}
		return copy;
	}

	public static List<CoinFestivalWarPassLevelCfg> getSortedLevels() {
		ConfigIterator<CoinFestivalWarPassLevelCfg> iterator = HawkConfigManager.getInstance()
				.getConfigIterator(CoinFestivalWarPassLevelCfg.class);
		if (iterator == null) {
			return Collections.emptyList();
		}
		List<CoinFestivalWarPassLevelCfg> list = new ArrayList<>();
		while (iterator.hasNext()) {
			list.add(iterator.next());
		}
		list.sort(Comparator.comparingInt(CoinFestivalWarPassLevelCfg::getLevel));
		return list;
	}
}
