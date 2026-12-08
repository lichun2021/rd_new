package com.hawk.game.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.hawk.collection.ConcurrentHashSet;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;
import org.hawk.redis.HawkRedisSession;
import org.hawk.tuple.HawkTuple3;
import org.hawk.util.HawkZlib;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.alibaba.fastjson.JSONObject;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.type.ActivityState;
import com.hawk.activity.type.impl.backImmigration.BackImmgrationActivity;
import com.hawk.activity.type.impl.immgration.cfg.ImmgrationActivityKVCfg;
import com.hawk.activity.type.impl.immgration.cfg.ImmgrationItemUseCfg;
import com.hawk.activity.type.impl.seasonImmgration.SeasonImmgrationActivity;
import com.hawk.activity.type.impl.seasonImmgration.SeasonImmgrationRuntimeBridge;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationKVCfg;
import com.hawk.common.AccountRoleInfo;
import com.hawk.common.ServerInfo;
import com.hawk.game.GsConfig;
import com.hawk.game.activity.impl.yurirevenge.YuriRevengeService;
import com.hawk.game.config.BuildingCfg;
import com.hawk.game.config.ImmgrationActivityCfg;
import com.hawk.game.crossproxy.CrossProxy;
import com.hawk.game.crossproxy.ProxyHeader;
import com.hawk.game.entity.BuildingBaseEntity;
import com.hawk.game.entity.PlayerBaseEntity;
import com.hawk.game.entity.PlayerEntity;
import com.hawk.game.global.CSRedisProxyPool;
import com.hawk.game.global.GlobalData;
import com.hawk.game.global.LocalRedis;
import com.hawk.game.global.RedisKey;
import com.hawk.game.global.RedisProxy;
import com.hawk.game.invoker.BanPersonalRankMsgInvoker;
import com.hawk.game.item.AwardItems;
import com.hawk.game.item.ConsumeItems;
import com.hawk.game.item.ItemInfo;
import com.hawk.game.module.PlayerImmgrationModule;
import com.hawk.game.module.ann7party384.Ann7Party384Service;
import com.hawk.game.player.Player;
import com.hawk.game.player.cache.PlayerDataKey;
import com.hawk.game.player.cache.PlayerDataSerializer;
import com.hawk.game.protocol.Activity.ActivityType;
import com.hawk.game.protocol.Const;
import com.hawk.game.protocol.Const.BuildingType;
import com.hawk.game.protocol.Const.ItemType;
import com.hawk.game.protocol.Const.MailRewardStatus;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Immgration.ImmgrationServerReq;
import com.hawk.game.protocol.Immgration.ImmgrationServerResp;
import com.hawk.game.protocol.MailConst.MailId;
import com.hawk.game.protocol.Rank.RankInfo;
import com.hawk.game.protocol.Rank.RankType;
import com.hawk.game.protocol.Status;
import com.hawk.game.rank.RankService;
import com.hawk.game.service.chat.ChatParames;
import com.hawk.game.service.chat.ChatService;
import com.hawk.game.service.mail.MailParames;
import com.hawk.game.service.mail.SystemMailService;
import com.hawk.game.util.GsConst;
import com.hawk.game.world.service.WorldPlayerService;
import com.hawk.game.world.service.WorldPointService;
import com.hawk.gamelib.GameConst;
import com.hawk.gamelib.GameConst.MsgId;
import com.hawk.gamelib.rank.RankScoreHelper;
import com.hawk.log.Action;

/**
 * 迁服服务类（支持普通移民293、回流移民357与赛季移民410两阶段安全事务）
 * @author Golden
 *
 */
public class ImmgrationService {
	
	static Logger logger = LoggerFactory.getLogger("Server");

	/** 移民请求类型常量（对齐 ImmgrationServerReq.type / ImmgrationServerResp.type） */
	public static final int IMMGRATION_TYPE_NORMAL = 1;
	public static final int IMMGRATION_TYPE_BACK = 2;
	public static final int IMMGRATION_TYPE_SEASON = 3;

	/** 赛季移民道具与事务 Redis 键前缀 */
	public static final int SEASON_IMMGRATION_ITEM_ID = 21065003;
	private static final String REDIS_TX_LOCK_PREFIX = "season_immgration:tx_lock:";
	private static final String REDIS_TX_RECORD_PREFIX = "season_immgration:tx:";
	private static final String REDIS_TX_AUDIT_LOG_PREFIX = "season_immgration:tx_audit:";
	private static final String REDIS_TX_REFUND_GUARD_PREFIX = "season_immgration:tx_refunded:";
	private static final String REDIS_IMMGRATION_BAN_LOGIN_PREFIX = "immgration_ban_login:";
	private static final int TX_RECORD_TTL_SECONDS = 7 * 86400;
	
	/**
	 * 正在迁服进行中的玩家
	 */
	private Set<String> immgratingPlayers = new ConcurrentHashSet<>();

	/**
	 * 原服处于已投递等待目标服回包的未决迁移事务（用于超时自动回滚）
	 */
	private final Map<String, SeasonImmgrationTx> pendingTransactions = new ConcurrentHashMap<>();

	private volatile boolean seasonBridgeRegistered = false;

	private static ImmgrationService instance = null;

	public static ImmgrationService getInstance() {
		if (instance == null) {
			instance = new ImmgrationService();
		}
		return instance;
	}
	
	/**
	 * 初始化
	 * @return
	 */
	public boolean init() {
		ensureSeasonBridgeRegistered();
		return true;
	}

	/**
	 * 向活动 410 注册 GameServer 侧运行时 Bridge（幂等）
	 */
	public void ensureSeasonBridgeRegistered() {
		if (seasonBridgeRegistered) {
			return;
		}
		synchronized (this) {
			if (seasonBridgeRegistered) {
				return;
			}
			SeasonImmgrationActivity.registerRuntimeBridge(new SeasonImmgrationRuntimeBridge() {
				@Override
				public long getPlayerStrength(String playerId) {
					Player player = GlobalData.getInstance().makesurePlayer(playerId);
					if (player == null) {
						return 0L;
					}
					return Math.max(0L, player.getStrength());
				}

				@Override
				public List<RankInfo> getLocalStrengthRankTop(int limit) {
					return buildLocalStrengthRankTop(limit);
				}

				@Override
				public int getLocalStrengthRank(String playerId) {
					return calcLocalStrengthRank(playerId);
				}

				@Override
				public boolean sendCrossNotify(String tarServerId, String playerId, HawkProtocol protocol) {
					String targetMain = GlobalData.getInstance().getMainServerId(tarServerId);
					String routeServer = HawkOSOperator.isEmptyString(targetMain) ? tarServerId : targetMain;
					return CrossProxy.getInstance().sendNotify(protocol, routeServer, playerId, null);
				}

				@Override
				public int executeSeasonImmgrationAction(
						String playerId,
						int termId,
						String tarServerId,
						long playerStrength,
						int sourceRank,
						int projectedRank,
						int costItemCount) {
					Player player = GlobalData.getInstance().makesurePlayer(playerId);
					if (player == null) {
						return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
					}
					return executeSeasonImmgrationTransaction(
							player, termId, tarServerId, playerStrength, sourceRank, projectedRank, costItemCount);
				}

				@Override
				public void checkTimeoutTransactions() {
					ImmgrationService.this.checkTimeoutTransactions();
				}
			});
			seasonBridgeRegistered = true;
		}
	}

