package com.hawk.activity.type.impl.starVoyage.cfg;

import java.security.InvalidParameterException;
import java.util.ArrayList;
import java.util.List;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.gamelib.activity.ConfigChecker;

/**
 * 活动 408（星轨溯源）消耗档位配置，对应客户端 ab:19 act408_draw_need
 */
@HawkConfigManager.XmlResource(file = "activity/star_voyage/star_voyage_cost.xml")
public class StarVoyageCostCfg extends HawkConfigBase {

	/** 当轮第几次抽取（1~9） */
	@Id
	private final int id;

	/** 金条消耗（如 10000_1000_60） */
	private final String drawGoldCost;

	/** 星轨探针消耗（如 30000_24201000_6） */
	private final String drawTicketCost;

	private List<RewardItem.Builder> cachedGoldCost;
	private List<RewardItem.Builder> cachedTicketCost;

	public StarVoyageCostCfg() {
		this.id = 0;
		this.drawGoldCost = "";
		this.drawTicketCost = "";
	}

	@Override
	protected boolean assemble() {
		if (id <= 0) {
			return false;
		}
		try {
			cachedGoldCost = HawkOSOperator.isEmptyString(drawGoldCost)
					? new ArrayList<>()
					: RewardHelper.toRewardItemImmutableList(drawGoldCost);
			cachedTicketCost = HawkOSOperator.isEmptyString(drawTicketCost)
					? new ArrayList<>()
					: RewardHelper.toRewardItemImmutableList(drawTicketCost);
			if (cachedGoldCost.isEmpty() && cachedTicketCost.isEmpty()) {
				return false;
			}
		} catch (Exception e) {
			HawkException.catchException(e);
			return false;
		}
		return true;
	}

	@Override
	protected boolean checkValid() {
		if (!HawkOSOperator.isEmptyString(drawGoldCost)
				&& !ConfigChecker.getDefaultChecker().checkAwardsValid(drawGoldCost)) {
			throw new InvalidParameterException(String.format("star_voyage_cost.xml drawGoldCost error, id: %d, cost: %s", id, drawGoldCost));
		}
		if (!HawkOSOperator.isEmptyString(drawTicketCost)
				&& !ConfigChecker.getDefaultChecker().checkAwardsValid(drawTicketCost)) {
			throw new InvalidParameterException(String.format("star_voyage_cost.xml drawTicketCost error, id: %d, cost: %s", id, drawTicketCost));
		}
		return super.checkValid();
	}

	public int getId() {
		return id;
	}

	public String getDrawGoldCost() {
		return drawGoldCost;
	}

	public String getDrawTicketCost() {
		return drawTicketCost;
	}

	/**
	 * 返回本次抽取完整消耗列表（金条 + 星轨探针），每次返回独立副本以便事务回滚与扣费
	 */
	public List<RewardItem.Builder> getCombinedCostList() {
		List<RewardItem.Builder> result = new ArrayList<>();
		if (!HawkOSOperator.isEmptyString(drawGoldCost)) {
			result.addAll(RewardHelper.toRewardItemList(drawGoldCost));
		}
		if (!HawkOSOperator.isEmptyString(drawTicketCost)) {
			result.addAll(RewardHelper.toRewardItemList(drawTicketCost));
		}
		return result;
	}
}
