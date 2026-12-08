package com.hawk.activity.type.impl.seasonImmgration;

import java.util.Optional;

import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;

import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationActionReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationApplyReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationCancenlReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationCostReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationDealApplyCrossReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationDealApplyReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationServerRankReq;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationStrengthLimitEditReq;
import com.hawk.game.protocol.HP;

/**
 * 活动 410（赛季移民）协议处理器
 * 完整覆盖 ab:19 官方 17 条协议（HP.code2 207031 ~ 207051）：
 *   - 207031 SEASON_IMMGRATION_MAIN_INFO_REQ -> 207032 SEASON_IMMGRATION_MAIN_INFO_RESP
 *   - 207033 SEASON_IMMGRATION_SERVER_DATA_REQ -> 207034 SEASON_IMMGRATION_SERVER_DATA_RESP
 *   - 207035 SEASON_IMMGRATION_SERVER_RANK_REQ -> 207036 SEASON_IMMGRATION_SERVER_RANK_RESP (Rank.HPPushRank)
 *   - 207037 SEASON_IMMGRATION_SERVER_ADD_APPLY_REQ
 *   - 207039 SEASON_IMMGRATION_SERVER_DEL_APPLY_REQ (PBSeasonImmgrationCancenlReq)
 *   - 207041 SEASON_IMMGRATION_SERVER_DEAL_APPLY_REQ (PBSeasonImmgrationDealApplyReq.palyerId)
 *   - 207043 SEASON_IMMGRATION_STRENGTH_LIMIT_EDIT_REQ
 *   - 207044 SEASON_IMMGRATION_SERVER_ACTION_REQ
 *   - 207045 SEASON_IMMGRATION_SERVER_RECORD_REQ -> 207046 SEASON_IMMGRATION_SERVER_RECORD_RESP
 *   - 207047 SEASON_IMMGRATION_COST_REQ -> 207048 SEASON_IMMGRATION_COST_RESP
 *   - 207050 SEASON_IMMGRATION_CROSS_MEMBER_APP_UPATE_REQ
 *   - 207051 SEASON_IMMGRATION_CROSS_MEMBER_APP_DEAL_REQ
 */
public class SeasonImmgrationHandler extends ActivityProtocolHandler {

	private SeasonImmgrationActivity getSeasonActivity() {
		Optional<ActivityBase> op = ActivityManager.getInstance()
				.getGameActivityByType(Activity.ActivityType.SEASON_IMMGRATION_VALUE);
		if (op.isPresent() && op.get() instanceof SeasonImmgrationActivity) {
			return (SeasonImmgrationActivity) op.get();
		}
		return null;
	}