	/**
	 * 赛季移民分布式事务上下文
	 */
	public static class SeasonImmgrationTx {
		public String txId = "";
		public int termId;
		public int immgrationType = IMMGRATION_TYPE_SEASON;
		public String playerId = "";
		public String playerName = "";
		public String openId = "";
		public String fromServerId = "";
		public String tarServerId = "";
		public long playerStrength;
		public int sourceRank;
		public int projectedRank;
		public int costItemId = SEASON_IMMGRATION_ITEM_ID;
		public int costItemCount;
		public String state = "INIT";
		public boolean quotaReserved;
		public boolean quotaReleased;
		public boolean itemConsumed;
		public boolean itemRefunded;
		public boolean banLoginCleared;
		public String rollbackReason = "";
		public long createTime;
		public long updateTime;

		public String serialize() {
			JSONObject obj = new JSONObject();
			obj.put("txId", txId);
			obj.put("termId", termId);
			obj.put("immgrationType", immgrationType);
			obj.put("playerId", playerId);
			obj.put("playerName", playerName);
			obj.put("openId", openId);
			obj.put("fromServerId", fromServerId);
			obj.put("tarServerId", tarServerId);
			obj.put("playerStrength", playerStrength);
			obj.put("sourceRank", sourceRank);
			obj.put("projectedRank", projectedRank);
			obj.put("costItemId", costItemId);
			obj.put("costItemCount", costItemCount);
			obj.put("state", state);
			obj.put("quotaReserved", quotaReserved);
			obj.put("quotaReleased", quotaReleased);
			obj.put("itemConsumed", itemConsumed);
			obj.put("itemRefunded", itemRefunded);
			obj.put("banLoginCleared", banLoginCleared);
			obj.put("rollbackReason", rollbackReason);
			obj.put("createTime", createTime);
			obj.put("updateTime", updateTime);
			return obj.toJSONString();
		}

		public static SeasonImmgrationTx parseFrom(String json) {
			if (HawkOSOperator.isEmptyString(json)) {
				return null;
			}
			JSONObject obj = JSONObject.parseObject(json);
			if (obj == null) {
				return null;
			}
			SeasonImmgrationTx tx = new SeasonImmgrationTx();
			tx.txId = obj.getString("txId") == null ? "" : obj.getString("txId");
			tx.termId = obj.getIntValue("termId");
			tx.immgrationType = obj.getIntValue("immgrationType");
			tx.playerId = obj.getString("playerId") == null ? "" : obj.getString("playerId");
			tx.playerName = obj.getString("playerName") == null ? "" : obj.getString("playerName");
			tx.openId = obj.getString("openId") == null ? "" : obj.getString("openId");
			tx.fromServerId = obj.getString("fromServerId") == null ? "" : obj.getString("fromServerId");
			tx.tarServerId = obj.getString("tarServerId") == null ? "" : obj.getString("tarServerId");
			tx.playerStrength = obj.getLongValue("playerStrength");
			tx.sourceRank = obj.getIntValue("sourceRank");
			tx.projectedRank = obj.getIntValue("projectedRank");
			tx.costItemId = obj.getIntValue("costItemId") > 0 ? obj.getIntValue("costItemId") : SEASON_IMMGRATION_ITEM_ID;
			tx.costItemCount = obj.getIntValue("costItemCount");
			tx.state = obj.getString("state") == null ? "INIT" : obj.getString("state");
			tx.quotaReserved = obj.getBooleanValue("quotaReserved");
			tx.quotaReleased = obj.getBooleanValue("quotaReleased");
			tx.itemConsumed = obj.getBooleanValue("itemConsumed");
			tx.itemRefunded = obj.getBooleanValue("itemRefunded");
			tx.banLoginCleared = obj.getBooleanValue("banLoginCleared");
			tx.rollbackReason = obj.getString("rollbackReason") == null ? "" : obj.getString("rollbackReason");
			tx.createTime = obj.getLongValue("createTime");
			tx.updateTime = obj.getLongValue("updateTime");
			return tx;
		}
	}

	public boolean isPlayerInTransaction(String playerId) {
		if (HawkOSOperator.isEmptyString(playerId)) {
			return false;
		}
		if (pendingTransactions.containsKey(playerId)) {
			return true;
		}
		try {
			HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
			return session != null && session.exists(REDIS_TX_LOCK_PREFIX + playerId);
		} catch (Exception e) {
			HawkException.catchException(e);
			return false;
		}
	}

	/**
	 * 赛季移民 410 两阶段安全迁移事务：
	 * 1. 前置校验（含 6 项新增队列与副本校验）+ 玩家级 Redis 事务锁防并发
	 * 2. Phase 1：Redis 原子预占目标服名额与可迁入实力额度（带 TTL 防死锁）并记录事务日志
	 * 3. Phase 2：try/catch 包裹扣减 21065003、flushToRedis、CrossProxy 跨服投递；任意环节异常或失败立即触发全链路自动回滚
	 */
	public int executeSeasonImmgrationTransaction(
			Player player,
			int termId,
			String tarServerId,
			long playerStrength,
			int sourceRank,
			int projectedRank,
			int costItemCount) {
		ensureSeasonBridgeRegistered();
		String playerId = player.getId();
		PlayerImmgrationModule module = player.getModule(GsConst.ModuleType.IMMGRATION);
		if (module == null) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		if (!module.checkBeforeImmgration(tarServerId, HP.code2.SEASON_IMMGRATION_SERVER_ACTION_REQ_VALUE)) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}

		SeasonImmgrationKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(SeasonImmgrationKVCfg.class);
		int lockTtl = kvCfg != null ? kvCfg.getReserveLockTtlSeconds() : 120;
		int costItemId = kvCfg != null ? kvCfg.getCostItemId() : SEASON_IMMGRATION_ITEM_ID;

		// 获取玩家级事务防重入锁
		HawkRedisSession redisSession = RedisProxy.getInstance().getRedisSession();
		String txLockKey = REDIS_TX_LOCK_PREFIX + playerId;
		String txId = "SI410-" + termId + "-" + UUID.randomUUID().toString().replace("-", "");
		if (redisSession != null) {
			if (!redisSession.setNx(txLockKey, txId)) {
				logger.warn("season immgration tx lock conflict, playerId:{}, tarServerId:{}", playerId, tarServerId);
				return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
			}
			redisSession.expire(txLockKey, lockTtl);
		}

