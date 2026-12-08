package com.hawk.activity.type.impl.seasonImmgration.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward.RewardItem;

/**
 * 活动410（赛季移民）自身实力强度段消耗配置（13档）
 * 注意：ab:19 官方表头为 powerLower / powerUpper（数值上 powerLower >= powerUpper），
 * assemble() 自动规范化为 minPower <= maxPower 区间匹配。
 */
@HawkConfigManager.XmlResource(file = "activity/season_immgration/season_immgration_power.xml")
public class SeasonImmgrationPowerCfg extends HawkConfigBase {

	@Id
	private final int id;

	private final long powerLower;

	private final long powerUpper;

	private final String cost;

	private long minPower;
	private long maxPower;
	private int costItemType;
	private int costItemId;
	private int costCount;

	public SeasonImmgrationPowerCfg() {
		this.id = 0;
		this.powerLower = 0L;
		this.powerUpper = 0L;
		this.cost = "";
	}

	@Override
	protected boolean assemble() {
		this.minPower = Math.min(powerLower, powerUpper);
		this.maxPower = Math.max(powerLower, powerUpper);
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
		return id > 0 && minPower >= 0 && maxPower >= minPower && costItemId > 0 && costCount >= 0;
	}

	public boolean matches(long strength) {
		return strength >= minPower && strength <= maxPower;
	}

	public int getId() {
		return id;
	}

	public long getPowerLower() {
		return powerLower;
	}

	public long getPowerUpper() {
		return powerUpper;
	}

	public long getMinPower() {
		return minPower;
	}

	public long getMaxPower() {
		return maxPower;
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
