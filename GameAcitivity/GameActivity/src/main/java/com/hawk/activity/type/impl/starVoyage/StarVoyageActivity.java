package com.hawk.activity.type.impl.starVoyage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkException;
import org.hawk.os.HawkRand;
import org.hawk.os.HawkTime;
import org.hawk.result.Result;

import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.AchieveItemCreateEvent;
import com.hawk.activity.event.impl.CommonActivityLoginEvent;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.starVoyage.cfg.StarVoyageAchieveCfg;
import com.hawk.activity.type.impl.starVoyage.cfg.StarVoyageCostCfg;
import com.hawk.activity.type.impl.starVoyage.cfg.StarVoyageKVCfg;
import com.hawk.activity.type.impl.starVoyage.cfg.StarVoyagePoolCfg;
import com.hawk.activity.type.impl.starVoyage.entity.StarVoyageEntity;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.Activity.StarVoyageDrawResp;
import com.hawk.game.protocol.Activity.StarVoyageInfoResp;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.game.protocol.Reward.RewardOrginType;
import com.hawk.game.protocol.Status;
import com.hawk.gamelib.GameConst;
import com.hawk.log.Action;

/**
 * 活动 408（星轨溯源 — 凤凰战机 1003 核心获取活动）
 *
 * <p>核心规则（100% 对齐客户端 ab:19 activity_408.txt）：
 * <ul>
 *   <li>9 格不放回加权抽取（权重 4000~10，总权重 10000）</li>
 *   <li>每档消耗对应数量的金条 + 星轨探针（24201000），原子扣除校验</li>
 *   <li>抽中溯源目标（jackpot=1，即 id=9 凤凰战机碎片）时直接获得当轮剩余全部奖励并开启新一轮（finishCnt+1）</li>
 *   <li>普通抽满全轮所有奖励时同样清空 drawItems 并递增 finishCnt+1</li>
 *   <li>提供事务快照回滚、实体级并发锁与冷却防刷、完整审计日志</li>
 * </ul>
 */
public class StarVoyageActivity extends ActivityBase implements AchieveProvider {

	/** 消耗校验失败时由 consumeItems 内部已下发具体错误码，返回负数哨兵避免重复下发且保持 Result.isFail()==true */
	public static final int STATUS_CONSUME_ALREADY_HANDLED = -1;

	public StarVoyageActivity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	@Override
	public ActivityType getActivityType() {
		return ActivityType.getType(Activity.ActivityType.STAR_VOYAGE_408_VALUE);
	}

	@Override
	public int providerActivityId() {
		return Activity.ActivityType.STAR_VOYAGE_408_VALUE;
	}

