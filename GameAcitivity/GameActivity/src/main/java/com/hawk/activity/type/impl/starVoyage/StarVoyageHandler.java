package com.hawk.activity.type.impl.starVoyage;

import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.result.Result;

import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Status;

/**
 * 活动 408（星轨溯源）协议处理器
 *
 * <p>处理 {@code HP.code2.STAR_VOYAGE_DRAW_REQ (205051)}，
 * 推送 {@code HP.code2.STAR_VOYAGE_DRAW_RESP (205052)} 与
 * {@code HP.code2.STAR_VOYAGE_INFO_RESP (205050)}。
 */
public class StarVoyageHandler extends ActivityProtocolHandler {

	protected StarVoyageActivity getStarVoyageActivity() {
		ActivityType type = ActivityType.getType(Activity.ActivityType.STAR_VOYAGE_408_VALUE);
		if (type == null) {
			return null;
		}
		return getActivity(type);
	}

	@ProtocolHandler(code = HP.code2.STAR_VOYAGE_DRAW_REQ_VALUE)
	public boolean onDrawReq(HawkProtocol protocol, String playerId) {
		StarVoyageActivity activity = getStarVoyageActivity();
		if (activity == null) {
			sendErrorAndBreak(playerId, protocol.getType(), Status.Error.ACTIVITY_NOT_OPEN_VALUE);
			return false;
		}
		Result<Integer> result = activity.onDraw(playerId, protocol.getType());
		if (result.isFail()) {
			if (result.getStatus() != StarVoyageActivity.STATUS_CONSUME_ALREADY_HANDLED) {
				sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
			}
			return false;
		}
		return true;
	}
}
