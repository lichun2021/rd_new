package com.hawk.game.module.starsplane;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.hawk.game.battle.BattleTroop;
import com.hawk.game.battle.effect.impl.starsplane.StarsPlaneBattleRuntime;
import com.hawk.game.config.StarsPlaneBattleConstCfg;
import com.hawk.game.entity.StarsPlaneEntity;
import com.hawk.game.global.GlobalData;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.GuildWar.GuildWarSingleInfo;
import com.hawk.game.protocol.GuildWar.GuildWarTeamInfo;
import com.hawk.game.protocol.StarsPlaneLocalV1.CombatCapabilities;
import com.hawk.game.protocol.StarsPlaneLocalV1.CombatReport;
import com.hawk.game.protocol.StarsPlaneLocalV1.EffectValue;
import com.hawk.game.protocol.StarsPlaneLocalV1.Fighter;
import com.hawk.game.protocol.StarsPlaneLocalV1.FighterSnapshot;
import com.hawk.game.protocol.StarsPlaneLocalV1.MarchSelection;
import com.hawk.game.protocol.StarsPlaneLocalV1.MemberSnapshot;
import com.hawk.game.protocol.StarsPlaneLocalV1.TeamSnapshot;
import com.hawk.game.protocol.Status;
import com.hawk.game.protocol.World.WorldPointType;
import com.hawk.game.util.EffectParams;
import com.hawk.game.world.WorldMarch;
import com.hawk.game.world.WorldMarchService;
import com.hawk.game.world.march.IWorldMarch;

/**
 * 星轨战机 StarsPlaneLocalV1 战斗能力、出征方案校验、行军/集结/战报不可变快照统一服务。
 *
 * 严格遵循客户端 2026-12-08 合同约束：
 * 1. 所有 required 字段必须显式赋值（含 0 / false / ""），确保 isInitialized() 恒为 true；
 * 2. activationPpm 使用百万分率 0..1_000_000；
 * 3. TeamSnapshot.commanderLimit 固定 16，contributors 去重且全为 active=true，数量 <= activeCommanders <= min(16, totalCommanders)；
 * 4. 历史战报与在途行军仅读取冻结快照，不因玩家后续改编队/改培养或热更配置而变动。
 */
public final class StarsPlaneSnapshotService {
	public static final int CONTRACT_VERSION = 1;
	public static final int COMMANDER_LIMIT = 16;
	public static final String EXTRA_KEY_SNAPSHOT = "spv1";
	public static final String EXTRA_KEY_NONE = "spv1_none";

	private static final int MAX_PPM = 1_000_000;

	private static final Comparator<MemberSnapshot> CONTRIBUTOR_ORDER = (a, b) -> {
		int cmp = Integer.compare(b.getControl(), a.getControl());
		if (cmp != 0) {
			return cmp;
		}
		cmp = Integer.compare(b.getFightersCount(), a.getFightersCount());
		if (cmp != 0) {
			return cmp;
		}
		return a.getPlayerId().compareTo(b.getPlayerId());
	};

	private StarsPlaneSnapshotService() {
	}

	public static final class SelectionCheckResult {
		public final boolean ok;
		public final int errorCode;
		public final boolean revisionConflict;
		public final MemberSnapshot snapshot;

		private SelectionCheckResult(boolean ok, int errorCode, boolean revisionConflict, MemberSnapshot snapshot) {
			this.ok = ok;
			this.errorCode = errorCode;
			this.revisionConflict = revisionConflict;
			this.snapshot = snapshot;
		}

		public static SelectionCheckResult success(MemberSnapshot snapshot) {
			return new SelectionCheckResult(true, 0, false, snapshot);
		}

		public static SelectionCheckResult fail(int errorCode, boolean revisionConflict) {
			return new SelectionCheckResult(false, errorCode, revisionConflict, null);
		}
	}

