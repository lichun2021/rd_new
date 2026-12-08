package com.hawk.activity.type.impl.seasonImmgration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;
import org.hawk.redis.HawkRedisSession;
import org.hawk.tuple.HawkTuple2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityAccountRoleInfo;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.redis.ActivityGlobalRedis;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationKVCfg;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationPowerCfg;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationRankCfg;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationServerCfg;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationTimeCfg;
import com.hawk.activity.type.impl.seasonImmgration.entity.SeasonImmgrationEntity;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationCostResp;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationDealApplyCrossReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationMainInfoResp;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationSelfApplyData;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationServerDataResp;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationServerRecordsResp;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationState;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationTimeData;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.MailConst.MailId;
import com.hawk.game.protocol.Rank;
import com.hawk.game.protocol.Rank.HPPushRank;
import com.hawk.game.protocol.Rank.RankInfo;
import com.hawk.game.protocol.Rank.RankType;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.game.protocol.Status;

/**
 * 活动 410：赛季移民（SeasonImmgrationActivity）
 *
 * 核心规则（严格对齐 ab:19 activity_410.txt）：
 * 1. 状态机：SIS_NONE(0) -> SIS_PRE_LAUNCH(1 预热) -> SIS_IMMGRATION(2 移民) -> SIS_END(3 结束)。
 * 2. 预热阶段开始时，通过分布式锁一次性锁定本区服初始实力强度，计算初始可迁入实力额度 = 上限 - 初始实力强度。
 * 3. 移民阶段开始前 1 小时（leaderTime）确定移民执行官（优先盟军司令，无则一盟盟主），当期锁定不可变更且不可外迁。
 * 4. 移民阶段玩家最多同时保有 applyCntLimit(3) 条申请（待审批 + 已通过），每期仅可成功移民 1 次。
 * 5. 执行官可编辑最低实力要求并审批申请（同意时二次校验额度与人数，不足则自动拒绝），通过发 2026090701、拒绝发 2026090702 邮件。
 * 6. 费用由自身实力强度段(13档) + 目标服预计实力排名段(13档) 实时相加，消耗 30000_21065003_x。
 * 7. 迁入扣减目标服额度，原服排名前50及以内迁出返还原服额度，50名以外迁出额度不变。
 * 8. 支持两阶段 Redis 原子预占与失败/异常/超时自动释放回滚。
 */
public class SeasonImmgrationActivity extends ActivityBase {

	private static final Logger logger = LoggerFactory.getLogger("Server");

	public static final int ACTIVITY_TYPE_ID = Activity.ActivityType.SEASON_IMMGRATION_VALUE;
	public static final int COST_ITEM_TYPE = 30000;
	public static final int COST_ITEM_ID = 21065003;

	/** 审批操作类型（对齐客户端 RAActivity410Manager: agree ? 1 : 0） */
	public static final int DEAL_TYPE_REFUSE = 0;
	public static final int DEAL_TYPE_ACCEPT = 1;

	/** Redis Key 命名空间 */
	public static final String REDIS_PREFIX = "season_immgration";
	private static final String REDIS_SERVER_DATA_KEY = REDIS_PREFIX + ":server_data:";
	private static final String REDIS_SERVER_LOCK_KEY = REDIS_PREFIX + ":server_lock:";
	private static final String REDIS_SERVER_RANK_KEY = REDIS_PREFIX + ":server_rank:";
	private static final String REDIS_MEMBER_APPS_KEY = REDIS_PREFIX + ":member_apps:";
	private static final String REDIS_APPLY_RESULT_KEY = REDIS_PREFIX + ":apply_result:";
	private static final String REDIS_APPLY_MAIL_SENT_KEY = REDIS_PREFIX + ":mail_sent:";
	private static final String REDIS_SERVER_RECORDS_KEY = REDIS_PREFIX + ":records:";
	private static final String REDIS_RESERVE_TICKET_KEY = REDIS_PREFIX + ":reserve_ticket:";
	private static final String REDIS_PLAYER_IMMGRATED_KEY = REDIS_PREFIX + ":immgrated:";

	private static final int DATA_EXPIRE_SECONDS = 30 * 86400;
	private static final long TICK_INTERVAL_MS = 30_000L;

	private static volatile SeasonImmgrationRuntimeBridge runtimeBridge;

	/** 未在 ActivityType 注册前的兜底内存缓存（注册后走 PlayerDataHelper + DB） */
	private final Map<String, SeasonImmgrationEntity> fallbackEntityCache = new ConcurrentHashMap<>();

	private long lastTickTime;

	public SeasonImmgrationActivity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	public static void registerRuntimeBridge(SeasonImmgrationRuntimeBridge bridge) {
		runtimeBridge = bridge;
		logger.info("SeasonImmgrationActivity registerRuntimeBridge: {}", bridge != null ? bridge.getClass().getName() : "null");
	}

	public static SeasonImmgrationRuntimeBridge getRuntimeBridge() {
		return runtimeBridge;
	}

	@Override
	public ActivityType getActivityType() {
		ActivityType type = ActivityType.getType(ACTIVITY_TYPE_ID);
		return type != null ? type : ActivityType.BACK_IMMGRATION;
	}

