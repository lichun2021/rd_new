package com.hawk.activity.type.impl.starVoyage.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/**
 * 活动 408（星轨溯源）基础 KV 配置
 */
@HawkConfigManager.KVResource(file = "activity/star_voyage/star_voyage_cfg.xml")
public class StarVoyageKVCfg extends HawkConfigBase {

	/** 服务器开服延时开启活动时间（秒） */
	private final long serverDelay;

	/** 关联星轨战机ID（ab:19 prop.starsPlane = 1003 凤凰战机） */
	private final int starsPlane;

	/** 最大完成轮次上限（ab:19 prop.drawLimit = 999） */
	private final int drawLimit;

	/** 单次抽取最小间隔冷却（毫秒，防连点并发刷奖） */
	private final int drawCooldownMs;

	/** 抽中溯源目标(jackpot=1)时是否直接发放当轮剩余全部奖励并开启新一轮（ab:19 tips规则2） */
	private final boolean jackpotGrantRemaining;

	/** 跨服状态是否允许抽取（默认关闭以策安全） */
	private final boolean crossOpen;

	/** 领奖是否弹窗提示 */
	private final boolean rewardPopup;

	/** 是否启用活动408充值/登录任务提供器（4080001~4080015） */
	private final boolean achieveEnabled;

	private static StarVoyageKVCfg instance;

	public StarVoyageKVCfg() {
		this.serverDelay = 0L;
		this.starsPlane = 1003;
		this.drawLimit = 999;
		this.drawCooldownMs = 200;
		this.jackpotGrantRemaining = true;
		this.crossOpen = false;
		this.rewardPopup = true;
		this.achieveEnabled = true;
	}

	@Override
	protected boolean assemble() {
		if (drawLimit <= 0) {
			return false;
		}
		instance = this;
		return true;
	}

	public static StarVoyageKVCfg getInstance() {
		return instance;
	}

	public long getServerDelay() {
		return serverDelay * 1000L;
	}

	public int getStarsPlane() {
		return starsPlane;
	}

	public int getDrawLimit() {
		return drawLimit;
	}

	public int getDrawCooldownMs() {
		return Math.max(0, drawCooldownMs);
	}

	public boolean isJackpotGrantRemaining() {
		return jackpotGrantRemaining;
	}

	public boolean isCrossOpen() {
		return crossOpen;
	}

	public boolean isRewardPopup() {
		return rewardPopup;
	}

	public boolean isAchieveEnabled() {
		return achieveEnabled;
	}
}
