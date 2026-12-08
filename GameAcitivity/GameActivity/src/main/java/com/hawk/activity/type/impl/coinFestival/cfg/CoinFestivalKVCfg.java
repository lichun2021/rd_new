package com.hawk.activity.type.impl.coinFestival.cfg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

import com.hawk.game.protocol.CoinFestival.CoinFestivalRankType;

/**
 * 活动409（币享周年）全局 KV 配置
 */
@HawkConfigManager.KVResource(file = "activity/coin_festival/coin_festival_cfg.xml")
public class CoinFestivalKVCfg extends HawkConfigBase {

	/** 服务器开服延时开启活动时间（秒） */
	private final long serverDelay;
	/** 充值1红警币获得充值积分 */
	private final int rechargeScoreRate;
	/** 消耗1红警币获得消耗积分 */
	private final int consumeScoreRate;
	/** 充值1红警币获得战令基础经验 */
	private final int baseTransRate;
	/** 高级经验倍率 */
	private final int highTransRate;
	/** 排行榜展示与发奖上限人数 */
	private final int rankSize;
	/** 排行榜缓存秒数 */
	private final int rankCacheSeconds;
	/** 充值榜前3名门槛 */
	private final String rankAwardLimitPoints1;
	/** 消耗榜前3名门槛 */
	private final String rankAwardLimitPoints2;
	/** 总榜前3名门槛 */
	private final String rankAwardLimitPoints3;
	/** 上榜保底积分门槛 */
	private final long rankTopThreshold;

	private List<Long> rechargeRankLimits = Collections.emptyList();
	private List<Long> consumeRankLimits = Collections.emptyList();
	private List<Long> totalRankLimits = Collections.emptyList();

	private static CoinFestivalKVCfg instance;

	public CoinFestivalKVCfg() {
		this.serverDelay = 0;
		this.rechargeScoreRate = 2;
		this.consumeScoreRate = 1;
		this.baseTransRate = 1;
		this.highTransRate = 1;
		this.rankSize = 100;
		this.rankCacheSeconds = 5;
		this.rankAwardLimitPoints1 = "60000_40000_20000";
		this.rankAwardLimitPoints2 = "30000_20000_10000";
		this.rankAwardLimitPoints3 = "100000_60000_30000";
		this.rankTopThreshold = 0L;
	}

	@Override
	protected boolean assemble() {
		this.rechargeRankLimits = parseLimits(rankAwardLimitPoints1);
		this.consumeRankLimits = parseLimits(rankAwardLimitPoints2);
		this.totalRankLimits = parseLimits(rankAwardLimitPoints3);
		instance = this;
		return true;
	}

	private static List<Long> parseLimits(String raw) {
		if (HawkOSOperator.isEmptyString(raw)) {
			return Collections.emptyList();
		}
		String[] parts = raw.trim().split("_");
		List<Long> list = new ArrayList<>(parts.length);
		for (String part : parts) {
			if (!HawkOSOperator.isEmptyString(part)) {
				list.add(Long.parseLong(part.trim()));
			}
		}
		return Collections.unmodifiableList(list);
	}

	public static CoinFestivalKVCfg getInstance() {
		CoinFestivalKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(CoinFestivalKVCfg.class);
		return cfg != null ? cfg : instance;
	}

	public long getServerDelay() {
		return serverDelay * 1000L;
	}

	public int getRechargeScoreRate() {
		return Math.max(0, rechargeScoreRate);
	}

	public int getConsumeScoreRate() {
		return Math.max(0, consumeScoreRate);
	}

	public int getBaseTransRate() {
		return Math.max(0, baseTransRate);
	}

	public int getHighTransRate() {
		return Math.max(0, highTransRate);
	}

	public int getRankSize() {
		return rankSize > 0 ? rankSize : 100;
	}

	public int getRankCacheSeconds() {
		return Math.max(1, rankCacheSeconds);
	}

	public long getRankTopThreshold() {
		return Math.max(0L, rankTopThreshold);
	}

	public List<Long> getRankLimits(CoinFestivalRankType rankType) {
		if (rankType == null) {
			return Collections.emptyList();
		}
		switch (rankType) {
		case COIN_FESTIVAL_RANK_RECHARGE:
			return rechargeRankLimits;
		case COIN_FESTIVAL_RANK_CONSUME:
			return consumeRankLimits;
		case COIN_FESTIVAL_RANK_TOTAL:
			return totalRankLimits;
		default:
			return Collections.emptyList();
		}
	}

	/**
	 * 返回指定榜单第 rank（1-based）名所需的最低积分门槛
	 */
	public long getMinScoreForRank(CoinFestivalRankType rankType, int rank) {
		if (rank <= 0) {
			return Long.MAX_VALUE;
		}
		List<Long> limits = getRankLimits(rankType);
		if (rank <= limits.size()) {
			return Math.max(getRankTopThreshold(), limits.get(rank - 1));
		}
		return getRankTopThreshold();
	}
}
