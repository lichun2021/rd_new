package com.hawk.activity.type.impl.starVoyage.cfg;

import java.security.InvalidParameterException;
import java.util.List;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkException;
import org.hawk.os.HawkRandObj;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.gamelib.activity.ConfigChecker;

/**
 * 活动 408（星轨溯源）奖池权重配置，对应客户端 ab:19 act408_draw_reward
 */
@HawkConfigManager.XmlResource(file = "activity/star_voyage/star_voyage_pool.xml")
public class StarVoyagePoolCfg extends HawkConfigBase implements HawkRandObj {

	@Id
	private final int id;

	/** 权重（ab:19: 4000/2500/1600/800/500/290/150/150/10） */
	private final int weight;

	/** 奖励道具串（如 30000_7100003_100） */
	private final String reward;

	/** 是否为当轮溯源目标大奖（1=大奖，抽中后直接发剩余全部奖励并开启新一轮） */
	private final int jackpot;

	/** 兼容字段：英雄皮肤标记 */
	private final int heroSkin;

	private List<RewardItem.Builder> cachedRewardList;

	public StarVoyagePoolCfg() {
		this.id = 0;
		this.weight = 0;
		this.reward = "";
		this.jackpot = 0;
		this.heroSkin = 0;
	}

	@Override
	protected boolean assemble() {
		if (id <= 0 || weight <= 0) {
			return false;
		}
		try {
			cachedRewardList = RewardHelper.toRewardItemImmutableList(reward);
			if (cachedRewardList == null || cachedRewardList.isEmpty()) {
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
		boolean valid = ConfigChecker.getDefaultChecker().checkAwardsValid(reward);
		if (!valid) {
			throw new InvalidParameterException(String.format("star_voyage_pool.xml reward error, id: %d, reward: %s", id, reward));
		}
		return super.checkValid();
	}

	public int getId() {
		return id;
	}

	@Override
	public int getWeight() {
		return weight;
	}

	public String getReward() {
		return reward;
	}

	public int getJackpot() {
		return jackpot;
	}

	public boolean isJackpot() {
		return jackpot == 1;
	}

	public int getHeroSkin() {
		return heroSkin;
	}

	/**
	 * 返回新构造的奖励 Builder 列表，避免并发修改共享配置对象
	 */
	public List<RewardItem.Builder> getRewardList() {
		return RewardHelper.toRewardItemList(reward);
	}
}
