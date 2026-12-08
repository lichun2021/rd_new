package com.hawk.game.script;

import java.util.List;
import java.util.Map;

import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;
import org.hawk.script.HawkScript;
import org.hawk.script.HawkScriptHttpInfo;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.event.impl.CoinFestivalConsumeEvent;
import com.hawk.activity.event.impl.CoinFestivalRechargeEvent;
import com.hawk.game.config.PayCoinCfg;
import com.hawk.game.entity.RedCoinOrderEntity;
import com.hawk.game.global.GlobalData;
import com.hawk.game.item.AwardItems;
import com.hawk.game.item.ConsumeItems;
import com.hawk.game.player.Player;
import com.hawk.game.recharge.RedCoinService;
import com.hawk.game.recharge.RedCoinService.RechargeDeliverResult;
import com.hawk.game.recharge.RedCoinService.RechargeOrderCreateResult;
import com.hawk.game.recharge.RedCoinService.RepairResult;
import com.hawk.log.Action;

/**
 * 红警币 GM 调试与运维脚本（不修改 script.xml，按脚本热加载使用）
 * 支持操作（action）：
 * - add: 发放红警币 (playerId, count, [triggerEvent=1])
 * - sub: 扣除红警币 (playerId, count, [triggerEvent=1])
 * - balance: 查询红警币余额 (playerId)
 * - simRecharge: 模拟红警币下单并到账 (playerId, goodsId, [note])
 * - repair: 按单号补单修复 (playerId, billno, [refund=1], [note])
 * - query: 查询订单流水 (playerId 或 billno, [limit])
 */
public class RedCoinGmHandler extends HawkScript {

	@Override
	public String action(Map<String, String> params, HawkScriptHttpInfo httpInfo) {
		String action = params.get("action");
		if (HawkOSOperator.isEmptyString(action)) {
			return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "missing param: action (add|sub|balance|simRecharge|repair|query)");
		}

		if ("query".equalsIgnoreCase(action)) {
			return handleQuery(params);
		}