		SeasonImmgrationTx tx = new SeasonImmgrationTx();
		tx.txId = txId;
		tx.termId = termId;
		tx.immgrationType = IMMGRATION_TYPE_SEASON;
		tx.playerId = playerId;
		tx.playerName = player.getName();
		tx.openId = player.getOpenId();
		tx.fromServerId = GlobalData.getInstance().getMainServerId(player.getServerId());
		if (HawkOSOperator.isEmptyString(tx.fromServerId)) {
			tx.fromServerId = GsConfig.getInstance().getServerId();
		}
		tx.tarServerId = tarServerId;
		tx.playerStrength = Math.max(0L, playerStrength);
		tx.sourceRank = sourceRank;
		tx.projectedRank = projectedRank;
		tx.costItemId = costItemId;
		tx.costItemCount = Math.max(0, costItemCount);
		tx.state = "INIT";
		tx.createTime = HawkTime.getMillisecond();
		tx.updateTime = tx.createTime;

		SeasonImmgrationActivity seasonActivity = getSeasonImmgrationActivity();
		if (seasonActivity == null) {
			releaseTxLock(playerId);
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}

		// Phase 1：Redis 原子预占目标服名额与额度（带 TTL）
		int reserveErr = seasonActivity.tryReserveTargetQuota(
				termId, tarServerId, playerId, tx.playerStrength, txId, lockTtl);
		if (reserveErr != 0) {
			releaseTxLock(playerId);
			logger.info("season immgration reserve failed, playerId:{}, tar:{}, err:{}", playerId, tarServerId, reserveErr);
			return reserveErr;
		}
		tx.quotaReserved = true;
		tx.state = "RESERVED";
		tx.updateTime = HawkTime.getMillisecond();
		saveSeasonTx(tx);

