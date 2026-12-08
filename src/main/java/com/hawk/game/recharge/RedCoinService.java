package com.hawk.game.recharge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.hawk.config.HawkConfigManager;
import org.hawk.db.HawkDBManager;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;
import org.hawk.redis.HawkRedisSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.alibaba.fastjson.JSONObject;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.event.ActivityEvent;
import com.hawk.activity.event.impl.CoinFestivalConsumeEvent;
import com.hawk.activity.event.impl.CoinFestivalRechargeEvent;
import com.hawk.game.GsConfig;
import com.hawk.game.config.PayCoinCfg;
import com.hawk.game.config.PayGiftCfg;
import com.hawk.game.entity.RechargeDailyEntity;
import com.hawk.game.entity.RedCoinOrderEntity;
import com.hawk.game.global.RedisProxy;
import com.hawk.game.item.AwardItems;
import com.hawk.game.item.ConsumeItems;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Recharge.RechargeSuccRespCode;
import com.hawk.game.protocol.Status;
import com.hawk.game.util.GameUtil;
import com.hawk.log.Action;

/**
 * 红警币账本、充值隔离、直购消费、事务回滚与补单服务：
 * - 余额以背包道具 100001（三段式 30000_100001_N）为唯一口径；
 * - 购买红警币严禁调用 MidasService.rechargeSuccess，彻底隔离 VIP 经验与普通充值活动，仅投递 CoinFestivalRechargeEvent；
 * - 红警币直购仅允许除金条外的直购礼包，采用 PENDING 建单 -> 原子扣币 -> RechargeManager.deliverGoods（正常获 VIP 经验并触发 PayGiftBuyEvent/RechargeAllRmbEvent）
 *   -> 投递 CoinFestivalConsumeEvent；任意异常自动返还红警币并标记 ROLLED_BACK。
 */
public class RedCoinService {

	private static final Logger logger = LoggerFactory.getLogger("Recharge");

	/** 红警币背包道具 ID（对应三段式 30000_100001_N） */
	public static final int RED_COIN_ITEM_ID = 100001;
	public static final String RED_COIN_AWARD_PREFIX = "30000_100001_";

	private static final int LOCK_TTL_SECONDS = 30;
	private static final int ORDER_CACHE_TTL_SECONDS = 7200;

	private static final RedCoinService INSTANCE = new RedCoinService();

	private final Set<String> inFlightLocks = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
	private final Map<String, AtomicInteger> localDailyCounter = new ConcurrentHashMap<>();
	private volatile RuntimeBridge bridge = new DefaultRuntimeBridge();

	public static RedCoinService getInstance() {
		return INSTANCE;
	}

	/**
	 * 允许测试替换底层运行时桥接器；生产环境始终使用 DefaultRuntimeBridge
	 */
	public void setRuntimeBridge(RuntimeBridge runtimeBridge) {
		this.bridge = runtimeBridge != null ? runtimeBridge : new DefaultRuntimeBridge();
	}

	public RuntimeBridge getRuntimeBridge() {
		return bridge;
	}

	public void resetLocalCountersForTest() {
		inFlightLocks.clear();
		localDailyCounter.clear();
	}

	/**
	 * 查询玩家当前红警币余额（背包道具 100001）
	 */
	public int getBalance(Player player) {
		if (player == null) {
			return 0;
		}
		return bridge.getRedCoinBalance(player);
	}

	/**
	 * 校验该直购礼包是否允许使用红警币支付（仅允许除金条外的非免费直购礼包）
	 */
	public boolean isGiftEligibleForRedCoin(PayGiftCfg giftCfg) {
		if (giftCfg == null) {
			return false;
		}
		if (giftCfg.isFree() || giftCfg.getPayRMB() <= 0) {
			return false;
		}
		// 严格排除充值金条类型，仅允许直购礼包（含月卡、活动直购、战令、商城礼包等）
		return giftCfg.getGiftType() != RechargeType.RECHARGE;
	}

	/**
	 * 计算直购礼包所需红警币数量（按 pay_coin.xml 配置的 rmbFenPerCoin 换算，默认 100 分 = 1 红警币）
	 */
	public int getCoinCostForGift(PayGiftCfg giftCfg) {
		if (!isGiftEligibleForRedCoin(giftCfg)) {
			return 0;
		}
		int fenPerCoin = Math.max(1, PayCoinCfg.getConfiguredRmbFenPerCoin());
		int payRmbFen = giftCfg.getPayRMB();
		return (payRmbFen + fenPerCoin - 1) / fenPerCoin;
	}

	/**
	 * 判断玩家红警币余额是否足以支付该直购礼包
	 */
	public boolean hasEnoughBalanceForGift(Player player, PayGiftCfg giftCfg) {
		int cost = getCoinCostForGift(giftCfg);
		return cost > 0 && getBalance(player) >= cost;
	}