		String playerId = params.get("playerId");
		if (HawkOSOperator.isEmptyString(playerId)) {
			return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "missing param: playerId");
		}
		Player player = GlobalData.getInstance().makesurePlayer(playerId);
		if (player == null) {
			return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "player not found: " + playerId);
		}

		if ("balance".equalsIgnoreCase(action)) {
			JSONObject ret = new JSONObject();
			ret.put("playerId", playerId);
			ret.put("balance", RedCoinService.getInstance().getBalance(player));
			return HawkScript.successResponse(ret.toJSONString());
		}

		if ("add".equalsIgnoreCase(action)) {
			int count = parsePositiveInt(params.get("count"));
			if (count <= 0) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "invalid count");
			}
			AwardItems award = AwardItems.valueOf(RedCoinService.RED_COIN_AWARD_PREFIX + count);
			award.rewardTakeAffectAndPush(player, Action.RECHARGE_BUY_GIFT, true);
			if ("1".equals(params.get("triggerEvent"))) {
				ActivityManager.getInstance().postEvent(new CoinFestivalRechargeEvent(playerId, count, "gm_add"));
			}
			JSONObject ret = new JSONObject();
			ret.put("playerId", playerId);
			ret.put("added", count);
			ret.put("balance", RedCoinService.getInstance().getBalance(player));
			return HawkScript.successResponse(ret.toJSONString());
		}

		if ("sub".equalsIgnoreCase(action)) {
			int count = parsePositiveInt(params.get("count"));
			if (count <= 0) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "invalid count");
			}
			ConsumeItems consume = ConsumeItems.valueOf();
			consume.addItemConsume(RedCoinService.RED_COIN_ITEM_ID, count);
			if (!consume.checkConsume(player)) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "insufficient red coin balance");
			}
			consume.consumeAndPush(player, Action.RECHARGE_BUY_GIFT);
			if ("1".equals(params.get("triggerEvent"))) {
				ActivityManager.getInstance().postEvent(new CoinFestivalConsumeEvent(playerId, count, "gm_sub"));
			}
			JSONObject ret = new JSONObject();
			ret.put("playerId", playerId);
			ret.put("subbed", count);
			ret.put("balance", RedCoinService.getInstance().getBalance(player));
			return HawkScript.successResponse(ret.toJSONString());
		}

		if ("simRecharge".equalsIgnoreCase(action)) {
			String goodsId = params.get("goodsId");
			PayCoinCfg coinCfg = HawkConfigManager.getInstance().getConfigByKey(PayCoinCfg.class, goodsId);
			if (coinCfg == null) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "pay_coin goods not found: " + goodsId);
			}
			String note = HawkOSOperator.isEmptyString(params.get("note")) ? "gm_sim" : params.get("note");
			RechargeOrderCreateResult created = RedCoinService.getInstance().createRechargeOrder(player, coinCfg);
			if (!created.success) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "create order failed: " + created.reason);
			}
			RechargeDeliverResult delivered = RedCoinService.getInstance().confirmPaidAndDeliver(player, created.billno, note);
			JSONObject ret = new JSONObject();
			ret.put("billno", created.billno);
			ret.put("success", delivered.success);
			ret.put("reason", delivered.reason);
			ret.put("balance", RedCoinService.getInstance().getBalance(player));
			return delivered.success
					? HawkScript.successResponse(ret.toJSONString())
					: HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, ret.toJSONString());
		}

		if ("repair".equalsIgnoreCase(action)) {
			String billno = params.get("billno");
			if (HawkOSOperator.isEmptyString(billno)) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "missing param: billno");
			}
			boolean refundIfConsumePending = !"0".equals(params.get("refund"));
			String note = HawkOSOperator.isEmptyString(params.get("note")) ? "gm_repair" : params.get("note");
			RepairResult result = RedCoinService.getInstance().repairOrder(player, billno, note, refundIfConsumePending);
			JSONObject ret = new JSONObject();
			ret.put("billno", billno);
			ret.put("success", result.success);
			ret.put("alreadyDone", result.alreadyDone);
			ret.put("reason", result.reason);
			ret.put("balance", RedCoinService.getInstance().getBalance(player));
			return result.success
					? HawkScript.successResponse(ret.toJSONString())
					: HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, ret.toJSONString());
		}

		return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "unsupported action: " + action);
	}

	private String handleQuery(Map<String, String> params) {
		String billno = params.get("billno");
		if (!HawkOSOperator.isEmptyString(billno)) {
			RedCoinOrderEntity order = RedCoinService.getInstance().queryOrderByBillno(billno);
			if (order == null) {
				return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "order not found: " + billno);
			}
			return HawkScript.successResponse(toOrderJson(order).toJSONString());
		}
		String playerId = params.get("playerId");
		if (HawkOSOperator.isEmptyString(playerId)) {
			return HawkScript.failedResponse(HawkScript.SCRIPT_ERROR, "missing param: playerId or billno");
		}
		int limit = parsePositiveInt(params.get("limit"));
		List<RedCoinOrderEntity> orders = RedCoinService.getInstance().queryOrdersByPlayer(playerId, limit > 0 ? limit : 50);
		JSONArray arr = new JSONArray();
		for (RedCoinOrderEntity order : orders) {
			arr.add(toOrderJson(order));
		}
		return HawkScript.successResponse(arr.toJSONString());
	}

	private static JSONObject toOrderJson(RedCoinOrderEntity order) {
		JSONObject obj = new JSONObject();
		obj.put("billno", order.getBillno());
		obj.put("orderType", order.getOrderType());
		obj.put("status", order.getStatus());
		obj.put("playerId", order.getPlayerId());
		obj.put("goodsId", order.getGoodsId());
		obj.put("payMoney", order.getPayMoney());
		obj.put("coinAmount", order.getCoinAmount());
		obj.put("riskNote", order.getRiskNote());
		obj.put("orderTime", order.getOrderTime());
		return obj;
	}

	private static int parsePositiveInt(String val) {
		if (HawkOSOperator.isEmptyString(val)) {
			return 0;
		}
		try {
			return Integer.parseInt(val.trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
