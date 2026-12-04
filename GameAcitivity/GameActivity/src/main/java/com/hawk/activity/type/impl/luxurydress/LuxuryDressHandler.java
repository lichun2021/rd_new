package com.hawk.activity.type.impl.luxurydress;

import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;
import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Activity.LuxuryDressDrawReq;
import com.hawk.game.protocol.Activity.LuxuryDressExchangeReq;
import com.hawk.game.protocol.Activity.LuxuryDressShopBuyReq;

/**
 * 天奢装扮投放
 *
 * @author lating
 */
public class LuxuryDressHandler extends ActivityProtocolHandler {
	
	/**
	 * 活动信息请求
	 * @param protocol
	 * @param playerId
	 */
	@ProtocolHandler(code = HP.code2.LUXURY_DRESS_INFO_C_VALUE)
	public void onPlayerReqInfo(HawkProtocol protocol, String playerId){
		LuxuryDressActivity activity = getActivity(ActivityType.LUXURY_DRESS);
		if(activity == null || !activity.isOpening(playerId)){
			return;
		}
		activity.syncActivityDataInfo(playerId);
	}

	/**
	 * 商店兑换
	 * @param protocol
	 * @param playerId
	 */
	@ProtocolHandler(code = HP.code2.LUXURY_DRESS_EXCHANGE_C_VALUE)
	public void onShopExchange(HawkProtocol protocol, String playerId){
		LuxuryDressActivity activity = getActivity(ActivityType.LUXURY_DRESS);
		if(activity == null || !activity.isOpening(playerId)){
			return;
		}
		
		LuxuryDressExchangeReq req = protocol.parseProtocol(LuxuryDressExchangeReq.getDefaultInstance());
		int result = activity.onShopExchange(playerId, req.getExchangeId(), req.getCount());
		if (result > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}
	
	/**
	 * 商店购买
	 * @param protocol
	 * @param playerId
	 */
	@ProtocolHandler(code = HP.code2.LUXURY_DRESS_BUY_C_VALUE)
	public void onShopBuy(HawkProtocol protocol, String playerId){
		LuxuryDressActivity activity = getActivity(ActivityType.LUXURY_DRESS);
		if(activity == null || !activity.isOpening(playerId)){
			return;
		}
		
		LuxuryDressShopBuyReq req = protocol.parseProtocol(LuxuryDressShopBuyReq.getDefaultInstance());
		int result = activity.onShopBuy(playerId, req.getShopId(), req.getCount());
		if (result > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}
	
	/**
	 * 活动抽奖
	 * @param protocol
	 * @param playerId
	 */
	@ProtocolHandler(code = HP.code2.LUXURY_DRESS_DRAW_C_VALUE)
	public void onActivityDraw(HawkProtocol protocol, String playerId){
		LuxuryDressActivity activity = getActivity(ActivityType.LUXURY_DRESS);
		if(activity == null || !activity.isOpening(playerId)){
			return;
		}
		
		LuxuryDressDrawReq req = protocol.parseProtocol(LuxuryDressDrawReq.getDefaultInstance());
		int result = activity.onDraw(playerId, req.getTimes());
		if (result > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}
	
	/**
	 * 领取每日免费奖励
	 * @param protocol
	 * @param playerId
	 */
	@ProtocolHandler(code = HP.code2.LUXURY_DRESS_FREE_AWARD_C_VALUE)
	public void onFreeRecieve(HawkProtocol protocol, String playerId){
		LuxuryDressActivity activity = getActivity(ActivityType.LUXURY_DRESS);
		if(activity == null || !activity.isOpening(playerId)){
			return;
		}
		int result = activity.recieveDailyReward(playerId);
		if (result > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), result);
		}
	}
	
}
