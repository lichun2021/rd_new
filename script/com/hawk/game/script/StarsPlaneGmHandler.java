package com.hawk.game.script;

import java.util.Map;
import java.util.Optional;

import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkException;
import org.hawk.script.HawkScript;
import org.hawk.script.HawkScriptHttpInfo;

import com.hawk.game.GsConfig;
import com.hawk.game.config.BuildingCfg;
import com.hawk.game.entity.BuildingBaseEntity;
import com.hawk.game.entity.StarsPlaneEntity;
import com.hawk.game.global.GlobalData;
import com.hawk.game.item.AwardItems;
import com.hawk.game.module.starsplane.PlayerStarsPlane;
import com.hawk.game.module.starsplane.StarsPlaneRules;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Building.BuildingUpdateOperation;
import com.hawk.game.protocol.Const.BuildingStatus;
import com.hawk.game.protocol.Const.BuildingType;
import com.hawk.game.protocol.Const.ItemType;
import com.hawk.game.protocol.Script.ScriptError;
import com.hawk.game.service.BuildingService;
import com.hawk.log.Action;
import com.hawk.log.LogConst.PowerChangeReason;

/**
 * 星轨战机运维测试 GM 脚本（不要修改 script.xml，由主协调器统一注册）。
 *
 * 支持 6 类操作（op 参数）：
 * 1. unlockAirport - 提升大本至解锁等级(40)并主动推送 202100
 * 2. setAirportLv  - 设置星轨机场等级（level=1..300，默认50）
 * 3. unlockFighter - 解锁指定或全部战机（fighterId=1001|1002|1003|all，默认all）
 * 4. maxAll        - 一键解锁大本40 + 满级机场(300) + 全战机满级(70)满星(5★0阶)并编队
 * 5. giveMat       - 发放星轨战机养成材料 7000001/7000002/7100001~7100003（count 默认 100000）
 * 6. reset         - 重置星轨战机数据至初始态（机场1级、方案1、空编队、无战机）
 */
public class StarsPlaneGmHandler extends HawkScript {

	private static final int[] DEFAULT_MAT_IDS = new int[] {
			7000001, 7000002, 7100001, 7100002, 7100003
	};