	/** 207031：主界面信息请求 -> 207032 */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_MAIN_INFO_REQ_VALUE)
	public void onMainInfoReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		activity.sendMainInfo(playerId);
	}

	/** 207033：目标区服列表数据请求 -> 207034 */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_DATA_REQ_VALUE)
	public void onServerDataReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null || activity.isActivityClose(playerId)) {
			return;
		}
		activity.sendServerDataList(playerId);
	}

	/** 207035：目标区服实力排行榜请求 -> 207036 (Rank.HPPushRank) */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_RANK_REQ_VALUE)
	public void onServerRankReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null || activity.isActivityClose(playerId)) {
			return;
		}
		PBSeasonImmgrationServerRankReq req = protocol.parseProtocol(PBSeasonImmgrationServerRankReq.getDefaultInstance());
		activity.sendServerRankInfo(playerId, req.getServerId());
	}

	/** 207037：发起移民申请 */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_ADD_APPLY_REQ_VALUE)
	public void onAddApplyReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		PBSeasonImmgrationApplyReq req = protocol.parseProtocol(PBSeasonImmgrationApplyReq.getDefaultInstance());
		int errCode = activity.onAddApply(playerId, req.getServerId());
		if (errCode > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), errCode);
			return;
		}
		responseSuccess(playerId, protocol.getType());
	}

	/** 207039：取消待审批移民申请（保留官方消息名 PBSeasonImmgrationCancenlReq） */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_DEL_APPLY_REQ_VALUE)
	public void onDelApplyReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		PBSeasonImmgrationCancenlReq req = protocol.parseProtocol(PBSeasonImmgrationCancenlReq.getDefaultInstance());
		int errCode = activity.onDelApply(playerId, req.getServerId());
		if (errCode > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), errCode);
			return;
		}
		responseSuccess(playerId, protocol.getType());
	}

	/** 207041：执行官审批转入申请（保留官方字段名 palyerId） */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_DEAL_APPLY_REQ_VALUE)
	public void onDealApplyReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		PBSeasonImmgrationDealApplyReq req = protocol.parseProtocol(PBSeasonImmgrationDealApplyReq.getDefaultInstance());
		int errCode = activity.onDealApply(playerId, req.getPalyerId(), req.getType());
		if (errCode > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), errCode);
			return;
		}
		responseSuccess(playerId, protocol.getType());
	}

	/** 207043：执行官修改本服最低实力强度要求 */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_STRENGTH_LIMIT_EDIT_REQ_VALUE)
	public void onStrengthLimitEditReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		PBSeasonImmgrationStrengthLimitEditReq req = protocol
				.parseProtocol(PBSeasonImmgrationStrengthLimitEditReq.getDefaultInstance());
		int errCode = activity.onEditStrengthLimit(playerId, req.getStrengthLimit());
		if (errCode > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), errCode);
			return;
		}
		responseSuccess(playerId, protocol.getType());
	}

	/** 207044：执行赛季移民（触发安全移民两阶段事务） */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_ACTION_REQ_VALUE)
	public void onServerActionReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		PBSeasonImmgrationActionReq req = protocol.parseProtocol(PBSeasonImmgrationActionReq.getDefaultInstance());
		int errCode = activity.onExecuteImmgrationAction(playerId, req.getServerId());
		if (errCode > 0) {
			sendErrorAndBreak(playerId, protocol.getType(), errCode);
			return;
		}
		responseSuccess(playerId, protocol.getType());
	}

	/** 207045：查询本服迁入/迁出记录 -> 207046 */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_SERVER_RECORD_REQ_VALUE)
	public void onServerRecordReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null || activity.isActivityClose(playerId)) {
			return;
		}
		activity.sendServerRecords(playerId);
	}

	/** 207047：实时查询去目标服所需赛季移民令 -> 207048 */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_COST_REQ_VALUE)
	public void onCostReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null || activity.isActivityClose(playerId)) {
			return;
		}
		PBSeasonImmgrationCostReq req = protocol.parseProtocol(PBSeasonImmgrationCostReq.getDefaultInstance());
		activity.sendImmgrationCost(playerId, req.getServerId());
	}

	/** 207050：跨服成员申请变更通知（保留官方拼写 SEASON_IMMGRATION_CROSS_MEMBER_APP_UPATE_REQ） */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_CROSS_MEMBER_APP_UPATE_REQ_VALUE)
	public void onCrossMemberAppUpdateReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		activity.onCrossMemberAppUpdate();
	}

	/** 207051：跨服成员审批结果通知（同步申请状态 + 发放 2026090701 / 2026090702 邮件） */
	@ProtocolHandler(code = HP.code2.SEASON_IMMGRATION_CROSS_MEMBER_APP_DEAL_REQ_VALUE)
	public void onCrossMemberAppDealReq(HawkProtocol protocol, String playerId) {
		SeasonImmgrationActivity activity = getSeasonActivity();
		if (activity == null) {
			return;
		}
		PBSeasonImmgrationDealApplyCrossReq req = protocol
				.parseProtocol(PBSeasonImmgrationDealApplyCrossReq.getDefaultInstance());
		activity.onCrossMemberAppDeal(req.getServerId(), req.getPalyerId(), req.getType());
	}
}
