package com.hawk.activity.type.impl.coinFestival;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;
import org.hawk.redis.HawkRedisSession;
import org.hawk.result.Result;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.constant.ActivityConst;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.CoinFestivalConsumeEvent;
import com.hawk.activity.event.impl.CoinFestivalRechargeEvent;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.event.impl.PayGiftBuyEvent;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.redis.ActivityGlobalRedis;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.helper.AchievePushHelper;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalAchieveCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalKVCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalRankCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalServerMatchCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalShopCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalWarPassAuthorityCfg;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalWarPassLevelCfg;
import com.hawk.activity.type.impl.coinFestival.entity.CoinFestivalEntity;
import com.hawk.activity.type.impl.exchangeTip.IExchangeTip;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.Activity.AchieveState;
import com.hawk.game.protocol.CoinFestival.CoinFestivalBattlePassLevel;
import com.hawk.game.protocol.CoinFestival.CoinFestivalPageInfoResp;
import com.hawk.game.protocol.CoinFestival.CoinFestivalRankPlayer;
import com.hawk.game.protocol.CoinFestival.CoinFestivalRankResp;
import com.hawk.game.protocol.CoinFestival.CoinFestivalRankType;
import com.hawk.game.protocol.CoinFestival.CoinFestivalShopItem;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.MailConst.MailId;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.game.protocol.Reward.RewardOrginType;
import com.hawk.game.protocol.Status;
import com.hawk.gamelib.GameConst.MsgId;
import com.hawk.log.Action;

import redis.clients.jedis.Tuple;

/**
 * 活动409（币享周年）全栈实现：
 * 1. 红警币累充/累消任务（34档，接入 AchieveProvider）
 * 2. 军火战令（免费/付费20级，充值1红警币=1经验，手动领奖，付费解锁发收据邮件）
 * 3. 限时商城（12档商品，免费/道具与直购礼包；缺失的 awardId=4090001~4090012 安全留空不伪造掉落）
 * 4. 充值榜/消耗榜/总榜跨服分组排行（前3名积分门槛顺延上榜 + 活动结束自动分榜邮件结算）
 */
public class CoinFestivalActivity extends ActivityBase implements AchieveProvider, IExchangeTip<CoinFestivalShopCfg> {

	/** 红警币背包道具ID */
	public static final int RED_COIN_ITEM_ID = 100001;

	/** Redis 榜单与玩家快照保留时长（60天） */
	private static final int REDIS_TTL_SECONDS = (int) TimeUnit.DAYS.toSeconds(60);

	public CoinFestivalActivity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	@Override
	public ActivityType getActivityType() {
		return ActivityType.getType(Activity.ActivityType.COIN_FESTIVAL_409_VALUE);
	}

	@Override
	public int providerActivityId() {
		return Activity.ActivityType.COIN_FESTIVAL_409_VALUE;
	}