	/**
	 * 风控限额校验（单笔上限 + 单日累计充值/消耗上限）
	 */
	public RiskCheckResult checkRiskLimit(String playerId, String orderType, int coinAmount) {
		if (HawkOSOperator.isEmptyString(playerId) || coinAmount <= 0) {
			return RiskCheckResult.reject("invalid_param");
		}
		int singleMax = PayCoinCfg.getConfiguredSingleOrderMaxCoin();
		if (coinAmount > singleMax) {
			return RiskCheckResult.reject("exceed_single_order_limit:" + coinAmount + ">" + singleMax);
		}
		int dailyLimit = RedCoinOrderEntity.TYPE_RECHARGE.equals(orderType)
				? PayCoinCfg.getConfiguredDailyRechargeLimitCoin()
				: PayCoinCfg.getConfiguredDailyConsumeLimitCoin();
		int usedToday = getDailyAmount(playerId, orderType);
		if ((long) usedToday + coinAmount > dailyLimit) {
			return RiskCheckResult.reject("exceed_daily_limit:" + (usedToday + coinAmount) + ">" + dailyLimit);
		}
		return RiskCheckResult.pass();
	}

	/**
	 * 创建红警币充值订单（722 RECHARGE_COIN_C）
	 */
	public RechargeOrderCreateResult createRechargeOrder(Player player, PayCoinCfg coinCfg) {
		if (player == null || coinCfg == null) {
			return RechargeOrderCreateResult.fail(Status.Error.PAY_GOODS_NOT_EXIST_VALUE, "invalid_args");
		}
		if (!PayCoinCfg.isCoinDisplayEnabled()) {
			return RechargeOrderCreateResult.fail(Status.SysError.MODULE_CLOSED_VALUE, "coin_display_disabled");
		}
		if (coinCfg.getPayOrNot() <= 0 || coinCfg.getGainCoin() <= 0) {
			return RechargeOrderCreateResult.fail(Status.Error.PAY_GOODS_CANNOT_SALE_VALUE, "goods_not_for_sale");
		}

		int totalGrantCoin = coinCfg.getGainCoin() + Math.max(0, coinCfg.getPresent());
		RiskCheckResult risk = checkRiskLimit(player.getId(), RedCoinOrderEntity.TYPE_RECHARGE, totalGrantCoin);
		if (!risk.passed) {
			logger.warn("red coin recharge blocked by risk control, playerId: {}, goodsId: {}, coin: {}, reason: {}",
					player.getId(), coinCfg.getId(), totalGrantCoin, risk.reason);
			return RechargeOrderCreateResult.fail(Status.Error.RECHARGE_ORDER_GEN_FAILED_VALUE, risk.reason);
		}

		String billno = generateBillno("rcr");
		String token = "rc_tok_" + HawkOSOperator.randomUUID();
		String tokenUrl = "";

		long now = HawkTime.getMillisecond();
		RedCoinOrderEntity order = new RedCoinOrderEntity();
		order.setBillno(billno);
		order.setOrderType(RedCoinOrderEntity.TYPE_RECHARGE);
		order.setStatus(RedCoinOrderEntity.STATUS_INIT);
		order.setPlayerId(player.getId());
		order.setPuid(safeString(player.getPuid()));
		order.setServerId(resolveServerId(player));
		order.setGoodsId(coinCfg.getId());
		order.setPayMoney(coinCfg.getPayRMB());
		order.setCoinAmount(totalGrantCoin);
		order.setToken(token);
		order.setRiskNote("init");
		order.setOrderTime(now);

		if (!bridge.insertOrder(order)) {
			logger.error("red coin recharge order persist failed, playerId: {}, goodsId: {}, billno: {}",
					player.getId(), coinCfg.getId(), billno);
			return RechargeOrderCreateResult.fail(Status.Error.RECHARGE_ORDER_GEN_FAILED_VALUE, "db_insert_failed");
		}

		bridge.cachePendingOrder(player.getId(), billno, coinCfg.getId(), ORDER_CACHE_TTL_SECONDS);
		logger.info("red coin recharge order created, playerId: {}, goodsId: {}, billno: {}, coinAmount: {}, payRMB: {}",
				player.getId(), coinCfg.getId(), billno, totalGrantCoin, coinCfg.getPayRMB());
		return RechargeOrderCreateResult.success(billno, coinCfg.getId(), token, tokenUrl);
	}

