package com.hawk.activity.type.impl.seasonImmgration.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward.RewardItem;

/**
 * 活动410（赛季移民）目标服预计实力排名段消耗配置（13档）
 */
@HawkConfigManager.XmlResource(file = "activity/season_immgration/season_immgration_rank.xml")
public class SeasonImmgrationRankCfg extends HawkConfigBase {

	@Id
	private final int id;

	private final int rankUpper;

	private final int rankLower;

	private final String cost;

	private int minRank;
	private int maxRank;
	private int costItemType;
	private int costItemId;
	private int costCount;

	public SeasonImmgrationRankCfg() {
		this.id = 0;
		this.rankUpper = 0;
		this.rankLower = 0;
		this.cost = "";
	}

	@Override
	protected boolean assemble() {
		this.minRank = Math.min(rankUpper, rankLower);
		this.maxRank = Math.max(rankUpper, rankLower);
		if (!HawkOSOperator.isEmptyString(cost)) {
			RewardItem.Builder item = RewardHelper.toRewardItem(cost);
			if (item != null) {
				this.costItemType = item.getItemType();
				this.costItemId = item.getItemId();
				this.costCount = (int) item.getItemCount();
			}
		}
		return true;
	}

	@Override
	protected boolean checkValid() {
		return id > 0 && minRank >= 1 && maxRank >= minRank && costItemId > 0 && costCount >= 0;
	}

	public boolean matches(int projectedRank) {
		return projectedRank >= minRank && projectedRank <= maxRank;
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

	public int getMinRank() {
		return minRank;
	}

	public int getMaxRank() {
		return maxRank;
	}

	public String getCost() {
		return cost;
	}

	public int getCostItemType() {
		return costItemType;
	}

	public int getCostItemId() {
		return costItemId;
	}

	public int getCostCount() {
		return costCount;
	}
}
