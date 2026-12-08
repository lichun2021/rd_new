package com.hawk.game.script;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.hawk.config.HawkConfigManager;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;
import org.hawk.script.HawkScript;
import org.hawk.script.HawkScriptHttpInfo;

import com.hawk.game.config.BuildingCfg;
import com.hawk.game.entity.BuildingBaseEntity;
import com.hawk.game.global.GlobalData;
import com.hawk.game.item.AwardItems;
import com.hawk.game.module.PlayerHeroModule;
import com.hawk.game.module.plantsoldier.strengthen.PlantSoldierSchool;
import com.hawk.game.module.plantsoldier.strengthen.general.GeneralRankService;
import com.hawk.game.module.plantsoldier.strengthen.general.GeneralServiceCfg;
import com.hawk.game.module.plantsoldier.strengthen.general.PlantSoldierGeneral;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.PlantSoldierMilitary;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.PlantSoldierMilitaryChip;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.cfg.PlantSoldierMilitaryChipCfg;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Building.BuildingUpdateOperation;
import com.hawk.game.protocol.Const.BuildingStatus;
import com.hawk.game.protocol.Const.BuildingType;
import com.hawk.game.protocol.Const.ItemType;
import com.hawk.game.protocol.Const.SoldierType;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantSwitchType;
import com.hawk.game.protocol.Script.ScriptError;
import com.hawk.game.service.BuildingService;
import com.hawk.log.Action;
import com.hawk.log.LogConst.PowerChangeReason;

/**
 * 泰能战士将官强化运维测试 GM 脚本
 *
 * 支持 9 类操作（op 参数）：
 * 1. colonel5    - 指定/全部兵种尉官+校官满 5 阶
 * 2. barracks12  - 主城与 4 大兵营（2011/2012/2013/2014）升至 12 星
 * 3. unlock      - 开启指定/全部兵种将官阶段
 * 4. setLevel    - 单模块设级（soldierType=1..8, group=1..5, level=0..100）
 * 5. maxGroup    - 单模块满级（soldierType=1..8, group=1..5）
 * 6. maxAll      - 指定/全部兵种将官满 5 阶
 * 7. giveMat     - 发放将官材料 21065001 / 21065002
 * 8. rollback    - 回退将官进度并自动卸任失格英雄官职（11522~11526）与刷新 WorldPoint
 * 9. reload      - 重载 GeneralServiceCfg 开关配置
 *
 * 示例：
 * localhost:8080/script/plantSoldierGeneral?op=reload
 * localhost:8080/script/plantSoldierGeneral?playerId=xxx&op=maxAll
 * localhost:8080/script/plantSoldierGeneral?playerId=xxx&op=setLevel&soldierType=1&group=2&level=50
 * localhost:8080/script/plantSoldierGeneral?playerId=xxx&op=rollback&targetRank=0
 */
public class PlantSoldierGeneralGmHandler extends HawkScript {

	private static final int ITEM_HUI_JIN = 21065001;
	private static final int ITEM_GENERAL_CORE = 21065002;
	private static final int TARGET_HONOR_12 = 12;