	/**
	 * 客户端 724 RECHARGE_COIN_SUCC_C 回调入口：
	 * 严禁无条件相信客户端通知直接发币！仅当订单已由可信服务端支付回调标记为 PAID 或已完成发货时返回结果。
	 */
	public int onClientRechargeCoinSucc(Player player, String billno, String goodsId, String rechargeInfo) {
		if (player == null || HawkOSOperator.isEmptyString(billno)) {
			return RechargeSuccRespCode.RECHARGE_INVALID_ORDER_VALUE;
		}
		if (!acquireLock("order:" + billno)) {
			return RechargeSuccRespCode.RECHARGE_PROCESSING_VALUE;
		}
		try {
			RedCoinOrderEntity order = bridge.findOrderByBillno(billno);
			if (order == null || !player.getId().equals(order.getPlayerId())
					|| !RedCoinOrderEntity.TYPE_RECHARGE.equals(order.getOrderType())) {
				logger.error("red coin succ invalid order, playerId: {}, billno: {}, goodsId: {}",
						player.getId(), billno, goodsId);
				return RechargeSuccRespCode.RECHARGE_INVALID_ORDER_VALUE;
			}
			if (!HawkOSOperator.isEmptyString(goodsId) && !goodsId.equals(order.getGoodsId())) {
				logger.error("red coin succ goodsId mismatch, playerId: {}, billno: {}, reqGoodsId: {}, orderGoodsId: {}",
						player.getId(), billno, goodsId, order.getGoodsId());
				return RechargeSuccRespCode.RECHARGE_INVALID_ORDER_VALUE;
			}
			if (order.isTerminalDelivered()) {
				return RechargeSuccRespCode.RECHARGE_DEAL_SUCCESS_VALUE;
			}
			if (isClientCancelOrParamError(rechargeInfo)) {
				order.setStatus(RedCoinOrderEntity.STATUS_ROLLED_BACK);
				order.setRiskNote("client_cancelled:" + truncateNote(rechargeInfo));
				bridge.updateOrder(order);
				bridge.removePendingOrder(player.getId(), billno);
				return RechargeSuccRespCode.RECHARGE_INVALID_ORDER_VALUE;
			}
			// 仅当服务端可信支付通道已将订单置为 PAID 时执行到账发币；否则告知客户端继续等待支付回调
			if (RedCoinOrderEntity.STATUS_PAID.equals(order.getStatus())) {
				boolean ok = deliverRechargeOrderLocked(player, order, RedCoinOrderEntity.STATUS_DELIVERED, "client_confirm_paid");
				return ok ? RechargeSuccRespCode.RECHARGE_DEAL_SUCCESS_VALUE
						: RechargeSuccRespCode.RECHARGE_DEAL_FAILED_VALUE;
			}
			logger.info("red coin order awaiting trusted payment callback, playerId: {}, billno: {}, status: {}",
					player.getId(), billno, order.getStatus());
			return RechargeSuccRespCode.RECHARGE_PROCESSING_VALUE;
		} finally {
			releaseLock("order:" + billno);
		}
	}

	/**
	 * 可信服务端支付回调 / GM 模拟充值到账入口：
	 * 标记 PAID -> 幂等发放 30000_100001_N -> 标记 DELIVERED -> 仅投递 CoinFestivalRechargeEvent（彻底隔离 VIP 经验与普通充值活动！）
	 */
	public RechargeDeliverResult confirmPaidAndDeliver(Player player, String billno, String callbackNote) {
		if (player == null || HawkOSOperator.isEmptyString(billno)) {
			return RechargeDeliverResult.fail("invalid_args");
		}
		if (!acquireLock("order:" + billno)) {
			return RechargeDeliverResult.fail("order_processing");
		}
		try {
			RedCoinOrderEntity order = bridge.findOrderByBillno(billno);
			if (order == null || !RedCoinOrderEntity.TYPE_RECHARGE.equals(order.getOrderType())) {
				return RechargeDeliverResult.fail("order_not_found");
			}
			if (!player.getId().equals(order.getPlayerId())) {
				return RechargeDeliverResult.fail("player_mismatch");
			}
			if (order.isTerminalDelivered()) {
				return RechargeDeliverResult.alreadyDelivered(order);
			}
			if (RedCoinOrderEntity.STATUS_ROLLED_BACK.equals(order.getStatus())) {
				return RechargeDeliverResult.fail("order_already_rolled_back");
			}

			order.setStatus(RedCoinOrderEntity.STATUS_PAID);
			order.setRiskNote(appendNote(order.getRiskNote(), "paid:" + safeString(callbackNote)));
			bridge.updateOrder(order);

			boolean delivered = deliverRechargeOrderLocked(player, order, RedCoinOrderEntity.STATUS_DELIVERED, callbackNote);
			return delivered ? RechargeDeliverResult.delivered(order) : RechargeDeliverResult.fail("grant_coin_failed");
		} finally {
			releaseLock("order:" + billno);
		}
	}

