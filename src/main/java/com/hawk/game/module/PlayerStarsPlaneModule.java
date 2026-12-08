package com.hawk.game.module;

import org.hawk.annotation.MessageHandler;
import org.hawk.annotation.ProtocolHandler;
import org.hawk.app.HawkApp;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.hawk.game.entity.StarsPlaneEntity;
import com.hawk.game.module.starsplane.PlayerStarsPlane;
import com.hawk.game.module.starsplane.StarsPlaneState;
import com.hawk.game.msg.BuildingLevelUpMsg;
import com.hawk.game.player.Player;
import com.hawk.game.player.PlayerModule;
import com.hawk.game.protocol.Const.BuildingType;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.StarsPlaneLocalV1.Command;
import com.hawk.game.protocol.StarsPlaneLocalV1.Query;
import com.hawk.game.protocol.StarsPlaneLocalV1.Result;
import com.hawk.game.protocol.StarsPlaneLocalV1.Sync;
import com.hawk.game.protocol.StarsPlaneLocalV1.WireCode;
import com.hawk.game.protocol.Starsplane.FighterDeployReq;
import com.hawk.game.protocol.Starsplane.FighterLevelUpReq;
import com.hawk.game.protocol.Starsplane.FighterStepUpReq;
import com.hawk.game.protocol.Starsplane.FighterUndeployReq;
import com.hawk.game.protocol.Starsplane.FighterUnlockReq;
import com.hawk.game.protocol.Starsplane.StarsplaneSuitNameChangeReq;
import com.hawk.game.protocol.Starsplane.StarsplaneSuitSwitchReq;
import com.hawk.game.protocol.Status;
import com.hawk.game.util.GameUtil;
import com.hawk.log.LogConst.PowerChangeReason;

/**
 * 星轨战机玩家模块：完整实现官方 ab:19 8条 C2S 协议 + 登录/大本40级主动推送 202100，并保留 310801/310802 只读兼容。
 */
public final class PlayerStarsPlaneModule extends PlayerModule {
	private static final Logger LOG = LoggerFactory.getLogger("Server");

	private long lastCheckTime = 0L;
	private boolean funcUnlocked = false;

	public PlayerStarsPlaneModule(Player player) {
		super(player);
	}

