package com.hawk.activity.type.impl.seasonImmgration;

import java.util.List;

import org.hawk.net.protocol.HawkProtocol;

import com.hawk.game.protocol.Rank.RankInfo;

/**
 * GameActivity 与 GameServer 移民核心服务之间的解耦桥接接口。
 * GameServer 侧由 ImmgrationService 在初始化时注册实现，避免修改公共 ActivityDataProxy 共享接口。
 */
public interface SeasonImmgrationRuntimeBridge {

	/**
	 * 获取玩家实时实力强度（GameServer 侧委托 Player.getStrength()）
	 */
	long getPlayerStrength(String playerId);

	/**
	 * 获取本服实力强度排行前 limit 名（用于初始化区服实力强度与目标服榜快照）
	 */
	List<RankInfo> getLocalStrengthRankTop(int limit);

	/**
	 * 获取玩家在本服的实时实力强度排名（未进榜返回 0 或 >50）
	 */
	int getLocalStrengthRank(String playerId);

	/**
	 * 跨服发送通知协议到目标服（委托 CrossProxy.sendNotify）
	 */
	boolean sendCrossNotify(String tarServerId, String playerId, HawkProtocol protocol);

	/**
	 * 执行赛季移民两阶段事务（含6项队列与副本校验、Redis预占、扣21065003、flushToRedis、CrossProxy与自动回滚）
	 *
	 * @return 0 表示已成功发起跨服迁移，非 0 表示失败错误码
	 */
	int executeSeasonImmgrationAction(
			String playerId,
			int termId,
			String tarServerId,
			long playerStrength,
			int sourceRank,
			int projectedRank,
			int costItemCount);

	/**
	 * 定时巡检并自动回滚超时未回包的赛季移民跨服事务
	 */
	default void checkTimeoutTransactions() {
	}
}