	@Override
	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		return new SeasonImmgrationActivity(config.getActivityId(), activityEntity);
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		try {
			List<SeasonImmgrationEntity> list = HawkDBManager.getInstance()
					.query("from SeasonImmgrationEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
			if (list != null && !list.isEmpty()) {
				return list.get(0);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
		return null;
	}

	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		return new SeasonImmgrationEntity(playerId, termId);
	}

	/**
	 * 兼容 ActivityType.java 尚未注册 410 与已注册 410 两种运行态的实体获取
	 */
	public Optional<SeasonImmgrationEntity> getSeasonEntity(String playerId, boolean autoCreate) {
		int termId = getActiveTermId();
		if (termId <= 0 || HawkOSOperator.isEmptyString(playerId)) {
			return Optional.empty();
		}
		if (ActivityType.getType(ACTIVITY_TYPE_ID) != null) {
			return super.getPlayerDataEntity(playerId, autoCreate);
		}
		String cacheKey = termId + ":" + playerId;
		SeasonImmgrationEntity entity = fallbackEntityCache.get(cacheKey);
		if (entity == null && autoCreate) {
			entity = new SeasonImmgrationEntity(playerId, termId);
			SeasonImmgrationEntity prev = fallbackEntityCache.putIfAbsent(cacheKey, entity);
			if (prev != null) {
				entity = prev;
			}
		}
		return Optional.ofNullable(entity);
	}

	@Override
	public boolean isActivityClose(String playerId) {
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		if (kvCfg == null || !kvCfg.isFeatureEnabled()) {
			return true;
		}
		SeasonImmgrationTimeCfg timeCfg = getCurrentTimeCfg();
		if (timeCfg == null) {
			return true;
		}
		String serverId = getLocalMainServerId();
		if (!isParticipatingServer(serverId)) {
			return true;
		}
		return false;
	}

	@Override
	public void onPlayerLogin(String playerId) {
		if (isActivityClose(playerId)) {
			return;
		}
		syncPendingApplyResultsForPlayer(playerId);
		syncActivityDataInfo(playerId);
	}

	@Override
	public void syncActivityDataInfo(String playerId) {
		if (HawkOSOperator.isEmptyString(playerId)) {
			return;
		}
		sendMainInfo(playerId);
	}

	@Override
	public void onTick() {
		long now = HawkTime.getMillisecond();
		if (now - lastTickTime < TICK_INTERVAL_MS) {
			return;
		}
		lastTickTime = now;

		// 优先巡检超时未回包的跨服移民事务并自动回滚（即使活动刚切换阶段也必须保障回滚）
		SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
		if (bridge != null) {
			try {
				bridge.checkTimeoutTransactions();
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}

		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		if (kvCfg == null || !kvCfg.isFeatureEnabled()) {
			return;
		}
		SeasonImmgrationTimeCfg timeCfg = getCurrentTimeCfg();
		if (timeCfg == null) {
			return;
		}
		String serverId = getLocalMainServerId();
		if (!isParticipatingServer(serverId)) {
			return;
		}

		int termId = timeCfg.getTermId();
		PBSeasonImmgrationState state = calcState(timeCfg, now);
		if (state == PBSeasonImmgrationState.SIS_NONE) {
			return;
		}

		// 1. 预热及后续阶段：锁定本服初始实力强度快照并周期刷新本服 Top100 实力排行
		ensureLocalServerSnapshotLocked(termId, serverId);
		refreshLocalRankSnapshot(termId, serverId);

		// 2. 达到执行官锁定时间（移民开始前1小时）：一次性锁定执行官
		if (now >= timeCfg.getLeaderTimeValue()) {
			ensureLocalLeaderLocked(termId, serverId);
		}

		// 3. 清理过期预占票据（防止节点宕机导致额度永久锁死）
		cleanupExpiredReserveTickets(termId, serverId);
	}

	// ==================== 配置与状态机辅助 ====================

	public SeasonImmgrationKVCfg getKVCfg() {
		return HawkConfigManager.getInstance().getKVInstance(SeasonImmgrationKVCfg.class);
	}

	public int getActiveTermId() {
		try {
			if (getActivityEntity() != null && ActivityType.getType(ACTIVITY_TYPE_ID) != null) {
				int entityTerm = getActivityTermId();
				if (entityTerm > 0) {
					return entityTerm;
				}
			}
		} catch (Exception e) {
			// 未在 ActivityType 注册时回退按时间表匹配
		}
		SeasonImmgrationTimeCfg cfg = getCurrentTimeCfg();
		return cfg != null ? cfg.getTermId() : 0;
	}

	public SeasonImmgrationTimeCfg getCurrentTimeCfg() {
		long now = HawkTime.getMillisecond();
		try {
			if (getActivityEntity() != null && ActivityType.getType(ACTIVITY_TYPE_ID) != null) {
				int termId = getActivityTermId();
				if (termId > 0) {
					SeasonImmgrationTimeCfg cfg = HawkConfigManager.getInstance()
							.getConfigByKey(SeasonImmgrationTimeCfg.class, termId);
					if (cfg != null) {
						return cfg;
					}
				}
			}
		} catch (Exception e) {
			// fallback
		}
		ConfigIterator<SeasonImmgrationTimeCfg> it = HawkConfigManager.getInstance()
				.getConfigIterator(SeasonImmgrationTimeCfg.class);
		if (it == null) {
			return null;
		}
		for (SeasonImmgrationTimeCfg cfg : it) {
			if (now >= cfg.getShowTimeValue() && now < cfg.getHiddenTimeValue()) {
				return cfg;
			}
		}
		return null;
	}

	public PBSeasonImmgrationState getCurrentState() {
		return calcState(getCurrentTimeCfg(), HawkTime.getMillisecond());
	}

	public static PBSeasonImmgrationState calcState(SeasonImmgrationTimeCfg timeCfg, long now) {
		if (timeCfg == null || now < timeCfg.getStartTimeValue() || now >= timeCfg.getHiddenTimeValue()) {
			return PBSeasonImmgrationState.SIS_NONE;
		}
		if (now < timeCfg.getImmgrationTimeValue()) {
			return PBSeasonImmgrationState.SIS_PRE_LAUNCH;
		}
		if (now < timeCfg.getEndTimeValue()) {
			return PBSeasonImmgrationState.SIS_IMMGRATION;
		}
		return PBSeasonImmgrationState.SIS_END;
	}

	public String getLocalMainServerId() {
		if (getDataGeter() == null) {
			return "";
		}
		String serverId = getDataGeter().getServerId();
		if (HawkOSOperator.isEmptyString(serverId)) {
			return "";
		}
		String mainServer = getDataGeter().getMainServer(serverId);
		return HawkOSOperator.isEmptyString(mainServer) ? serverId : mainServer;
	}

	public boolean isParticipatingServer(String serverId) {
		if (HawkOSOperator.isEmptyString(serverId)) {
			return false;
		}
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		if (kvCfg != null && !kvCfg.isRequireServerWhitelist()) {
			return true;
		}
		SeasonImmgrationServerCfg serverCfg = HawkConfigManager.getInstance()
				.getConfigByKey(SeasonImmgrationServerCfg.class, serverId);
		if (serverCfg == null) {
			return false;
		}
		if (kvCfg != null && kvCfg.getMergeCountLimit() > 0 && getDataGeter() != null) {
			List<String> mergeList = getDataGeter().getMergeServerList();
			int mergeCount = mergeList == null ? 0 : mergeList.size();
			if (mergeCount < kvCfg.getMergeCountLimit()) {
				return false;
			}
		}
		return true;
	}

	public long getPlayerStrength(String playerId) {
		SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
		if (bridge != null) {
			try {
				long val = bridge.getPlayerStrength(playerId);
				if (val >= 0) {
					return val;
				}
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
		if (getDataGeter() != null) {
			return Math.max(0L, getDataGeter().getPlayerNoArmyPower(playerId));
		}
		return 0L;
	}

	public int getPlayerLocalStrengthRank(String playerId) {
		SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
		if (bridge != null) {
			try {
				return bridge.getLocalStrengthRank(playerId);
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
		if (getDataGeter() != null) {
			Map<String, HawkTuple2<Integer, Long>> cache = getDataGeter().getRankDataMapCache(RankType.PLAYER_NOARMY_POWER_RANK);
			if (cache != null && cache.containsKey(playerId)) {
				return cache.get(playerId).first;
			}
		}
		return 0;
	}

	// ==================== 费用实时计算（13档实力 + 13档排名） ====================

	/**
	 * 静态纯函数：按实力强度段 + 预计排名段计算所需赛季移民令数量（便于运行时与单测复核）
	 */
	public static int calcPowerTierCost(long strength) {
		ConfigIterator<SeasonImmgrationPowerCfg> it = HawkConfigManager.getInstance()
				.getConfigIterator(SeasonImmgrationPowerCfg.class);
		if (it == null) {
			return 0;
		}
		SeasonImmgrationPowerCfg highestTier = null;
		SeasonImmgrationPowerCfg lowestTier = null;
		for (SeasonImmgrationPowerCfg cfg : it) {
			if (cfg.matches(strength)) {
				return cfg.getCostCount();
			}
			if (highestTier == null || cfg.getMaxPower() > highestTier.getMaxPower()) {
				highestTier = cfg;
			}
			if (lowestTier == null || cfg.getMinPower() < lowestTier.getMinPower()) {
				lowestTier = cfg;
			}
		}
		if (highestTier != null && strength > highestTier.getMaxPower()) {
			return highestTier.getCostCount();
		}
		return lowestTier != null ? lowestTier.getCostCount() : 0;
	}

	public static int calcRankTierCost(int projectedRank) {
		int normalizedRank = Math.max(1, projectedRank);
		ConfigIterator<SeasonImmgrationRankCfg> it = HawkConfigManager.getInstance()
				.getConfigIterator(SeasonImmgrationRankCfg.class);
		if (it == null) {
			return 0;
		}
		SeasonImmgrationRankCfg fallbackTail = null;
		for (SeasonImmgrationRankCfg cfg : it) {
			if (cfg.matches(normalizedRank)) {
				return cfg.getCostCount();
			}
			if (fallbackTail == null || cfg.getMaxRank() > fallbackTail.getMaxRank()) {
				fallbackTail = cfg;
			}
		}
		return fallbackTail != null ? fallbackTail.getCostCount() : 0;
	}

	public static int calcTotalImmgrationCost(long playerStrength, int projectedRank) {
		return calcPowerTierCost(Math.max(0L, playerStrength)) + calcRankTierCost(Math.max(1, projectedRank));
	}

	public int calcProjectedRankInTargetServer(int termId, String tarServerId, long playerStrength) {
		List<RankInfo> rankList = getTargetServerRankSnapshot(termId, tarServerId);
		if (rankList.isEmpty()) {
			return 1;
		}
		int higherCount = 0;
		for (RankInfo info : rankList) {
			if (info.getRankInfoValue() > playerStrength) {
				higherCount++;
			}
		}
		return higherCount + 1;
	}

	public RewardItem.Builder buildCostRewardItem(int totalCount) {
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int itemType = kvCfg != null ? kvCfg.getCostItemType() : COST_ITEM_TYPE;
		int itemId = kvCfg != null ? kvCfg.getCostItemId() : COST_ITEM_ID;
		RewardItem.Builder builder = RewardItem.newBuilder();
		builder.setItemType(itemType);
		builder.setItemId(itemId);
		builder.setItemCount(Math.max(0, totalCount));
		return builder;
	}

	// ==================== 协议业务处理（207031 ~ 207051） ====================

	/** 207031 -> 207032：主界面信息同步 */
	public void sendMainInfo(String playerId) {
		SeasonImmgrationTimeCfg timeCfg = getCurrentTimeCfg();
		PBSeasonImmgrationMainInfoResp.Builder resp = PBSeasonImmgrationMainInfoResp.newBuilder();
		long now = HawkTime.getMillisecond();
		PBSeasonImmgrationState state = calcState(timeCfg, now);
		resp.setState(state);

		if (timeCfg != null) {
			PBSeasonImmgrationTimeData.Builder timeBuilder = PBSeasonImmgrationTimeData.newBuilder();
			timeBuilder.setStartTime(timeCfg.getStartTimeValue());
			timeBuilder.setLeaderTime(timeCfg.getLeaderTimeValue());
			timeBuilder.setImmgrationTime(timeCfg.getImmgrationTimeValue());
			timeBuilder.setEndTime(timeCfg.getEndTimeValue());
			timeBuilder.setHiddenTime(timeCfg.getHiddenTimeValue());
			resp.setTimeData(timeBuilder);
		}

		long myStrength = getPlayerStrength(playerId);
		resp.setMyStrength(myStrength);

		int termId = timeCfg != null ? timeCfg.getTermId() : 0;
		String localServerId = getLocalMainServerId();
		if (termId > 0 && !HawkOSOperator.isEmptyString(localServerId)) {
			SeasonImmgrationServerData localData = getOrInitServerData(termId, localServerId);
			if (localData != null) {
				resp.setLocalServerData(localData.toPB());
				// 本服执行官可见待审批成员申请列表
				if (playerId.equals(localData.getLeaderId())) {
					List<SeasonImmgrationApplyEntry> memberApps = getTargetServerApplyList(termId, localServerId);
					for (SeasonImmgrationApplyEntry entry : memberApps) {
						resp.addMemberApps(entry.toPB());
					}
				}
			}

			// 合并跨服审批结果，确保离线/重登玩家状态一致
			syncPendingApplyResultsForPlayer(playerId);
			Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, true);
			if (opEntity.isPresent()) {
				SeasonImmgrationEntity entity = opEntity.get();
				for (Map.Entry<String, Integer> entry : entity.getApplyStateMap().entrySet()) {
					PBSeasonImmgrationSelfApplyData.Builder selfApply = PBSeasonImmgrationSelfApplyData.newBuilder();
					selfApply.setServerId(entry.getKey());
					selfApply.setState(entry.getValue());
					resp.addSelfApplys(selfApply);
				}
			}
		}

		PlayerPushHelper.getInstance().pushToPlayer(
				playerId, HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_MAIN_INFO_RESP_VALUE, resp));
	}

	/** 207033 -> 207034：全部参与区服实时数据列表 */
	public void sendServerDataList(String playerId) {
		int termId = getActiveTermId();
		PBSeasonImmgrationServerDataResp.Builder resp = PBSeasonImmgrationServerDataResp.newBuilder();
		if (termId > 0) {
			String localServerId = getLocalMainServerId();
			Map<String, SeasonImmgrationServerData> allData = loadAllServerData(termId);
			Set<String> existingAccounts = getPlayerExistingAccountServers(playerId);

			List<SeasonImmgrationServerData> sorted = new ArrayList<>();
			ConfigIterator<SeasonImmgrationServerCfg> cfgIt = HawkConfigManager.getInstance()
					.getConfigIterator(SeasonImmgrationServerCfg.class);
			if (cfgIt != null) {
				for (SeasonImmgrationServerCfg cfg : cfgIt) {
					String sid = cfg.getServerId();
					if (sid.equals(localServerId) || existingAccounts.contains(sid)) {
						continue;
					}
					SeasonImmgrationServerData data = allData.get(sid);
					if (data == null) {
						data = buildDefaultServerData(cfg);
					}
					sorted.add(data);
				}
			}
			sorted.sort(Comparator.comparing(SeasonImmgrationServerData::getServerId));
			for (SeasonImmgrationServerData data : sorted) {
				resp.addServerDatas(data.toPB());
			}
		}
		PlayerPushHelper.getInstance().pushToPlayer(
				playerId, HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_SERVER_DATA_RESP_VALUE, resp));
	}

	/** 207035 -> 207036：查询目标区服实力强度排行榜（响应协议体为 Rank.HPPushRank） */
	public void sendServerRankInfo(String playerId, String tarServerId) {
		int termId = getActiveTermId();
		long myStrength = getPlayerStrength(playerId);
		List<RankInfo> rankList = termId > 0 ? getTargetServerRankSnapshot(termId, tarServerId) : Collections.emptyList();
		int projectedRank = calcProjectedRankInTargetServer(termId, tarServerId, myStrength);

		HPPushRank.Builder resp = HPPushRank.newBuilder();
		resp.setRankType(RankType.PLAYER_NOARMY_POWER_RANK);
		resp.setMyRank(projectedRank);
		resp.setMyRankScore(myStrength);
		resp.setUpdateTime(HawkTime.getMillisecond());
		resp.setRankTime(HawkTime.getMillisecond());
		resp.addAllRankInfo(rankList);

		PlayerPushHelper.getInstance().pushToPlayer(
				playerId, HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_SERVER_RANK_RESP_VALUE, resp));
	}

	/** 207047 -> 207048：实时计算去目标服所需赛季移民令 */
	public void sendImmgrationCost(String playerId, String tarServerId) {
		int termId = getActiveTermId();
		long myStrength = getPlayerStrength(playerId);
		int projectedRank = termId > 0 ? calcProjectedRankInTargetServer(termId, tarServerId, myStrength) : 1;
		int totalCost = calcTotalImmgrationCost(myStrength, projectedRank);

		PBSeasonImmgrationCostResp.Builder resp = PBSeasonImmgrationCostResp.newBuilder();
		resp.setServerId(tarServerId == null ? "" : tarServerId);
		resp.addCost(buildCostRewardItem(totalCost));

		PlayerPushHelper.getInstance().pushToPlayer(
				playerId, HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_COST_RESP_VALUE, resp));
	}

	/** 207045 -> 207046：本服迁入/迁出记录列表 */
	public void sendServerRecords(String playerId) {
		int termId = getActiveTermId();
		PBSeasonImmgrationServerRecordsResp.Builder resp = PBSeasonImmgrationServerRecordsResp.newBuilder();
		if (termId > 0) {
			String localServerId = getLocalMainServerId();
			List<SeasonImmgrationRecord> records = loadServerRecords(termId, localServerId);
			for (SeasonImmgrationRecord rec : records) {
				resp.addRecords(rec.toPB());
			}
		}
		PlayerPushHelper.getInstance().pushToPlayer(
				playerId, HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_SERVER_RECORD_RESP_VALUE, resp));
	}

