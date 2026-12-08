package com.hawk.activity.type.impl.coinFestival;

import java.util.Optional;

import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;

import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.CoinFestival.CoinFestivalBattlePassRewardReq;
import com.hawk.game.protocol.CoinFestival.CoinFestivalRankReq;
import com.hawk.game.protocol.CoinFestival.CoinFestivalShopBuyReq;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Status;

/**
 * 活动409（币享周年）协议处理器（64950 ~ 64955）
 */
public class CoinFestivalHandler extends ActivityProtocolHandler {

	private CoinFestivalActivity resolveActivity() {
		ActivityType type = ActivityType.getType(Activity.ActivityType.COIN_FESTIVAL_409_VALUE);
		if (type != null) {
			CoinFestivalActivity activity = getActivity(type);
			if (activity != null) {
				return activity;
			}
		}
		Optional<ActivityBase> op = ActivityManager.getInstance().getActivity(Activity.ActivityType.COIN_FESTIVAL_409_VALUE);
		if (op.isPresent() && op.get() instanceof CoinFestivalActivity) {
			return (CoinFestivalActivity) op.get();
		}
		return null;
	}

	/**
	 * 64950 请求币享周年主界面信息 -> 推送 64951
	 */
	@ProtocolHandler(code = HP.code2.COIN_FESTIVAL_PAGE_INFO_REQ_VALUE)
	public void onPageInfoReq(HawkProtocol protocol, String playerId) {
		CoinFestivalActivity activity = resolveActivity();
		if (activity == null || !activity.isShow(playerId)) {
			sendErrorAndBreak(playerId, protocol.getType(), Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE);
			return;
		}
		activity.syncActivityDataInfo(playerId);
	}

	/**
	 * 64952 请求领取军火战令等级奖励
	 */
	@ProtocolHandler(code = HP.code2.COIN_FESTIVAL_BATTLE_PASS_REWARD_REQ_VALUE)
	public void onBattlePassRewardReq(HawkProtocol protocol, String playerId) {
		CoinFestivalActivity activity = resolveActivity();
		if (activity == null || !activity.isOpening(playerId)) {
			sendErrorAndBreak(playerId, protocol.getType(), Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE);
			return;
		}
		CoinFestivalBattlePassRewardReq req = protocol.parseProtocol(CoinFestivalBattlePassRewardReq.getDefaultInstance());
		int result = activity.takeBattlePassReward(playerId, req.getLevel());
		if (result != 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}

	/**
	 * 64953 请求限时商城购买（免费/道具消耗商品）
	 */
	@ProtocolHandler(code = HP.code2.COIN_FESTIVAL_SHOP_BUY_REQ_VALUE)
	public void onShopBuyReq(HawkProtocol protocol, String playerId) {
		CoinFestivalActivity activity = resolveActivity();
		if (activity == null || !activity.isOpening(playerId)) {
			sendErrorAndBreak(playerId, protocol.getType(), Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE);
			return;
		}
		CoinFestivalShopBuyReq req = protocol.parseProtocol(CoinFestivalShopBuyReq.getDefaultInstance());
		int result = activity.buyShopItem(playerId, req.getCfgId(), req.getCount());
		if (result != 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}

	/**
	 * 64954 请求币享周年排行榜 -> 推送 64955
	 */
	@ProtocolHandler(code = HP.code2.COIN_FESTIVAL_RANK_REQ_VALUE)
	public void onRankReq(HawkProtocol protocol, String playerId) {
		CoinFestivalActivity activity = resolveActivity();
		if (activity == null || !activity.isShow(playerId)) {
			sendErrorAndBreak(playerId, protocol.getType(), Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE);
			return;
		}
		CoinFestivalRankReq req = protocol.parseProtocol(CoinFestivalRankReq.getDefaultInstance());
		int result = activity.reqRankInfo(playerId, req.getRankType());
		if (result != 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}
}