	@Override
	public String action(Map<String, String> params, HawkScriptHttpInfo httpInfo) {
		try {
			String op = params.getOrDefault("op", params.getOrDefault("action", "")).trim();
			if (op.isEmpty()) {
				return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE,
						"missing op: colonel5|barracks12|unlock|setLevel|maxGroup|maxAll|giveMat|rollback|reload");
			}

			if ("reload".equalsIgnoreCase(op)) {
				return handleReload();
			}

			Player player = GlobalData.getInstance().scriptMakesurePlayer(params);
			if (player == null) {
				return HawkScript.failedResponse(ScriptError.ACCOUNT_NOT_EXIST_VALUE, params.toString());
			}

			switch (op) {
				case "colonel5":
					return handleColonel5(player, params);
				case "barracks12":
					return handleBarracks12(player);
				case "unlock":
					return handleUnlock(player, params);
				case "setLevel":
					return handleSetLevel(player, params);
				case "maxGroup":
					return handleMaxGroup(player, params);
				case "maxAll":
					return handleMaxAll(player, params);
				case "giveMat":
					return handleGiveMat(player, params);
				case "rollback":
					return handleRollback(player, params);
				default:
					return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "unknown op=" + op);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
			return HawkScript.failedResponse(ScriptError.EXCEPTION_VALUE, e.getMessage() == null ? e.toString() : e.getMessage());
		}
	}

	private String handleReload() {
		GeneralServiceCfg cfg = GeneralServiceCfg.reload();
		boolean available = GeneralServiceCfg.gate().isAvailable();
		return HawkScript.successResponse("reload ok, cfgLoaded=" + (cfg != null)
				+ ", writeEnabled=" + (cfg != null && cfg.isWriteEnabled())
				+ ", available=" + available
				+ ", status=" + GeneralServiceCfg.status());
	}

	private String handleColonel5(Player player, Map<String, String> params) {
		PlantSoldierSchool school = player.getPlantSoldierSchool();
		List<SoldierType> targets = resolveSoldiers(params, true);
		for (SoldierType soldierType : targets) {
			maxMilitary(school.getSoldierMilitaryByType(soldierType));
			maxMilitary(school.getSoldierMilitary3ByType(soldierType));
		}
		school.setChanged(true);
		school.notifyChange(null);
		GeneralRankService.refreshWorldPoint(player);
		return HawkScript.successResponse("colonel5 ok, soldiers=" + targets.size()
				+ ", maxPlantMilitaryLevel=" + player.getMaxSoldierPlantMilitaryLevel());
	}

	private void maxMilitary(PlantSoldierMilitary military) {
		if (military == null) {
			return;
		}
		military.setUnlock(true);
		for (PlantSoldierMilitaryChip chip : military.getChips()) {
			while (chip.getNextCfg() != null) {
				PlantSoldierMilitaryChipCfg nextCfg = chip.getNextCfg();
				chip.setCfgId(nextCfg.getId());
			}
		}
		military.notifyChange();
	}

	private String handleBarracks12(Player player) {
		int[] buildTypes = new int[] {
				BuildingType.CONSTRUCTION_FACTORY_VALUE,
				BuildingType.BARRACKS_VALUE,
				BuildingType.WAR_FACTORY_VALUE,
				BuildingType.REMOTE_FIRE_FACTORY_VALUE,
				BuildingType.AIR_FORCE_COMMAND_VALUE
		};
		for (int buildType : buildTypes) {
			BuildingBaseEntity entity = findBuilding(player, buildType);
			if (entity == null) {
				BuildingCfg initCfg = HawkConfigManager.getInstance().getConfigByKey(BuildingCfg.class, buildType * 100 + 1);
				if (initCfg != null) {
					entity = player.getData().createBuildingEntity(initCfg, "1", false);
					BuildingService.getInstance().createBuildingFinish(player, entity,
							BuildingUpdateOperation.BUILDING_UPDATE_IMMIDIATELY, HP.code.BUILDING_CREATE_PUSH_VALUE);
				}
			}
			if (entity != null) {
				upgradeBuildingToHonor(player, entity, TARGET_HONOR_12);
			}
		}
		player.refreshPowerElectric(PowerChangeReason.BUILD_LVUP);
		PlantSoldierSchool school = player.getPlantSoldierSchool();
		school.checkUnlock();
		school.notifyChange(null);
		player.sendProtocol(HawkProtocol.valueOf(HP.code2.PLANT_SOLDIER_SYNC, school.toPBobj().toBuilder()));
		return HawkScript.successResponse("barracks12 ok, playerId=" + player.getId());
	}

	private BuildingBaseEntity findBuilding(Player player, int buildType) {
		Optional<BuildingBaseEntity> op = player.getData().getBuildingEntities().stream()
				.filter(e -> e.getStatus() != BuildingStatus.BUILDING_CREATING_VALUE)
				.filter(e -> e.getType() == buildType)
				.findAny();
		return op.orElse(null);
	}

	private void upgradeBuildingToHonor(Player player, BuildingBaseEntity entity, int targetHonor) {
		int guard = 0;
		while (guard++ < 500) {
			BuildingCfg curCfg = HawkConfigManager.getInstance().getConfigByKey(BuildingCfg.class, entity.getBuildingCfgId());
			if (curCfg == null || curCfg.getHonor() >= targetHonor) {
				break;
			}
			BuildingCfg nextCfg = HawkConfigManager.getInstance().getConfigByKey(BuildingCfg.class, curCfg.getPostStage());
			if (nextCfg == null || nextCfg.getBuildType() != entity.getType()) {
				break;
			}
			BuildingService.getInstance().buildingUpgrade(player, entity, BuildingUpdateOperation.BUILDING_UPDATE_IMMIDIATELY);
		}
	}

	private String handleUnlock(Player player, Map<String, String> params) {
		PlantSoldierSchool school = player.getPlantSoldierSchool();
		List<SoldierType> targets = resolveSoldiers(params, true);
		for (SoldierType soldierType : targets) {
			PlantSoldierGeneral general = school.getSoldierGeneralByType(soldierType);
			if (general == null) {
				continue;
			}
			if (!general.isUnlock()) {
				general.resetState(true, general.getState().getLevels());
				general.notifyChange();
			}
		}
		school.setChanged(true);
		school.notifyChange(null);
		return HawkScript.successResponse("unlock ok, soldiers=" + targets.size());
	}

	private String handleSetLevel(Player player, Map<String, String> params) {
		SoldierType soldierType = parseSingleSoldier(params);
		int group = parseIntRange(params.get("group"), 1, 5, "group");
		int level = parseIntRange(params.get("level"), 0, 100, "level");

		PlantSoldierSchool school = player.getPlantSoldierSchool();
		PlantSoldierGeneral general = school.getSoldierGeneralByType(soldierType);
		if (general == null) {
			return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "general not found");
		}
		int beforeRank = general.getRank();
		int[] levels = general.getState().getLevels();
		if (level > 0) {
			for (int i = 0; i < group - 1; i++) {
				levels[i] = 100;
			}
			levels[group - 1] = level;
			if (level < 100) {
				for (int i = group; i < 5; i++) {
					levels[i] = 0;
				}
			}
		} else {
			levels[group - 1] = 0;
			for (int i = group; i < 5; i++) {
				levels[i] = 0;
			}
		}
		boolean unlock = true;
		if ("false".equalsIgnoreCase(params.get("unlock")) && Arrays.stream(levels).allMatch(v -> v == 0)) {
			unlock = false;
		}
		general.resetState(unlock, levels);
		if (general.getRank() >= 5) {
			GeneralRankService.defaultAppearance(school, soldierType, general.getRank());
		}
		general.notifyChange();
		school.notifyChange(soldierType);
		GeneralRankService.onRankChanged(player, soldierType, beforeRank, general.getRank());
		GeneralRankService.refreshWorldPoint(player);
		int unappointed = PlayerHeroModule.recheckPlantMilitaryHeroOffices(player);
		return HawkScript.successResponse("setLevel ok, soldierType=" + soldierType.getNumber()
				+ ", group=" + group + ", level=" + level + ", levels=" + Arrays.toString(general.getState().getLevels())
				+ ", rank=" + general.getRank() + ", maxLevel=" + player.getMaxSoldierPlantMilitaryLevel()
				+ ", unappointedHeroes=" + unappointed);
	}

	private String handleMaxGroup(Player player, Map<String, String> params) {
		SoldierType soldierType = parseSingleSoldier(params);
		int group = parseIntRange(params.get("group"), 1, 5, "group");

		PlantSoldierSchool school = player.getPlantSoldierSchool();
		PlantSoldierGeneral general = school.getSoldierGeneralByType(soldierType);
		if (general == null) {
			return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "general not found");
		}
		int beforeRank = general.getRank();
		int[] levels = general.getState().getLevels();
		for (int i = 0; i < group; i++) {
			levels[i] = 100;
		}
		general.resetState(true, levels);
		if (general.getRank() >= 5) {
			GeneralRankService.defaultAppearance(school, soldierType, general.getRank());
		}
		general.notifyChange();
		school.notifyChange(soldierType);
		GeneralRankService.onRankChanged(player, soldierType, beforeRank, general.getRank());
		GeneralRankService.refreshWorldPoint(player);
		return HawkScript.successResponse("maxGroup ok, soldierType=" + soldierType.getNumber()
				+ ", group=" + group + ", rank=" + general.getRank()
				+ ", maxLevel=" + player.getMaxSoldierPlantMilitaryLevel());
	}

	private String handleMaxAll(Player player, Map<String, String> params) {
		PlantSoldierSchool school = player.getPlantSoldierSchool();
		List<SoldierType> targets = resolveSoldiers(params, true);
		int[] maxLevels = new int[] { 100, 100, 100, 100, 100 };
		for (SoldierType soldierType : targets) {
			PlantSoldierGeneral general = school.getSoldierGeneralByType(soldierType);
			if (general == null) {
				continue;
			}
			int beforeRank = general.getRank();
			general.resetState(true, maxLevels);
			GeneralRankService.defaultAppearance(school, soldierType, general.getRank());
			general.notifyChange();
			GeneralRankService.onRankChanged(player, soldierType, beforeRank, general.getRank());
		}
		school.setChanged(true);
		school.notifyChange(null);
		GeneralRankService.refreshWorldPoint(player);
		return HawkScript.successResponse("maxAll ok, soldiers=" + targets.size()
				+ ", maxLevel=" + player.getMaxSoldierPlantMilitaryLevel());
	}

	private String handleGiveMat(Player player, Map<String, String> params) {
		long defaultCount = parsePositiveLong(params.getOrDefault("count", "100000"), 100000L);
		long count1 = params.containsKey("count1") ? parseNonNegativeLong(params.get("count1"), defaultCount) : defaultCount;
		long count2 = params.containsKey("count2") ? parseNonNegativeLong(params.get("count2"), defaultCount) : defaultCount;

		String itemIdParam = params.get("itemId");
		AwardItems award = AwardItems.valueOf();
		if (itemIdParam != null && !itemIdParam.trim().isEmpty()) {
			int itemId = Integer.parseInt(itemIdParam.trim());
			if (itemId != ITEM_HUI_JIN && itemId != ITEM_GENERAL_CORE) {
				return HawkScript.failedResponse(ScriptError.PARAMS_ERROR_VALUE, "only 21065001 or 21065002 allowed");
			}
			award.addItem(ItemType.TOOL_VALUE, itemId, defaultCount);
		} else {
			if (count1 > 0) {
				award.addItem(ItemType.TOOL_VALUE, ITEM_HUI_JIN, count1);
			}
			if (count2 > 0) {
				award.addItem(ItemType.TOOL_VALUE, ITEM_GENERAL_CORE, count2);
			}
		}
		award.rewardTakeAffectAndPush(player, Action.PLANTSOLDIER_MILITARY_UPGRADE);
		return HawkScript.successResponse("giveMat ok, 21065001=" + count1 + ", 21065002=" + count2);
	}

	private String handleRollback(Player player, Map<String, String> params) {
		PlantSoldierSchool school = player.getPlantSoldierSchool();
		List<SoldierType> targets = resolveSoldiers(params, true);
		int targetRank = parseIntRange(params.getOrDefault("targetRank", "0"), 0, 5, "targetRank");
		boolean keepUnlock = "true".equalsIgnoreCase(params.get("keepUnlock"));

		int[] targetLevels = new int[5];
		for (int i = 0; i < targetRank; i++) {
			targetLevels[i] = 100;
		}
		boolean targetUnlock = targetRank > 0 || keepUnlock;

		for (SoldierType soldierType : targets) {
			PlantSoldierGeneral general = school.getSoldierGeneralByType(soldierType);
			if (general == null) {
				continue;
			}
			int beforeRank = general.getRank();
			general.resetState(targetUnlock, targetLevels);
			general.notifyChange();
			GeneralRankService.onRankChanged(player, soldierType, beforeRank, general.getRank());
		}

		// 若回退后没有任何兵种达到校官5阶或将官5阶，重置非法外显开关
		if (player.getMaxSoldierPlantMilitaryLevel() < 10 && school.getSwitchMap() != null) {
			school.getSwitchMap().remove(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE);
			school.getSwitchMap().remove(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_OUT_SHOW_VALUE);
		}

		school.setChanged(true);
		school.notifyChange(null);
		int unappointed = PlayerHeroModule.recheckPlantMilitaryHeroOffices(player);
		GeneralRankService.refreshWorldPoint(player);
		return HawkScript.successResponse("rollback ok, soldiers=" + targets.size()
				+ ", targetRank=" + targetRank
				+ ", maxLevel=" + player.getMaxSoldierPlantMilitaryLevel()
				+ ", unappointedHeroes=" + unappointed);
	}

	private List<SoldierType> resolveSoldiers(Map<String, String> params, boolean defaultAll) {
		String raw = params.get("soldierType");
		if (raw == null || raw.trim().isEmpty() || "0".equals(raw.trim()) || "all".equalsIgnoreCase(raw.trim())) {
			List<SoldierType> all = new ArrayList<>(8);
			for (int i = 1; i <= 8; i++) {
				SoldierType st = SoldierType.valueOf(i);
				if (st != null) {
					all.add(st);
				}
			}
			return all;
		}
		int num = parseIntRange(raw, 1, 8, "soldierType");
		List<SoldierType> single = new ArrayList<>(1);
		single.add(SoldierType.valueOf(num));
		return single;
	}

	private SoldierType parseSingleSoldier(Map<String, String> params) {
		int num = parseIntRange(params.get("soldierType"), 1, 8, "soldierType");
		SoldierType st = SoldierType.valueOf(num);
		if (st == null) {
			throw new IllegalArgumentException("invalid soldierType=" + num);
		}
		return st;
	}

	private int parseIntRange(String raw, int min, int max, String name) {
		if (raw == null || raw.trim().isEmpty()) {
			throw new IllegalArgumentException("missing " + name);
		}
		int value = Integer.parseInt(raw.trim());
		if (value < min || value > max) {
			throw new IllegalArgumentException(name + " out of range [" + min + "," + max + "]: " + value);
		}
		return value;
	}

	private long parsePositiveLong(String raw, long fallback) {
		if (raw == null || raw.trim().isEmpty()) {
			return fallback;
		}
		long val = Long.parseLong(raw.trim());
		if (val <= 0) {
			throw new IllegalArgumentException("count must be positive: " + val);
		}
		return val;
	}

	private long parseNonNegativeLong(String raw, long fallback) {
		if (raw == null || raw.trim().isEmpty()) {
			return fallback;
		}
		long val = Long.parseLong(raw.trim());
		if (val < 0) {
			throw new IllegalArgumentException("count must be non-negative: " + val);
		}
		return val;
	}
}
