package com.hawk.activity.type.impl.coinFestival.cfg;

import java.util.Collections;
import java.util.List;

import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.gamelib.activity.ConfigChecker;

/**
 * 活动409（币享周年）累充/累消红警币任务成就配置
 */
@HawkConfigManager.XmlResource(file = "activity/coin_festival/coin_festival_achieve.xml")
public class CoinFestivalAchieveCfg extends AchieveConfig {

	/** 任务类型：累计充值红警币 */
	public static final int TYPE_RECHARGE = 1;
	/** 任务类型：累计消耗红警币 */
	public static final int TYPE_CONSUME = 2;
	/** 客户端配置条件类型：累计充值红警币 */
	public static final int CONDITION_RECHARGE_COIN = 409001;
	/** 客户端配置条件类型：累计消耗红警币 */
	public static final int CONDITION_CONSUME_COIN = 409002;

	@Id
	private final int achieveId;
	private final int type;
	private final int conditionType;
	private final int conditionValue;
	private final String rewards;

	private List<Integer> conditionValueList = Collections.emptyList();
	private List<RewardItem.Builder> rewardList = Collections.emptyList();

	public CoinFestivalAchieveCfg() {
		this.achieveId = 0;
		this.type = 0;
		this.conditionType = 0;
		this.conditionValue = 0;
		this.rewards = "";
	}

	@Override
	protected boolean assemble() {
		this.conditionValueList = Collections.singletonList(conditionValue);
		if (!HawkOSOperator.isEmptyString(rewards)) {
			this.rewardList = RewardHelper.toRewardItemImmutableList(rewards);
		}
		return true;
	}

	@Override
	public int getAchieveId() {
		return achieveId;
	}

	public int getTaskType() {
		return type;
	}

	public int getConditionType() {
		return conditionType;
	}

	public int getTargetValue() {
		return conditionValue;
	}

	@Override
	public AchieveType getAchieveType() {
		// 活动409内部自行订阅 CoinFestivalRechargeEvent / CoinFestivalConsumeEvent 驱动成就进度，
		// 返回 NONE 避免与未修改的 AchieveType 枚举及通用 AchieveParser 发生串扰。
		return AchieveType.NONE;
	}

	@Override
	public List<Integer> getConditionValues() {
		return conditionValueList;
	}

	@Override
	public List<RewardItem.Builder> getRewardList() {
		return rewardList;
	}

	@Override
	public String getReward() {
		return rewards;
	}

	@Override
	protected boolean checkValid() {
		if (existConfigId()) {
			return false;
		}
		if (ConfigChecker.getDefaultChecker() != null && !HawkOSOperator.isEmptyString(rewards)) {
			if (!ConfigChecker.getDefaultChecker().checkAwardsValid(rewards)) {
				return false;
			}
		}
		return true;
	}
}