	@Override
	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		CoinFestivalActivity activity = new CoinFestivalActivity(config.getActivityId(), activityEntity);
		AchieveContext.registeProvider(activity);
		return activity;
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		List<CoinFestivalEntity> queryList = HawkDBManager.getInstance().query(
				"from CoinFestivalEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
		if (queryList != null && !queryList.isEmpty()) {
			return queryList.get(0);
		}
		return null;
	}

	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		return new CoinFestivalEntity(playerId, termId);
	}

	@Override
	public boolean isProviderActive(String playerId) {
		return isOpening(playerId);
	}

	@Override
	public boolean isProviderNeedSync(String playerId) {
		return !isHidden(playerId);
	}

	@Override
	public AchieveConfig getAchieveCfg(int achieveId) {
		return HawkConfigManager.getInstance().getConfigByKey(CoinFestivalAchieveCfg.class, achieveId);
	}

	@Override
	public Action takeRewardAction() {
		return Action.ACTIVITY_ACHIEVE_REWARD;
	}

	@Override
	public Optional<AchieveItems> getAchieveItems(String playerId) {
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Optional.empty();
		}
		CoinFestivalEntity entity = opEntity.get();
		ensureAchieveItemsInitialized(playerId, entity, false);
		return Optional.of(new AchieveItems(entity.getAchieveItemList(), entity));
	}

	@Override
	public void onOpen() {
		Collection<String> onlinePlayers = getDataGeter().getOnlinePlayers();
		int msgId = MsgId.SYNC_ACTIVITY_DATA_INFO * ActivityConst.MSGID_OFFSET + Activity.ActivityType.COIN_FESTIVAL_409_VALUE;
		for (String playerId : onlinePlayers) {
			if (!isOpening(playerId)) {
				continue;
			}
			callBack(playerId, msgId, () -> {
				Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
				if (opEntity.isPresent()) {
					ensureAchieveItemsInitialized(playerId, opEntity.get(), true);
					syncActivityInfo(playerId, opEntity.get());
				}
			});
		}
	}

	@Override
	public void onPlayerLogin(String playerId) {
		if (!isShow(playerId)) {
			return;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		CoinFestivalEntity entity = opEntity.get();
		ensureAchieveItemsInitialized(playerId, entity, false);
		syncActivityInfo(playerId, entity);
	}

	@Subscribe
	public void onEvent(ContinueLoginEvent event) {
		String playerId = event.getPlayerId();
		if (!isShow(playerId)) {
			return;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		CoinFestivalEntity entity = opEntity.get();
		ensureAchieveItemsInitialized(playerId, entity, false);
		syncActivityInfo(playerId, entity);
	}

	/**
	 * 确保 34 条累充/累消任务已初始化并与配置对齐（兼容新开期与旧存档热增配置）
	 */
	private void ensureAchieveItemsInitialized(String playerId, CoinFestivalEntity entity, boolean pushAdd) {
		List<AchieveItem> items = entity.getAchieveItemList();
		Set<Integer> existingIds = new HashSet<>();
		for (AchieveItem item : items) {
			existingIds.add(item.getAchieveId());
		}

		ConfigIterator<CoinFestivalAchieveCfg> iterator = HawkConfigManager.getInstance()
				.getConfigIterator(CoinFestivalAchieveCfg.class);
		if (iterator == null) {
			return;
		}

		List<AchieveItem> added = new ArrayList<>();
		while (iterator.hasNext()) {
			CoinFestivalAchieveCfg cfg = iterator.next();
			if (existingIds.contains(cfg.getAchieveId())) {
				continue;
			}
			AchieveItem item = AchieveItem.valueOf(cfg.getAchieveId());
			long currentVal = cfg.getTaskType() == CoinFestivalAchieveCfg.TYPE_RECHARGE
					? entity.getRechargeCoin()
					: entity.getConsumeCoin();
			int target = cfg.getTargetValue();
			int clamped = (int) Math.min(Integer.MAX_VALUE, Math.min(currentVal, target));
			item.setValue(0, clamped);
			if (currentVal >= target && target > 0) {
				item.setState(AchieveState.NOT_REWARD_VALUE);
			}
			items.add(item);
			added.add(item);
		}

		if (!added.isEmpty()) {
			entity.notifyUpdate();
			if (pushAdd) {
				AchievePushHelper.pushAchieveAdd(playerId, added);
			}
		}
	}

	/**
	 * 监听红警币充值到账事件：
	 * - 充值 1 红警币 -> rechargeScoreRate(2) 充值积分
	 * - 充值 1 红警币 -> baseTransRate(1) 战令经验
	 * - 推进累计充值红警币成就任务
	 * - 刷新充值排行榜 & 总排行榜
	 */
	@Subscribe
	public void onEvent(CoinFestivalRechargeEvent event) {
		if (event == null || event.getCoinAmount() <= 0) {
			return;
		}
		String playerId = event.getPlayerId();
		if (!isOpening(playerId)) {
			return;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		CoinFestivalEntity entity = opEntity.get();
		ensureAchieveItemsInitialized(playerId, entity, false);

		CoinFestivalKVCfg kvCfg = getKVCfg();
		int coinAmount = event.getCoinAmount();
		long addScore = (long) coinAmount * kvCfg.getRechargeScoreRate();
		long addExp = (long) coinAmount * kvCfg.getBaseTransRate();

		entity.setRechargeCoin(entity.getRechargeCoin() + coinAmount);
		entity.setRechargeScore(entity.getRechargeScore() + addScore);
		applyBattlePassExp(entity, addExp);
		entity.notifyUpdate();

		updateAchieveProgress(playerId, entity, CoinFestivalAchieveCfg.TYPE_RECHARGE, entity.getRechargeCoin());
		updatePlayerRankScores(playerId, entity);
		syncActivityInfo(playerId, entity);

		HawkLog.logPrintln(
				"CoinFestivalActivity recharge coin processed, playerId: {}, billno: {}, coin: {}, totalRechargeCoin: {}, rechargeScore: {}, passLevel: {}, passExp: {}",
				playerId, event.getBillno(), coinAmount, entity.getRechargeCoin(), entity.getRechargeScore(),
				entity.getPassLevel(), entity.getPassExp());
	}

	/**
	 * 监听红警币消耗事件：
	 * - 消耗 1 红警币 -> consumeScoreRate(1) 消耗积分
	 * - 推进累计消耗红警币成就任务
	 * - 刷新消耗排行榜 & 总排行榜
	 */
	@Subscribe
	public void onEvent(CoinFestivalConsumeEvent event) {
		if (event == null || event.getCoinAmount() <= 0) {
			return;
		}
		String playerId = event.getPlayerId();
		if (!isOpening(playerId)) {
			return;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		CoinFestivalEntity entity = opEntity.get();
		ensureAchieveItemsInitialized(playerId, entity, false);

		CoinFestivalKVCfg kvCfg = getKVCfg();
		int coinAmount = event.getCoinAmount();
		long addScore = (long) coinAmount * kvCfg.getConsumeScoreRate();

		entity.setConsumeCoin(entity.getConsumeCoin() + coinAmount);
		entity.setConsumeScore(entity.getConsumeScore() + addScore);
		entity.notifyUpdate();

		updateAchieveProgress(playerId, entity, CoinFestivalAchieveCfg.TYPE_CONSUME, entity.getConsumeCoin());
		updatePlayerRankScores(playerId, entity);
		syncActivityInfo(playerId, entity);

		HawkLog.logPrintln(
				"CoinFestivalActivity consume coin processed, playerId: {}, goodsId: {}, coin: {}, totalConsumeCoin: {}, consumeScore: {}",
				playerId, event.getGoodsId(), coinAmount, entity.getConsumeCoin(), entity.getConsumeScore());
	}

	/**
	 * 更新指定类型（累充/累消）成就任务进度并推送增量
	 */
	private void updateAchieveProgress(String playerId, CoinFestivalEntity entity, int taskType, long totalCoinValue) {
		List<AchieveItem> changed = new ArrayList<>();
		for (AchieveItem item : entity.getAchieveItemList()) {
			if (item.getState() == AchieveState.TOOK_VALUE) {
				continue;
			}
			CoinFestivalAchieveCfg cfg = HawkConfigManager.getInstance()
					.getConfigByKey(CoinFestivalAchieveCfg.class, item.getAchieveId());
			if (cfg == null || cfg.getTaskType() != taskType) {
				continue;
			}
			int target = cfg.getTargetValue();
			int newVal = (int) Math.min(Integer.MAX_VALUE, Math.min(totalCoinValue, target));
			int oldVal = item.getValue(0);
			int oldState = item.getState();
			if (newVal != oldVal) {
				item.setValue(0, newVal);
			}
			if (item.getState() == AchieveState.NOT_ACHIEVE_VALUE && totalCoinValue >= target && target > 0) {
				item.setState(AchieveState.NOT_REWARD_VALUE);
			}
			if (item.getValue(0) != oldVal || item.getState() != oldState) {
				changed.add(item);
			}
		}
		if (!changed.isEmpty()) {
			entity.notifyUpdate();
			AchievePushHelper.pushAchieveUpdate(playerId, changed);
		}
	}

	/**
	 * 监听直购礼包回调：
	 * 1. 付费战令解锁（act409_war_pass_authority: 4090001 / 4090101）
	 * 2. 限时商城直购礼包（act409_boost_goods: 4091001~4091011 / 4091101~4091111）
	 */
	@Subscribe
	public void onEvent(PayGiftBuyEvent event) {
		if (event == null || HawkOSOperator.isEmptyString(event.getGiftId())) {
			return;
		}
		String playerId = event.getPlayerId();
		String giftId = event.getGiftId();

		CoinFestivalWarPassAuthorityCfg authCfg = CoinFestivalWarPassAuthorityCfg.getByPayGiftId(giftId);
		if (authCfg != null) {
			unlockBattlePassByAuthority(playerId, authCfg);
			return;
		}

		CoinFestivalShopCfg shopCfg = CoinFestivalShopCfg.getByPayGiftId(giftId);
		if (shopCfg != null) {
			deliverShopDirectPayGift(playerId, shopCfg);
		}
	}

	/**
	 * 直购战令权限购买前校验（供 CoinFestivalPassGift 调用）
	 */
	public int buyPassCheck(String playerId, String payGiftId) {
		if (!isOpening(playerId)) {
			return Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE;
		}
		CoinFestivalWarPassAuthorityCfg authCfg = CoinFestivalWarPassAuthorityCfg.getByPayGiftId(payGiftId);
		if (authCfg == null) {
			return Status.SysError.CONFIG_ERROR_VALUE;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		if (opEntity.get().isAdvancedUnlocked()) {
			return Status.CoinFestivalError.COIN_FESTIVAL_BATTLE_PASS_UNLOCKED_VALUE;
		}
		return 0;
	}

	/**
	 * 直购限时商城礼包购买前校验（供 CoinFestivalShopGift 调用）
	 */
	public int buyShopPayGiftCheck(String playerId, String payGiftId) {
		if (!isOpening(playerId)) {
			return Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE;
		}
		CoinFestivalShopCfg shopCfg = CoinFestivalShopCfg.getByPayGiftId(payGiftId);
		if (shopCfg == null) {
			return Status.SysError.CONFIG_ERROR_VALUE;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		int bought = opEntity.get().getShopBuyCount(shopCfg.getId());
		if (shopCfg.getBuyLimit() > 0 && bought + 1 > shopCfg.getBuyLimit()) {
			return Status.CoinFestivalError.COIN_FESTIVAL_SHOP_BUY_LIMIT_VALUE;
		}
		return 0;
	}

	/**
	 * 幂等解锁付费战令
	 */
	public boolean unlockBattlePassByAuthority(String playerId, CoinFestivalWarPassAuthorityCfg authCfg) {
		if (!isOpening(playerId) || authCfg == null) {
			return false;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return false;
		}
		CoinFestivalEntity entity = opEntity.get();
		if (entity.isAdvancedUnlocked()) {
			HawkLog.logPrintln("CoinFestivalActivity battle pass already unlocked, playerId: {}, authorityId: {}",
					playerId, entity.getAuthorityId());
			return false;
		}

		entity.setAuthorityId(authCfg.getId());
		if (authCfg.getExp() > 0) {
			applyBattlePassExp(entity, authCfg.getExp());
		}
		entity.notifyUpdate();

		sendMailToPlayer(playerId, MailId.COIN_FESTIVAL_PASS_PURCHASE, null, null, null, Collections.emptyList(), true);
		syncActivityInfo(playerId, entity);
		HawkLog.logPrintln("CoinFestivalActivity unlock battle pass success, playerId: {}, authorityId: {}, passLevel: {}",
				playerId, authCfg.getId(), entity.getPassLevel());
		return true;
	}

	/**
	 * 限时商城直购商品发货回调（缺失的 awardId 不伪造掉落，仅记录告警与收据）
	 */
	private void deliverShopDirectPayGift(String playerId, CoinFestivalShopCfg shopCfg) {
		if (!isOpening(playerId) || shopCfg == null) {
			HawkLog.errPrintln("CoinFestivalActivity direct shop deliver ignored (not open), playerId: {}, cfgId: {}",
					playerId, shopCfg == null ? 0 : shopCfg.getId());
			return;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		CoinFestivalEntity entity = opEntity.get();
		entity.addShopBuyCount(shopCfg.getId(), 1);

		List<RewardItem.Builder> rewardItems = resolveShopRewards(shopCfg, 1);
		if (!rewardItems.isEmpty()) {
			getDataGeter().takeReward(playerId, rewardItems, 1, Action.BUY_GIFT, true, RewardOrginType.ACTIVITY_REWARD);
			sendMailToPlayer(playerId, MailId.COIN_FESTIVAL_PURCHASE, null, null, null, rewardItems, true);
		} else {
			HawkLog.errPrintln(
					"CoinFestivalActivity shop reward unconfigured (awardId={} missing in award.xml and reward empty), playerId: {}, cfgId: {}",
					shopCfg.getAwardId(), playerId, shopCfg.getId());
			sendMailToPlayer(playerId, MailId.COIN_FESTIVAL_PURCHASE, null, null, null, Collections.emptyList(), true);
		}
		syncActivityInfo(playerId, entity);
	}

	/**
	 * 64952 领取战令奖励：
	 * - level > 0：领取指定等级尚未领取的免费/（已解锁时）付费奖励
	 * - level <= 0：一键领取 1..passLevel 所有可领取奖励
	 */
	public int takeBattlePassReward(String playerId, int level) {
		if (!isOpening(playerId)) {
			return Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		CoinFestivalEntity entity = opEntity.get();
		List<RewardItem.Builder> rewardItems = new ArrayList<>();

		if (level <= 0) {
			for (int lv = 1; lv <= entity.getPassLevel(); lv++) {
				collectLevelRewards(entity, lv, rewardItems);
			}
			if (rewardItems.isEmpty()) {
				return Status.CoinFestivalError.COIN_FESTIVAL_REWARD_ALREADY_TAKEN_VALUE;
			}
		} else {
			CoinFestivalWarPassLevelCfg levelCfg = HawkConfigManager.getInstance()
					.getConfigByKey(CoinFestivalWarPassLevelCfg.class, level);
			if (levelCfg == null) {
				return Status.SysError.CONFIG_ERROR_VALUE;
			}
			if (entity.getPassLevel() < level) {
				return Status.CoinFestivalError.COIN_FESTIVAL_LEVEL_NOT_REACH_VALUE;
			}
			boolean normalTaken = entity.getRewardNormalLevelSet().contains(level);
			boolean advTaken = entity.getRewardAdvancedLevelSet().contains(level);
			if (normalTaken && !entity.isAdvancedUnlocked()) {
				return Status.CoinFestivalError.COIN_FESTIVAL_BATTLE_PASS_NOT_UNLOCK_VALUE;
			}
			if (normalTaken && advTaken) {
				return Status.CoinFestivalError.COIN_FESTIVAL_REWARD_ALREADY_TAKEN_VALUE;
			}
			collectLevelRewards(entity, level, rewardItems);
			if (rewardItems.isEmpty()) {
				return Status.CoinFestivalError.COIN_FESTIVAL_REWARD_ALREADY_TAKEN_VALUE;
			}
		}

		entity.notifyUpdate();
		getDataGeter().takeReward(playerId, rewardItems, 1, Action.ACTIVITY_ACHIEVE_REWARD, true, RewardOrginType.ACTIVITY_REWARD);
		syncActivityInfo(playerId, entity);
		return 0;
	}

	private void collectLevelRewards(CoinFestivalEntity entity, int level, List<RewardItem.Builder> outRewards) {
		CoinFestivalWarPassLevelCfg cfg = HawkConfigManager.getInstance()
				.getConfigByKey(CoinFestivalWarPassLevelCfg.class, level);
		if (cfg == null) {
			return;
		}
		if (!entity.getRewardNormalLevelSet().contains(level)) {
			List<RewardItem.Builder> normal = cfg.getNormalRewardList();
			if (!normal.isEmpty()) {
				outRewards.addAll(normal);
			}
			entity.getRewardNormalLevelSet().add(level);
		}
		if (entity.isAdvancedUnlocked() && !entity.getRewardAdvancedLevelSet().contains(level)) {
			List<RewardItem.Builder> adv = cfg.getAdvRewardList();
			if (!adv.isEmpty()) {
				outRewards.addAll(adv);
			}
			entity.getRewardAdvancedLevelSet().add(level);
		}
	}

	/**
	 * 64953 限时商城道具/免费商品购买
	 */
	public int buyShopItem(String playerId, int cfgId, int count) {
		if (!isOpening(playerId)) {
			return Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE;
		}
		if (count <= 0) {
			return Status.SysError.PARAMS_INVALID_VALUE;
		}
		CoinFestivalShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(CoinFestivalShopCfg.class, cfgId);
		if (shopCfg == null) {
			return Status.SysError.CONFIG_ERROR_VALUE;
		}
		if (shopCfg.isDirectPayGoods()) {
			return Status.SysError.PARAMS_INVALID_VALUE;
		}

		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		CoinFestivalEntity entity = opEntity.get();
		int bought = entity.getShopBuyCount(cfgId);
		if (shopCfg.getBuyLimit() > 0 && bought + count > shopCfg.getBuyLimit()) {
			return Status.CoinFestivalError.COIN_FESTIVAL_SHOP_BUY_LIMIT_VALUE;
		}

		// 安全前置校验：缺失 awardId 且未配 reward 时直接报错，既不扣道具也不伪造掉落
		List<RewardItem.Builder> rewards = resolveShopRewards(shopCfg, count);
		if (rewards.isEmpty()) {
			HawkLog.errPrintln("CoinFestivalActivity shop buy rejected: missing award config, playerId: {}, cfgId: {}, awardId: {}",
					playerId, cfgId, shopCfg.getAwardId());
			return Status.SysError.CONFIG_ERROR_VALUE;
		}

		List<RewardItem.Builder> consumeItems = new ArrayList<>();
		long redCoinSpent = 0L;
		for (RewardItem.Builder item : shopCfg.getNeedItemList()) {
			if (item.getItemCount() > 0) {
				consumeItems.add(item);
				if (item.getItemId() == RED_COIN_ITEM_ID) {
					redCoinSpent += item.getItemCount() * count;
				}
			}
		}

		if (!consumeItems.isEmpty()) {
			boolean ok = getDataGeter().cost(playerId, consumeItems, count, Action.BUY_GIFT, false);
			if (!ok) {
				return Status.Error.ITEM_NOT_ENOUGH_VALUE;
			}
		}

		entity.addShopBuyCount(cfgId, count);
		getDataGeter().takeReward(playerId, rewards, 1, Action.BUY_GIFT, true, RewardOrginType.ACTIVITY_REWARD);

		// 规则4：商店内消耗红警币同样计入消耗积分
		if (redCoinSpent > 0) {
			ActivityManager.getInstance().postEvent(
					new CoinFestivalConsumeEvent(playerId, (int) Math.min(Integer.MAX_VALUE, redCoinSpent), "shop_" + cfgId));
		}

		syncActivityInfo(playerId, entity);
		return 0;
	}

	/**
	 * 安全解析限时商城奖励：优先使用 coin_festival_shop.xml 的 reward，其次查询服务端 award.xml 的 awardId；
	 * 两者皆无时返回空列表（绝不伪造掉落）。
	 */
	private List<RewardItem.Builder> resolveShopRewards(CoinFestivalShopCfg shopCfg, int count) {
		List<RewardItem.Builder> singleList = shopCfg.getRewardItemList();
		if (singleList.isEmpty() && shopCfg.getAwardId() > 0 && getDataGeter() != null) {
			String awardStr = getDataGeter().getItemAward(shopCfg.getAwardId());
			if (!HawkOSOperator.isEmptyString(awardStr)) {
				singleList = RewardHelper.toRewardItemImmutableList(awardStr);
			}
		}
		if (singleList.isEmpty()) {
			return Collections.emptyList();
		}
		List<RewardItem.Builder> result = new ArrayList<>(singleList.size() * count);
		for (int i = 0; i < count; i++) {
			for (RewardItem.Builder item : singleList) {
				result.add(item.clone());
			}
		}
		return result;
	}

	/**
	 * 64954 请求排行榜 -> 推送 64955
	 */
	public int reqRankInfo(String playerId, CoinFestivalRankType rankType) {
		if (rankType == null) {
			return Status.SysError.PARAMS_INVALID_VALUE;
		}
		int termId = getActivityTermId(playerId);
		if (termId <= 0) {
			return Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE;
		}
		HawkRedisSession redis = getGlobalRedisSession();
		if (redis == null) {
			return Status.CoinFestivalError.COIN_FESTIVAL_RANK_NOT_READY_VALUE;
		}

		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		long myScore = 0L;
		if (opEntity.isPresent()) {
			myScore = getScoreByRankType(opEntity.get(), rankType);
		}

		List<RankedEntry> ranked = loadRankedEntries(termId, rankType);
		Map<String, JSONObject> playerInfos = loadPlayerInfoSnapshots(termId);

		int myRank = 0;
		CoinFestivalRankResp.Builder resp = CoinFestivalRankResp.newBuilder();
		resp.setRankType(rankType);
		for (RankedEntry entry : ranked) {
			if (entry.playerId.equals(playerId)) {
				myRank = entry.rank;
				myScore = Math.max(myScore, entry.score);
			}
			resp.addRankList(buildRankPlayerPB(entry, playerInfos.get(entry.playerId)));
		}
		resp.setMyScore(myScore);
		resp.setMyRank(myRank);

		pushToPlayer(playerId, HP.code2.COIN_FESTIVAL_RANK_RESP_VALUE, resp);
		return 0;
	}

	private CoinFestivalRankPlayer.Builder buildRankPlayerPB(RankedEntry entry, JSONObject info) {
		CoinFestivalRankPlayer.Builder builder = CoinFestivalRankPlayer.newBuilder();
		builder.setRank(entry.rank);
		builder.setPlayerId(entry.playerId);
		builder.setScore(entry.score);
		String name = info != null ? info.getString("playerName") : null;
		String guildName = info != null ? info.getString("guildName") : null;
		Integer icon = info != null ? info.getInteger("icon") : null;
		String pfIcon = info != null ? info.getString("pfIcon") : null;
		String serverId = info != null ? info.getString("serverId") : null;

		if (HawkOSOperator.isEmptyString(name) && getDataGeter() != null) {
			name = getDataGeter().getPlayerName(entry.playerId);
		}
		builder.setPlayerName(HawkOSOperator.isEmptyString(name) ? entry.playerId : name);
		if (!HawkOSOperator.isEmptyString(guildName)) {
			builder.setGuildName(guildName);
		}
		if (icon != null) {
			builder.setIcon(icon);
		}
		if (!HawkOSOperator.isEmptyString(pfIcon)) {
			builder.setPfIcon(pfIcon);
		}
		if (!HawkOSOperator.isEmptyString(serverId)) {
			builder.setServerId(serverId);
		}
		return builder;
	}

	/**
	 * 活动结束时分别结算充值榜、消耗榜、总榜（仅向本服归属玩家发放排名奖励邮件，Redis NX 防重复结算）
	 */
	@Override
	public void onEnd() {
		int termId = getActivityTermId();
		if (termId <= 0 && getActivityEntity() != null) {
			termId = getActivityEntity().getTermId();
		}
		if (termId <= 0) {
			return;
		}
		HawkRedisSession redis = getGlobalRedisSession();
		if (redis == null) {
			return;
		}

		String localServerId = getDataGeter().getServerId();
		String mainServerId = getDataGeter().getMainServer(localServerId);
		String groupKey = CoinFestivalServerMatchCfg.resolveGroupKey(localServerId, mainServerId);
		String settleLockKey = String.format("coin_festival:settled:%d:%s:%s", termId, groupKey, localServerId);
		if (!redis.setNx(settleLockKey, String.valueOf(HawkTime.getMillisecond()))) {
			HawkLog.logPrintln("CoinFestivalActivity rank settle already executed, key: {}", settleLockKey);
			return;
		}
		redis.expire(settleLockKey, REDIS_TTL_SECONDS);

		Map<String, JSONObject> snapshots = loadPlayerInfoSnapshots(termId);
		settleSingleBoard(termId, CoinFestivalRankType.COIN_FESTIVAL_RANK_RECHARGE, MailId.COIN_FESTIVAL_RANK_RECHARGE,
				localServerId, mainServerId, snapshots);
		settleSingleBoard(termId, CoinFestivalRankType.COIN_FESTIVAL_RANK_CONSUME, MailId.COIN_FESTIVAL_RANK_CONSUME,
				localServerId, mainServerId, snapshots);
		settleSingleBoard(termId, CoinFestivalRankType.COIN_FESTIVAL_RANK_TOTAL, MailId.COIN_FESTIVAL_RANK_TOTAL,
				localServerId, mainServerId, snapshots);
	}

	private void settleSingleBoard(int termId, CoinFestivalRankType rankType, MailId mailId,
			String localServerId, String mainServerId, Map<String, JSONObject> snapshots) {
		try {
			List<RankedEntry> ranked = loadRankedEntries(termId, rankType);
			for (RankedEntry entry : ranked) {
				JSONObject info = snapshots.get(entry.playerId);
				String ownerServer = info != null ? info.getString("serverId") : getDataGeter().getPlayerServerId(entry.playerId);
				if (!isLocalServerPlayer(ownerServer, localServerId, mainServerId)) {
					continue;
				}
				CoinFestivalRankCfg rewardCfg = CoinFestivalRankCfg.matchRankReward(rankType, entry.rank);
				if (rewardCfg == null || rewardCfg.getRewardList().isEmpty()) {
					continue;
				}
				Object[] content = new Object[] { entry.rank };
				sendMailToPlayer(entry.playerId, mailId, null, null, content, rewardCfg.getRewardList(), false);
				HawkLog.logPrintln("CoinFestivalActivity rank mail sent, termId: {}, board: {}, playerId: {}, rank: {}, score: {}",
						termId, rankType.name(), entry.playerId, entry.rank, entry.score);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private boolean isLocalServerPlayer(String playerServerId, String localServerId, String mainServerId) {
		if (HawkOSOperator.isEmptyString(playerServerId)) {
			return true;
		}
		if (playerServerId.equals(localServerId)) {
			return true;
		}
		if (!HawkOSOperator.isEmptyString(mainServerId) && playerServerId.equals(mainServerId)) {
			return true;
		}
		String playerMain = getDataGeter() != null ? getDataGeter().getMainServer(playerServerId) : "";
		return !HawkOSOperator.isEmptyString(playerMain)
				&& (playerMain.equals(localServerId) || playerMain.equals(mainServerId));
	}

	/**
	 * 更新三榜积分与玩家信息快照到跨服分组 Redis
	 */
	private void updatePlayerRankScores(String playerId, CoinFestivalEntity entity) {
		HawkRedisSession redis = getGlobalRedisSession();
		if (redis == null) {
			return;
		}
		int termId = entity.getTermId();
		if (entity.getRechargeScore() > 0) {
			String key = getRankRedisKey(termId, CoinFestivalRankType.COIN_FESTIVAL_RANK_RECHARGE);
			redis.zAdd(key, (double) entity.getRechargeScore(), playerId, REDIS_TTL_SECONDS);
		}
		if (entity.getConsumeScore() > 0) {
			String key = getRankRedisKey(termId, CoinFestivalRankType.COIN_FESTIVAL_RANK_CONSUME);
			redis.zAdd(key, (double) entity.getConsumeScore(), playerId, REDIS_TTL_SECONDS);
		}
		if (entity.getTotalScore() > 0) {
			String key = getRankRedisKey(termId, CoinFestivalRankType.COIN_FESTIVAL_RANK_TOTAL);
			redis.zAdd(key, (double) entity.getTotalScore(), playerId, REDIS_TTL_SECONDS);
		}
		savePlayerInfoSnapshot(termId, playerId);
	}

	private void savePlayerInfoSnapshot(int termId, String playerId) {
		if (getDataGeter() == null) {
			return;
		}
		try {
			JSONObject info = new JSONObject();
			info.put("playerId", playerId);
			info.put("playerName", getDataGeter().getPlayerName(playerId));
			info.put("guildName", getDataGeter().getGuildNameByByPlayerId(playerId));
			info.put("icon", getDataGeter().getIcon(playerId));
			info.put("pfIcon", getDataGeter().getPfIcon(playerId));
			String playerServerId = getDataGeter().getPlayerServerId(playerId);
			info.put("serverId", HawkOSOperator.isEmptyString(playerServerId) ? getDataGeter().getServerId() : playerServerId);
			ActivityGlobalRedis.getInstance().hset(getPlayerInfoRedisKey(termId), playerId, info.toJSONString(), REDIS_TTL_SECONDS);
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private Map<String, JSONObject> loadPlayerInfoSnapshots(int termId) {
		Map<String, JSONObject> result = new HashMap<>();
		try {
			Map<String, String> raw = ActivityGlobalRedis.getInstance().hgetAll(getPlayerInfoRedisKey(termId));
			if (raw != null) {
				for (Map.Entry<String, String> e : raw.entrySet()) {
					if (!HawkOSOperator.isEmptyString(e.getValue())) {
						result.put(e.getKey(), JSON.parseObject(e.getValue()));
					}
				}
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
		return result;
	}

	private List<RankedEntry> loadRankedEntries(int termId, CoinFestivalRankType rankType) {
		HawkRedisSession redis = getGlobalRedisSession();
		if (redis == null) {
			return Collections.emptyList();
		}
		CoinFestivalKVCfg kvCfg = getKVCfg();
		int maxSize = kvCfg.getRankSize();
		String rankKey = getRankRedisKey(termId, rankType);
		Set<Tuple> tuples = redis.zRevrangeWithScores(rankKey, 0, Math.max(maxSize - 1, 0), 0);
		if (tuples == null || tuples.isEmpty()) {
			return Collections.emptyList();
		}
		List<RawScoreEntry> rawList = new ArrayList<>(tuples.size());
		for (Tuple tuple : tuples) {
			long score = (long) tuple.getScore();
			if (score > 0) {
				rawList.add(new RawScoreEntry(tuple.getElement(), score));
			}
		}
		return assignRanksWithThreshold(rawList, rankType, kvCfg);
	}

	/**
	 * 核心排名门槛分配算法（供实时榜单与活动结束邮件结算共同调用，保证绝对一致）：
	 * 前3名必须达到对应档位门槛（如充值榜 60000 / 40000 / 20000），未达门槛则顺延至下一个满足门槛的可用名次。
	 */
	public static List<RankedEntry> assignRanksWithThreshold(
			List<RawScoreEntry> sortedDesc, CoinFestivalRankType rankType, CoinFestivalKVCfg kvCfg) {
		if (sortedDesc == null || sortedDesc.isEmpty() || rankType == null || kvCfg == null) {
			return Collections.emptyList();
		}
		int maxRank = kvCfg.getRankSize();
		List<RankedEntry> ranked = new ArrayList<>(Math.min(sortedDesc.size(), maxRank));
		int nextSlot = 1;
		for (RawScoreEntry entry : sortedDesc) {
			if (entry == null || entry.score <= 0) {
				continue;
			}
			while (nextSlot <= maxRank && entry.score < kvCfg.getMinScoreForRank(rankType, nextSlot)) {
				nextSlot++;
			}
			if (nextSlot > maxRank) {
				break;
			}
			ranked.add(new RankedEntry(nextSlot, entry.playerId, entry.score));
			nextSlot++;
		}
		return ranked;
	}

	/**
	 * 战令累计经验 -> (当前等级, 当前等级展示经验) 纯计算方法
	 */
	public static long[] calculateBattlePassLevelAndShowExp(long totalExp, List<CoinFestivalWarPassLevelCfg> sortedLevels) {
		if (sortedLevels == null || sortedLevels.isEmpty()) {
			return new long[] { 1L, Math.max(0L, totalExp) };
		}
		long remaining = Math.max(0L, totalExp);
		int currentLevel = sortedLevels.get(0).getLevel();
		for (int i = 0; i < sortedLevels.size(); i++) {
			CoinFestivalWarPassLevelCfg cfg = sortedLevels.get(i);
			int need = cfg.getNeedExp();
			if (i == 0) {
				currentLevel = cfg.getLevel();
				if (need > 0 && remaining >= need) {
					remaining -= need;
				}
				continue;
			}
			if (remaining >= need) {
				remaining -= need;
				currentLevel = cfg.getLevel();
			} else {
				break;
			}
		}
		return new long[] { currentLevel, remaining };
	}

	private void applyBattlePassExp(CoinFestivalEntity entity, long addExp) {
		if (addExp <= 0) {
			return;
		}
		long newExp = entity.getPassExp() + addExp;
		entity.setPassExp(newExp);
		long[] levelAndShow = calculateBattlePassLevelAndShowExp(newExp, CoinFestivalWarPassLevelCfg.getSortedLevels());
		entity.setPassLevel((int) levelAndShow[0]);
	}

	private long getScoreByRankType(CoinFestivalEntity entity, CoinFestivalRankType rankType) {
		switch (rankType) {
		case COIN_FESTIVAL_RANK_RECHARGE:
			return entity.getRechargeScore();
		case COIN_FESTIVAL_RANK_CONSUME:
			return entity.getConsumeScore();
		case COIN_FESTIVAL_RANK_TOTAL:
			return entity.getTotalScore();
		default:
			return 0L;
		}
	}

	private String getRankRedisKey(int termId, CoinFestivalRankType rankType) {
		String localServerId = getDataGeter() != null ? getDataGeter().getServerId() : "0";
		String mainServerId = getDataGeter() != null ? getDataGeter().getMainServer(localServerId) : "";
		String groupKey = CoinFestivalServerMatchCfg.resolveGroupKey(localServerId, mainServerId);
		return String.format("coin_festival:rank:%d:%s:%d", termId, groupKey, rankType.getNumber());
	}

	private String getPlayerInfoRedisKey(int termId) {
		String localServerId = getDataGeter() != null ? getDataGeter().getServerId() : "0";
		String mainServerId = getDataGeter() != null ? getDataGeter().getMainServer(localServerId) : "";
		String groupKey = CoinFestivalServerMatchCfg.resolveGroupKey(localServerId, mainServerId);
		return String.format("coin_festival:pinfo:%d:%s", termId, groupKey);
	}

	private HawkRedisSession getGlobalRedisSession() {
		return ActivityGlobalRedis.getInstance() == null ? null : ActivityGlobalRedis.getInstance().getRedisSession();
	}

	private CoinFestivalKVCfg getKVCfg() {
		CoinFestivalKVCfg cfg = CoinFestivalKVCfg.getInstance();
		return cfg != null ? cfg : new CoinFestivalKVCfg();
	}

	@Override
	public void syncActivityDataInfo(String playerId) {
		if (!isShow(playerId)) {
			return;
		}
		Optional<CoinFestivalEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		syncActivityInfo(playerId, opEntity.get());
	}

	private void syncActivityInfo(String playerId, CoinFestivalEntity entity) {
		CoinFestivalPageInfoResp.Builder resp = CoinFestivalPageInfoResp.newBuilder();
		resp.setBattlePassLevels(buildBattlePassPB(entity));

		for (Map.Entry<Integer, Integer> entry : entity.getShopItemMap().entrySet()) {
			CoinFestivalShopItem.Builder shopItem = CoinFestivalShopItem.newBuilder();
			shopItem.setCfgId(entry.getKey());
			shopItem.setBoughtCount(entry.getValue());
			resp.addShopItems(shopItem);
		}

		String localServerId = getDataGeter() != null ? getDataGeter().getServerId() : "";
		String mainServerId = getDataGeter() != null ? getDataGeter().getMainServer(localServerId) : "";
		resp.setServerList(CoinFestivalServerMatchCfg.resolveServerList(localServerId, mainServerId));
		resp.addAllTips(getTips(CoinFestivalShopCfg.class, entity.getTipSet()));

		pushToPlayer(playerId, HP.code2.COIN_FESTIVAL_PAGE_INFO_RESP_VALUE, resp);
	}

	public CoinFestivalBattlePassLevel.Builder buildBattlePassPB(CoinFestivalEntity entity) {
		long[] levelAndShow = calculateBattlePassLevelAndShowExp(entity.getPassExp(), CoinFestivalWarPassLevelCfg.getSortedLevels());
		CoinFestivalBattlePassLevel.Builder pb = CoinFestivalBattlePassLevel.newBuilder();
		pb.setLevel((int) levelAndShow[0]);
		pb.setExp(levelAndShow[1]);
		pb.setAuthorityId(entity.getAuthorityId());
		if (!entity.getBuyExpIdList().isEmpty()) {
			pb.addAllBuyExpId(entity.getBuyExpIdList());
		}
		if (!entity.getRewardNormalLevelSet().isEmpty()) {
			pb.addAllRewardNormalLevel(entity.getRewardNormalLevelSet());
		}
		if (!entity.getRewardAdvancedLevelSet().isEmpty()) {
			pb.addAllRewardAdvancedLevel(entity.getRewardAdvancedLevelSet());
		}
		// rewardLevel 兼容填充：免费已领且（未解锁进阶或进阶也已领）的完整已领等级
		for (Integer lv : entity.getRewardNormalLevelSet()) {
			if (!entity.isAdvancedUnlocked() || entity.getRewardAdvancedLevelSet().contains(lv)) {
				pb.addRewardLevel(lv);
			}
		}
		return pb;
	}

	@Override
	public Result<?> onTakeReward(String playerId, int achieveId) {
		if (!isOpening(playerId)) {
			return Result.fail(Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE);
		}
		return Result.success();
	}

	@Override
	public void onPlayerMigrate(String playerId) {
	}

	@Override
	public void onImmigrateInPlayer(String playerId) {
	}

	public static class RawScoreEntry {
		public final String playerId;
		public final long score;

		public RawScoreEntry(String playerId, long score) {
			this.playerId = playerId;
			this.score = score;
		}
	}

	public static class RankedEntry {
		public final int rank;
		public final String playerId;
		public final long score;

		public RankedEntry(int rank, String playerId, long score) {
			this.rank = rank;
			this.playerId = playerId;
			this.score = score;
		}
	}
}