	@Override
	protected boolean onPlayerLogin() {
		try {
			funcUnlocked = PlayerStarsPlane.isFuncUnlocked(player.getCityLevel());
			lastCheckTime = HawkApp.getInstance().getCurrentTime();
			PlayerStarsPlane starsPlane = getStarsPlane();
			if (starsPlane != null) {
				starsPlane.loadEffVal();
				starsPlane.syncToPlayer(player);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
		return true;
	}

	@Override
	public boolean onTick() {
		if (funcUnlocked || player.isInDungeonMap()) {
			return true;
		}
		long now = HawkApp.getInstance().getCurrentTime();
		if (now - lastCheckTime < 2000L) {
			return true;
		}
		lastCheckTime = now;
		if (PlayerStarsPlane.isFuncUnlocked(player.getCityLevel())) {
			onFuncUnlocked();
		}
		return true;
	}

	/**
	 * 大本升级到 40 级时即时解锁并主动推送 STARSPLANE_INFO_SYNC_S (202100)。
	 */
	@MessageHandler
	private boolean onBuildingLevelUp(BuildingLevelUpMsg msg) {
		if (msg == null || msg.getBuildingType() != BuildingType.CONSTRUCTION_FACTORY_VALUE || funcUnlocked) {
			return true;
		}
		int cityLv = Math.max(player.getCityLevel(), msg.getCurLeve());
		if (PlayerStarsPlane.isFuncUnlocked(cityLv)) {
			onFuncUnlocked();
		}
		return true;
	}

	private void onFuncUnlocked() {
		funcUnlocked = true;
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane != null) {
			starsPlane.notifyChange(player, PowerChangeReason.OTHER);
			starsPlane.syncToPlayer(player);
		}
	}

	private PlayerStarsPlane getStarsPlane() {
		StarsPlaneEntity entity = player.getData().getStarsPlaneEntity();
		return entity == null ? null : entity.getStarsPlaneObj();
	}

	private boolean checkFuncUnlocked(int protocolType) {
		if (!funcUnlocked) {
			funcUnlocked = PlayerStarsPlane.isFuncUnlocked(player.getCityLevel());
		}
		if (!funcUnlocked) {
			sendError(protocolType, Status.Error.STARSPLANE_LOCK_STATE_VALUE);
			return false;
		}
		return true;
	}

	// ==================== 官方 8 条 C2S 协议 ====================

	/**
	 * 202101: 星轨机场升级
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_AIRPORT_LEVEL_UP_C_VALUE)
	private boolean onAirportLevelUp(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		int ret = starsPlane.upgradeAirport(
				player.getCityLevel(),
				PlayerStarsPlane.playerCostConsumer(player, protocol.getType()),
				PlayerStarsPlane.playerCostRefunder(player));
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		if (ret == 0) {
			starsPlane.notifyChange(player, PowerChangeReason.OTHER);
			starsPlane.syncToPlayer(player);
			player.responseSuccess(protocol.getType());
		}
		return true;
	}

	/**
	 * 202002: 星轨战机解锁
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_FIGHTER_UNLOCK_C_VALUE)
	private boolean onFighterUnlock(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		FighterUnlockReq req = protocol.parseProtocol(FighterUnlockReq.getDefaultInstance());
		int ret = starsPlane.unlockFighter(
				player.getCityLevel(),
				req.getFighterId(),
				PlayerStarsPlane.playerCostConsumer(player, protocol.getType()),
				PlayerStarsPlane.playerCostRefunder(player));
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		if (ret == 0) {
			starsPlane.notifyChange(player, PowerChangeReason.OTHER);
			starsPlane.syncToPlayer(player);
			player.responseSuccess(protocol.getType());
		}
		return true;
	}

	/**
	 * 202103: 星轨战机升级
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_FIGHTER_LEVEL_UP_C_VALUE)
	private boolean onFighterLevelUp(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		FighterLevelUpReq req = protocol.parseProtocol(FighterLevelUpReq.getDefaultInstance());
		int ret = starsPlane.upgradeFighterLevel(
				player.getCityLevel(),
				req.getFighterId(),
				PlayerStarsPlane.playerCostConsumer(player, protocol.getType()),
				PlayerStarsPlane.playerCostRefunder(player));
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		if (ret == 0) {
			starsPlane.notifyChange(player, PowerChangeReason.OTHER);
			starsPlane.syncToPlayer(player);
			player.responseSuccess(protocol.getType());
		}
		return true;
	}

	/**
	 * 202104: 星轨战机进阶/升星
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_FIGHTER_STEP_UP_C_VALUE)
	private boolean onFighterStepUp(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		FighterStepUpReq req = protocol.parseProtocol(FighterStepUpReq.getDefaultInstance());
		int ret = starsPlane.upgradeFighterStep(
				player.getCityLevel(),
				req.getFighterId(),
				PlayerStarsPlane.playerCostConsumer(player, protocol.getType()),
				PlayerStarsPlane.playerCostRefunder(player));
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		if (ret == 0) {
			starsPlane.notifyChange(player, PowerChangeReason.OTHER);
			starsPlane.syncToPlayer(player);
			player.responseSuccess(protocol.getType());
		}
		return true;
	}

	/**
	 * 202105: 战机部署到编队槽位
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_FIGHTER_DEPLOY_C_VALUE)
	private boolean onFighterDeploy(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		FighterDeployReq req = protocol.parseProtocol(FighterDeployReq.getDefaultInstance());
		int ret = starsPlane.deployFighter(player.getCityLevel(), req.getFighterId(), req.getSlotId());
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		starsPlane.notifyChange(player, null);
		starsPlane.syncToPlayer(player);
		player.responseSuccess(protocol.getType());
		return true;
	}

	/**
	 * 202106: 战机从编队槽位卸下
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_FIGHTER_UNDEPLOY_C_VALUE)
	private boolean onFighterUndeploy(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		FighterUndeployReq req = protocol.parseProtocol(FighterUndeployReq.getDefaultInstance());
		int ret = starsPlane.undeployFighter(
				player.getCityLevel(),
				req.hasFighterId() ? req.getFighterId() : 0,
				req.hasSlotId() ? req.getSlotId() : 0);
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		starsPlane.notifyChange(player, null);
		starsPlane.syncToPlayer(player);
		player.responseSuccess(protocol.getType());
		return true;
	}

	/**
	 * 202107: 切换编队方案
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_SUIT_SWITCH_C_VALUE)
	private boolean onSuitSwitch(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		StarsplaneSuitSwitchReq req = protocol.parseProtocol(StarsplaneSuitSwitchReq.getDefaultInstance());
		int ret = starsPlane.switchSuit(player.getCityLevel(), req.getSuitId());
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		starsPlane.notifyChange(player, null);
		starsPlane.syncToPlayer(player);
		player.responseSuccess(protocol.getType());
		return true;
	}

	/**
	 * 202108: 修改编队方案名
	 */
	@ProtocolHandler(code = HP.code2.STARSPLANE_SUIT_NAME_CHANGE_C_VALUE)
	private boolean onSuitNameChange(HawkProtocol protocol) {
		if (!checkFuncUnlocked(protocol.getType())) {
			return false;
		}
		if (!GameUtil.checkBanMsg(player)) {
			return false;
		}
		PlayerStarsPlane starsPlane = getStarsPlane();
		if (starsPlane == null) {
			sendError(protocol.getType(), Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE);
			return false;
		}
		StarsplaneSuitNameChangeReq req = protocol.parseProtocol(StarsplaneSuitNameChangeReq.getDefaultInstance());
		int ret = starsPlane.changeSuitName(player.getCityLevel(), req.getSuitId(), req.getSuitName());
		if (ret > 0) {
			sendError(protocol.getType(), ret);
			return false;
		}
		starsPlane.syncToPlayer(player);
		player.responseSuccess(protocol.getType());
		return true;
	}

	// ==================== StarsPlaneLocalV1 (310801-310803) 正式读写与能力同步 ====================

	@ProtocolHandler(code = WireCode.STARS_LOCAL_QUERY_C_VALUE)
	public boolean query(HawkProtocol protocol) {
		try {
			Query request = protocol.parseProtocol(Query.getDefaultInstance());
			PlayerStarsPlane starsPlane = getStarsPlane();
			if (starsPlane == null) {
				sendUnavailable(Result.STORAGE_UNAVAILABLE, null);
				return true;
			}
			if (request == null || !request.isInitialized() || request.getSchemaVersion() != StarsPlaneState.VERSION) {
				starsPlane.syncLocalToPlayer(player, Result.INVALID_REQUEST, null);
				return true;
			}
			funcUnlocked = PlayerStarsPlane.isFuncUnlocked(player.getCityLevel());
			starsPlane.syncLocalToPlayer(player, Result.OK, null);
		} catch (RuntimeException e) {
			LOG.error("SLF local query failed for player {}", player.getId(), e);
			sendUnavailable(Result.STORAGE_UNAVAILABLE, null);
		}
		return true;
	}

	@ProtocolHandler(code = WireCode.STARS_LOCAL_MUTATE_C_VALUE)
	public boolean mutate(HawkProtocol protocol) {
		String requestId = null;
		try {
			Command request = protocol.parseProtocol(Command.getDefaultInstance());
			if (request != null && request.hasRequestId()) {
				requestId = request.getRequestId();
			}
			PlayerStarsPlane starsPlane = getStarsPlane();
			if (starsPlane == null) {
				sendUnavailable(Result.STORAGE_UNAVAILABLE, requestId);
				return true;
			}
			if (request == null || !request.isInitialized()) {
				starsPlane.syncLocalToPlayer(player, Result.INVALID_REQUEST, requestId);
				return true;
			}
			PlayerStarsPlane.LocalCommandResult res = starsPlane.executeLocalCommand(
					player.getCityLevel(),
					request,
					PlayerStarsPlane.silentPlayerCostConsumer(player),
					PlayerStarsPlane.playerCostRefunder(player));
			if (res.changed) {
				starsPlane.notifyChange(player, PowerChangeReason.OTHER);
				player.sendProtocol(HawkProtocol.valueOf(
						HP.code2.STARSPLANE_INFO_SYNC_S_VALUE,
						starsPlane.buildInfoSync(PlayerStarsPlane.isFuncUnlocked(player.getCityLevel()))));
			}
			starsPlane.syncLocalToPlayer(player, res.result, requestId);
		} catch (RuntimeException e) {
			LOG.error("SLF local command failed for player {}", player.getId(), e);
			sendUnavailable(Result.STORAGE_UNAVAILABLE, requestId);
		}
		return true;
	}

	private void sendUnavailable(Result result, String requestId) {
		Sync.Builder sync = Sync.newBuilder()
				.setSchemaVersion(StarsPlaneState.VERSION)
				.setResult(result)
				.setAvailable(false)
				.setBaseUnlocked(PlayerStarsPlane.isFuncUnlocked(player.getCityLevel()));
		if (requestId != null && requestId.matches("[A-Za-z0-9_-]{1,64}")) {
			sync.setRequestId(requestId);
		}
		player.sendProtocol(HawkProtocol.valueOf(WireCode.STARS_LOCAL_SYNC_S_VALUE, sync));
	}
}