	/**
	 * 持锁执行红警币充值到账：
	 * 【安全红线】绝不调用 MidasService.rechargeSuccess、绝不加 VIP 经验、绝不投递普通充值事件！
	 */
	private boolean deliverRechargeOrderLocked(Player player, RedCoinOrderEntity order, String targetStatus, String note) {
		int coinAmount = order.getCoinAmount();
		if (coinAmount <= 0) {
			return false;
		}
		try {
			boolean granted = bridge.grantRedCoin(player, coinAmount, Action.RECHARGE_BUY_GIFT, true);
			if (!granted) {
				logger.error("red coin grant failed, playerId: {}, billno: {}, coinAmount: {}",
						player.getId(), order.getBillno(), coinAmount);
				return false;
			}
			order.setStatus(targetStatus);
			order.setRiskNote(appendNote(order.getRiskNote(), targetStatus.toLowerCase() + ":" + safeString(note)));
			bridge.updateOrder(order);
			bridge.removePendingOrder(player.getId(), order.getBillno());
			recordDailyAmount(player.getId(), RedCoinOrderEntity.TYPE_RECHARGE, coinAmount);

			// 仅投递给活动 409（币享周年），彻底隔离普通充值活动与 VIP 经验体系
			bridge.postActivityEvent(new CoinFestivalRechargeEvent(player.getId(), coinAmount, order.getBillno()));

			logger.info("red coin recharge delivered (VIP isolated), playerId: {}, billno: {}, goodsId: {}, coinAmount: {}, status: {}",
					player.getId(), order.getBillno(), order.getGoodsId(), coinAmount, targetStatus);
			return true;
		} catch (Exception e) {
			HawkException.catchException(e);
			return false;
		}
	}