	public static CombatCapabilities buildCombatCapabilities(StarsPlaneBattleConstCfg cfg) {
		StarsPlaneBattleConstCfg activeCfg = cfg != null ? cfg : StarsPlaneBattleConstCfg.getInstance();
		boolean marchAvailable = activeCfg != null && activeCfg.isMarchAvailable();
		CombatCapabilities.Builder cap = CombatCapabilities.newBuilder()
				.setContractVersion(CONTRACT_VERSION)
				.setMarchAvailable(marchAvailable);
		if (marchAvailable) {
			cap.addAllAllowedMarchTypes(activeCfg.getAllowedMarchTypeList());
		}
		return cap.build();
	}

	public static SelectionCheckResult validateAndBuildMarchSnapshot(Player player, int marchType,
			MarchSelection selection) {
		return validateAndBuildMarchSnapshot(player, marchType, selection, StarsPlaneBattleConstCfg.getInstance());
	}

	public static SelectionCheckResult validateAndBuildMarchSnapshot(Player player, int marchType,
			MarchSelection selection, StarsPlaneBattleConstCfg cfg) {
		if (player == null || player.getData() == null) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_LOCK_STATE_VALUE, false);
		}
		StarsPlaneEntity entity = player.getData().getStarsPlaneEntity();
		PlayerStarsPlane starsPlane = entity == null ? null : entity.getStarsPlaneObj();
		return validateAndBuildMarchSnapshot(
				player.getId(), player.getCityLevel(), starsPlane, marchType, selection, cfg);
	}

	public static SelectionCheckResult validateAndBuildMarchSnapshot(String playerId, int cityLevel,
			PlayerStarsPlane starsPlane, int marchType, MarchSelection selection, StarsPlaneBattleConstCfg cfg) {
		StarsPlaneBattleConstCfg activeCfg = cfg != null ? cfg : StarsPlaneBattleConstCfg.getInstance();
		if (activeCfg == null || !activeCfg.isMarchAvailable()) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_LOCK_STATE_VALUE, false);
		}
		if (marchType > 0 && !activeCfg.isMarchTypeAllowed(marchType)) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_SUIT_ERROR_VALUE, false);
		}
		if (selection == null || !selection.isInitialized()
				|| selection.getContractVersion() != CONTRACT_VERSION
				|| !selection.getUnknownFields().asMap().isEmpty()) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_SUIT_ERROR_VALUE, false);
		}
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel) || starsPlane == null) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_LOCK_STATE_VALUE, false);
		}
		int planId = selection.getPlanId();
		if (planId < 1 || planId > rules.planCount()) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_SUIT_ERROR_VALUE, false);
		}
		if (selection.getExpectedRevision() != starsPlane.getRevision()) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_SUIT_ERROR_VALUE, true);
		}
		PlayerStarsPlane.SuitData suit = starsPlane.getSuit(planId);
		if (suit == null) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_SUIT_ERROR_VALUE, false);
		}
		List<StarsPlaneRules.Fighter> owned = new ArrayList<>();
		for (PlayerStarsPlane.FighterData f : starsPlane.getFighters()) {
			owned.add(f.toRuleFighter());
		}
		try {
			rules.validatePlan(starsPlane.getAirportLevel(), suit.getSlots(), owned);
		} catch (IllegalArgumentException ex) {
			return SelectionCheckResult.fail(Status.Error.STARSPLANE_SUIT_ERROR_VALUE, false);
		}
		MemberSnapshot snapshot = buildMemberSnapshot(playerId, starsPlane, planId, true, false, activeCfg);
		return SelectionCheckResult.success(snapshot);
	}

	/**
	 * 从玩家当前状态与指定方案构建冻结成员快照（适用于出征冻结、守城快照、遗留兼容回退）。
	 */
	public static MemberSnapshot buildMemberSnapshot(String playerId, PlayerStarsPlane starsPlane, int planId,
			boolean active, boolean controlTriggered, StarsPlaneBattleConstCfg cfg) {
		if (starsPlane == null) {
			return null;
		}
		StarsPlaneRules rules = StarsPlaneRules.current();
		StarsPlaneBattleConstCfg activeCfg = cfg != null ? cfg : StarsPlaneBattleConstCfg.getInstance();
		int resolvedPlanId = (planId >= 1 && planId <= rules.planCount()) ? planId : starsPlane.getCurrSuit();
		if (resolvedPlanId < 1 || resolvedPlanId > rules.planCount()) {
			resolvedPlanId = 1;
		}
		PlayerStarsPlane.SuitData suit = starsPlane.getSuit(resolvedPlanId);
		int airportLevel = starsPlane.getAirportLevel();

		List<FighterSnapshot> fighterSnapshots = new ArrayList<>(StarsPlaneRules.SLOT_COUNT);
		Map<Integer, Double> skillEffects = new TreeMap<>();
		Set<Integer> seenCfgIds = new HashSet<>();
		if (suit != null) {
			for (int slot = 1; slot <= StarsPlaneRules.SLOT_COUNT; slot++) {
				if (!rules.slotUnlocked(airportLevel, slot)) {
					continue;
				}
				int cfgId = suit.getSlotFighter(slot);
				if (cfgId <= 0 || !seenCfgIds.add(cfgId)) {
					continue;
				}
				PlayerStarsPlane.FighterData fd = starsPlane.getFighter(cfgId);
				if (fd == null) {
					continue;
				}
				StarsPlaneRules.Stats stats = rules.fighter(fd.toRuleFighter());
				Fighter fighterPb = Fighter.newBuilder()
						.setCfgId(fd.getCfgId())
						.setLevel(fd.getLevel())
						.setStarLevel(fd.getStarLevel())
						.setStepLevel(fd.getStepLevel())
						.build();
				fighterSnapshots.add(FighterSnapshot.newBuilder()
						.setSlot(slot)
						.setFighter(fighterPb)
						.setSkillLevel(Math.max(0, stats.skillLevel))
						.build());
				for (Map.Entry<Integer, Double> e : stats.skillEffects.entrySet()) {
					skillEffects.merge(e.getKey(), e.getValue(), Double::sum);
				}
			}
		}

		int control = Math.max(0, starsPlane.getEffVal(EffType.EFF_90000_VALUE, EffectParams.getDefaultVal()));
		int eff90001 = Math.max(0, starsPlane.getEffVal(EffType.EFF_90001_VALUE, EffectParams.getDefaultVal()));
		int eff90002 = Math.max(0, starsPlane.getEffVal(EffType.EFF_90002_VALUE, EffectParams.getDefaultVal()));
		int mastery = calcMasteryValue(activeCfg, controlTriggered, eff90001, eff90002);
		int activationPpm = fighterSnapshots.isEmpty()
				? 0
				: calcActivationPpm(activeCfg, controlTriggered, eff90001);
		boolean effectiveActive = active && (control > 0 || !fighterSnapshots.isEmpty());

		MemberSnapshot.Builder builder = MemberSnapshot.newBuilder()
				.setContractVersion(CONTRACT_VERSION)
				.setPlayerId(playerId == null ? "" : playerId)
				.setPlanId(resolvedPlanId)
				.setRevision(Math.max(0, starsPlane.getRevision()))
				.setActive(effectiveActive)
				.setControl(control)
				.setMastery(mastery)
				.setActivationPpm(activationPpm);
		for (FighterSnapshot fs : fighterSnapshots) {
			builder.addFighters(fs);
		}
		for (Map.Entry<Integer, Double> e : skillEffects.entrySet()) {
			int intVal = (int) Math.round(e.getValue());
			if (intVal != 0) {
				builder.addEffects(EffectValue.newBuilder()
						.setEffectId(e.getKey())
						.setValue(intVal));
			}
		}
		return builder.build();
	}

	/**
	 * 基于既有冻结成员快照（如出征快照）在守城/遗留出征路径构建快照，若玩家未解锁且无数据则返回 null。
	 */
	public static MemberSnapshot buildPlayerDefaultSnapshot(Player player, EffectParams effParams,
			boolean controlTriggered, StarsPlaneBattleConstCfg cfg) {
		if (player == null || player.getData() == null) {
			return null;
		}
		if (effParams != null && effParams.getStarsPlaneSnapshot() != null) {
			return effParams.getStarsPlaneSnapshot();
		}
		if (effParams != null && effParams.isStarsPlaneExplicitlyCleared()) {
			return null;
		}
		if (!PlayerStarsPlane.isFuncUnlocked(player.getCityLevel())) {
			return null;
		}
		StarsPlaneEntity entity = player.getData().getStarsPlaneEntity();
		if (entity == null) {
			return null;
		}
		PlayerStarsPlane sp = entity.getStarsPlaneObj();
		int planId = (effParams != null && effParams.getStarsplaneSuit() > 0)
				? effParams.getStarsplaneSuit()
				: sp.getCurrSuit();
		MemberSnapshot snap = buildMemberSnapshot(player.getId(), sp, planId, true, controlTriggered, cfg);
		if (snap == null || (snap.getControl() <= 0 && snap.getFightersCount() == 0)) {
			return null;
		}
		return snap;
	}

	/**
	 * 保持冻结战机/方案/控制值不变，仅按服务端队伍筛选与战斗掌控结果刷新 active/mastery/activationPpm。
	 */
	public static MemberSnapshot withFinalStatus(MemberSnapshot base, boolean active, boolean controlTriggered,
			int extraEff90001, int extraEff90002, StarsPlaneBattleConstCfg cfg) {
		if (base == null) {
			return null;
		}
		StarsPlaneBattleConstCfg activeCfg = cfg != null ? cfg : StarsPlaneBattleConstCfg.getInstance();
		int mastery = calcMasteryValue(activeCfg, controlTriggered, extraEff90001, extraEff90002);
		int activationPpm = base.getFightersCount() == 0
				? 0
				: calcActivationPpm(activeCfg, controlTriggered, extraEff90001);
		return base.toBuilder()
				.setContractVersion(CONTRACT_VERSION)
				.setActive(active)
				.setMastery(mastery)
				.setActivationPpm(activationPpm)
				.build();
	}

	public static int calcMasteryValue(StarsPlaneBattleConstCfg cfg, boolean controlTriggered,
			int eff90001, int eff90002) {
		long sum = Math.max(0L, eff90001) + Math.max(0L, eff90002);
		if (controlTriggered && cfg != null) {
			sum += Math.max(0L, cfg.getControlDamageBonus());
		}
		return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, sum));
	}

	public static int calcActivationPpm(StarsPlaneBattleConstCfg cfg, boolean controlTriggered, int eff90001) {
		if (cfg == null || !cfg.isBattleEnabled()) {
			return 0;
		}
		int myriabit = StarsPlaneBattleRuntime.calcTriggerProb(cfg, controlTriggered, eff90001);
		long ppm = myriabit * 100L;
		return (int) Math.max(0L, Math.min(MAX_PPM, ppm));
	}

	/**
	 * 服务端权威集结/战斗队伍汇总：按控制值降序最多选 16 名不重复指挥官作为生效 contributors。
	 */
	public static TeamSnapshot buildTeamSnapshot(Collection<MemberSnapshot> members,
			boolean controlTriggered, StarsPlaneBattleConstCfg cfg) {
		StarsPlaneBattleConstCfg activeCfg = cfg != null ? cfg : StarsPlaneBattleConstCfg.getInstance();
		Map<String, MemberSnapshot> dedup = new LinkedHashMap<>();
		if (members != null) {
			for (MemberSnapshot m : members) {
				if (m == null || !m.isInitialized() || m.getContractVersion() != CONTRACT_VERSION) {
					continue;
				}
				String pid = m.getPlayerId();
				if (pid == null || pid.isEmpty()) {
					continue;
				}
				MemberSnapshot existing = dedup.get(pid);
				if (existing == null || CONTRIBUTOR_ORDER.compare(m, existing) < 0) {
					dedup.put(pid, m);
				}
			}
		}

		int totalCommanders = dedup.size();
		List<MemberSnapshot> eligible = new ArrayList<>(totalCommanders);
		for (MemberSnapshot m : dedup.values()) {
			if (m.getControl() > 0 || m.getFightersCount() > 0) {
				eligible.add(m);
			}
		}
		eligible.sort(CONTRIBUTOR_ORDER);

		int configuredLimit = activeCfg != null ? activeCfg.getMaxCommanders() : COMMANDER_LIMIT;
		int cap = Math.min(COMMANDER_LIMIT, Math.max(1, configuredLimit));
		int activeCount = Math.min(eligible.size(), cap);

		long totalControl = 0L;
		long totalMastery = 0L;
		int maxActivationPpm = 0;
		Map<Integer, Long> totalEffects = new TreeMap<>();
		List<MemberSnapshot> contributors = new ArrayList<>(activeCount);

		for (int i = 0; i < activeCount; i++) {
			MemberSnapshot raw = eligible.get(i);
			MemberSnapshot finalized = raw.toBuilder()
					.setContractVersion(CONTRACT_VERSION)
					.setActive(true)
					.setMastery(controlTriggered
							? Math.max(raw.getMastery(), calcMasteryValue(activeCfg, true, 0, 0))
							: raw.getMastery())
					.setActivationPpm(raw.getFightersCount() == 0
							? 0
							: Math.max(raw.getActivationPpm(), calcActivationPpm(activeCfg, controlTriggered, 0)))
					.build();
			contributors.add(finalized);
			totalControl += Math.max(0L, finalized.getControl());
			totalMastery += Math.max(0L, finalized.getMastery());
			if (finalized.getActivationPpm() > maxActivationPpm) {
				maxActivationPpm = finalized.getActivationPpm();
			}
			for (EffectValue ev : finalized.getEffectsList()) {
				totalEffects.merge(ev.getEffectId(), (long) ev.getValue(), Long::sum);
			}
		}

		TeamSnapshot.Builder team = TeamSnapshot.newBuilder()
				.setContractVersion(CONTRACT_VERSION)
				.setTotalCommanders(totalCommanders)
				.setActiveCommanders(contributors.size())
				.setCommanderLimit(COMMANDER_LIMIT)
				.setControl((int) Math.min(Integer.MAX_VALUE, totalControl))
				.setMastery((int) Math.min(Integer.MAX_VALUE, totalMastery))
				.setActivationPpm(Math.max(0, Math.min(MAX_PPM, maxActivationPpm)))
				.addAllContributors(contributors);
		for (Map.Entry<Integer, Long> e : totalEffects.entrySet()) {
			long clamped = Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, e.getValue()));
			if (clamped != 0L) {
				team.addEffects(EffectValue.newBuilder()
						.setEffectId(e.getKey())
						.setValue((int) clamped));
			}
		}
		return team.build();
	}

	// ==================== WorldMarch.extraInfo 持久化编解码 ====================

	public static void writeMarchStarsPlane(WorldMarch march, MemberSnapshot snapshot, boolean explicitlyCleared) {
		if (march == null) {
			return;
		}
		String existing = march.getExtraInfo();
		JSONObject root = parseJsonObjectOrNull(existing);
		if (snapshot == null && !explicitlyCleared) {
			if (root != null && (root.containsKey(EXTRA_KEY_SNAPSHOT) || root.containsKey(EXTRA_KEY_NONE))) {
				root.remove(EXTRA_KEY_SNAPSHOT);
				root.remove(EXTRA_KEY_NONE);
				march.setExtraInfo(root.isEmpty() ? "" : root.toJSONString());
			}
			return;
		}
		// 保留非 JSON 字符串（如 CollectResTreasureMarch 的数字目标 ID）不被无意覆盖
		if (root == null) {
			if (!HawkOSOperator.isEmptyString(existing)) {
				return;
			}
			root = new JSONObject(true);
		}
		if (snapshot != null) {
			root.put(EXTRA_KEY_SNAPSHOT, Base64.getEncoder().encodeToString(snapshot.toByteArray()));
			root.remove(EXTRA_KEY_NONE);
		} else {
			root.remove(EXTRA_KEY_SNAPSHOT);
			root.put(EXTRA_KEY_NONE, Boolean.TRUE);
		}
		march.setExtraInfo(root.toJSONString());
	}

	public static MemberSnapshot readMarchSnapshot(WorldMarch march) {
		if (march == null) {
			return null;
		}
		return decodeSnapshotFromExtraInfo(march.getExtraInfo());
	}

	public static MemberSnapshot decodeSnapshotFromExtraInfo(String extraInfo) {
		JSONObject root = parseJsonObjectOrNull(extraInfo);
		if (root == null) {
			return null;
		}
		String b64 = root.getString(EXTRA_KEY_SNAPSHOT);
		if (HawkOSOperator.isEmptyString(b64)) {
			return null;
		}
		try {
			byte[] bytes = Base64.getDecoder().decode(b64);
			MemberSnapshot snap = MemberSnapshot.parseFrom(bytes);
			if (snap.isInitialized() && snap.getContractVersion() == CONTRACT_VERSION) {
				return snap;
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
		return null;
	}

	public static boolean isMarchExplicitlyCleared(WorldMarch march) {
		if (march == null) {
			return false;
		}
		JSONObject root = parseJsonObjectOrNull(march.getExtraInfo());
		return root != null && root.getBooleanValue(EXTRA_KEY_NONE);
	}

	private static JSONObject parseJsonObjectOrNull(String raw) {
		if (HawkOSOperator.isEmptyString(raw)) {
			return null;
		}
		String trimmed = raw.trim();
		if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
			return null;
		}
		try {
			return JSON.parseObject(trimmed);
		} catch (Exception ignored) {
			return null;
		}
	}

	// ==================== GuildWar 单人/集结快照填充 ====================

	public static void enrichGuildWarSingle(GuildWarSingleInfo.Builder singleBuilder, WorldMarch worldMarch) {
		if (singleBuilder == null || worldMarch == null) {
			return;
		}
		MemberSnapshot snap = readMarchSnapshot(worldMarch);
		if (snap != null) {
			singleBuilder.setStarsPlane(snap);
		}
	}

	/**
	 * 统一为 GuildWarTeamInfo 补齐成员快照（field 17）与队伍汇总快照（field 18），
	 * 并按前 16 名生效规则回填每个成员的 active 标记。
	 */
	public static void enrichGuildWarTeam(GuildWarTeamInfo.Builder teamBuilder) {
		if (teamBuilder == null) {
			return;
		}
		StarsPlaneBattleConstCfg cfg = StarsPlaneBattleConstCfg.getInstance();
		if (cfg == null || !cfg.isBattleEnabled()) {
			return;
		}

		List<MemberSnapshot> collected = new ArrayList<>();

		if (teamBuilder.hasLeaderMarch()) {
			GuildWarSingleInfo.Builder leader = teamBuilder.getLeaderMarchBuilder();
			MemberSnapshot leaderSnap = resolveGuildWarSingleSnapshot(leader, teamBuilder.getPointType(), true, cfg);
			if (leaderSnap != null) {
				leader.setStarsPlane(leaderSnap);
				collected.add(leaderSnap);
			}
		}

		for (int i = 0; i < teamBuilder.getJoinMarchsCount(); i++) {
			GuildWarSingleInfo.Builder join = teamBuilder.getJoinMarchsBuilder(i);
			if (join.hasNotJoin() && join.getNotJoin()) {
				continue;
			}
			MemberSnapshot joinSnap = resolveGuildWarSingleSnapshot(join, teamBuilder.getPointType(), false, cfg);
			if (joinSnap != null) {
				join.setStarsPlane(joinSnap);
				collected.add(joinSnap);
			}
		}

		if (collected.isEmpty()) {
			return;
		}

		TeamSnapshot teamSnap = buildTeamSnapshot(collected, false, cfg);
		Map<String, MemberSnapshot> activeByPlayer = new HashMap<>(teamSnap.getContributorsCount() * 2 + 1);
		for (MemberSnapshot c : teamSnap.getContributorsList()) {
			activeByPlayer.put(c.getPlayerId(), c);
		}

		// 回填成员 active 状态，确保客户端展开成员列表与服务端前 16 名判定 100% 一致
		if (teamBuilder.hasLeaderMarch() && teamBuilder.getLeaderMarchBuilder().hasStarsPlane()) {
			GuildWarSingleInfo.Builder leader = teamBuilder.getLeaderMarchBuilder();
			MemberSnapshot current = leader.getStarsPlane();
			MemberSnapshot activeSnap = activeByPlayer.get(current.getPlayerId());
			leader.setStarsPlane(activeSnap != null ? activeSnap : current.toBuilder().setActive(false).build());
		}
		for (int i = 0; i < teamBuilder.getJoinMarchsCount(); i++) {
			GuildWarSingleInfo.Builder join = teamBuilder.getJoinMarchsBuilder(i);
			if (!join.hasStarsPlane()) {
				continue;
			}
			MemberSnapshot current = join.getStarsPlane();
			MemberSnapshot activeSnap = activeByPlayer.get(current.getPlayerId());
			join.setStarsPlane(activeSnap != null ? activeSnap : current.toBuilder().setActive(false).build());
		}

		teamBuilder.setStarsPlane(teamSnap);
	}

	private static MemberSnapshot resolveGuildWarSingleSnapshot(GuildWarSingleInfo.Builder single,
			WorldPointType pointType, boolean isLeader, StarsPlaneBattleConstCfg cfg) {
		if (single == null) {
			return null;
		}
		if (single.hasStarsPlane()) {
			MemberSnapshot existing = single.getStarsPlane();
			if (existing.isInitialized() && existing.getContractVersion() == CONTRACT_VERSION) {
				return existing;
			}
		}
		if (single.hasMarchId() && !HawkOSOperator.isEmptyString(single.getMarchId())) {
			IWorldMarch imarch = WorldMarchService.getInstance().getMarch(single.getMarchId());
			if (imarch != null && imarch.getMarchEntity() != null) {
				return readMarchSnapshot(imarch.getMarchEntity());
			}
			return null;
		}
		// 守城主基地被动方队长没有独立行军，按玩家当前默认方案生成防守快照
		if (isLeader && pointType == WorldPointType.PLAYER && single.hasPlayerId()) {
			Player defender = GlobalData.getInstance().makesurePlayer(single.getPlayerId());
			return buildPlayerDefaultSnapshot(defender, null, false, cfg);
		}
		return null;
	}

	// ==================== 战报 CombatReport 构造 ====================

	public static CombatReport buildCombatReport(BattleTroop selfTroop, BattleTroop oppTroop) {
		TeamSnapshot selfTeam = StarsPlaneBattleRuntime.getTeamSnapshot(selfTroop);
		TeamSnapshot oppTeam = StarsPlaneBattleRuntime.getTeamSnapshot(oppTroop);
		boolean hasSelf = selfTeam != null && selfTeam.getTotalCommanders() > 0;
		boolean hasOpp = oppTeam != null && oppTeam.getTotalCommanders() > 0;
		if (!hasSelf && !hasOpp) {
			return null;
		}
		CombatReport.Builder report = CombatReport.newBuilder()
				.setContractVersion(CONTRACT_VERSION);
		if (hasSelf) {
			report.setSelfTeam(selfTeam);
		}
		if (hasOpp) {
			report.setOppTeam(oppTeam);
		}
		return report.build();
	}
}