		// Phase 2：扣减 21065003 -> 刷新数据到 Redis -> 跨服投递（全程异常安全回滚）
		try {
			if (tx.costItemCount > 0) {
				ConsumeItems consumeItems = ConsumeItems.valueOf();
				consumeItems.addItemConsume(tx.costItemId, tx.costItemCount);
				if (!consumeItems.checkConsume(player)) {
					rollbackSeasonImmgrationTransaction(player, tx, "INSUFFICIENT_ITEM_21065003");
					return Status.Error.ITEM_NOT_ENOUGH_VALUE;
				}
				consumeItems.consumeAndPush(player, Action.IMMGRATION);
				tx.itemConsumed = true;
				tx.state = "CONSUMED";
				tx.updateTime = HawkTime.getMillisecond();
				saveSeasonTx(tx);
			}

			// 记录迁移前审计日志
			try {
				JSONObject immgrationLog = new JSONObject();
				immgrationLog.put("txId", tx.txId);
				immgrationLog.put("type", IMMGRATION_TYPE_SEASON);
				immgrationLog.put("playerId", playerId);
				immgrationLog.put("fromServer", tx.fromServerId);
				immgrationLog.put("tarServer", tarServerId);
				immgrationLog.put("strength", tx.playerStrength);
				immgrationLog.put("costItemCount", tx.costItemCount);
				immgrationLog.put("time", HawkTime.formatNowTime());
				immgrationLog.put("puid", player.getPuid());
				RedisProxy.getInstance().updateImmgrationRecord(termId, playerId, immgrationLog.toJSONString());
			} catch (Exception logEx) {
				HawkException.catchException(logEx);
			}

			// 刷新玩家数据及活动实体到 Redis
			boolean flushOk = PlayerDataSerializer.flushToRedis(player.getData().getDataCache(), null, false);
			if (!flushOk) {
				logger.error("season immgration flushToRedis returned false, trigger rollback, txId:{}, playerId:{}", txId, playerId);
				rollbackSeasonImmgrationTransaction(player, tx, "FLUSH_TO_REDIS_FALSE");
				return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
			}
			ConfigIterator<ImmgrationActivityCfg> cfgIter = HawkConfigManager.getInstance()
					.getConfigIterator(ImmgrationActivityCfg.class);
			if (cfgIter != null) {
				while (cfgIter.hasNext()) {
					ImmgrationActivityCfg cfg = cfgIter.next();
					if (module.flushActivityToRedis(playerId, cfg.getActivityId())) {
						logger.info("season immgration flush activity ok, playerId:{}, activityId:{}", playerId, cfg.getActivityId());
					}
				}
			}
			tx.state = "FLUSHED";
			tx.updateTime = HawkTime.getMillisecond();
			saveSeasonTx(tx);

			// 投递跨服移民请求（显式携带 type = 3 赛季移民）
			ImmgrationServerReq.Builder crossBuilder = ImmgrationServerReq.newBuilder();
			crossBuilder.setTarServerId(tarServerId);
			crossBuilder.setPlayerId(playerId);
			crossBuilder.setType(IMMGRATION_TYPE_SEASON);
			HawkProtocol crossProto = HawkProtocol.valueOf(HP.code2.IMMGRATION_SERVER_REQ_VALUE, crossBuilder);

			String tarMainServer = GlobalData.getInstance().getMainServerId(tarServerId);
			String routeServer = HawkOSOperator.isEmptyString(tarMainServer) ? tarServerId : tarMainServer;
			boolean sent = CrossProxy.getInstance().sendNotify(crossProto, routeServer, playerId, null);
			if (!sent) {
				logger.error("season immgration cross sendNotify failed, trigger rollback, txId:{}, playerId:{}, tar:{}",
						txId, playerId, routeServer);
				rollbackSeasonImmgrationTransaction(player, tx, "CROSS_RPC_SEND_FAILED");
				return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
			}

			tx.state = "SENT";
			tx.updateTime = HawkTime.getMillisecond();
			saveSeasonTx(tx);
			pendingTransactions.put(playerId, tx);
			logger.info("season immgration tx sent ok, txId:{}, playerId:{}, from:{}, tar:{}, cost:{}",
					txId, playerId, tx.fromServerId, tarServerId, tx.costItemCount);
			return 0;
		} catch (Throwable t) {
			HawkException.catchException(t instanceof Exception ? (Exception) t : new RuntimeException(t));
			logger.error("season immgration tx exception, trigger rollback, txId:{}, playerId:{}, err:{}",
					txId, playerId, t.getMessage());
			rollbackSeasonImmgrationTransaction(player, tx, "EXCEPTION:" + t.getClass().getSimpleName());
			return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
		}
	}

	/**
	 * 定时巡检超时的跨服移民事务并自动回滚（防止目标服无回包导致道具扣除与名额死锁）
	 */
	public void checkTimeoutTransactions() {
		if (pendingTransactions.isEmpty()) {
			return;
		}
		SeasonImmgrationKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(SeasonImmgrationKVCfg.class);
		long timeoutMs = kvCfg != null ? kvCfg.getTxTimeoutMillis() : 90_000L;
		long now = HawkTime.getMillisecond();
		for (SeasonImmgrationTx tx : new ArrayList<>(pendingTransactions.values())) {
			if (tx == null || !"SENT".equals(tx.state)) {
				continue;
			}
			if (now - tx.updateTime >= timeoutMs) {
				pendingTransactions.remove(tx.playerId);
				Player player = GlobalData.getInstance().makesurePlayer(tx.playerId);
				logger.error("season immgration tx timeout({}ms), auto rollback! txId:{}, playerId:{}, tar:{}",
						now - tx.updateTime, tx.txId, tx.playerId, tx.tarServerId);
				rollbackSeasonImmgrationTransaction(player, tx, "CROSS_RPC_TIMEOUT");
			}
		}
	}

	/**
	 * 统一幂等回滚：释放目标服预占额度 + 原路退还 21065003 + 解除原服登录封禁 + 记录详细回滚审计日志
	 */
	public boolean rollbackSeasonImmgrationTransaction(Player player, SeasonImmgrationTx tx, String reason) {
		if (tx == null) {
			return false;
		}
		if ("ROLLED_BACK".equals(tx.state) || "COMMITTED".equals(tx.state)) {
			releaseTxLock(tx.playerId);
			pendingTransactions.remove(tx.playerId);
			return false;
		}
		long now = HawkTime.getMillisecond();
		tx.rollbackReason = reason == null ? "UNKNOWN" : reason;

		// 1. 幂等释放目标服预占名额与可迁入实力额度
		if (tx.quotaReserved && !tx.quotaReleased) {
			try {
				SeasonImmgrationActivity seasonActivity = getSeasonImmgrationActivity();
				if (seasonActivity != null) {
					seasonActivity.releaseReservedTargetQuota(tx.termId, tx.tarServerId, tx.playerId, tx.playerStrength);
					seasonActivity.unmarkPlayerImmgratedOnRollback(tx.termId, tx.playerId);
				}
				tx.quotaReleased = true;
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}

		// 2. 幂等退还已扣减的赛季移民令 21065003（AwardItems 直接入包，离线/失败自动降级系统邮件附件退还）
		if (tx.itemConsumed && tx.costItemCount > 0 && !tx.itemRefunded) {
			boolean allowRefund = true;
			HawkRedisSession redisSession = RedisProxy.getInstance().getRedisSession();
			if (redisSession != null && !HawkOSOperator.isEmptyString(tx.txId)) {
				String refundGuardKey = REDIS_TX_REFUND_GUARD_PREFIX + tx.txId;
				allowRefund = redisSession.setNx(refundGuardKey, String.valueOf(now));
				if (allowRefund) {
					redisSession.expire(refundGuardKey, TX_RECORD_TTL_SECONDS);
				}
			}
			if (allowRefund) {
				refundImmgrationItem(player, tx.playerId, tx.costItemId, tx.costItemCount, tx.txId, tx.rollbackReason);
				tx.itemRefunded = true;
			}
		}

		// 3. 解除原服登录封禁
		String openId = !HawkOSOperator.isEmptyString(tx.openId)
				? tx.openId
				: (player != null ? player.getOpenId() : "");
		if (!HawkOSOperator.isEmptyString(openId)) {
			clearImmgrationBanLogin(openId);
			tx.banLoginCleared = true;
		}

		// 4. 释放事务锁、更新事务状态并写入回滚审计流水
		pendingTransactions.remove(tx.playerId);
		releaseTxLock(tx.playerId);
		tx.state = "ROLLED_BACK";
		tx.updateTime = now;
		saveSeasonTx(tx);
		appendTxAuditLog(tx);

		logger.warn("season immgration rollback completed, txId:{}, playerId:{}, tar:{}, reason:{}, quotaReleased:{}, itemRefunded:{}, cost:{}, banCleared:{}",
				tx.txId, tx.playerId, tx.tarServerId, tx.rollbackReason,
				tx.quotaReleased, tx.itemRefunded, tx.costItemCount, tx.banLoginCleared);
		return true;
	}

	/**
	 * GM/运维手工强制回滚解锁入口
	 */
	public String manualRollbackAndUnlock(String playerId, String reason) {
		SeasonImmgrationTx tx = pendingTransactions.remove(playerId);
		if (tx == null) {
			tx = loadSeasonTx(playerId);
		}
		Player player = GlobalData.getInstance().makesurePlayer(playerId);
		if (tx != null && !"ROLLED_BACK".equals(tx.state) && !"COMMITTED".equals(tx.state)) {
			rollbackSeasonImmgrationTransaction(player, tx, "MANUAL_GM:" + (reason == null ? "" : reason));
			return "rolled_back txId=" + tx.txId + ", refunded=" + tx.itemRefunded + ", quotaReleased=" + tx.quotaReleased;
		}
		// 即使无活跃事务，也执行安全解锁与解除登录封禁
		releaseTxLock(playerId);
		if (player != null && !HawkOSOperator.isEmptyString(player.getOpenId())) {
			clearImmgrationBanLogin(player.getOpenId());
		}
		return "unlocked playerId=" + playerId + " (no pending active tx)";
	}

	private void refundImmgrationItem(Player player, String playerId, int itemId, int itemCount, String txId, String reason) {
		int itemType = ItemType.TOOL_VALUE * GameConst.ITEM_TYPE_BASE;
		boolean deliveredDirect = false;
		if (player != null) {
			try {
				AwardItems awardItems = AwardItems.valueOf();
				awardItems.addItem(itemType, itemId, itemCount);
				awardItems.rewardTakeAffectAndPush(player, Action.IMMGRATION);
				deliveredDirect = true;
				logger.info("season immgration direct refund ok via AwardItems, txId:{}, playerId:{}, itemId:{}, count:{}",
						txId, playerId, itemId, itemCount);
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
		try {
			MailParames.Builder mailBuilder = MailParames.newBuilder()
					.setPlayerId(playerId)
					.setMailId(deliveredDirect ? MailId.SYSTEM_NOTICE : MailId.REWARD_MAIL)
					.addContents("season_immgration_rollback:" + txId + ":" + reason);
			if (!deliveredDirect) {
				mailBuilder.addReward(new ItemInfo(itemType, itemId, itemCount))
						.setAwardStatus(MailRewardStatus.NOT_GET);
			}
			SystemMailService.getInstance().sendMail(mailBuilder.build());
			logger.info("season immgration refund mail sent, txId:{}, playerId:{}, direct:{}, itemId:{}, count:{}",
					txId, playerId, deliveredDirect, itemId, itemCount);
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	public void clearImmgrationBanLogin(String openId) {
		if (HawkOSOperator.isEmptyString(openId)) {
			return;
		}
		try {
			HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
			if (session != null) {
				session.del(REDIS_IMMGRATION_BAN_LOGIN_PREFIX + openId);
				logger.info("immgration ban login cleared, openId:{}", openId);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private void releaseTxLock(String playerId) {
		if (HawkOSOperator.isEmptyString(playerId)) {
			return;
		}
		try {
			HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
			if (session != null) {
				session.del(REDIS_TX_LOCK_PREFIX + playerId);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private void saveSeasonTx(SeasonImmgrationTx tx) {
		if (tx == null || HawkOSOperator.isEmptyString(tx.playerId)) {
			return;
		}
		try {
			HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
			if (session != null) {
				session.setString(REDIS_TX_RECORD_PREFIX + tx.playerId, tx.serialize(), TX_RECORD_TTL_SECONDS);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	public SeasonImmgrationTx loadSeasonTx(String playerId) {
		if (HawkOSOperator.isEmptyString(playerId)) {
			return null;
		}
		try {
			HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
			if (session == null) {
				return null;
			}
			return SeasonImmgrationTx.parseFrom(session.getString(REDIS_TX_RECORD_PREFIX + playerId));
		} catch (Exception e) {
			HawkException.catchException(e);
			return null;
		}
	}

	private void appendTxAuditLog(SeasonImmgrationTx tx) {
		if (tx == null) {
			return;
		}
		try {
			HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
			if (session != null) {
				String key = REDIS_TX_AUDIT_LOG_PREFIX + tx.termId;
				session.lPush(key, TX_RECORD_TTL_SECONDS, tx.serialize());
				session.lTrim(key, 0, 999);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	public SeasonImmgrationActivity getSeasonImmgrationActivity() {
		Optional<ActivityBase> op = ActivityManager.getInstance()
				.getGameActivityByType(ActivityType.SEASON_IMMGRATION_VALUE);
		if (op.isPresent() && op.get() instanceof SeasonImmgrationActivity) {
			return (SeasonImmgrationActivity) op.get();
		}
		return null;
	}

	private List<RankInfo> buildLocalStrengthRankTop(int limit) {
		int cap = Math.max(1, limit);
		List<RankInfo> baseRank = RankService.getInstance().getRankCache(RankType.PLAYER_NOARMY_POWER_RANK, cap);
		if (baseRank == null || baseRank.isEmpty()) {
			return Collections.emptyList();
		}
		List<RankInfo> strengthRanked = new ArrayList<>(baseRank.size());
		for (RankInfo info : baseRank) {
			Player p = GlobalData.getInstance().getActivePlayer(info.getId());
			long strengthVal = (p != null && p.getStrength() > 0) ? p.getStrength() : info.getRankInfoValue();
			RankInfo.Builder rb = info.toBuilder();
			rb.setRankInfoValue(strengthVal);
			strengthRanked.add(rb.build());
		}
		strengthRanked.sort((a, b) -> Long.compare(b.getRankInfoValue(), a.getRankInfoValue()));
		List<RankInfo> normalized = new ArrayList<>(strengthRanked.size());
		for (int i = 0; i < strengthRanked.size(); i++) {
			normalized.add(strengthRanked.get(i).toBuilder().setRank(i + 1).build());
		}
		return normalized;
	}

	private int calcLocalStrengthRank(String playerId) {
		List<RankInfo> top = buildLocalStrengthRankTop(100);
		for (RankInfo info : top) {
			if (playerId.equals(info.getId())) {
				return info.getRank();
			}
		}
		RankInfo fallback = RankService.getInstance().getRankInfo(RankType.PLAYER_NOARMY_POWER_RANK, playerId);
		return fallback != null ? fallback.getRank() : 0;
	}
	
	/**
	 * 迁服处理(A迁B，B处理)
	 * 区分普通移民(1)、回流移民(2)、赛季移民410(3)，失败返回非0错误码触发原服自动回滚。
	 * @param protocol
	 */
	public void onImmgrationReq(HawkProtocol protocol) {
		ProxyHeader proxyHeader = (ProxyHeader)protocol.getUserData();
		String playerId = proxyHeader.getSource();
		String fromServer = proxyHeader.getFrom();
		// 迁服请求信息
		ImmgrationServerReq reqInfo = protocol.parseProtocol(ImmgrationServerReq.getDefaultInstance());
		int immgrationType = reqInfo.hasType() && reqInfo.getType() > 0 ? reqInfo.getType() : IMMGRATION_TYPE_NORMAL;
		logger.info("player immgration, onImmgrationReq, begin, playerId: {}, fromServer: {}, type: {}", playerId, fromServer, immgrationType);

		String playerName = "";
		PlayerBaseEntity playerBase = null;
		BuildingBaseEntity building = null;
		int respCode = 0;
		try {
			// 反序列化数据
			HawkTuple3<String, PlayerBaseEntity, BuildingBaseEntity> tuple = unserializeImmigrationData(playerId, reqInfo);
			logger.info("player immgration, onImmgrationReq, end, playerId: {}, fromServer: {}, type: {}", playerId, fromServer, immgrationType);
			playerName = tuple.first;
			playerBase = tuple.second;
			building = tuple.third;
			if (HawkOSOperator.isEmptyString(playerName) && playerBase == null) {
				respCode = Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
				logger.error("player immgration, onImmgrationReq, unserialize core entity empty! playerId:{}, fromServer:{}, type:{}",
						playerId, fromServer, immgrationType);
			}
		} catch (Throwable t) {
			HawkException.catchException(t instanceof Exception ? (Exception) t : new RuntimeException(t));
			respCode = Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
			immgratingPlayers.remove(playerId);
			logger.error("player immgration, onImmgrationReq, unserialize exception! playerId:{}, fromServer:{}, type:{}, err:{}",
					playerId, fromServer, immgrationType, t.getMessage());
		}

		// 若目标服反序列化失败，立即回包非 0 错误码，由原服触发自动回滚
		if (respCode != 0) {
			ImmgrationServerResp.Builder failBuilder = ImmgrationServerResp.newBuilder();
			failBuilder.setCode(respCode);
			failBuilder.setTarServerId(reqInfo.getTarServerId());
			failBuilder.setType(immgrationType);
			HawkProtocol failProtocol = HawkProtocol.valueOf(HP.code2.IMMGRATION_SERVER_RESP, failBuilder);
			CrossProxy.getInstance().sendNotify(failProtocol, proxyHeader.getFrom(), playerId, null);
			return;
		}
		
		String serverId = GsConfig.getInstance().getServerId();
		if (immgrationType == IMMGRATION_TYPE_SEASON) {
			// 赛季移民410：提交目标服与源服额度并记录双服流水
			try {
				SeasonImmgrationTx tx = loadSeasonTx(playerId);
				SeasonImmgrationActivity seasonActivity = getSeasonImmgrationActivity();
				if (seasonActivity != null && tx != null) {
					int targetRank = seasonActivity.calcProjectedRankInTargetServer(tx.termId, serverId, tx.playerStrength);
					seasonActivity.commitSeasonImmgrationQuota(
							tx.termId,
							tx.fromServerId,
							serverId,
							playerId,
							HawkOSOperator.isEmptyString(playerName) ? tx.playerName : playerName,
							tx.playerStrength,
							tx.sourceRank,
							targetRank);
				}
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		} else {
			// 普通/回流移民保持原有统计逻辑
			RedisProxy.getInstance().immgratioinNumAdd(getImmgrationActivityTermId(), serverId);
			RedisProxy.getInstance().setPlayerImmgration(getImmgrationActivityTermId(), playerId);
		}

		// 回包（携带 type 以便原服准确区分事务提交逻辑）
		ImmgrationServerResp.Builder builder = ImmgrationServerResp.newBuilder();
		builder.setCode(0);
		builder.setTarServerId(reqInfo.getTarServerId());
		builder.setType(immgrationType);
		HawkProtocol sendProtocol = HawkProtocol.valueOf(HP.code2.IMMGRATION_SERVER_RESP, builder);
		CrossProxy.getInstance().sendNotify(sendProtocol, proxyHeader.getFrom(), playerId, null);

		// 添加进迁入玩家列表
		GlobalData.getInstance().addImmgrationInPlayerIds(playerId);
		// 清除玩家所有邮件
		MailService.getInstance().clearAll(playerId);
		// 刷新排行榜信息
		refreshRankInfo(playerId, building, playerBase);
		
		// 发迁服成功邮件
		ServerInfo serverInfo = RedisProxy.getInstance().getServerInfo(serverId);
		String serverName = serverInfo != null ? serverInfo.getName() : serverId;
		SystemMailService.getInstance().sendMail(MailParames.newBuilder()
				.setPlayerId(playerId)
				.setMailId(MailId.IMMGRATION_SUCCESS)
				.addContents(serverName)
				.addSubTitles(serverName)
				.build());
		// 发跑马灯（回流移民与赛季移民均支持）
		if (immgrationType == IMMGRATION_TYPE_BACK) {
			this.addBackImmgrationNotice(playerId, playerName);
		} else if (immgrationType == IMMGRATION_TYPE_NORMAL) {
			this.addBackImmgrationNotice(playerId, playerName);
		}
		logger.info("player immgration, onImmgrationReq, finish, playerId: {}, fromServer: {}, type: {}", playerId, fromServer, immgrationType);
	}
	
	/**
	 * 反序列化数据
	 */
	@SuppressWarnings("unchecked")
	private HawkTuple3<String, PlayerBaseEntity, BuildingBaseEntity> unserializeImmigrationData(String playerId, ImmgrationServerReq reqInfo) {
		BuildingBaseEntity building = null;
		PlayerBaseEntity playerBase = null;
		String playerName = "";
		for (PlayerDataKey dataKey : EnumSet.allOf(PlayerDataKey.class)) {
			try {
				// recharge表不处理（注意：以下几行代码只在trunk被注释掉了，后面分支都是正常存在的）
				// recharge表不处理
				if (dataKey == PlayerDataKey.PlayerRechargeEntities) {
					continue;
				}
				
				// 方尖碑不处理
				if (dataKey == PlayerDataKey.ObeliskEntities) { 
					continue;
				}
				
				// 从redis读取数据
				byte[] bytes = CSRedisProxyPool.getInstance().getRedisSession(playerId).hGetBytes(RedisKey.PLAYER_DATA_KEY + playerId, dataKey.name());
				if(dataKey.isZlibDeflate()){
					byte[] bytes2 = HawkZlib.zlibInflate(bytes);
					if(bytes2!=null){
						bytes = bytes2;
					}
				}
				// 反序列化
				Object data = PlayerDataSerializer.unserializeData(dataKey, bytes, false);
				if (data == null) {
					continue;
				}
				
				if (!dataKey.listMode()) {
					HawkDBEntity entity = (HawkDBEntity) data;
					if (dataKey == PlayerDataKey.PlayerEntity) {
						PlayerEntity playerEntity = (PlayerEntity) data;
						playerEntity.setServerId(reqInfo.getTarServerId());
						immgratingPlayers.add(playerId);
						GlobalData.getInstance().updateAccountInfo(playerEntity.getPuid(), reqInfo.getTarServerId(), playerId, 0, playerEntity.getName());
						playerName = playerEntity.getName();
					}
					
					if (dataKey == PlayerDataKey.PlayerBaseEntity) {
						PlayerBaseEntity playerBaseEntity = (PlayerBaseEntity) data;
						playerBaseEntity.setSaveAmt(0);
						playerBaseEntity._setChargeAmt(0);
						playerBase = playerBaseEntity;
					}
					
					entity.setPersistable(true);
					entity.create();
				} else {
					List<HawkDBEntity> entityList = (List<HawkDBEntity>) data;
					for (HawkDBEntity entity : entityList) {
						try {
							entity.setPersistable(true);
							entity.create();
							if (dataKey == PlayerDataKey.BuildingEntities) {
								BuildingBaseEntity buildingEntity = (BuildingBaseEntity) entity;
								if (buildingEntity.getType() == BuildingType.CONSTRUCTION_FACTORY_VALUE) {
									building = buildingEntity;
								}
							}
						} catch (Exception e) {
							HawkException.catchException(e);
						}
					}
				}
			} catch (Exception e) {
				HawkException.catchException(e);				
			}
		}
		
		// 反序列化活动数据
		immgrationActivityData(playerId);
		immgratingPlayers.remove(playerId);
		
		return new HawkTuple3<String, PlayerBaseEntity, BuildingBaseEntity>(playerName, playerBase, building);
	}
	
	/**
	 * 判断玩家是否正在迁服进行中
	 * @param playerId
	 * @return
	 */
	public boolean isPlayerImmigrating(String playerId) {
		return immgratingPlayers.contains(playerId);
	}
	
	/**
	 * 刷新排行榜信息
	 * @param playerId
	 * @param building
	 * @param playerBase
	 */
	private void refreshRankInfo(String playerId, BuildingBaseEntity building, PlayerBaseEntity playerBase) {
		//刷新大本等级排行榜
		if (building != null) {
			try {
				BuildingCfg buildingCfg = HawkConfigManager.getInstance().getConfigByKey(BuildingCfg.class, building.getBuildingCfgId());
				int rankScore = buildingCfg.getLevel(), honor = buildingCfg.getHonor(), progress = buildingCfg.getProgress();
				if (honor > 0 || progress > 0) {
					rankScore = buildingCfg.getLevel() * RankService.HONOR_CITY_OFFSET + progress;
				}
				long upgradeTime = building.getLastUpgradeTime();
				if (buildingCfg.getLevel() >= 40) {
					upgradeTime = GlobalData.getInstance().getCityRankTime(playerId);
				}

				long value = upgradeTime/1000 - RankScoreHelper.rankSpecialSeconds;
				long score = Long.valueOf(rankScore + "" + (RankScoreHelper.rankSpecialOffset - value));
				LocalRedis.getInstance().updateRankScore(RankType.PLAYER_CASTLE_KEY, score, playerId);
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
		//刷新指挥官等级排行榜
		if (playerBase != null) {
			try {
				long calcTime = playerBase.getLevelUpTime();
				if (calcTime <= 0) {
					String timeStr = RedisProxy.getInstance().getRedisSession().hGet(RedisKey.PLAYER_LEVELUP_TIME, playerBase.getPlayerId());
					if (!HawkOSOperator.isEmptyString(timeStr)) {
						calcTime = Long.parseLong(timeStr);
						playerBase.setLevelUpTime(calcTime);
					}
				}
				if (calcTime <= 0) {
					calcTime = HawkTime.getSeconds();
				} else {
					calcTime = calcTime/1000;
				}
				
				long value = calcTime - RankScoreHelper.rankSpecialSeconds;
				long calcScore = Long.valueOf(playerBase.getLevel() + "" + (RankScoreHelper.rankSpecialOffset - value));
				LocalRedis.getInstance().updateRankScore(RankType.PLAYER_GRADE_KEY, calcScore, playerId);
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
	}
	
	/**
	 * 反序列化活动数据
	 * @param playerId
	 */
	private void immgrationActivityData(String playerId) {
		String key = RedisKey.PLAYER_ACTIVITY_KEY + playerId;
		HawkRedisSession session = RedisProxy.getInstance().getRedisSession();
		Map<byte[], byte[]> infos = session.hGetAllBytes(key.getBytes());
		if (infos == null || infos.isEmpty()) {
			return;
		}
		for (Entry<byte[], byte[]> info : infos.entrySet()) {
			try {
				// 活动ID
				String activityId = new String(info.getKey());
				// 数据
				byte[] data = info.getValue();
				
				// 反序列化存储
				com.hawk.activity.type.ActivityType type = com.hawk.activity.type.ActivityType.getType(Integer.parseInt(activityId));
				Class<? extends HawkDBEntity> clz = type.getDbEntity();
				if (clz == null) {
					logger.info("immgrationActivityData error, clz not exist, playerId:{}, activityId:{}, data:{}, type:{}", playerId, activityId, data, type.name());
					continue;
				}
				HawkDBEntity entity = clz.newInstance();
				entity.setPersistable(true);
				if (!entity.parseFrom(data)) {
					logger.info("immgrationActivityData error, parse error, playerId:{}, activityId:{}, data:{}, type:{}", playerId, activityId, data, type.name());
					continue;
				}			
				entity.afterRead();
				entity.create();
				logger.info("immgration activity data success, playerId:{}, activityId:{}, data:{}, type:{}", playerId, activityId, data, type.name());
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
	}
	
	/**
	 * 迁服处理(A迁B，B返回，这里A接收B的返回)
	 * @param protocol
	 */
	@SuppressWarnings("deprecation")
	public void onImmgrationResp(HawkProtocol protocol) {
		ProxyHeader proxyHeader = (ProxyHeader)protocol.getUserData();
		String tarMainServerId = proxyHeader.getFrom();
		String playerId = proxyHeader.getSource();
		Player player = GlobalData.getInstance().makesurePlayer(playerId);
		String puid = player != null ? player.getPuid() : "";
		
		logger.info("player immgration, onImmgrationResp, start, playerId:{}", playerId);
		
		ImmgrationServerResp resp = protocol.parseProtocol(ImmgrationServerResp.getDefaultInstance());
		int code = resp.getCode();
		String tarServerId = resp.getTarServerId();
		int immgrationType = resp.hasType() && resp.getType() > 0 ? resp.getType() : IMMGRATION_TYPE_NORMAL;
		
		logger.info("player immgration, onImmgrationResp, start, playerId:{}, code:{}, type:{}", playerId, code, immgrationType);

		SeasonImmgrationTx activeTx = pendingTransactions.remove(playerId);
		if (activeTx == null && immgrationType == IMMGRATION_TYPE_SEASON) {
			activeTx = loadSeasonTx(playerId);
		}
		if (activeTx != null && immgrationType == IMMGRATION_TYPE_NORMAL && activeTx.immgrationType == IMMGRATION_TYPE_SEASON) {
			immgrationType = IMMGRATION_TYPE_SEASON;
		}
		
		if (code == 0) {
			if (activeTx != null) {
				activeTx.state = "COMMITTED";
				activeTx.updateTime = HawkTime.getMillisecond();
				saveSeasonTx(activeTx);
				appendTxAuditLog(activeTx);
				releaseTxLock(playerId);
				SeasonImmgrationActivity seasonActivity = getSeasonImmgrationActivity();
				if (seasonActivity != null) {
					seasonActivity.markPlayerImmgrated(activeTx.termId, playerId, tarServerId);
				}
			}

			if (player != null) {
				// 添加最近登录
				RedisProxy.getInstance().updateRecentServer(tarServerId, player.getOpenId(), player.getPlatform());
				RedisProxy.getInstance().deleRecentServer(player.getServerId(), player.getOpenId(), player.getPlatform());
				// 从周年聚会排队队列中移除
				Ann7Party384Service.getInstance().kickout(player.getId());
				
				/**
				 * 移民钻石处理
				 */
				int diamonds = player.getDiamonds();
				if (diamonds > 0) {
					RedisProxy.getInstance().updateImmgrationDiamonds(player.getId() + ":" + tarMainServerId, diamonds);
					// 把原服的钻石消耗掉
					try {
						player.consumeDiamonds(diamonds, Action.IMMGRATION_DIAMONDS, null);	
					} catch (Exception e) {
						HawkException.catchException(e);
					}
					
				}
				
				// 踢下线
				if (player.isActiveOnline()) {
					player.kickout(Status.Immgration.IMMGRATION_KICK_OUT_VALUE, true, null);
				}
				
				// 设置禁止登录
				RedisProxy.getInstance().updateImmgrationBanLogin(player.getOpenId(), player.getServerId(), tarServerId);
				
				// 清除排行榜数据
				RankService.getInstance().dealMsg(MsgId.PERSONAL_RANK_BAN, new BanPersonalRankMsgInvoker(player.getId()));
		
				// 清除城点
				int pointId = WorldPlayerService.getInstance().getPlayerPos(player.getId());
				WorldPointService.getInstance().removeWorldPoint(pointId, true);
				
				// 删除本地所有数据
				PlayerDataSerializer.deleteAllEntity(playerId);

				// 添加目标服的accountRoleInfo
				AccountRoleInfo accountRoleInfo = GlobalData.getInstance().getAccountRoleInfo(player.getId());
				if (accountRoleInfo != null) {
					accountRoleInfo.serverId(tarServerId);
					RedisProxy.getInstance().addAccountRole(accountRoleInfo);
				}
				
				// 清除账号信息
				GlobalData.getInstance().removeAccountInfo(player.getId());
				RedisProxy.getInstance().removeAccountRole(player.getOpenId(), player.getServerId(), player.getPlatform());
				
				// cache移除
				GlobalData.getInstance().removeCacheEntity(playerId);
				
				// 活动排行榜数据清理
				clearActivityInfo(playerId);
			}
		} else {
			// 目标服返回非 0 错误码：立即执行自动回滚（释放预占、退还21065003、解封原服登录、记录回滚审计日志）
			if (activeTx != null) {
				rollbackSeasonImmgrationTransaction(player, activeTx, "TARGET_SERVER_RESP_CODE_" + code);
			} else {
				releaseTxLock(playerId);
				if (player != null && !HawkOSOperator.isEmptyString(player.getOpenId())) {
					clearImmgrationBanLogin(player.getOpenId());
				}
				logger.warn("player immgration failed without active season tx, playerId:{}, code:{}, type:{}",
						playerId, code, immgrationType);
			}
		}
		
		// 返回给客户端（同步携带 tarServerId 与 type）
		if (player != null) {
			ImmgrationServerResp.Builder builder = ImmgrationServerResp.newBuilder();
			builder.setCode(code);
			if (!HawkOSOperator.isEmptyString(tarServerId)) {
				builder.setTarServerId(tarServerId);
			}
			builder.setType(immgrationType);
			player.sendProtocol(HawkProtocol.valueOf(HP.code2.IMMGRATION_SERVER_RESP, builder));
		}
		
		logger.info("player immgration, onImmgrationResp, finish, playerId:{}, code:{}, type:{}", playerId, code, immgrationType);

		// 记录一下
		int termId = (immgrationType == IMMGRATION_TYPE_SEASON && activeTx != null)
				? activeTx.termId
				: getImmgrationActivityTermId();
		JSONObject immgrationLog = new JSONObject();
		immgrationLog.put("playerId", playerId);
		immgrationLog.put("fromServer", player != null ? player.getServerId() : "");
		immgrationLog.put("tarServer", tarServerId);
		immgrationLog.put("type", immgrationType);
		immgrationLog.put("code", code);
		immgrationLog.put("time", HawkTime.formatNowTime());
		immgrationLog.put("puid", puid);
		RedisProxy.getInstance().addImmgrationLog(termId, immgrationLog);
	}
	
	/**
	 * 活动排行榜数据清理
	 */
	private void clearActivityInfo(String playerId) {
		HawkLog.logPrintln("immgrationService remove player rank info start, playerId: {}", playerId);
		
		//能量源收集、铁血军团、全军动员、......（17是尤里复仇）
		//List<Integer> activityList = Arrays.asList(15,25,26,40,76,89,93,103,104,163,275,284,317,345,347,351);
		
		YuriRevengeService.getInstance().removeRank(playerId); //17是尤里复仇
		for (ActivityType activityType : ActivityType.values()) {
			try {
				Optional<ActivityBase> activityOp = ActivityManager.getInstance().getGameActivityByType(activityType.getNumber());
				if (activityOp.isPresent()) {
					activityOp.get().removePlayerRank(playerId);
				}
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
		
		HawkLog.logPrintln("immgrationService remove player rank info end, playerId: {}", playerId);
	}
	
	/**
	 * 迁服活动是否开启
	 * @return
	 */
	public boolean isImmgrationActivityOpen() {
		Optional<ActivityBase> activity = ActivityManager.getInstance().getGameActivityByType(ActivityType.IMMGRATION_VALUE);
		if (!activity.isPresent()) {
			return false;
		}
		
		ActivityState state = activity.get().getActivityEntity().getActivityState();
		return state == ActivityState.OPEN || state == ActivityState.SHOW;
	}
	
	/**
	 * 获取迁服活动期数
	 * @return
	 */
	public int getImmgrationActivityTermId() {
		if (!isImmgrationActivityOpen()) {
			return 0;
		}
		Optional<ActivityBase> activity = ActivityManager.getInstance().getGameActivityByType(ActivityType.IMMGRATION_VALUE);
		return activity.get().getActivityTermId();
	}
	
	/**
	 * 计算迁服消耗道具数量
	 * @return
	 */
	public int calcImmgrationCostItemCount(Player player, String tarServerId) {
		int itemCount = 0;
		
		int ownServerRank = 0;
		RankInfo ownServerRankInfo = RankService.getInstance().getRankInfo(RankType.PLAYER_NOARMY_POWER_RANK, player.getId());
		if (ownServerRankInfo != null) {
			ownServerRank = ownServerRankInfo.getRank();
		}
		itemCount += getItemUseCfg(ownServerRank).getLocalNumber();
		
		int otherServerRank = RankService.getInstance().getOtherServerNoArmyPowerRank(tarServerId, player.getNoArmyPower());
		itemCount += getItemUseCfg(otherServerRank).getTargetNumber();
		
		if (itemCount == 0) {
			ImmgrationActivityKVCfg constCfg = HawkConfigManager.getInstance().getKVInstance(ImmgrationActivityKVCfg.class);
			itemCount = constCfg.getItemNumMin();
		}
		return itemCount;
	}
	
	/**
	 * 获取迁服道具数量配置
	 * @param rank
	 * @return
	 */
	private ImmgrationItemUseCfg getItemUseCfg(int rank) {
		ImmgrationItemUseCfg cfg = HawkConfigManager.getInstance().getConfigByKey(ImmgrationItemUseCfg.class, rank);
		if (cfg == null) {
			int configSize = HawkConfigManager.getInstance().getConfigSize(ImmgrationItemUseCfg.class);
			cfg = HawkConfigManager.getInstance().getConfigByIndex(ImmgrationItemUseCfg.class, configSize - 1);
		}
		return cfg;
	}
	
	
	private void addBackImmgrationNotice(String playerId,String playerName){
		String serverId = GsConfig.getInstance().getServerId();
		Optional<ActivityBase> activity = ActivityManager.getInstance().getGameActivityByType(ActivityType.BACK_IMMGRATION_VALUE);
		if(!activity.isPresent()){
			return;
		}
		BackImmgrationActivity backActivity = (BackImmgrationActivity) activity.get();
		int termId = backActivity.getActivityTermId();
		String rlt = RedisProxy.getInstance().getBackImmgrationRecord(termId, playerId);
		if(HawkOSOperator.isEmptyString(rlt)){
			HawkLog.logPrintln("immgrationService addBackImmgrationNotice rlt null, playerId: {}", playerId);
			return;
		}
		JSONObject rltObj = JSONObject.parseObject(rlt);
		if(!rltObj.containsKey("tarServer")){
			HawkLog.logPrintln("immgrationService addBackImmgrationNotice rlt tarServer null, playerId: {},str:{}", playerId,rlt);
			return;
		}
		String tarServer = rltObj.getString("tarServer");
		if(!tarServer.equals(serverId)){
			HawkLog.logPrintln("immgrationService addBackImmgrationNotice rlt tarServer er r, playerId: {},str:{}", playerId,rlt);
			return;
		}
		//跑马灯
		Const.NoticeCfgId noticeId = Const.NoticeCfgId.PLAYER_IMMIGRATE_IN;
		ChatParames chatParams = ChatParames.newBuilder()
				.setChatType(Const.ChatType.SPECIAL_BROADCAST)
				.setKey(noticeId)
				.addParms(playerName)
				.build();
		ChatService.getInstance().addWorldBroadcastMsg(chatParams);
	}
}
