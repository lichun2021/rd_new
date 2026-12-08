package com.hawk.activity.type.impl.coinFestival.cfg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.CoinFestival.CoinFestivalRankType;
import com.hawk.game.protocol.Reward.RewardItem;

/**
 * 活动409（币享周年）三榜排名奖励配置
 */
@HawkConfigManager.XmlResource(file = "activity/coin_festival/coin_festival_rank.xml")
public class CoinFestivalRankCfg extends HawkConfigBase {

	@Id
	private final int id;
	private final int rankUpper;
	private final int rankLower;
	private final int rankType;
	private final String reward;

	private List<RewardItem.Builder> rewardList = Collections.emptyList();

	public CoinFestivalRankCfg() {
		this.id = 0;
		this.rankUpper = 0;
		this.rankLower = 0;
		this.rankType = 0;
		this.reward = "";
	}

	@Override
	protected boolean assemble() {
		if (!HawkOSOperator.isEmptyString(reward)) {
			this.rewardList = RewardHelper.toRewardItemImmutableList(reward);
		}
		return true;
	}

	public int getId() {
		return id;
	}

	public int getRankUpper() {
		return rankUpper;
	}

	public int getRankLower() {
		return rankLower;
	}

	public int getRankType() {
		return rankType;
	}

	public String getReward() {
		return reward;
	}

	public List<RewardItem.Builder> getRewardList() {
		List<RewardItem.Builder> copy = new ArrayList<>(rewardList.size());
		for (RewardItem.Builder item : rewardList) {
			copy.add(item.clone());
		}
		return copy;
	}

	public boolean containsRank(int rank) {
		return rank >= rankUpper && rank <= rankLower;
	}

	public static CoinFestivalRankCfg matchRankReward(CoinFestivalRankType type, int rank) {
		if (type == null || rank <= 0) {
			return null;
		}
		ConfigIterator<CoinFestivalRankCfg> iterator = HawkConfigManager.getInstance()
				.getConfigIterator(CoinFestivalRankCfg.class);
		if (iterator == null) {
			return null;
		}
		int typeVal = type.getNumber();
		while (iterator.hasNext()) {
			CoinFestivalRankCfg cfg = iterator.next();
			if (cfg.getRankType() == typeVal && cfg.containsRank(rank)) {
				return cfg;
			}
		}
		return null;
	}
}
