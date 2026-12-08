package com.hawk.game.script;

import java.util.Map;

import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;
import org.hawk.script.HawkScript;
import org.hawk.script.HawkScriptHttpInfo;

import com.hawk.activity.type.impl.seasonImmgration.SeasonImmgrationActivity;
import com.hawk.activity.type.impl.seasonImmgration.SeasonImmgrationServerData;
import com.hawk.activity.type.impl.seasonImmgration.cfg.SeasonImmgrationKVCfg;
import com.hawk.game.GsConfig;
import com.hawk.game.global.GlobalData;
import com.hawk.game.item.AwardItems;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.ItemType;
import com.hawk.game.protocol.Script.ScriptError;
import com.hawk.game.service.ImmgrationService;
import com.hawk.gamelib.GameConst;
import com.hawk.log.Action;

/**
 * 活动 410（赛季移民）运维测试 GM 脚本（无需修改 script.xml，支持动态脚本调用）
 *
 * 支持操作（op 参数）：
 * 1. giveItem    - 发放赛季移民令 21065003（参数：playerId, count=100）
 * 2. queryServer - 查询指定服或本服额度、初始实力、预占与执行官（参数：serverId 可选, termId 可选）
 * 3. resetApply  - 强制切换/重置玩家申请状态或已移民标记（参数：playerId, tarServerId 可选, state=-1删除/0待审批/1已通过, clearImmgrated=true|false）
 * 4. rollback    - 手动触发指定玩家赛季移民回滚与解锁（参数：playerId, reason 可选）
 * 5. setLeader   - 测试辅助：设置本服/指定服移民执行官（参数：playerId, serverId 可选, termId 可选）
 *
 * 调用示例：
 *   localhost:8080/script/seasonImmgrationGm?op=giveItem&playerId=xxx&count=500
 *   localhost:8080/script/seasonImmgrationGm?op=queryServer&serverId=10001
 *   localhost:8080/script/seasonImmgrationGm?op=resetApply&playerId=xxx&tarServerId=10001&state=1&clearImmgrated=true
 *   localhost:8080/script/seasonImmgrationGm?op=rollback&playerId=xxx&reason=ops_unlock
 */
public class SeasonImmgrationGmHandler extends HawkScript {

	private static final int ITEM_SEASON_IMMGRATION = 21065003;