	@Override
	public String action(Map<String, String> params, HawkScriptHttpInfo httpInfo) {
		if (!GsConfig.getInstance().isDebug()) {
			return HawkScript.failedResponse(SCRIPT_ERROR, "debug mode required");
		}
		try {
			String op = params.getOrDefault("op", params.getOrDefault("action", "")).trim();
			if (op.isEmpty()) {
				return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE,
						"missing op: unlockAirport|setAirportLv|unlockFighter|maxAll|giveMat|reset");
			}

			Player player = GlobalData.getInstance().scriptMakesurePlayer(params);
			if (player == null) {
				return HawkScript.failedResponse(ScriptError.ACCOUNT_NOT_EXIST_VALUE, params.toString());
			}

			StarsPlaneEntity entity = player.getData().getStarsPlaneEntity();
			if (entity == null) {
				return HawkScript.failedResponse(SCRIPT_ERROR, "starsplane entity unavailable");
			}
			PlayerStarsPlane starsPlane = entity.getStarsPlaneObj();

			switch (op) {
			case "unlockAirport":
				return handleUnlockAirport(player, starsPlane);
			case "setAirportLv":
				return handleSetAirportLv(player, starsPlane, params);
			case "unlockFighter":
				return handleUnlockFighter(player, starsPlane, params);
			case "maxAll":
				return handleMaxAll(player, starsPlane);
			case "giveMat":
				return handleGiveMat(player, params);
			case "reset":
				return handleReset(player, starsPlane);
			default:
				return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "unknown op=" + op);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
			return HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE,
					e.getMessage() == null ? e.toString() : e.getMessage());
		}
	}

	private String handleUnlockAirport(Player player, PlayerStarsPlane starsPlane) {
		int targetLevel = StarsPlaneRules.current().unlockBaseLevel();
		upgradeCityToLevel(player, targetLevel);
		starsPlane.notifyChange(player, PowerChangeReason.OTHER);
		starsPlane.syncToPlayer(player);
		return HawkScript.successResponse("unlockAirport ok, playerId=" + player.getId()
				+ ", cityLevel=" + player.getCityLevel()
				+ ", airportLevel=" + starsPlane.getAirportLevel()
				+ ", revision=" + starsPlane.getRevision());
	}

	private String handleSetAirportLv(Player player, PlayerStarsPlane starsPlane, Map<String, String> params) {
		int targetLv = Integer.parseInt(params.getOrDefault("level", "50"));
		starsPlane.gmSetAirportLevel(targetLv);
		starsPlane.notifyChange(player, PowerChangeReason.OTHER);
		starsPlane.syncToPlayer(player);
		return HawkScript.successResponse("setAirportLv ok, playerId=" + player.getId()
				+ ", airportLevel=" + starsPlane.getAirportLevel()
				+ ", airportPower=" + starsPlane.getAirportPower());
	}

	private String handleUnlockFighter(Player player, PlayerStarsPlane starsPlane, Map<String, String> params) {
		String fighterParam = params.getOrDefault("fighterId", "all").trim();
		int unlockedCount = 0;
		if (fighterParam.isEmpty() || "all".equalsIgnoreCase(fighterParam)) {
			for (int cfgId : StarsPlaneRules.current().allFighterIds()) {
				if (starsPlane.gmUnlockFighter(cfgId)) {
					unlockedCount++;
				}
			}
		} else {
			int cfgId = Integer.parseInt(fighterParam);
			if (!starsPlane.gmUnlockFighter(cfgId)) {
				return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "invalid fighterId=" + cfgId);
			}
			unlockedCount = 1;
		}
		starsPlane.notifyChange(player, PowerChangeReason.OTHER);
		starsPlane.syncToPlayer(player);
		return HawkScript.successResponse("unlockFighter ok, playerId=" + player.getId()
				+ ", unlocked=" + unlockedCount
				+ ", totalFighters=" + starsPlane.getFighters().size());
	}

	private String handleMaxAll(Player player, PlayerStarsPlane starsPlane) {
		int targetCity = StarsPlaneRules.current().unlockBaseLevel();
		if (player.getCityLevel() < targetCity) {
			upgradeCityToLevel(player, targetCity);
		}
		starsPlane.gmMaxAll();
		starsPlane.notifyChange(player, PowerChangeReason.OTHER);
		starsPlane.syncToPlayer(player);
		return HawkScript.successResponse("maxAll ok, playerId=" + player.getId()
				+ ", airportLevel=" + starsPlane.getAirportLevel()
				+ ", airportPower=" + starsPlane.getAirportPower()
				+ ", fightPower=" + starsPlane.getFightPower()
				+ ", revision=" + starsPlane.getRevision());
	}

	private String handleGiveMat(Player player, Map<String, String> params) {
		int count = Math.max(1, Integer.parseInt(params.getOrDefault("count", "100000")));
		String itemIdStr = params.getOrDefault("itemId", "").trim();
		AwardItems award = AwardItems.valueOf();
		if (!itemIdStr.isEmpty()) {
			int itemId = Integer.parseInt(itemIdStr);
			award.addItem(ItemType.TOOL_VALUE, itemId, count);
		} else {
			for (int itemId : DEFAULT_MAT_IDS) {
				award.addItem(ItemType.TOOL_VALUE, itemId, count);
			}
		}
		award.rewardTakeAffectAndPush(player, Action.GM_AWARD, true);
		return HawkScript.successResponse("giveMat ok, playerId=" + player.getId() + ", count=" + count);
	}

	private String handleReset(Player player, PlayerStarsPlane starsPlane) {
		starsPlane.gmReset();
		starsPlane.notifyChange(player, PowerChangeReason.OTHER);
		starsPlane.syncToPlayer(player);
		return HawkScript.successResponse("reset ok, playerId=" + player.getId()
				+ ", revision=" + starsPlane.getRevision());
	}

	private void upgradeCityToLevel(Player player, int targetLevel) {
		Optional<BuildingBaseEntity> op = player.getData().getBuildingEntities().stream()
				.filter(e -> e.getStatus() != BuildingStatus.BUILDING_CREATING_VALUE)
				.filter(e -> e.getType() == BuildingType.CONSTRUCTION_FACTORY_VALUE)
				.findAny();
		if (!op.isPresent()) {
			return;
		}
		BuildingBaseEntity city = op.get();
		int guard = 0;
		while (guard++ < 200) {
			BuildingCfg curCfg = HawkConfigManager.getInstance().getConfigByKey(BuildingCfg.class, city.getBuildingCfgId());
			if (curCfg == null || curCfg.getLevel() >= targetLevel) {
				break;
			}
			BuildingCfg nextCfg = HawkConfigManager.getInstance().getConfigByKey(BuildingCfg.class, curCfg.getPostStage());
			if (nextCfg == null || nextCfg.getBuildType() != BuildingType.CONSTRUCTION_FACTORY_VALUE) {
				break;
			}
			BuildingService.getInstance().buildingUpgrade(player, city, BuildingUpdateOperation.BUILDING_UPDATE_IMMIDIATELY);
		}
		player.refreshPowerElectric(PowerChangeReason.BUILD_LVUP);
	}
}
