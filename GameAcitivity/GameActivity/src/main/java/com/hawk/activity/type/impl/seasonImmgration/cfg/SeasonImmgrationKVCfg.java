package com.hawk.activity.type.impl.seasonImmgration.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/**
 * 活动410（赛季移民）服务端热更KV配置
 */
@HawkConfigManager.KVResource(file = "activity/season_immgration/season_immgration_cfg.xml")
public class SeasonImmgrationKVCfg extends HawkConfigBase {

	/** 服务器开服延时开启活动时间（秒） */
	private final int serverDelay;

	/** 功能总开关（1开启，0关闭） */
	private final int featureEnabled;

	/** 单玩家同时有效申请上限（待审批+已通过） */
	private final int applyCntLimit;

	/** 消耗道具类型 */
	private final int costItemType;

	/** 消耗道具ID（赛季移民令 21065003） */
	private final int costItemId;

	/** 移民阶段开始前锁定执行官提前秒数（默认3600秒） */
	private final int leaderLockBeforeImmgrationSeconds;

	/** 迁出返还本服可迁入额度的实力排名阈值（默认50） */
	private final int exportQuotaTopRank;

	/** 目标服实力榜最大拉取条数 */
	private final int rankListMaxSize;

	/** 目标服待审批列表上限（超出返回93323） */
	private final int pendingAppNoDealLimit;

	/** 默认转入最低实力强度门槛 */
	private final long defaultStrengthLimit;

	/** 可配置的转入最低实力强度上限 */
	private final long strengthLimitMax;

	/** 是否开启参与区服白名单校验（1开启，0关闭） */
	private final int requireServerWhitelist;

	/** 参与合服数量门槛（0不限制，以白名单为准） */
	private final int mergeCountLimit;

	/** 两阶段预占分布式锁TTL（秒） */
	private final int reserveLockTtlSeconds;

	/** 跨服移民事务超时回滚阈值（秒） */
	private final int txTimeoutSeconds;

	/** 单服移民记录最大保存条数 */
	private final int recordMaxCount;

	/** 区服初始实力强度采样人数 */
	private final int serverStrengthTopN;

	public SeasonImmgrationKVCfg() {
		this.serverDelay = 0;
		this.featureEnabled = 0;
		this.applyCntLimit = 3;
		this.costItemType = 30000;
		this.costItemId = 21065003;
		this.leaderLockBeforeImmgrationSeconds = 3600;
		this.exportQuotaTopRank = 50;
		this.rankListMaxSize = 100;
		this.pendingAppNoDealLimit = 100;
		this.defaultStrengthLimit = 0L;
		this.strengthLimitMax = 9999999999L;
		this.requireServerWhitelist = 1;
		this.mergeCountLimit = 0;
		this.reserveLockTtlSeconds = 120;
		this.txTimeoutSeconds = 90;
		this.recordMaxCount = 200;
		this.serverStrengthTopN = 100;
	}

	@Override
	protected boolean assemble() {
		return true;
	}

	@Override
	protected boolean checkValid() {
		return applyCntLimit > 0
				&& costItemId > 0
				&& leaderLockBeforeImmgrationSeconds > 0
				&& exportQuotaTopRank > 0
				&& reserveLockTtlSeconds > 0
				&& txTimeoutSeconds > 0;
	}

	public long getServerDelay() {
		return serverDelay * 1000L;
	}

	public boolean isFeatureEnabled() {
		return featureEnabled > 0;
	}

	public int getApplyCntLimit() {
		return applyCntLimit > 0 ? applyCntLimit : 3;
	}

	public int getCostItemType() {
		return costItemType > 0 ? costItemType : 30000;
	}

	public int getCostItemId() {
		return costItemId > 0 ? costItemId : 21065003;
	}

	public long getLeaderLockBeforeImmgrationMillis() {
		return Math.max(60, leaderLockBeforeImmgrationSeconds) * 1000L;
	}

	public int getExportQuotaTopRank() {
		return exportQuotaTopRank > 0 ? exportQuotaTopRank : 50;
	}

	public int getRankListMaxSize() {
		return rankListMaxSize > 0 ? rankListMaxSize : 100;
	}

	public int getPendingAppNoDealLimit() {
		return pendingAppNoDealLimit > 0 ? pendingAppNoDealLimit : 100;
	}

	public long getDefaultStrengthLimit() {
		return Math.max(0L, defaultStrengthLimit);
	}

	public long getStrengthLimitMax() {
		return strengthLimitMax > 0 ? strengthLimitMax : 9999999999L;
	}

	public boolean isRequireServerWhitelist() {
		return requireServerWhitelist > 0;
	}

	public int getMergeCountLimit() {
		return Math.max(0, mergeCountLimit);
	}

	public int getReserveLockTtlSeconds() {
		return Math.max(30, reserveLockTtlSeconds);
	}

	public long getTxTimeoutMillis() {
		return Math.max(30, txTimeoutSeconds) * 1000L;
	}

	public int getRecordMaxCount() {
		return recordMaxCount > 0 ? recordMaxCount : 200;
	}

	public int getServerStrengthTopN() {
		return serverStrengthTopN > 0 ? serverStrengthTopN : 100;
	}
}