	/** 207037：发起移民申请 */
	public int onAddApply(String playerId, String tarServerId) {
		if (isActivityClose(playerId)) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		if (getCurrentState() != PBSeasonImmgrationState.SIS_IMMGRATION) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		int termId = getActiveTermId();
		String localServerId = getLocalMainServerId();
		if (HawkOSOperator.isEmptyString(tarServerId) || tarServerId.equals(localServerId) || !isParticipatingServer(tarServerId)) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		// 规则 4：执行官不可向其他区服申请移民
		if (isLocalLeader(termId, playerId)) {
			return Status.Immgration.SEASON_IMMGRATION_LEADER_LIMIT_VALUE;
		}
		// 目标服已有账号不可申请
		if (getPlayerExistingAccountServers(playerId).contains(tarServerId)) {
			return Status.Immgration.IMMGRATION_TARGET_HAS_ACCOUNT_VALUE;
		}

		syncPendingApplyResultsForPlayer(playerId);
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, true);
		if (!opEntity.isPresent()) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		SeasonImmgrationEntity entity = opEntity.get();
		// 规则 5.1 & 8：每期仅可成功移民一次
		if (entity.isImmgrated() || isPlayerImmgratedInRedis(termId, playerId)) {
			return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
		}
		// 规则 5.2：待审批 + 已通过未满 3 个，且不重复申请同一目标服
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int limit = kvCfg != null ? kvCfg.getApplyCntLimit() : 3;
		if (entity.getApplyState(tarServerId) != null || entity.getActiveApplyCount() >= limit) {
			return Status.Immgration.SEASON_IMMGRATION_APP_CNT_LIMIT_VALUE;
		}

		// 规则 5.3 / 5.4 / 5.5：门槛、可迁入实力额度、转入人数上限校验
		cleanupExpiredReserveTickets(termId, tarServerId);
		SeasonImmgrationServerData targetData = getOrInitServerData(termId, tarServerId);
		if (targetData == null) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		long myStrength = getPlayerStrength(playerId);
		if (myStrength < targetData.getImmgrationStrengthLimit()) {
			return Status.Immgration.SEASON_IMMGRATION_STRENGTH_LESS_VALUE;
		}
		if (targetData.getEffectiveImmgrationCnt() >= targetData.getImmgrationCntLimit()) {
			return Status.Immgration.SEASON_IMMGRATION_TARGET_JOIN_CNT_LIMIT_VALUE;
		}
		if (targetData.getAvailableImmgrationValue() < myStrength) {
			return Status.Immgration.SEASON_IMMGRATION_TARGET_VALUE_LESS_VALUE;
		}

		// 目标服未处理审批上限校验（93323）
		List<SeasonImmgrationApplyEntry> targetApps = getTargetServerApplyList(termId, tarServerId);
		int noDealLimit = kvCfg != null ? kvCfg.getPendingAppNoDealLimit() : 100;
		if (targetApps.size() >= noDealLimit) {
			return Status.Immgration.SEASON_IMMGRATION_APP_NO_DEAL_CNT_LIMIT_VALUE;
		}

