package com.hawk.activity.type.impl.alliancerush;

import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.ActivityAllianceRush;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Status;
import org.hawk.annotation.ProtocolHandler;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.result.Result;

/**
 * 联盟冲刺协议处理器
 *
 * @author Frank
 * @date 2025/9/5
 */
public class AllianceRushHandler extends ActivityProtocolHandler {
	
	/**
	 * 请求联盟冲刺信息
	 */
	@ProtocolHandler(code = HP.code2.ALLIANCE_RUSH_INFO_REQ_VALUE)
	public void syncActivityDataInfo(HawkProtocol protocol, String playerId) {
		AllianceRushActivity activity = this.getActivity(ActivityType.ALLIANCE_RUSH);
		if (activity == null) {
			HawkLog.logPrintln("AllianceRushHandler pageInfo failed, activity not exist, playerId: {}", playerId);
			return;
		}
		
		activity.syncActivityDataInfo(playerId);
	}
	
	/**
	 * 请求领取联盟冲刺奖励
	 */
	@ProtocolHandler(code = HP.code2.GET_ALLIANCE_RUSH_REWARD_REQ_VALUE)
	public void reqRushReward(HawkProtocol protocol, String playerId) {
		AllianceRushActivity activity = this.getActivity(ActivityType.ALLIANCE_RUSH);
		if (activity == null) {
			HawkLog.logPrintln("AllianceRushHandler receive failed, activity not exist, playerId: {}", playerId);
			return;
		}

		Result<?> result = activity.reqRushReward(playerId);
		if (result.isFail()) {
			sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
		} else {
			// 通用成功返回
			responseSuccess(playerId, HP.code2.GET_ALLIANCE_RUSH_REWARD_REQ_VALUE);
		}
	}
	
	/**
	 * 请求联盟冲刺转盘抽奖
	 */
	@ProtocolHandler(code = HP.code2.ALLIANCE_RUSH_POINT_WHEEL_DRAW_REQ_VALUE)
	public void reqWheelDraw(HawkProtocol protocol, String playerId) {
		AllianceRushActivity activity = this.getActivity(ActivityType.ALLIANCE_RUSH);
		if (activity == null) {
			HawkLog.logPrintln("AllianceRushHandler abandon failed, activity not exist, playerId: {}", playerId);
			return;
		}

		ActivityAllianceRush.AllianceRushPointWheelDrawReq drawReq = protocol.parseProtocol(ActivityAllianceRush.AllianceRushPointWheelDrawReq.getDefaultInstance());
		int drawCount = drawReq.getDrawCount();
		Result<?> result = activity.reqWheelDraw(playerId, drawCount);
		if (result.isFail()) {
			sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
		}
	}
	
}