	@Override
	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		StarVoyageActivity activity = new StarVoyageActivity(config.getActivityId(), activityEntity);
		AchieveContext.registeProvider(activity);
		return activity;
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		List<StarVoyageEntity> queryList = HawkDBManager.getInstance()
				.query("from StarVoyageEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
		if (queryList != null && !queryList.isEmpty()) {
			return queryList.get(0);
		}
		return null;
	}

	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		return new StarVoyageEntity(playerId, termId);
	}

	@Override
	public void onOpen() {
		Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
		for (String playerId : onlinePlayerIds) {
			if (!isOpening(playerId)) {
				continue;
			}
			callBack(playerId, GameConst.MsgId.SYNC_ACTIVITY_DATA_INFO, () -> {
				ensurePlayerInitAndDailyReset(playerId);
				syncActivityDataInfo(playerId);
			});
		}
	}

	@Override
	public void onPlayerLogin(String playerId) {
		if (!isOpening(playerId)) {
			return;
		}
		ensurePlayerInitAndDailyReset(playerId);
		syncActivityDataInfo(playerId);
	}

	@Subscribe
	public void onEvent(ContinueLoginEvent event) {
		String playerId = event.getPlayerId();
		if (!isOpening(playerId)) {
			return;
		}
		ensurePlayerInitAndDailyReset(playerId);
		syncActivityDataInfo(playerId);
	}

	@Override
	public void onPlayerMigrate(String playerId) {
		// 迁移保留期次实体数据，不做清理
	}

	@Override
	public void onImmigrateInPlayer(String playerId) {
		if (isOpening(playerId)) {
			syncActivityDataInfo(playerId);
		}
	}

	@Override
	public void syncActivityDataInfo(String playerId) {
		if (!isOpening(playerId)) {
			return;
		}
		Optional<StarVoyageEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		syncActivityInfo(playerId, opEntity.get());
	}

	public void syncActivityInfo(String playerId, StarVoyageEntity entity) {
		StarVoyageInfoResp.Builder builder = StarVoyageInfoResp.newBuilder();
		builder.addAllDrawItems(entity.getDrawItemList());
		builder.setFinishCnt(entity.getFinishCnt());
		pushToPlayer(playerId, HP.code2.STAR_VOYAGE_INFO_RESP_VALUE, builder);
	}

	/**
	 * 执行一次不放回加权溯源抽取
	 *
	 * @param playerId     玩家ID
	 * @param protocolType 请求协议号（STAR_VOYAGE_DRAW_REQ_VALUE）
	 * @return 成功返回抽中的奖池ID；失败返回错误码（0 表示 consumeItems 已下发具体道具/金条不足错误码）
	 */
	public Result<Integer> onDraw(String playerId, int protocolType) {
		if (!isOpening(playerId)) {
			return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
		}
		StarVoyageKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(StarVoyageKVCfg.class);
		if (kvCfg == null) {
			HawkLog.errPrintln("StarVoyageActivity kv config missing, playerId: {}", playerId);
			return Result.fail(Status.SysError.CONFIG_ERROR_VALUE);
		}
		if (!kvCfg.isCrossOpen() && getDataGeter().isCrossPlayer(playerId)) {
			return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
		}
		Optional<StarVoyageEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Result.fail(Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE);
		}
		StarVoyageEntity entity = opEntity.get();
		synchronized (entity) {
			long now = HawkTime.getMillisecond();
			int cooldownMs = kvCfg.getDrawCooldownMs();
			if (cooldownMs > 0 && entity.getLastDrawTime() > 0 && (now - entity.getLastDrawTime()) < cooldownMs) {
				HawkLog.logPrintln("StarVoyageActivity draw rate limited, playerId: {}, deltaMs: {}", playerId, now - entity.getLastDrawTime());
				return Result.fail(Status.SysError.PARAMS_INVALID_VALUE);
			}
			if (kvCfg.getDrawLimit() > 0 && entity.getFinishCnt() >= kvCfg.getDrawLimit()) {
				HawkLog.logPrintln("StarVoyageActivity draw limit reached, playerId: {}, finishCnt: {}, limit: {}",
						playerId, entity.getFinishCnt(), kvCfg.getDrawLimit());
				return Result.fail(Status.Error.ACTIVITY_CAN_NOT_TAKE_REWARD_VALUE);
			}

			List<StarVoyagePoolCfg> allPool = loadSortedPoolConfigs();
			if (allPool.isEmpty()) {
				HawkLog.errPrintln("StarVoyageActivity pool config empty, playerId: {}", playerId);
				return Result.fail(Status.SysError.CONFIG_ERROR_VALUE);
			}

			List<StarVoyagePoolCfg> remainingPool = collectRemainingPool(allPool, entity.getDrawItemList());
			if (remainingPool.isEmpty()) {
				HawkLog.errPrintln("StarVoyageActivity remaining pool empty, playerId: {}, drawItems: {}", playerId, entity.getDrawItemList());
				return Result.fail(Status.SysError.DATA_ERROR_VALUE);
			}
			int totalRemainingWeight = sumWeight(remainingPool);
			if (totalRemainingWeight <= 0) {
				HawkLog.errPrintln("StarVoyageActivity remaining weight invalid, playerId: {}, weight: {}", playerId, totalRemainingWeight);
				return Result.fail(Status.SysError.CONFIG_ERROR_VALUE);
			}

			int drawStep = entity.getCurrentRoundDrawCount() + 1;
			StarVoyageCostCfg costCfg = HawkConfigManager.getInstance().getConfigByKey(StarVoyageCostCfg.class, drawStep);
			if (costCfg == null) {
				HawkLog.errPrintln("StarVoyageActivity cost config missing, playerId: {}, step: {}", playerId, drawStep);
				return Result.fail(Status.SysError.CONFIG_ERROR_VALUE);
			}
			List<RewardItem.Builder> costItems = costCfg.getCombinedCostList();
			if (costItems.isEmpty()) {
				HawkLog.errPrintln("StarVoyageActivity cost items empty, playerId: {}, step: {}", playerId, drawStep);
				return Result.fail(Status.SysError.CONFIG_ERROR_VALUE);
			}

			// 1. 原子扣费（同时校验并扣除金条 + 星轨探针 24201000）
			boolean consumed = getDataGeter().consumeItems(playerId, costItems, protocolType, Action.ACTIVITY_REWARD_LOTTERY_DRAW);
			if (!consumed) {
				return Result.fail(STATUS_CONSUME_ALREADY_HANDLED);
			}

			// 2. 保存实体快照，后续任意异常自动回滚实体状态并退还已扣除资产
			StarVoyageEntity.DrawSnapshot snapshot = entity.captureDrawSnapshot();
			try {
				StarVoyagePoolCfg picked = HawkRand.randomWeightObject(remainingPool);
				if (picked == null) {
					throw new IllegalStateException("randomWeightObject returned null for non-empty remainingPool");
				}

				DrawOutcome outcome = computeDrawOutcome(
						allPool.size(),
						remainingPool,
						entity.getCurrentRoundDrawCount(),
						picked,
						kvCfg.isJackpotGrantRemaining());

				if (outcome.isRoundCompleted()) {
					entity.clearDrawItems();
					entity.setFinishCnt(entity.getFinishCnt() + 1);
				} else {
					entity.addDrawItem(picked.getId());
				}
				entity.setTotalDrawCnt(entity.getTotalDrawCnt() + 1);
				entity.setLastDrawTime(now);
				entity.notifyUpdate();

				// 3. 发放本次应得全部奖励
				getDataGeter().takeReward(
						playerId,
						outcome.getGrantedRewards(),
						1,
						Action.ACTIVITY_REWARD_LOTTERY_DRAW,
						kvCfg.isRewardPopup(),
						RewardOrginType.ACTIVITY_REWARD);

				// 4. 推送抽取结果与最新盘面状态
				StarVoyageDrawResp.Builder drawResp = StarVoyageDrawResp.newBuilder();
				drawResp.setDrawId(picked.getId());
				pushToPlayer(playerId, HP.code2.STAR_VOYAGE_DRAW_RESP_VALUE, drawResp);
				syncActivityInfo(playerId, entity);

				// 5. 审计日志
				HawkLog.logPrintln(
						"StarVoyageActivity draw audit, playerId: {}, termId: {}, step: {}, drawId: {}, jackpot: {}, roundCompleted: {}, finishCnt: {}, totalDrawCnt: {}, goldCost: {}, ticketCost: {}, grantedPoolIds: {}",
						playerId, entity.getTermId(), drawStep, picked.getId(), outcome.isHitJackpot(),
						outcome.isRoundCompleted(), entity.getFinishCnt(), entity.getTotalDrawCnt(),
						costCfg.getDrawGoldCost(), costCfg.getDrawTicketCost(), outcome.getGrantedPoolIds());
				super.logger.info(
						"StarVoyageActivity draw success playerId={} termId={} step={} drawId={} jackpot={} roundCompleted={} finishCnt={} totalDrawCnt={} grantedPoolIds={}",
						playerId, entity.getTermId(), drawStep, picked.getId(), outcome.isHitJackpot(),
						outcome.isRoundCompleted(), entity.getFinishCnt(), entity.getTotalDrawCnt(),
						outcome.getGrantedPoolIds());

				return Result.success(picked.getId());
			} catch (Throwable t) {
				entity.restoreDrawSnapshot(snapshot);
				entity.notifyUpdate();
				try {
					List<RewardItem.Builder> refundItems = costCfg.getCombinedCostList();
					getDataGeter().takeReward(
							playerId,
							refundItems,
							1,
							Action.ACTIVITY_REWARD_LOTTERY_DRAW,
							false,
							RewardOrginType.ACTIVITY_REWARD);
				} catch (Throwable refundEx) {
					HawkLog.errPrintln("StarVoyageActivity refund failed during rollback, playerId: {}, step: {}", playerId, drawStep);
					HawkException.catchException(refundEx);
				}
				HawkLog.errPrintln(
						"StarVoyageActivity draw rollback, playerId: {}, termId: {}, step: {}, refundedGold: {}, refundedTicket: {}",
						playerId, entity.getTermId(), drawStep, costCfg.getDrawGoldCost(), costCfg.getDrawTicketCost());
				HawkException.catchException(t);
				return Result.fail(Status.SysError.DATA_ERROR_VALUE);
			}
		}
	}

	/**
	 * 纯函数：根据已抽列表过滤剩余未抽奖池项
	 */
	public static List<StarVoyagePoolCfg> collectRemainingPool(List<StarVoyagePoolCfg> allPool, Collection<Integer> drawnIds) {
		List<StarVoyagePoolCfg> remaining = new ArrayList<>();
		for (StarVoyagePoolCfg cfg : allPool) {
			if (cfg != null && (drawnIds == null || !drawnIds.contains(cfg.getId()))) {
				remaining.add(cfg);
			}
		}
		return remaining;
	}

	/**
	 * 纯函数：计算剩余奖池总权重
	 */
	public static int sumWeight(List<StarVoyagePoolCfg> pool) {
		int total = 0;
		for (StarVoyagePoolCfg cfg : pool) {
			if (cfg != null && cfg.getWeight() > 0) {
				total += cfg.getWeight();
			}
		}
		return total;
	}

	/**
	 * 纯函数：按权重与确定性掷点 [0, totalWeight) 选出不放回目标（供测试与核验）
	 */
	public static StarVoyagePoolCfg pickByWeightRoll(List<StarVoyagePoolCfg> remainingPool, int roll) {
		if (remainingPool == null || remainingPool.isEmpty()) {
			return null;
		}
		int total = sumWeight(remainingPool);
		if (total <= 0) {
			return null;
		}
		int normalized = Math.floorMod(roll, total);
		int acc = 0;
		for (StarVoyagePoolCfg cfg : remainingPool) {
			acc += cfg.getWeight();
			if (normalized < acc) {
				return cfg;
			}
		}
		return remainingPool.get(remainingPool.size() - 1);
	}

	/**
	 * 纯函数：计算单次抽中后的奖励集合与轮次结算状态
	 */
	public static DrawOutcome computeDrawOutcome(
			int totalPoolSize,
			List<StarVoyagePoolCfg> remainingPool,
			int alreadyDrawnCount,
			StarVoyagePoolCfg picked,
			boolean jackpotGrantRemaining) {
		List<RewardItem.Builder> grantedRewards = new ArrayList<>(picked.getRewardList());
		List<Integer> grantedPoolIds = new ArrayList<>();
		grantedPoolIds.add(picked.getId());

		boolean hitJackpot = picked.isJackpot();
		boolean allDrawn = (alreadyDrawnCount + 1) >= totalPoolSize;
		boolean roundCompleted = hitJackpot || allDrawn;

		if (hitJackpot && jackpotGrantRemaining) {
			for (StarVoyagePoolCfg rem : remainingPool) {
				if (rem.getId() != picked.getId()) {
					grantedRewards.addAll(rem.getRewardList());
					grantedPoolIds.add(rem.getId());
				}
			}
		}
		return new DrawOutcome(picked.getId(), hitJackpot, roundCompleted, grantedPoolIds, grantedRewards);
	}

	/**
	 * 单次抽取计算结果值对象
	 */
	public static class DrawOutcome {
		private final int drawId;
		private final boolean hitJackpot;
		private final boolean roundCompleted;
		private final List<Integer> grantedPoolIds;
		private final List<RewardItem.Builder> grantedRewards;

		public DrawOutcome(
				int drawId,
				boolean hitJackpot,
				boolean roundCompleted,
				List<Integer> grantedPoolIds,
				List<RewardItem.Builder> grantedRewards) {
			this.drawId = drawId;
			this.hitJackpot = hitJackpot;
			this.roundCompleted = roundCompleted;
			this.grantedPoolIds = grantedPoolIds;
			this.grantedRewards = grantedRewards;
		}

		public int getDrawId() {
			return drawId;
		}

		public boolean isHitJackpot() {
			return hitJackpot;
		}

		public boolean isRoundCompleted() {
			return roundCompleted;
		}

		public List<Integer> getGrantedPoolIds() {
			return grantedPoolIds;
		}

		public List<RewardItem.Builder> getGrantedRewards() {
			return grantedRewards;
		}
	}

	private List<StarVoyagePoolCfg> loadSortedPoolConfigs() {
		ConfigIterator<StarVoyagePoolCfg> it = HawkConfigManager.getInstance().getConfigIterator(StarVoyagePoolCfg.class);
		List<StarVoyagePoolCfg> list = new ArrayList<>();
		if (it != null) {
			while (it.hasNext()) {
				list.add(it.next());
			}
		}
		list.sort(Comparator.comparingInt(StarVoyagePoolCfg::getId));
		return list;
	}

	private void ensurePlayerInitAndDailyReset(String playerId) {
		StarVoyageKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(StarVoyageKVCfg.class);
		if (kvCfg != null && !kvCfg.isAchieveEnabled()) {
			return;
		}
		Optional<StarVoyageEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		StarVoyageEntity entity = opEntity.get();
		long now = HawkTime.getMillisecond();
		boolean changed = false;
		if (entity.getItemList().isEmpty()) {
			initAchieveInfo(entity);
			entity.setDayTime(now);
			changed = true;
		} else if (!HawkTime.isSameDay(entity.getDayTime(), now)) {
			refreshDailyAchieves(entity);
			entity.setDayTime(now);
			changed = true;
		}
		if (changed) {
			entity.notifyUpdate();
		}
		ActivityManager.getInstance().postEvent(
				new CommonActivityLoginEvent(playerId, Activity.ActivityType.STAR_VOYAGE_408_VALUE), true);
	}

	private void initAchieveInfo(StarVoyageEntity entity) {
		ConfigIterator<StarVoyageAchieveCfg> it = HawkConfigManager.getInstance().getConfigIterator(StarVoyageAchieveCfg.class);
		if (it == null) {
			return;
		}
		List<AchieveItem> items = new CopyOnWriteArrayList<>();
		while (it.hasNext()) {
			StarVoyageAchieveCfg cfg = it.next();
			items.add(AchieveItem.valueOf(cfg.getAchieveId()));
		}
		entity.setItemList(items);
		ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), entity.getItemList()), true);
	}

	private void refreshDailyAchieves(StarVoyageEntity entity) {
		Map<Integer, AchieveItem> kept = new HashMap<>();
		for (AchieveItem item : entity.getItemList()) {
			StarVoyageAchieveCfg cfg = HawkConfigManager.getInstance().getConfigByKey(StarVoyageAchieveCfg.class, item.getAchieveId());
			if (cfg != null && cfg.getRefreshType() != 1) {
				kept.put(item.getAchieveId(), item);
			}
		}
		ConfigIterator<StarVoyageAchieveCfg> it = HawkConfigManager.getInstance().getConfigIterator(StarVoyageAchieveCfg.class);
		if (it == null) {
			return;
		}
		List<AchieveItem> nextItems = new CopyOnWriteArrayList<>();
		while (it.hasNext()) {
			StarVoyageAchieveCfg cfg = it.next();
			AchieveItem existing = kept.get(cfg.getAchieveId());
			if (existing != null) {
				nextItems.add(existing);
			} else {
				nextItems.add(AchieveItem.valueOf(cfg.getAchieveId()));
			}
		}
		entity.setItemList(nextItems);
		ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), entity.getItemList()), true);
	}

	// ==================== AchieveProvider ====================

	@Override
	public boolean isProviderActive(String playerId) {
		StarVoyageKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(StarVoyageKVCfg.class);
		if (kvCfg != null && !kvCfg.isAchieveEnabled()) {
			return false;
		}
		return isOpening(playerId);
	}

	@Override
	public boolean isProviderNeedSync(String playerId) {
		StarVoyageKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(StarVoyageKVCfg.class);
		if (kvCfg != null && !kvCfg.isAchieveEnabled()) {
			return false;
		}
		return !isHidden(playerId);
	}

	@Override
	public Optional<AchieveItems> getAchieveItems(String playerId) {
		Optional<StarVoyageEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Optional.empty();
		}
		StarVoyageEntity entity = opEntity.get();
		if (entity.getItemList().isEmpty()) {
			initAchieveInfo(entity);
		}
		return Optional.of(new AchieveItems(entity.getItemList(), entity));
	}

	@Override
	public AchieveConfig getAchieveCfg(int achieveId) {
		return HawkConfigManager.getInstance().getConfigByKey(StarVoyageAchieveCfg.class, achieveId);
	}

	@Override
	public Action takeRewardAction() {
		return Action.ACTIVITY_ACHIEVE_REWARD;
	}
}