		// 写入目标服申请队列 & 本人申请列表
		SeasonImmgrationApplyEntry entry = new SeasonImmgrationApplyEntry();
		entry.setPlayerId(playerId);
		entry.setServerId(localServerId);
		entry.setName(getDataGeter() != null ? getDataGeter().getPlayerName(playerId) : playerId);
		entry.setIcon(getDataGeter() != null ? getDataGeter().getIcon(playerId) : 0);
		entry.setPfIcon(getDataGeter() != null ? getDataGeter().getPfIcon(playerId) : "");
		entry.setCityLevel(getDataGeter() != null ? getDataGeter().getConstructionFactoryLevel(playerId) : 0);
		entry.setStrength(myStrength);
		entry.setPower(getDataGeter() != null ? getDataGeter().getPlayerNoArmyPower(playerId) : myStrength);
		entry.setApplyTime(HawkTime.getMillisecond());

		saveTargetServerApplyEntry(termId, tarServerId, entry);
		entity.putApplyState(tarServerId, SeasonImmgrationEntity.APPLY_STATE_PENDING);

		// 跨服通知目标服刷新执行官审批列表（207050）
		notifyCrossMemberAppUpdate(tarServerId, playerId);
		sendMainInfo(playerId);
		logger.info("season immgration add apply ok, termId:{}, playerId:{}, from:{}, tar:{}, strength:{}",
				termId, playerId, localServerId, tarServerId, myStrength);
		return 0;
	}

	/** 207039：取消待审批移民申请 */
	public int onDelApply(String playerId, String tarServerId) {
		if (isActivityClose(playerId)) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		if (getCurrentState() != PBSeasonImmgrationState.SIS_IMMGRATION) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		int termId = getActiveTermId();
		syncPendingApplyResultsForPlayer(playerId);
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, false);
		if (!opEntity.isPresent()) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		SeasonImmgrationEntity entity = opEntity.get();
		Integer curState = entity.getApplyState(tarServerId);
		// 规则 6：仅可在执行官审批前随时取消（待审批 state == 0）
		if (curState == null || curState != SeasonImmgrationEntity.APPLY_STATE_PENDING) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		removeTargetServerApplyEntry(termId, tarServerId, playerId);
		entity.removeApplyState(tarServerId);

		notifyCrossMemberAppUpdate(tarServerId, playerId);
		sendMainInfo(playerId);
		logger.info("season immgration cancel apply ok, termId:{}, playerId:{}, tar:{}", termId, playerId, tarServerId);
		return 0;
	}

	/** 207041：执行官审批转入申请（type: 1=同意, 0=拒绝） */
	public int onDealApply(String leaderPlayerId, String applicantPlayerId, int dealType) {
		if (isActivityClose(leaderPlayerId)) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		if (getCurrentState() != PBSeasonImmgrationState.SIS_IMMGRATION) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		int termId = getActiveTermId();
		String localServerId = getLocalMainServerId();
		if (!isLocalLeader(termId, leaderPlayerId)) {
			return Status.Immgration.SEASON_IMMGRATION_LEADER_LIMIT_VALUE;
		}
		if (HawkOSOperator.isEmptyString(applicantPlayerId)) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		SeasonImmgrationApplyEntry app = getTargetServerApplyEntry(termId, localServerId, applicantPlayerId);
		if (app == null) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}

		// 规则 7：审批通过时二次校验可迁入实力额度与转入人数上限，不满足则自动拒绝
		int finalDealType = (dealType == DEAL_TYPE_ACCEPT) ? DEAL_TYPE_ACCEPT : DEAL_TYPE_REFUSE;
		if (finalDealType == DEAL_TYPE_ACCEPT) {
			cleanupExpiredReserveTickets(termId, localServerId);
			SeasonImmgrationServerData serverData = getOrInitServerData(termId, localServerId);
			if (serverData == null || !serverData.hasRemainingCapacity(app.getStrength())) {
				logger.info("season immgration deal auto-refuse due to capacity, termId:{}, target:{}, applicant:{}, strength:{}",
						termId, localServerId, applicantPlayerId, app.getStrength());
				finalDealType = DEAL_TYPE_REFUSE;
			}
		}

		// 移除待审批队列条目，写入跨服审批结果供源服实时同步或重登补偿
		removeTargetServerApplyEntry(termId, localServerId, applicantPlayerId);
		recordApplyDealResult(termId, applicantPlayerId, localServerId, finalDealType);

		// 跨服发送 207051 通知申请者源服实时刷新状态与发送邮件（2026090701 / 2026090702）
		PBSeasonImmgrationDealApplyCrossReq.Builder crossBuilder = PBSeasonImmgrationDealApplyCrossReq.newBuilder();
		crossBuilder.setServerId(localServerId);
		crossBuilder.setPalyerId(applicantPlayerId);
		crossBuilder.setType(finalDealType);
		HawkProtocol crossProto = HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_CROSS_MEMBER_APP_DEAL_REQ_VALUE, crossBuilder);

		if (localServerId.equals(app.getServerId())) {
			onCrossMemberAppDeal(localServerId, applicantPlayerId, finalDealType);
		} else {
			SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
			if (bridge != null && !HawkOSOperator.isEmptyString(app.getServerId())) {
				bridge.sendCrossNotify(app.getServerId(), applicantPlayerId, crossProto);
			}
		}

		sendMainInfo(leaderPlayerId);
		logger.info("season immgration deal apply ok, termId:{}, leader:{}, applicant:{}, reqType:{}, finalType:{}",
				termId, leaderPlayerId, applicantPlayerId, dealType, finalDealType);
		return 0;
	}

	/** 207043：执行官修改本服转入最低实力强度门槛 */
	public int onEditStrengthLimit(String leaderPlayerId, long strengthLimit) {
		if (isActivityClose(leaderPlayerId)) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		PBSeasonImmgrationState state = getCurrentState();
		if (state != PBSeasonImmgrationState.SIS_PRE_LAUNCH && state != PBSeasonImmgrationState.SIS_IMMGRATION) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		int termId = getActiveTermId();
		String localServerId = getLocalMainServerId();
		if (!isLocalLeader(termId, leaderPlayerId)) {
			return Status.Immgration.SEASON_IMMGRATION_LEADER_LIMIT_VALUE;
		}
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		long maxLimit = kvCfg != null ? kvCfg.getStrengthLimitMax() : 9999999999L;
		if (strengthLimit < 0 || strengthLimit > maxLimit) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}

		Boolean updated = executeWithServerLock(termId, localServerId, 15, () -> {
			SeasonImmgrationServerData data = getOrInitServerData(termId, localServerId);
			if (data == null) {
				return false;
			}
			long bounded = Math.min(strengthLimit, data.getServerStrengthMax() > 0 ? data.getServerStrengthMax() : maxLimit);
			data.setImmgrationStrengthLimit(bounded);
			data.setUpdateTime(HawkTime.getMillisecond());
			saveServerData(termId, data);
			return true;
		});

		if (!Boolean.TRUE.equals(updated)) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		sendMainInfo(leaderPlayerId);
		logger.info("season immgration edit strength limit ok, termId:{}, serverId:{}, leader:{}, newLimit:{}",
				termId, localServerId, leaderPlayerId, strengthLimit);
		return 0;
	}

	/** 207044：执行赛季移民（触发 GameServer 完整校验 + 两阶段预占与自动回滚事务） */
	public int onExecuteImmgrationAction(String playerId, String tarServerId) {
		if (isActivityClose(playerId)) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		if (getCurrentState() != PBSeasonImmgrationState.SIS_IMMGRATION) {
			return Status.Immgration.SEASON_IMMGRATION_STAGE_LIMIT_VALUE;
		}
		int termId = getActiveTermId();
		String localServerId = getLocalMainServerId();
		if (HawkOSOperator.isEmptyString(tarServerId) || tarServerId.equals(localServerId) || !isParticipatingServer(tarServerId)) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		if (isLocalLeader(termId, playerId)) {
			return Status.Immgration.SEASON_IMMGRATION_LEADER_LIMIT_VALUE;
		}

		syncPendingApplyResultsForPlayer(playerId);
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, false);
		if (!opEntity.isPresent()) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		SeasonImmgrationEntity entity = opEntity.get();
		if (entity.isImmgrated() || isPlayerImmgratedInRedis(termId, playerId)) {
			return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
		}
		// 必须处于审批已通过状态（state == 1）
		Integer applyState = entity.getApplyState(tarServerId);
		if (applyState == null || applyState != SeasonImmgrationEntity.APPLY_STATE_APPROVED) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}

		// 规则 7 & 9：实际移民时再次校验目标服额度、名额并实时计算赛季移民令消耗
		cleanupExpiredReserveTickets(termId, tarServerId);
		SeasonImmgrationServerData targetData = getOrInitServerData(termId, tarServerId);
		if (targetData == null) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		long myStrength = getPlayerStrength(playerId);
		if (targetData.getEffectiveImmgrationCnt() >= targetData.getImmgrationCntLimit()) {
			return Status.Immgration.SEASON_IMMGRATION_TARGET_JOIN_CNT_LIMIT_VALUE;
		}
		if (targetData.getAvailableImmgrationValue() < myStrength) {
			return Status.Immgration.SEASON_IMMGRATION_TARGET_VALUE_LESS_VALUE;
		}

		int sourceRank = getPlayerLocalStrengthRank(playerId);
		int projectedRank = calcProjectedRankInTargetServer(termId, tarServerId, myStrength);
		int costItemCount = calcTotalImmgrationCost(myStrength, projectedRank);

		SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
		if (bridge == null) {
			logger.error("season immgration runtime bridge not registered! playerId:{}, tarServerId:{}", playerId, tarServerId);
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}

		return bridge.executeSeasonImmgrationAction(
				playerId, termId, tarServerId, myStrength, sourceRank, projectedRank, costItemCount);
	}

	/** 207050：目标服收到申请列表变更通知，实时推送给在线执行官 */
	public void onCrossMemberAppUpdate() {
		int termId = getActiveTermId();
		if (termId <= 0) {
			return;
		}
		String localServerId = getLocalMainServerId();
		SeasonImmgrationServerData localData = getOrInitServerData(termId, localServerId);
		if (localData == null || HawkOSOperator.isEmptyString(localData.getLeaderId())) {
			return;
		}
		String leaderId = localData.getLeaderId();
		if (getDataGeter() != null && getDataGeter().isOnlinePlayer(leaderId)) {
			sendMainInfo(leaderId);
		}
	}

	/** 207051：源服收到目标服审批结果通知，更新玩家申请状态并发审批结果邮件 */
	public void onCrossMemberAppDeal(String targetServerId, String applicantPlayerId, int dealType) {
		int termId = getActiveTermId();
		if (termId <= 0 || HawkOSOperator.isEmptyString(applicantPlayerId) || HawkOSOperator.isEmptyString(targetServerId)) {
			return;
		}
		applyDealResultLocally(termId, applicantPlayerId, targetServerId, dealType);
		if (getDataGeter() != null && getDataGeter().isOnlinePlayer(applicantPlayerId)) {
			sendMainInfo(applicantPlayerId);
		}
	}

	private void syncPendingApplyResultsForPlayer(String playerId) {
		int termId = getActiveTermId();
		if (termId <= 0 || HawkOSOperator.isEmptyString(playerId)) {
			return;
		}
		try {
			HawkRedisSession session = getGlobalRedis();
			if (session == null) {
				return;
			}
			String key = REDIS_APPLY_RESULT_KEY + termId + ":" + playerId;
			Map<String, String> resultMap = session.hGetAll(key);
			if (resultMap == null || resultMap.isEmpty()) {
				return;
			}
			for (Map.Entry<String, String> entry : resultMap.entrySet()) {
				String tarServerId = entry.getKey();
				int dealType = Integer.parseInt(entry.getValue());
				applyDealResultLocally(termId, playerId, tarServerId, dealType);
				session.hDel(key, tarServerId);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private void applyDealResultLocally(int termId, String applicantPlayerId, String targetServerId, int dealType) {
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(applicantPlayerId, true);
		if (opEntity.isPresent()) {
			SeasonImmgrationEntity entity = opEntity.get();
			if (dealType == DEAL_TYPE_ACCEPT) {
				entity.putApplyState(targetServerId, SeasonImmgrationEntity.APPLY_STATE_APPROVED);
			} else {
				entity.removeApplyState(targetServerId);
			}
		}
		sendDealResultMailIdempotent(termId, applicantPlayerId, targetServerId, dealType);
	}

	private void sendDealResultMailIdempotent(int termId, String applicantPlayerId, String targetServerId, int dealType) {
		if (getDataGeter() == null) {
			return;
		}
		HawkRedisSession session = getGlobalRedis();
		String mailField = applicantPlayerId + ":" + targetServerId + ":" + dealType;
		if (session != null) {
			String key = REDIS_APPLY_MAIL_SENT_KEY + termId;
			long first = session.hSetNx(key, mailField, String.valueOf(HawkTime.getMillisecond()));
			session.expire(key, DATA_EXPIRE_SECONDS);
			if (first <= 0) {
				return;
			}
		}
		MailId mailId = (dealType == DEAL_TYPE_ACCEPT)
				? MailId.SEASON_IMMGRATION_ACCEPT_MAIL
				: MailId.SEASON_IMMGRATION_REFUSE_MAIL;
		Object[] params = new Object[] { targetServerId };
		try {
			getDataGeter().sendMail(applicantPlayerId, mailId, params, params, params, Collections.emptyList(), false);
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private void notifyCrossMemberAppUpdate(String tarServerId, String playerId) {
		if (tarServerId.equals(getLocalMainServerId())) {
			onCrossMemberAppUpdate();
			return;
		}
		SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
		if (bridge != null) {
			HawkProtocol proto = HawkProtocol.valueOf(HP.code2.SEASON_IMMGRATION_CROSS_MEMBER_APP_UPATE_REQ_VALUE);
			bridge.sendCrossNotify(tarServerId, playerId, proto);
		}
	}

	// ==================== 两阶段原子预占 / 提交 / 释放（供 ImmgrationService 调用） ====================

	/**
	 * 阶段一：Redis 分布式锁下原子校验并预占目标服转入名额与实力额度（带 TTL 防死锁）
	 *
	 * @return 0 表示预占成功，否则返回对应 Status.Immgration 错误码
	 */
	public int tryReserveTargetQuota(int termId, String tarServerId, String playerId, long playerStrength, String txId, int ttlSeconds) {
		if (termId <= 0 || HawkOSOperator.isEmptyString(tarServerId) || HawkOSOperator.isEmptyString(playerId)) {
			return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
		}
		int effectiveTtl = Math.max(30, ttlSeconds);
		Integer result = executeWithServerLock(termId, tarServerId, Math.min(effectiveTtl, 30), () -> {
			cleanupExpiredReserveTicketsInternal(termId, tarServerId);
			SeasonImmgrationServerData serverData = getOrInitServerData(termId, tarServerId);
			if (serverData == null) {
				return Status.Immgration.SEASON_IMMGRATION_APP_PRE_LIMIT_VALUE;
			}

			HawkRedisSession session = getGlobalRedis();
			String ticketKey = REDIS_RESERVE_TICKET_KEY + termId + ":" + tarServerId;
			if (session != null) {
				String existing = session.hGet(ticketKey, playerId);
				if (!HawkOSOperator.isEmptyString(existing)) {
					return Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
				}
			}

			if (serverData.getEffectiveImmgrationCnt() >= serverData.getImmgrationCntLimit()) {
				return Status.Immgration.SEASON_IMMGRATION_TARGET_JOIN_CNT_LIMIT_VALUE;
			}
			if (serverData.getAvailableImmgrationValue() < playerStrength) {
				return Status.Immgration.SEASON_IMMGRATION_TARGET_VALUE_LESS_VALUE;
			}

			long now = HawkTime.getMillisecond();
			serverData.setReservedCnt(serverData.getReservedCnt() + 1);
			serverData.setReservedStrength(serverData.getReservedStrength() + Math.max(0L, playerStrength));
			serverData.setUpdateTime(now);
			saveServerData(termId, serverData);

			if (session != null) {
				JSONObject ticket = new JSONObject();
				ticket.put("playerId", playerId);
				ticket.put("txId", txId == null ? "" : txId);
				ticket.put("strength", Math.max(0L, playerStrength));
				ticket.put("createTime", now);
				ticket.put("expireAt", now + effectiveTtl * 1000L);
				session.hSet(ticketKey, playerId, ticket.toJSONString(), DATA_EXPIRE_SECONDS);
			}
			logger.info("season immgration reserve quota ok, termId:{}, tar:{}, playerId:{}, strength:{}, txId:{}",
					termId, tarServerId, playerId, playerStrength, txId);
			return 0;
		});
		return result != null ? result : Status.Immgration.BACK_IMMGRATION_IN_ACTION_LIMIT_VALUE;
	}

	/**
	 * 阶段二提交：目标服落地成功后，扣减目标服真实额度+转入人数、按规则返还原服前50名额度，并写入双服移民记录
	 */
	public boolean commitSeasonImmgrationQuota(
			int termId,
			String fromServerId,
			String tarServerId,
			String playerId,
			String playerName,
			long playerStrength,
			int sourceRank,
			int targetRank) {
		if (termId <= 0 || HawkOSOperator.isEmptyString(tarServerId) || HawkOSOperator.isEmptyString(playerId)) {
			return false;
		}
		long now = HawkTime.getMillisecond();
		long normalizedStrength = Math.max(0L, playerStrength);

		// 1. 原子提交目标服（消耗预占票据 -> 真实计数+1、额度扣减）
		executeWithServerLock(termId, tarServerId, 20, () -> {
			SeasonImmgrationServerData tarData = getOrInitServerData(termId, tarServerId);
			if (tarData != null) {
				HawkRedisSession session = getGlobalRedis();
				String ticketKey = REDIS_RESERVE_TICKET_KEY + termId + ":" + tarServerId;
				if (session != null) {
					String ticketStr = session.hGet(ticketKey, playerId);
					if (!HawkOSOperator.isEmptyString(ticketStr)) {
						JSONObject ticket = JSONObject.parseObject(ticketStr);
						long reservedStr = ticket != null ? ticket.getLongValue("strength") : normalizedStrength;
						tarData.setReservedCnt(Math.max(0, tarData.getReservedCnt() - 1));
						tarData.setReservedStrength(Math.max(0L, tarData.getReservedStrength() - reservedStr));
						session.hDel(ticketKey, playerId);
					}
				}
				tarData.setImmgrationCnt(tarData.getImmgrationCnt() + 1);
				tarData.setImmgrationValue(Math.max(0L, tarData.getImmgrationValue() - normalizedStrength));
				tarData.setUpdateTime(now);
				saveServerData(termId, tarData);
			}
			return true;
		});

		// 2. 规则 10：源服实力强度排名前 50 名及以内迁出时，源服可迁入额度增加玩家实时实力强度；50名以外不变
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int topRankThreshold = kvCfg != null ? kvCfg.getExportQuotaTopRank() : 50;
		long exportQuotaDelta = (sourceRank >= 1 && sourceRank <= topRankThreshold) ? normalizedStrength : 0L;
		if (!HawkOSOperator.isEmptyString(fromServerId) && exportQuotaDelta > 0) {
			executeWithServerLock(termId, fromServerId, 20, () -> {
				SeasonImmgrationServerData srcData = getOrInitServerData(termId, fromServerId);
				if (srcData != null) {
					srcData.setImmgrationValue(srcData.getImmgrationValue() + exportQuotaDelta);
					srcData.setUpdateTime(now);
					saveServerData(termId, srcData);
				}
				return true;
			});
		}

		// 3. 记录双服迁入/迁出流水
		SeasonImmgrationRecord importRec = new SeasonImmgrationRecord();
		importRec.setPlayerId(playerId);
		importRec.setPlayerName(playerName);
		importRec.setPlayerServer(fromServerId);
		importRec.setPlayerStrength(normalizedStrength);
		importRec.setImmgrationValue(normalizedStrength);
		importRec.setSourceRank(sourceRank);
		importRec.setImmgrationRank(targetRank);
		importRec.setRecordTime(now);
		importRec.setImmgrationType(SeasonImmgrationRecord.TYPE_IMPORT);
		appendServerRecord(termId, tarServerId, importRec);

		if (!HawkOSOperator.isEmptyString(fromServerId)) {
			SeasonImmgrationRecord exportRec = new SeasonImmgrationRecord();
			exportRec.setPlayerId(playerId);
			exportRec.setPlayerName(playerName);
			exportRec.setPlayerServer(tarServerId);
			exportRec.setPlayerStrength(normalizedStrength);
			exportRec.setImmgrationValue(exportQuotaDelta);
			exportRec.setSourceRank(sourceRank);
			exportRec.setImmgrationRank(targetRank);
			exportRec.setRecordTime(now);
			exportRec.setImmgrationType(SeasonImmgrationRecord.TYPE_EXPORT);
			appendServerRecord(termId, fromServerId, exportRec);
		}

		// 4. 标记该玩家当期已成功移民（每人限成功移民一次）
		markPlayerImmgrated(termId, playerId, tarServerId);
		logger.info("season immgration commit quota ok, termId:{}, playerId:{}, from:{}(rank={},delta={}), tar:{}(rank={}), strength:{}",
				termId, playerId, fromServerId, sourceRank, exportQuotaDelta, tarServerId, targetRank, normalizedStrength);
		return true;
	}

	/**
	 * 回滚释放：幂等释放目标服预占的名额与实力额度
	 */
	public boolean releaseReservedTargetQuota(int termId, String tarServerId, String playerId, long fallbackStrength) {
		if (termId <= 0 || HawkOSOperator.isEmptyString(tarServerId) || HawkOSOperator.isEmptyString(playerId)) {
			return false;
		}
		Boolean released = executeWithServerLock(termId, tarServerId, 20, () -> {
			HawkRedisSession session = getGlobalRedis();
			String ticketKey = REDIS_RESERVE_TICKET_KEY + termId + ":" + tarServerId;
			if (session == null) {
				return false;
			}
			String ticketStr = session.hGet(ticketKey, playerId);
			if (HawkOSOperator.isEmptyString(ticketStr)) {
				return false;
			}
			JSONObject ticket = JSONObject.parseObject(ticketStr);
			long reservedStr = ticket != null ? ticket.getLongValue("strength") : Math.max(0L, fallbackStrength);
			SeasonImmgrationServerData tarData = getOrInitServerData(termId, tarServerId);
			if (tarData != null) {
				tarData.setReservedCnt(Math.max(0, tarData.getReservedCnt() - 1));
				tarData.setReservedStrength(Math.max(0L, tarData.getReservedStrength() - reservedStr));
				tarData.setUpdateTime(HawkTime.getMillisecond());
				saveServerData(termId, tarData);
			}
			session.hDel(ticketKey, playerId);
			logger.info("season immgration release reserved quota ok, termId:{}, tar:{}, playerId:{}, strength:{}",
					termId, tarServerId, playerId, reservedStr);
			return true;
		});
		return Boolean.TRUE.equals(released);
	}

	public void markPlayerImmgrated(int termId, String playerId, String tarServerId) {
		HawkRedisSession session = getGlobalRedis();
		if (session != null && termId > 0) {
			session.hSet(REDIS_PLAYER_IMMGRATED_KEY + termId, playerId, tarServerId == null ? "1" : tarServerId, DATA_EXPIRE_SECONDS);
		}
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, false);
		if (opEntity.isPresent()) {
			SeasonImmgrationEntity entity = opEntity.get();
			entity.setImmgrated(true);
			entity.setTargetServerId(tarServerId);
			entity.setImmgrationTime(HawkTime.getMillisecond());
			entity.setTxState("COMMITTED");
			entity.clearApplyStates();
			entity.notifyUpdate();
		}
	}

	public void unmarkPlayerImmgratedOnRollback(int termId, String playerId) {
		HawkRedisSession session = getGlobalRedis();
		if (session != null && termId > 0) {
			session.hDel(REDIS_PLAYER_IMMGRATED_KEY + termId, playerId);
		}
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, false);
		if (opEntity.isPresent()) {
			SeasonImmgrationEntity entity = opEntity.get();
			entity.setImmgrated(false);
			entity.setTargetServerId("");
			entity.setImmgrationTime(0L);
			entity.setTxState("ROLLED_BACK");
			entity.notifyUpdate();
		}
	}

	public boolean isPlayerImmgratedInRedis(int termId, String playerId) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(playerId)) {
			return false;
		}
		return !HawkOSOperator.isEmptyString(session.hGet(REDIS_PLAYER_IMMGRATED_KEY + termId, playerId));
	}

	// ==================== 预热锁定初始实力 / 前1小时锁定执行官 ====================

	public SeasonImmgrationServerData ensureLocalServerSnapshotLocked(int termId, String serverId) {
		return executeWithServerLock(termId, serverId, 20, () -> {
			SeasonImmgrationServerData data = loadServerData(termId, serverId);
			if (data != null && data.isStrengthLocked()) {
				return data;
			}
			SeasonImmgrationServerCfg cfg = HawkConfigManager.getInstance()
					.getConfigByKey(SeasonImmgrationServerCfg.class, serverId);
			if (data == null) {
				data = cfg != null ? buildDefaultServerData(cfg) : buildFallbackServerData(serverId);
			}
			long initialStrength = calcLocalInitialServerStrength();
			data.setServerStrength(initialStrength);
			data.setImmgrationValue(Math.max(0L, data.getServerStrengthMax() - initialStrength));
			data.setStrengthLocked(true);
			data.setUpdateTime(HawkTime.getMillisecond());
			saveServerData(termId, data);
			logger.info("season immgration locked initial server strength, termId:{}, serverId:{}, initStrength:{}, cap:{}, initQuota:{}",
					termId, serverId, initialStrength, data.getServerStrengthMax(), data.getImmgrationValue());
			return data;
		});
	}

	public SeasonImmgrationServerData ensureLocalLeaderLocked(int termId, String serverId) {
		return executeWithServerLock(termId, serverId, 20, () -> {
			SeasonImmgrationServerData data = getOrInitServerData(termId, serverId);
			if (data == null || data.isLeaderLocked()) {
				return data;
			}
			String leaderId = "";
			String leaderName = "";
			if (getDataGeter() != null) {
				// 规则 3：优先盟军司令；无则一盟盟主（复用已有 chooseInviteMergeLeader）
				String elected = getDataGeter().chooseInviteMergeLeader();
				if (!HawkOSOperator.isEmptyString(elected)) {
					leaderId = elected;
					leaderName = getDataGeter().getPlayerName(elected);
				}
			}
			data.setLeaderId(leaderId);
			data.setLeaderName(leaderName == null ? "" : leaderName);
			data.setLeaderLocked(true);
			data.setUpdateTime(HawkTime.getMillisecond());
			saveServerData(termId, data);
			logger.info("season immgration locked leader, termId:{}, serverId:{}, leaderId:{}, leaderName:{}",
					termId, serverId, leaderId, leaderName);
			return data;
		});
	}

	public boolean isLocalLeader(int termId, String playerId) {
		if (termId <= 0 || HawkOSOperator.isEmptyString(playerId)) {
			return false;
		}
		SeasonImmgrationServerData localData = getOrInitServerData(termId, getLocalMainServerId());
		return localData != null && playerId.equals(localData.getLeaderId());
	}

	private long calcLocalInitialServerStrength() {
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int topN = kvCfg != null ? kvCfg.getServerStrengthTopN() : 100;
		List<RankInfo> rankList = collectLocalRankTop(topN);
		long sum = 0L;
		for (RankInfo info : rankList) {
			sum += Math.max(0L, info.getRankInfoValue());
		}
		return sum;
	}

	private List<RankInfo> collectLocalRankTop(int limit) {
		SeasonImmgrationRuntimeBridge bridge = runtimeBridge;
		if (bridge != null) {
			try {
				List<RankInfo> list = bridge.getLocalStrengthRankTop(limit);
				if (list != null) {
					return list;
				}
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
		if (getDataGeter() != null) {
			List<RankInfo> cache = getDataGeter().getRankCache(RankType.PLAYER_NOARMY_POWER_RANK, limit);
			if (cache != null) {
				return cache;
			}
		}
		return Collections.emptyList();
	}

	public void refreshLocalRankSnapshot(int termId, String serverId) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(serverId)) {
			return;
		}
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int maxSize = kvCfg != null ? kvCfg.getRankListMaxSize() : 100;
		List<RankInfo> list = collectLocalRankTop(maxSize);
		JSONArray arr = new JSONArray();
		int rankIdx = 1;
		for (RankInfo info : list) {
			JSONObject obj = new JSONObject();
			obj.put("id", info.getId());
			obj.put("playerName", info.getPlayerName());
			obj.put("rank", info.getRank() > 0 ? info.getRank() : rankIdx);
			obj.put("rankInfoValue", info.getRankInfoValue());
			obj.put("icon", info.getIcon());
			obj.put("pfIcon", info.getPfIcon());
			obj.put("guildTag", info.getGuildTag());
			obj.put("allianceName", info.getAllianceName());
			arr.add(obj);
			rankIdx++;
		}
		session.hSet(REDIS_SERVER_RANK_KEY + termId, serverId, arr.toJSONString(), DATA_EXPIRE_SECONDS);
	}

	public List<RankInfo> getTargetServerRankSnapshot(int termId, String tarServerId) {
		if (HawkOSOperator.isEmptyString(tarServerId)) {
			return Collections.emptyList();
		}
		if (tarServerId.equals(getLocalMainServerId())) {
			SeasonImmgrationKVCfg kvCfg = getKVCfg();
			return collectLocalRankTop(kvCfg != null ? kvCfg.getRankListMaxSize() : 100);
		}
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0) {
			return Collections.emptyList();
		}
		String raw = session.hGet(REDIS_SERVER_RANK_KEY + termId, tarServerId);
		if (HawkOSOperator.isEmptyString(raw)) {
			return Collections.emptyList();
		}
		List<RankInfo> result = new ArrayList<>();
		try {
			JSONArray arr = JSONArray.parseArray(raw);
			if (arr != null) {
				for (int i = 0; i < arr.size(); i++) {
					JSONObject obj = arr.getJSONObject(i);
					RankInfo.Builder rb = RankInfo.newBuilder();
					rb.setRankType(RankType.PLAYER_NOARMY_POWER_RANK);
					rb.setId(obj.getString("id") == null ? "" : obj.getString("id"));
					rb.setPlayerName(obj.getString("playerName") == null ? "" : obj.getString("playerName"));
					rb.setRank(obj.getIntValue("rank"));
					rb.setRankInfoValue(obj.getLongValue("rankInfoValue"));
					rb.setIcon(obj.getIntValue("icon"));
					rb.setPfIcon(obj.getString("pfIcon") == null ? "" : obj.getString("pfIcon"));
					rb.setGuildTag(obj.getString("guildTag") == null ? "" : obj.getString("guildTag"));
					rb.setAllianceName(obj.getString("allianceName") == null ? "" : obj.getString("allianceName"));
					result.add(rb.build());
				}
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
		return result;
	}

	// ==================== Redis 存取与分布式锁 ====================

	private HawkRedisSession getGlobalRedis() {
		try {
			return ActivityGlobalRedis.getInstance().getRedisSession();
		} catch (Exception e) {
			return null;
		}
	}

	public <T> T executeWithServerLock(int termId, String serverId, int ttlSeconds, Supplier<T> action) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null) {
			return action.get();
		}
		String lockKey = REDIS_SERVER_LOCK_KEY + termId + ":" + serverId;
		String token = UUID.randomUUID().toString();
		boolean acquired = false;
		for (int attempt = 0; attempt < 5; attempt++) {
			if (session.setNx(lockKey, token)) {
				session.expire(lockKey, Math.max(5, ttlSeconds));
				acquired = true;
				break;
			}
			try {
				Thread.sleep(15L);
			} catch (InterruptedException ie) {
				Thread.currentThread().interrupt();
				break;
			}
		}
		if (!acquired) {
			logger.warn("season immgration acquire lock failed, termId:{}, serverId:{}", termId, serverId);
			return null;
		}
		try {
			return action.get();
		} finally {
			try {
				String current = session.getString(lockKey);
				if (token.equals(current)) {
					session.del(lockKey);
				}
			} catch (Exception e) {
				HawkException.catchException(e);
			}
		}
	}

	public SeasonImmgrationServerData getOrInitServerData(int termId, String serverId) {
		SeasonImmgrationServerData data = loadServerData(termId, serverId);
		if (data != null) {
			return data;
		}
		SeasonImmgrationServerCfg cfg = HawkConfigManager.getInstance()
				.getConfigByKey(SeasonImmgrationServerCfg.class, serverId);
		if (cfg != null) {
			return buildDefaultServerData(cfg);
		}
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		if (kvCfg != null && !kvCfg.isRequireServerWhitelist()) {
			return buildFallbackServerData(serverId);
		}
		return null;
	}

	public SeasonImmgrationServerData loadServerData(int termId, String serverId) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(serverId)) {
			return null;
		}
		String raw = session.hGet(REDIS_SERVER_DATA_KEY + termId, serverId);
		return SeasonImmgrationServerData.parseFrom(raw);
	}

	public Map<String, SeasonImmgrationServerData> loadAllServerData(int termId) {
		Map<String, SeasonImmgrationServerData> result = new HashMap<>();
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0) {
			return result;
		}
		Map<String, String> all = session.hGetAll(REDIS_SERVER_DATA_KEY + termId);
		if (all != null) {
			for (Map.Entry<String, String> entry : all.entrySet()) {
				SeasonImmgrationServerData parsed = SeasonImmgrationServerData.parseFrom(entry.getValue());
				if (parsed != null) {
					result.put(entry.getKey(), parsed);
				}
			}
		}
		return result;
	}

	public void saveServerData(int termId, SeasonImmgrationServerData data) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || data == null || HawkOSOperator.isEmptyString(data.getServerId())) {
			return;
		}
		session.hSet(REDIS_SERVER_DATA_KEY + termId, data.getServerId(), data.serialize(), DATA_EXPIRE_SECONDS);
	}

	private SeasonImmgrationServerData buildDefaultServerData(SeasonImmgrationServerCfg cfg) {
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		SeasonImmgrationServerData data = new SeasonImmgrationServerData();
		data.setServerId(cfg.getServerId());
		data.setServerStrength(0L);
		data.setServerStrengthMax(cfg.getServerPowerCap());
		data.setImmgrationStrengthLimit(kvCfg != null ? kvCfg.getDefaultStrengthLimit() : 0L);
		data.setImmgrationValue(cfg.getServerPowerCap());
		data.setImmgrationCntLimit(cfg.getImmigrationJoinCnt());
		data.setImmgrationCnt(0);
		data.setUpdateTime(HawkTime.getMillisecond());
		return data;
	}

	private SeasonImmgrationServerData buildFallbackServerData(String serverId) {
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		SeasonImmgrationServerData data = new SeasonImmgrationServerData();
		data.setServerId(serverId);
		data.setServerStrength(0L);
		data.setServerStrengthMax(72500000L);
		data.setImmgrationStrengthLimit(kvCfg != null ? kvCfg.getDefaultStrengthLimit() : 0L);
		data.setImmgrationValue(72500000L);
		data.setImmgrationCntLimit(35);
		data.setImmgrationCnt(0);
		data.setUpdateTime(HawkTime.getMillisecond());
		return data;
	}

	private void cleanupExpiredReserveTickets(int termId, String serverId) {
		executeWithServerLock(termId, serverId, 10, () -> {
			cleanupExpiredReserveTicketsInternal(termId, serverId);
			return true;
		});
	}

	private void cleanupExpiredReserveTicketsInternal(int termId, String serverId) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(serverId)) {
			return;
		}
		String ticketKey = REDIS_RESERVE_TICKET_KEY + termId + ":" + serverId;
		Map<String, String> tickets = session.hGetAll(ticketKey);
		if (tickets == null || tickets.isEmpty()) {
			return;
		}
		long now = HawkTime.getMillisecond();
		int expiredCnt = 0;
		long expiredStrength = 0L;
		List<String> expiredFields = new ArrayList<>();
		for (Map.Entry<String, String> entry : tickets.entrySet()) {
			JSONObject obj = JSONObject.parseObject(entry.getValue());
			if (obj == null || obj.getLongValue("expireAt") <= now) {
				expiredCnt++;
				expiredStrength += obj != null ? Math.max(0L, obj.getLongValue("strength")) : 0L;
				expiredFields.add(entry.getKey());
			}
		}
		if (expiredFields.isEmpty()) {
			return;
		}
		for (String field : expiredFields) {
			session.hDel(ticketKey, field);
		}
		SeasonImmgrationServerData data = loadServerData(termId, serverId);
		if (data != null) {
			data.setReservedCnt(Math.max(0, data.getReservedCnt() - expiredCnt));
			data.setReservedStrength(Math.max(0L, data.getReservedStrength() - expiredStrength));
			data.setUpdateTime(now);
			saveServerData(termId, data);
		}
		logger.warn("season immgration cleaned {} expired reserve tickets on server {}, releasedStrength={}",
				expiredCnt, serverId, expiredStrength);
	}

	public List<SeasonImmgrationApplyEntry> getTargetServerApplyList(int termId, String targetServerId) {
		List<SeasonImmgrationApplyEntry> list = new ArrayList<>();
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(targetServerId)) {
			return list;
		}
		Map<String, String> map = session.hGetAll(REDIS_MEMBER_APPS_KEY + termId + ":" + targetServerId);
		if (map != null) {
			for (String raw : map.values()) {
				SeasonImmgrationApplyEntry entry = SeasonImmgrationApplyEntry.parseFrom(raw);
				if (entry != null) {
					list.add(entry);
				}
			}
		}
		list.sort(Comparator.comparingLong(SeasonImmgrationApplyEntry::getApplyTime));
		return list;
	}

	private SeasonImmgrationApplyEntry getTargetServerApplyEntry(int termId, String targetServerId, String applicantPlayerId) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null) {
			return null;
		}
		String raw = session.hGet(REDIS_MEMBER_APPS_KEY + termId + ":" + targetServerId, applicantPlayerId);
		return SeasonImmgrationApplyEntry.parseFrom(raw);
	}

	private void saveTargetServerApplyEntry(int termId, String targetServerId, SeasonImmgrationApplyEntry entry) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null) {
			return;
		}
		session.hSet(REDIS_MEMBER_APPS_KEY + termId + ":" + targetServerId, entry.getPlayerId(), entry.serialize(), DATA_EXPIRE_SECONDS);
	}

	public void removeTargetServerApplyEntry(int termId, String targetServerId, String applicantPlayerId) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null) {
			return;
		}
		session.hDel(REDIS_MEMBER_APPS_KEY + termId + ":" + targetServerId, applicantPlayerId);
	}

	private void recordApplyDealResult(int termId, String applicantPlayerId, String targetServerId, int dealType) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null) {
			return;
		}
		session.hSet(REDIS_APPLY_RESULT_KEY + termId + ":" + applicantPlayerId,
				targetServerId, String.valueOf(dealType), DATA_EXPIRE_SECONDS);
	}

	public void appendServerRecord(int termId, String serverId, SeasonImmgrationRecord record) {
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(serverId) || record == null) {
			return;
		}
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int maxCnt = kvCfg != null ? kvCfg.getRecordMaxCount() : 200;
		String key = REDIS_SERVER_RECORDS_KEY + termId + ":" + serverId;
		session.lPush(key, DATA_EXPIRE_SECONDS, record.serialize());
		session.lTrim(key, 0, Math.max(10, maxCnt) - 1);
	}

	public List<SeasonImmgrationRecord> loadServerRecords(int termId, String serverId) {
		List<SeasonImmgrationRecord> records = new ArrayList<>();
		HawkRedisSession session = getGlobalRedis();
		if (session == null || termId <= 0 || HawkOSOperator.isEmptyString(serverId)) {
			return records;
		}
		SeasonImmgrationKVCfg kvCfg = getKVCfg();
		int maxCnt = kvCfg != null ? kvCfg.getRecordMaxCount() : 200;
		String key = REDIS_SERVER_RECORDS_KEY + termId + ":" + serverId;
		List<String> rawList = session.lRange(key, 0, maxCnt - 1, DATA_EXPIRE_SECONDS);
		if (rawList != null) {
			for (String raw : rawList) {
				SeasonImmgrationRecord rec = SeasonImmgrationRecord.parseFrom(raw);
				if (rec != null) {
					records.add(rec);
				}
			}
		}
		return records;
	}

	private Set<String> getPlayerExistingAccountServers(String playerId) {
		Set<String> servers = new HashSet<>();
		if (getDataGeter() == null) {
			return servers;
		}
		try {
			String openId = getDataGeter().getOpenId(playerId);
			if (HawkOSOperator.isEmptyString(openId)) {
				return servers;
			}
			List<ActivityAccountRoleInfo> roleList = ActivityGlobalRedis.getInstance().getActivityAccountRoleList(openId);
			if (roleList != null) {
				for (ActivityAccountRoleInfo role : roleList) {
					if (role != null && !HawkOSOperator.isEmptyString(role.getServerId())) {
						servers.add(role.getServerId());
						String mainSrv = getDataGeter().getMainServer(role.getServerId());
						if (!HawkOSOperator.isEmptyString(mainSrv)) {
							servers.add(mainSrv);
						}
					}
				}
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
		return servers;
	}

	// ==================== GM 辅助方法 ====================

	public boolean gmSetServerLeader(int termId, String serverId, String leaderId, String leaderName) {
		Boolean ok = executeWithServerLock(termId, serverId, 15, () -> {
			SeasonImmgrationServerData data = getOrInitServerData(termId, serverId);
			if (data == null) {
				return false;
			}
			data.setLeaderId(leaderId);
			data.setLeaderName(leaderName);
			data.setLeaderLocked(true);
			data.setUpdateTime(HawkTime.getMillisecond());
			saveServerData(termId, data);
			return true;
		});
		return Boolean.TRUE.equals(ok);
	}

	public void gmResetPlayerApplyState(int termId, String playerId, String tarServerId, int targetState, boolean clearImmgrated) {
		if (clearImmgrated) {
			unmarkPlayerImmgratedOnRollback(termId, playerId);
		}
		Optional<SeasonImmgrationEntity> opEntity = getSeasonEntity(playerId, true);
		if (!opEntity.isPresent()) {
			return;
		}
		SeasonImmgrationEntity entity = opEntity.get();
		if (HawkOSOperator.isEmptyString(tarServerId)) {
			for (String sid : new ArrayList<>(entity.getApplyStateMap().keySet())) {
				removeTargetServerApplyEntry(termId, sid, playerId);
			}
			entity.clearApplyStates();
		} else if (targetState < 0) {
			removeTargetServerApplyEntry(termId, tarServerId, playerId);
			entity.removeApplyState(tarServerId);
		} else {
			entity.putApplyState(tarServerId, targetState);
		}
		if (getDataGeter() != null && getDataGeter().isOnlinePlayer(playerId)) {
			sendMainInfo(playerId);
		}
	}
}