	@Override
	public String action(Map<String, String> params, HawkScriptHttpInfo httpInfo) {
		try {
			String op = params.getOrDefault("op", params.getOrDefault("action", "")).trim();
			if (op.isEmpty()) {
				return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE,
						"missing op: giveItem|queryServer|resetApply|rollback|setLeader");
			}

			switch (op) {
				case "giveItem":
					return handleGiveItem(params);
				case "queryServer":
					return handleQueryServer(params);
				case "resetApply":
				case "setState":
					return handleResetApply(params);
				case "rollback":
				case "unlock":
					return handleRollback(params);
				case "setLeader":
					return handleSetLeader(params);
				default:
					return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "unknown op=" + op);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
			return HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE, e.getMessage() == null ? e.toString() : e.getMessage());
		}
	}

	private String handleGiveItem(Map<String, String> params) {
		Player player = GlobalData.getInstance().scriptMakesurePlayer(params);
		if (player == null) {
			return HawkScript.failedResponse(ScriptError.ACCOUNT_NOT_EXIST_VALUE, params.toString());
		}
		int count = 100;
		String countStr = params.get("count");
		if (!HawkOSOperator.isEmptyString(countStr)) {
			count = Math.max(1, Integer.parseInt(countStr.trim()));
		}
		SeasonImmgrationKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(SeasonImmgrationKVCfg.class);
		int itemId = kvCfg != null ? kvCfg.getCostItemId() : ITEM_SEASON_IMMGRATION;
		int itemType = ItemType.TOOL_VALUE * GameConst.ITEM_TYPE_BASE;

		AwardItems awardItems = AwardItems.valueOf();
		awardItems.addItem(itemType, itemId, count);
		awardItems.rewardTakeAffectAndPush(player, Action.IMMGRATION);
		return HawkScript.successResponse("giveItem ok, playerId=" + player.getId()
				+ ", itemId=" + itemId + ", count=" + count);
	}

	private String handleQueryServer(Map<String, String> params) {
		SeasonImmgrationActivity activity = ImmgrationService.getInstance().getSeasonImmgrationActivity();
		if (activity == null) {
			return HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE, "SeasonImmgrationActivity not registered/active");
		}
		String serverId = params.getOrDefault("serverId", GsConfig.getInstance().getServerId()).trim();
		int termId = resolveTermId(params, activity);
		SeasonImmgrationServerData data = activity.getOrInitServerData(termId, serverId);
		if (data == null) {
			return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE,
					"server not found in termId=" + termId + ", serverId=" + serverId);
		}
		return HawkScript.successResponse("termId=" + termId
				+ ", state=" + activity.getCurrentState()
				+ ", serverId=" + data.getServerId()
				+ ", serverStrength=" + data.getServerStrength()
				+ ", serverStrengthMax=" + data.getServerStrengthMax()
				+ ", strengthLimit=" + data.getImmgrationStrengthLimit()
				+ ", immgrationValue=" + data.getImmgrationValue()
				+ ", availableValue=" + data.getAvailableImmgrationValue()
				+ ", cnt=" + data.getImmgrationCnt() + "/" + data.getImmgrationCntLimit()
				+ ", reservedCnt=" + data.getReservedCnt()
				+ ", reservedStrength=" + data.getReservedStrength()
				+ ", leaderId=" + data.getLeaderId()
				+ ", leaderName=" + data.getLeaderName()
				+ ", leaderLocked=" + data.isLeaderLocked());
	}

	private String handleResetApply(Map<String, String> params) {
		Player player = GlobalData.getInstance().scriptMakesurePlayer(params);
		if (player == null) {
			return HawkScript.failedResponse(ScriptError.ACCOUNT_NOT_EXIST_VALUE, params.toString());
		}
		SeasonImmgrationActivity activity = ImmgrationService.getInstance().getSeasonImmgrationActivity();
		if (activity == null) {
			return HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE, "SeasonImmgrationActivity not registered/active");
		}
		int termId = resolveTermId(params, activity);
		String tarServerId = params.getOrDefault("tarServerId", "").trim();
		int targetState = -1;
		if (!HawkOSOperator.isEmptyString(params.get("state"))) {
			targetState = Integer.parseInt(params.get("state").trim());
		}
		boolean clearImmgrated = Boolean.parseBoolean(params.getOrDefault("clearImmgrated", "false").trim());
		activity.gmResetPlayerApplyState(termId, player.getId(), tarServerId, targetState, clearImmgrated);
		return HawkScript.successResponse("resetApply ok, termId=" + termId
				+ ", playerId=" + player.getId()
				+ ", tarServerId=" + tarServerId
				+ ", targetState=" + targetState
				+ ", clearImmgrated=" + clearImmgrated);
	}

	private String handleRollback(Map<String, String> params) {
		String playerId = params.getOrDefault("playerId", "").trim();
		if (HawkOSOperator.isEmptyString(playerId)) {
			Player player = GlobalData.getInstance().scriptMakesurePlayer(params);
			if (player != null) {
				playerId = player.getId();
			}
		}
		if (HawkOSOperator.isEmptyString(playerId)) {
			return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "missing playerId");
		}
		String reason = params.getOrDefault("reason", "gm_manual_rollback").trim();
		String detail = ImmgrationService.getInstance().manualRollbackAndUnlock(playerId, reason);
		return HawkScript.successResponse("rollback ok: " + detail);
	}

	private String handleSetLeader(Map<String, String> params) {
		Player player = GlobalData.getInstance().scriptMakesurePlayer(params);
		if (player == null) {
			return HawkScript.failedResponse(ScriptError.ACCOUNT_NOT_EXIST_VALUE, params.toString());
		}
		SeasonImmgrationActivity activity = ImmgrationService.getInstance().getSeasonImmgrationActivity();
		if (activity == null) {
			return HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE, "SeasonImmgrationActivity not registered/active");
		}
		int termId = resolveTermId(params, activity);
		String serverId = params.getOrDefault("serverId", GsConfig.getInstance().getServerId()).trim();
		boolean ok = activity.gmSetServerLeader(termId, serverId, player.getId(), player.getName());
		return ok
				? HawkScript.successResponse("setLeader ok, termId=" + termId + ", serverId=" + serverId + ", leaderId=" + player.getId())
				: HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE, "setLeader failed for serverId=" + serverId);
	}

	private int resolveTermId(Map<String, String> params, SeasonImmgrationActivity activity) {
		String termStr = params.get("termId");
		if (!HawkOSOperator.isEmptyString(termStr)) {
			return Integer.parseInt(termStr.trim());
		}
		int active = activity.getActiveTermId();
		return active > 0 ? active : 1;
	}
}