	/**
	 * 红警币直购消费通道：
	 * 1. 校验开关、礼包资格、风控限额、余额；
	 * 2. 加防重入锁 + 锁内二次校验余额；
	 * 3. 先落 PENDING 账本订单 -> ConsumeItems 原子扣 30000_100001_cost；
	 * 4. 走 RechargeManager.deliverGoods 正常发放直购礼包（正常获得 VIP 经验与触发 PayGiftBuyEvent/RechargeAllRmbEvent）；
	 * 5. 投递 CoinFestivalConsumeEvent 给活动 409；
	 * 6. 任意步骤失败或抛异常自动返还 30000_100001_cost 并标记订单为 ROLLED_BACK。
	 */
	public boolean buyGiftWithRedCoin(Player player, PayGiftCfg giftCfg, int protocol) {
		if (player == null || giftCfg == null) {
			return false;
		}
		if (!PayCoinCfg.isCoinUseEnabled()) {
			sendPlayerError(player, protocol, Status.SysError.MODULE_CLOSED_VALUE);
			return false;
		}
		if (!isGiftEligibleForRedCoin(giftCfg)) {
			sendPlayerError(player, protocol, Status.Error.PAY_GIFT_BUY_FAILED_VALUE);
			return false;
		}

		int coinCost = getCoinCostForGift(giftCfg);
		if (coinCost <= 0) {
			sendPlayerError(player, protocol, Status.Error.PAY_GIFT_BUY_FAILED_VALUE);
			return false;
		}

		RiskCheckResult risk = checkRiskLimit(player.getId(), RedCoinOrderEntity.TYPE_CONSUME, coinCost);
		if (!risk.passed) {
			logger.warn("red coin consume blocked by risk control, playerId: {}, giftId: {}, coinCost: {}, reason: {}",
					player.getId(), giftCfg.getId(), coinCost, risk.reason);
			sendPlayerError(player, protocol, Status.Error.PAY_GIFT_BUY_FAILED_VALUE);
			return false;
		}

		String lockKey = "consume:" + player.getId();
		if (!acquireLock(lockKey)) {
			logger.warn("red coin consume reentrant blocked, playerId: {}, giftId: {}", player.getId(), giftCfg.getId());
			sendPlayerError(player, protocol, Status.Error.PAY_GIFT_LAST_UNFINISH_VALUE);
			return false;
		}

		RedCoinOrderEntity order = null;
		boolean deducted = false;
		try {
			// 锁内双检余额，避免并发双击扣穿
			int balance = bridge.getRedCoinBalance(player);
			if (balance < coinCost) {
				logger.warn("red coin balance insufficient, playerId: {}, giftId: {}, balance: {}, cost: {}",
						player.getId(), giftCfg.getId(), balance, coinCost);
				sendPlayerError(player, protocol, Status.Error.ITEM_NOT_ENOUGH_VALUE);
				return false;
			}

			String billno = generateBillno("rcc");
			long now = HawkTime.getMillisecond();
			order = new RedCoinOrderEntity();
			order.setBillno(billno);
			order.setOrderType(RedCoinOrderEntity.TYPE_CONSUME);
			order.setStatus(RedCoinOrderEntity.STATUS_PENDING);
			order.setPlayerId(player.getId());
			order.setPuid(safeString(player.getPuid()));
			order.setServerId(resolveServerId(player));
			order.setGoodsId(giftCfg.getId());
			order.setPayMoney(giftCfg.getPayRMB());
			order.setCoinAmount(coinCost);
			order.setToken("redcoin_consume_" + billno);
			order.setRiskNote("pending");
			order.setOrderTime(now);

			if (!bridge.insertOrder(order)) {
				logger.error("red coin consume order insert failed, playerId: {}, giftId: {}, billno: {}",
						player.getId(), giftCfg.getId(), billno);
				sendPlayerError(player, protocol, Status.Error.PAY_GIFT_BUY_FAILED_VALUE);
				return false;
			}

			// 原子扣除背包道具 30000_100001_coinCost
			boolean consumeOk = bridge.consumeRedCoin(player, coinCost, protocol, Action.RECHARGE_BUY_GIFT);
			if (!consumeOk) {
				order.setStatus(RedCoinOrderEntity.STATUS_ROLLED_BACK);
				order.setRiskNote("consume_check_failed");
				bridge.updateOrder(order);
				return false;
			}
			deducted = true;

			// 走标准直购礼包发货通道（正常获 VIP 经验并触发 PayGiftBuyEvent / RechargeAllRmbEvent）
			boolean delivered = bridge.deliverGiftGoods(player, giftCfg, billno);
			if (!delivered) {
				throw new IllegalStateException("deliverGiftGoods returned false for giftId=" + giftCfg.getId());
			}

			order.setStatus(RedCoinOrderEntity.STATUS_DELIVERED);
			order.setRiskNote("delivered");
			bridge.updateOrder(order);

			recordDailyAmount(player.getId(), RedCoinOrderEntity.TYPE_CONSUME, coinCost);
			bridge.postActivityEvent(new CoinFestivalConsumeEvent(player.getId(), coinCost, giftCfg.getId()));

			logger.info("red coin direct gift buy success, playerId: {}, billno: {}, giftId: {}, coinCost: {}, payRMB: {}",
					player.getId(), billno, giftCfg.getId(), coinCost, giftCfg.getPayRMB());
			return true;
		} catch (Throwable t) {
			logger.error("red coin direct gift buy failed, auto rollback triggered, playerId: {}, giftId: {}, deducted: {}, err: {}",
					player.getId(), giftCfg.getId(), deducted, t.getMessage());
			HawkException.catchException(t instanceof Exception ? (Exception) t : new RuntimeException(t));
			if (deducted) {
				try {
					bridge.grantRedCoin(player, coinCost, Action.RECHARGE_BUY_GIFT, false);
				} catch (Exception refundEx) {
					HawkException.catchException(refundEx);
				}
			}
			if (order != null) {
				order.setStatus(RedCoinOrderEntity.STATUS_ROLLED_BACK);
				order.setRiskNote(truncateNote("rollback:" + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage())));
				bridge.updateOrder(order);
			}
			sendPlayerError(player, protocol, Status.Error.PAY_GIFT_BUY_FAILED_VALUE);
			return false;
		} finally {
			releaseLock(lockKey);
		}
	}

	/**
	 * 补单修复接口（支持充值漏单补发、以及异常中断的 PENDING 消费单补偿退款或补发货）
	 */
	public RepairResult repairOrder(Player player, String billno, String operatorNote) {
		return repairOrder(player, billno, operatorNote, true);
	}

	public RepairResult repairOrder(Player player, String billno, String operatorNote, boolean refundIfConsumePending) {
		if (player == null || HawkOSOperator.isEmptyString(billno)) {
			return RepairResult.fail("invalid_args");
		}
		if (!acquireLock("order:" + billno)) {
			return RepairResult.fail("order_processing");
		}
		try {
			RedCoinOrderEntity order = bridge.findOrderByBillno(billno);
			if (order == null) {
				return RepairResult.fail("order_not_found");
			}
			if (!player.getId().equals(order.getPlayerId())) {
				return RepairResult.fail("player_mismatch");
			}
			if (order.isTerminalDelivered()) {
				return RepairResult.alreadyDone(order);
			}

			if (RedCoinOrderEntity.TYPE_RECHARGE.equals(order.getOrderType())) {
				if (RedCoinOrderEntity.STATUS_INIT.equals(order.getStatus())
						|| RedCoinOrderEntity.STATUS_PAID.equals(order.getStatus())) {
					boolean ok = deliverRechargeOrderLocked(player, order, RedCoinOrderEntity.STATUS_REPAIRED, operatorNote);
					return ok ? RepairResult.repaired(order, "recharge_repaired") : RepairResult.fail("recharge_grant_failed");
				}
				return RepairResult.fail("unsupported_recharge_status:" + order.getStatus());
			}

			if (RedCoinOrderEntity.TYPE_CONSUME.equals(order.getOrderType())) {
				if (!RedCoinOrderEntity.STATUS_PENDING.equals(order.getStatus())) {
					return RepairResult.fail("unsupported_consume_status:" + order.getStatus());
				}
				if (refundIfConsumePending) {
					boolean refunded = bridge.grantRedCoin(player, order.getCoinAmount(), Action.RECHARGE_BUY_GIFT, false);
					if (!refunded) {
						return RepairResult.fail("consume_refund_failed");
					}
					order.setStatus(RedCoinOrderEntity.STATUS_ROLLED_BACK);
					order.setRiskNote(appendNote(order.getRiskNote(), "repair_refund:" + safeString(operatorNote)));
					bridge.updateOrder(order);
					return RepairResult.repaired(order, "consume_refunded");
				}
				PayGiftCfg giftCfg = HawkConfigManager.getInstance().getConfigByKey(PayGiftCfg.class, order.getGoodsId());
				if (giftCfg == null) {
					return RepairResult.fail("gift_cfg_not_found:" + order.getGoodsId());
				}
				boolean delivered = bridge.deliverGiftGoods(player, giftCfg, order.getBillno());
				if (!delivered) {
					return RepairResult.fail("consume_redeliver_failed");
				}
				order.setStatus(RedCoinOrderEntity.STATUS_REPAIRED);
				order.setRiskNote(appendNote(order.getRiskNote(), "repair_deliver:" + safeString(operatorNote)));
				bridge.updateOrder(order);
				recordDailyAmount(player.getId(), RedCoinOrderEntity.TYPE_CONSUME, order.getCoinAmount());
				bridge.postActivityEvent(new CoinFestivalConsumeEvent(player.getId(), order.getCoinAmount(), order.getGoodsId()));
				return RepairResult.repaired(order, "consume_redelivered");
			}

			return RepairResult.fail("unknown_order_type:" + order.getOrderType());
		} finally {
			releaseLock("order:" + billno);
		}
	}

	/**
	 * 查询订单流水（按单号或玩家ID）
	 */
	public RedCoinOrderEntity queryOrderByBillno(String billno) {
		if (HawkOSOperator.isEmptyString(billno)) {
			return null;
		}
		return bridge.findOrderByBillno(billno);
	}

	public List<RedCoinOrderEntity> queryOrdersByPlayer(String playerId, int limit) {
		if (HawkOSOperator.isEmptyString(playerId)) {
			return Collections.emptyList();
		}
		return bridge.findOrdersByPlayer(playerId, limit > 0 ? limit : 50);
	}

	private boolean acquireLock(String key) {
		if (!inFlightLocks.add(key)) {
			return false;
		}
		if (!bridge.acquireDistributedLock(key, LOCK_TTL_SECONDS)) {
			inFlightLocks.remove(key);
			return false;
		}
		return true;
	}

	private void releaseLock(String key) {
		try {
			bridge.releaseDistributedLock(key);
		} finally {
			inFlightLocks.remove(key);
		}
	}

	private int getDailyAmount(String playerId, String orderType) {
		int day = HawkTime.getYyyyMMddIntVal();
		String counterKey = buildDailyCounterKey(playerId, orderType, day);
		int redisVal = bridge.getDailyCounter(counterKey);
		if (redisVal >= 0) {
			return redisVal;
		}
		AtomicInteger local = localDailyCounter.get(counterKey);
		return local == null ? 0 : local.get();
	}

	private void recordDailyAmount(String playerId, String orderType, int delta) {
		if (delta <= 0) {
			return;
		}
		int day = HawkTime.getYyyyMMddIntVal();
		String counterKey = buildDailyCounterKey(playerId, orderType, day);
		bridge.incrDailyCounter(counterKey, delta, 172800);
		localDailyCounter.computeIfAbsent(counterKey, k -> new AtomicInteger(0)).addAndGet(delta);
	}

	private static String buildDailyCounterKey(String playerId, String orderType, int day) {
		return "red_coin:daily:" + day + ":" + orderType + ":" + playerId;
	}

	private static boolean isClientCancelOrParamError(String rechargeInfo) {
		if (HawkOSOperator.isEmptyString(rechargeInfo)) {
			return false;
		}
		try {
			JSONObject json = JSONObject.parseObject(rechargeInfo);
			if (json != null && json.containsKey("resultCode")) {
				int code = json.getIntValue("resultCode");
				return code == 2 || code == 3;
			}
		} catch (Exception ignored) {
		}
		return false;
	}

	private static String generateBillno(String prefix) {
		String ts = HawkTime.formatTime(HawkTime.getMillisecond(), "yyyyMMddHHmmss");
		return prefix + "_" + ts + "_" + HawkOSOperator.randomUUID();
	}

	private static String resolveServerId(Player player) {
		if (player != null && !HawkOSOperator.isEmptyString(player.getServerId())) {
			return player.getServerId();
		}
		if (GsConfig.getInstance() != null && !HawkOSOperator.isEmptyString(GsConfig.getInstance().getServerId())) {
			return GsConfig.getInstance().getServerId();
		}
		return "";
	}

	private static String safeString(String s) {
		return s == null ? "" : s;
	}

	private static String appendNote(String existing, String extra) {
		if (HawkOSOperator.isEmptyString(extra)) {
			return safeString(existing);
		}
		String combined = HawkOSOperator.isEmptyString(existing) ? extra : (existing + ";" + extra);
		return truncateNote(combined);
	}

	private static String truncateNote(String note) {
		if (note == null) {
			return "";
		}
		return note.length() <= 500 ? note : note.substring(0, 500);
	}

	private static void sendPlayerError(Player player, int protocol, int errCode) {
		if (player != null && protocol > 0) {
			player.sendError(protocol, errCode, 0);
		}
	}

	/**
	 * 运行时外部依赖桥接接口（生产默认连接 HawkDB / RedisProxy / ConsumeItems / AwardItems / RechargeManager / ActivityManager）
	 */
	public interface RuntimeBridge {
		int getRedCoinBalance(Player player);

		boolean grantRedCoin(Player player, int coinAmount, Action action, boolean popup);

		boolean consumeRedCoin(Player player, int coinCost, int protocol, Action action);

		boolean deliverGiftGoods(Player player, PayGiftCfg giftCfg, String billno);

		void postActivityEvent(ActivityEvent event);

		boolean insertOrder(RedCoinOrderEntity order);

		boolean updateOrder(RedCoinOrderEntity order);

		RedCoinOrderEntity findOrderByBillno(String billno);

		List<RedCoinOrderEntity> findOrdersByPlayer(String playerId, int limit);

		boolean acquireDistributedLock(String lockKey, int ttlSeconds);

		void releaseDistributedLock(String lockKey);

		void cachePendingOrder(String playerId, String billno, String goodsId, int ttlSeconds);

		void removePendingOrder(String playerId, String billno);

		int getDailyCounter(String key);

		void incrDailyCounter(String key, int delta, int ttlSeconds);
	}

	/**
	 * 生产环境默认桥接实现
	 */
	public static class DefaultRuntimeBridge implements RuntimeBridge {

		private HawkRedisSession getRedisSession() {
			return RedisProxy.getInstance() == null ? null : RedisProxy.getInstance().getRedisSession();
		}

		@Override
		public int getRedCoinBalance(Player player) {
			if (player == null || player.getData() == null) {
				return 0;
			}
			return player.getData().getItemNumByItemId(RED_COIN_ITEM_ID);
		}

		@Override
		public boolean grantRedCoin(Player player, int coinAmount, Action action, boolean popup) {
			if (player == null || coinAmount <= 0) {
				return false;
			}
			AwardItems awardItems = AwardItems.valueOf(RED_COIN_AWARD_PREFIX + coinAmount);
			awardItems.rewardTakeAffectAndPush(player, action, popup);
			return true;
		}

		@Override
		public boolean consumeRedCoin(Player player, int coinCost, int protocol, Action action) {
			if (player == null || coinCost <= 0) {
				return false;
			}
			ConsumeItems consumeItems = ConsumeItems.valueOf();
			consumeItems.addItemConsume(RED_COIN_ITEM_ID, coinCost);
			boolean checkOk = protocol > 0 ? consumeItems.checkConsume(player, protocol) : consumeItems.checkConsume(player);
			if (!checkOk) {
				return false;
			}
			consumeItems.consumeAndPush(player, action);
			return true;
		}

		@Override
		public boolean deliverGiftGoods(Player player, PayGiftCfg giftCfg, String billno) {
			String currency = GameUtil.getPriceType(player.getChannel()).name();
			boolean created = RechargeManager.getInstance().createRechargeRecord(
					player,
					billno,
					"redcoin_" + billno,
					giftCfg.getId(),
					giftCfg.getPayRMB() / 10,
					giftCfg.getPayRMB(),
					currency,
					RechargeType.GIFT,
					HawkTime.getSeconds(),
					giftCfg.getGainDia());
			if (!created) {
				return false;
			}
			RechargeDailyEntity dailyEntity = player.getData().getPlayerRechargeDailyEntity(billno);
			if (dailyEntity == null) {
				return false;
			}
			boolean delivered = false;
			try {
				delivered = RechargeManager.getInstance().deliverGoods(player, giftCfg, dailyEntity);
			} finally {
				if (!delivered) {
					try {
						dailyEntity.delete(true);
						player.getData().getPlayerRechargeDailyEntities().remove(dailyEntity);
					} catch (Exception cleanupEx) {
						HawkException.catchException(cleanupEx);
					}
				}
			}
			if (delivered && !giftCfg.isMonthCard() && player.getPush() != null) {
				player.getPush().syncGiftList();
			}
			return delivered;
		}

		@Override
		public void postActivityEvent(ActivityEvent event) {
			if (event != null) {
				ActivityManager.getInstance().postEvent(event);
			}
		}

		@Override
		public boolean insertOrder(RedCoinOrderEntity order) {
			return order != null && order.create(true);
		}

		@Override
		public boolean updateOrder(RedCoinOrderEntity order) {
			if (order == null) {
				return false;
			}
			order.notifyUpdate();
			return true;
		}

		@Override
		public RedCoinOrderEntity findOrderByBillno(String billno) {
			List<RedCoinOrderEntity> list = HawkDBManager.getInstance()
					.query("from RedCoinOrderEntity where billno = ? and invalid = 0", billno);
			return list == null || list.isEmpty() ? null : list.get(0);
		}

		@Override
		public List<RedCoinOrderEntity> findOrdersByPlayer(String playerId, int limit) {
			List<RedCoinOrderEntity> list = HawkDBManager.getInstance()
					.query("from RedCoinOrderEntity where playerId = ? and invalid = 0 order by orderTime desc", playerId);
			if (list == null || list.isEmpty()) {
				return Collections.emptyList();
			}
			return list.size() <= limit ? list : new ArrayList<>(list.subList(0, limit));
		}

		@Override
		public boolean acquireDistributedLock(String lockKey, int ttlSeconds) {
			HawkRedisSession redis = getRedisSession();
			if (redis == null) {
				return true;
			}
			String fullKey = "red_coin:lock:" + lockKey;
			boolean acquired = redis.setNx(fullKey, String.valueOf(HawkTime.getMillisecond()));
			if (acquired) {
				redis.expire(fullKey, ttlSeconds);
			}
			return acquired;
		}

		@Override
		public void releaseDistributedLock(String lockKey) {
			HawkRedisSession redis = getRedisSession();
			if (redis != null) {
				redis.del("red_coin:lock:" + lockKey);
			}
		}

		@Override
		public void cachePendingOrder(String playerId, String billno, String goodsId, int ttlSeconds) {
			HawkRedisSession redis = getRedisSession();
			if (redis != null) {
				redis.setString("red_coin:pending:" + playerId + ":" + billno, goodsId, ttlSeconds);
			}
		}

		@Override
		public void removePendingOrder(String playerId, String billno) {
			HawkRedisSession redis = getRedisSession();
			if (redis != null) {
				redis.del("red_coin:pending:" + playerId + ":" + billno);
			}
		}

		@Override
		public int getDailyCounter(String key) {
			HawkRedisSession redis = getRedisSession();
			if (redis == null) {
				return -1;
			}
			String val = redis.getString(key);
			if (HawkOSOperator.isEmptyString(val)) {
				return 0;
			}
			try {
				return Integer.parseInt(val);
			} catch (NumberFormatException e) {
				return 0;
			}
		}

		@Override
		public void incrDailyCounter(String key, int delta, int ttlSeconds) {
			HawkRedisSession redis = getRedisSession();
			if (redis != null) {
				redis.increaseBy(key, delta, ttlSeconds);
			}
		}
	}

	public static class RiskCheckResult {
		public final boolean passed;
		public final String reason;

		private RiskCheckResult(boolean passed, String reason) {
			this.passed = passed;
			this.reason = reason;
		}

		public static RiskCheckResult pass() {
			return new RiskCheckResult(true, "ok");
		}

		public static RiskCheckResult reject(String reason) {
			return new RiskCheckResult(false, reason);
		}
	}

	public static class RechargeOrderCreateResult {
		public final boolean success;
		public final int errorCode;
		public final String reason;
		public final String billno;
		public final String goodsId;
		public final String redCoinToken;
		public final String redCoinTokenUrl;

		private RechargeOrderCreateResult(boolean success, int errorCode, String reason,
				String billno, String goodsId, String redCoinToken, String redCoinTokenUrl) {
			this.success = success;
			this.errorCode = errorCode;
			this.reason = reason;
			this.billno = billno;
			this.goodsId = goodsId;
			this.redCoinToken = redCoinToken;
			this.redCoinTokenUrl = redCoinTokenUrl;
		}

		public static RechargeOrderCreateResult success(String billno, String goodsId, String token, String tokenUrl) {
			return new RechargeOrderCreateResult(true, 0, "ok", billno, goodsId, token, tokenUrl);
		}

		public static RechargeOrderCreateResult fail(int errorCode, String reason) {
			return new RechargeOrderCreateResult(false, errorCode, reason, "", "", "", "");
		}
	}

	public static class RechargeDeliverResult {
		public final boolean success;
		public final boolean alreadyDelivered;
		public final String reason;
		public final RedCoinOrderEntity order;

		private RechargeDeliverResult(boolean success, boolean alreadyDelivered, String reason, RedCoinOrderEntity order) {
			this.success = success;
			this.alreadyDelivered = alreadyDelivered;
			this.reason = reason;
			this.order = order;
		}

		public static RechargeDeliverResult delivered(RedCoinOrderEntity order) {
			return new RechargeDeliverResult(true, false, "delivered", order);
		}

		public static RechargeDeliverResult alreadyDelivered(RedCoinOrderEntity order) {
			return new RechargeDeliverResult(true, true, "already_delivered", order);
		}

		public static RechargeDeliverResult fail(String reason) {
			return new RechargeDeliverResult(false, false, reason, null);
		}
	}

	public static class RepairResult {
		public final boolean success;
		public final boolean alreadyDone;
		public final String reason;
		public final RedCoinOrderEntity order;

		private RepairResult(boolean success, boolean alreadyDone, String reason, RedCoinOrderEntity order) {
			this.success = success;
			this.alreadyDone = alreadyDone;
			this.reason = reason;
			this.order = order;
		}

		public static RepairResult repaired(RedCoinOrderEntity order, String reason) {
			return new RepairResult(true, false, reason, order);
		}

		public static RepairResult alreadyDone(RedCoinOrderEntity order) {
			return new RepairResult(true, true, "already_delivered", order);
		}

		public static RepairResult fail(String reason) {
			return new RepairResult(false, false, reason, null);
		}
	}
}
