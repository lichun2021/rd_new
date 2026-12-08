package com.hawk.activity.type.impl.starVoyage.cfg;

import java.util.List;

import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkException;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.serialize.string.SerializeHelper;

/**
 * 活动 408（星轨溯源）任务成就配置，对应客户端 ab:19 act408_achieve（充值及每日登录获取星轨探针）
 */
@HawkConfigManager.XmlResource(file = "activity/star_voyage/star_voyage_achieve.xml")
public class StarVoyageAchieveCfg extends AchieveConfig {

	@Id
	private final int achieveId;

	/** 刷新类型：1=每日重置，2=活动期间不重置 */
	private final int refreshType;

	/** 成就条件类型（对应 AchieveType） */
	private final int conditionType;

	/** 条件值 */
	private final String conditionValue;

	/** 奖励道具串 */
	private final String rewards;

	/** 所属页签（1=充值任务，2=战机/日常任务） */
	private final int achievePage;

	private AchieveType achieveType;
	private List<RewardItem.Builder> rewardList;
	private List<Integer> conditionValueList;

	public StarVoyageAchieveCfg() {
		this.achieveId = 0;
		this.refreshType = 2;
		this.conditionType = 0;
		this.conditionValue = "";
		this.rewards = "";
		this.achievePage = 1;
	}

	@Override
	protected boolean assemble() {
		try {
			achieveType = AchieveType.getType(conditionType);
			if (achieveType == null) {
				HawkLog.errPrintln("StarVoyageAchieveCfg achieve type not found! achieveId: {}, type: {}", achieveId, conditionType);
				return false;
			}
			rewardList = RewardHelper.toRewardItemImmutableList(rewards);
			conditionValueList = SerializeHelper.stringToList(Integer.class, conditionValue, SerializeHelper.ATTRIBUTE_SPLIT);
		} catch (Exception e) {
			HawkException.catchException(e);
			return false;
		}
		return true;
	}

	@Override
	public int getAchieveId() {
		return achieveId;
	}

	@Override
	public AchieveType getAchieveType() {
		return achieveType;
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

	public int getRefreshType() {
		return refreshType;
	}

	public int getAchievePage() {
		return achievePage;
	}
}
