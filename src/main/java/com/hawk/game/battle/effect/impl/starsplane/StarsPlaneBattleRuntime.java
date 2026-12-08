package com.hawk.game.battle.effect.impl.starsplane;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.hawk.os.HawkRand;

import com.hawk.game.battle.BattleSoldier;
import com.hawk.game.battle.BattleTroop;
import com.hawk.game.battle.guarder.GuarderPlayer;
import com.hawk.game.battle.sssSolomon.ISSSSolomonPet;
import com.hawk.game.config.StarsPlaneBattleConstCfg;
import com.hawk.game.module.starsplane.StarsPlaneSnapshotService;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.StarsPlaneLocalV1.EffectValue;
import com.hawk.game.protocol.StarsPlaneLocalV1.MemberSnapshot;
import com.hawk.game.protocol.StarsPlaneLocalV1.TeamSnapshot;
import com.hawk.game.util.GsConst;

/**
 * 星轨战机战斗运行时（战斗局部上下文，线程安全）：
 * 1. 开战前按个人星轨控制值（EFF_90000）降序汇总攻守双方最多前 N（默认 16）名指挥官；
 * 2. 判定「星轨掌控」（starsPlaneTrigger），触发侧生效 EFF_90001（触发率加成）与 EFF_90002（技能伤害/效果加成）；
 * 3. 执行 1001 摇光（91003 攻击后追加伤害）、1002 玉衡（91001 自身+1队友增伤 / 91002 敌方易伤）、1003 荧惑（91004 自身增伤 + 91005 每回合伤害）。
 */
public final class StarsPlaneBattleRuntime {
	private static final String SIDE_CTX_KEY = StarsPlaneBattleRuntime.class.getName() + ".sideCtx";
	private static final double MAX_RATIO_CAP = 5.0;
	private static final ThreadLocal<Boolean> IN_EXTRA_ATTACK = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private static final Comparator<BattleSoldier> CARRIER_ORDER = Comparator
			.comparingLong(StarsPlaneBattleRuntime::initialCount).reversed()
			.thenComparing(Comparator.comparingInt(BattleSoldier::getLevel).reversed())
			.thenComparingInt(s -> s.getType().getNumber())
			.thenComparing(BattleSoldier::getUUID);

	private StarsPlaneBattleRuntime() {
	}

	public static long initialCount(BattleSoldier s) {
		return s == null ? 0L : Math.max(0L, (long) s.getOriCnt() - s.getShadowCnt());
	}

	public static boolean realTroop(BattleSoldier s) {
		return s != null
				&& s.isSoldier()
				&& s.getPlayerId() != null
				&& !s.getPlayerId().isEmpty()
				&& !GuarderPlayer.isGuarderPlayer(s.getPlayerId())
				&& !(s instanceof ISSSSolomonPet)
				&& initialCount(s) > 0;
	}

	public static boolean living(BattleSoldier s) {
		return realTroop(s)
				&& s.isAlive()
				&& s.canBeAttack()
				&& (long) s.getFreeCnt() - Math.max(0L, (long) s.getShadowCnt() - s.getShadowDead()) > 0;
	}

	private static final class CommanderState {
		final String playerId;
		BattleSoldier carrier;
		MemberSnapshot baseSnapshot;
		boolean active;
		final List<BattleSoldier> units = new ArrayList<>();
		int eff90000;
		int eff90001;
		int eff90002;
		int eff91001;
		int eff91002;
		int eff91003;
		int eff91004;
		int eff91005;

		CommanderState(String playerId) {
			this.playerId = playerId;
		}

		boolean hasLivingUnit() {
			for (BattleSoldier u : units) {
				if (living(u)) {
					return true;
				}
			}
			return false;
		}

		boolean hasAnySkillEff() {
			return eff91001 > 0 || eff91002 > 0 || eff91003 > 0 || eff91004 > 0 || eff91005 > 0;
		}

		boolean hasStarsPlaneParticipation() {
			return baseSnapshot != null || eff90000 > 0 || hasAnySkillEff();
		}
	}

	private static final class SideContext {
		final StarsPlaneBattleConstCfg cfg;
		final boolean enabled;
		final Map<String, CommanderState> commanders = new TreeMap<>();
		final Set<String> activeCommanderIds = new HashSet<>();
		final Map<String, MemberSnapshot> memberSnapshots = new HashMap<>();
		final Map<String, Double> roundYuhengDamageBonus = new HashMap<>();
		final Map<String, Double> roundYuhengVulnDebuff = new HashMap<>();
		long controlValue;
		int controlCommanderCount;
		boolean controlTriggered;
		int trigger1001Count;
		int trigger1002Count;
		int trigger1003Count;
		TeamSnapshot teamSnapshot;

		SideContext(StarsPlaneBattleConstCfg cfg, boolean enabled) {
			this.cfg = cfg;
			this.enabled = enabled;
		}
	}

	/**
	 * 开战前初始化双方星轨控制值（最多前 maxCommanders=16 名指挥官降序求和）、星轨掌控判定与不可变战报快照。
	 */
	public static void prepare(BattleTroop attackerTroop, BattleTroop defencerTroop) {
		prepare(attackerTroop, defencerTroop, StarsPlaneBattleConstCfg.getInstance());
	}

	public static void prepare(BattleTroop attackerTroop, BattleTroop defencerTroop, StarsPlaneBattleConstCfg cfg) {
		if (attackerTroop == null || defencerTroop == null) {
			return;
		}
		StarsPlaneBattleConstCfg activeCfg = cfg != null ? cfg : StarsPlaneBattleConstCfg.getInstance();
		boolean enabled = activeCfg != null && activeCfg.isBattleEnabled();

		SideContext atkCtx = buildSideContext(attackerTroop, activeCfg, enabled);
		SideContext defCtx = buildSideContext(defencerTroop, activeCfg, enabled);

		if (enabled) {
			int diff = activeCfg.getControlTriggerDiff();
			atkCtx.controlTriggered = atkCtx.controlValue > 0 && (atkCtx.controlValue - defCtx.controlValue) >= diff;
			defCtx.controlTriggered = defCtx.controlValue > 0 && (defCtx.controlValue - atkCtx.controlValue) >= diff;
			finalizeSideSnapshots(atkCtx);
			finalizeSideSnapshots(defCtx);
		}

		attackerTroop.putExtryParam(SIDE_CTX_KEY, atkCtx);
		defencerTroop.putExtryParam(SIDE_CTX_KEY, defCtx);

		if (attackerTroop.getBattle() != null) {
			attackerTroop.getBattle().addDebugLog(
					"### [StarsPlane] enabled={} atkVal={}(cnt={},trig={}) vs defVal={}(cnt={},trig={})",
					enabled, atkCtx.controlValue, atkCtx.controlCommanderCount, atkCtx.controlTriggered,
					defCtx.controlValue, defCtx.controlCommanderCount, defCtx.controlTriggered);
		}
	}

	private static SideContext buildSideContext(BattleTroop troop, StarsPlaneBattleConstCfg cfg, boolean enabled) {
		SideContext ctx = new SideContext(cfg, enabled);
		if (!enabled) {
			return ctx;
		}
		for (BattleSoldier s : troop.getSoldierList()) {
			if (!realTroop(s)) {
				continue;
			}
			CommanderState cmd = ctx.commanders.computeIfAbsent(s.getPlayerId(), CommanderState::new);
			cmd.units.add(s);
			if (cmd.carrier == null || CARRIER_ORDER.compare(s, cmd.carrier) < 0) {
				cmd.carrier = s;
			}
			if (cmd.baseSnapshot == null && s.getStarsPlaneSnapshot() != null) {
				cmd.baseSnapshot = s.getStarsPlaneSnapshot();
			}
			cmd.eff90000 = Math.max(cmd.eff90000, Math.max(0, s.getEffVal(EffType.EFF_90000)));
			cmd.eff90001 = Math.max(cmd.eff90001, Math.max(0, s.getEffVal(EffType.EFF_90001)));
			cmd.eff90002 = Math.max(cmd.eff90002, Math.max(0, s.getEffVal(EffType.EFF_90002)));
			cmd.eff91001 = Math.max(cmd.eff91001, Math.max(0, s.getEffVal(EffType.EFF_91001)));
			cmd.eff91002 = Math.max(cmd.eff91002, Math.max(0, s.getEffVal(EffType.EFF_91002)));
			cmd.eff91003 = Math.max(cmd.eff91003, Math.max(0, s.getEffVal(EffType.EFF_91003)));
			cmd.eff91004 = Math.max(cmd.eff91004, Math.max(0, s.getEffVal(EffType.EFF_91004)));
			cmd.eff91005 = Math.max(cmd.eff91005, Math.max(0, s.getEffVal(EffType.EFF_91005)));
		}

		// 若士兵携带冻结快照，确保控制值与技能值以冻结快照为准
		for (CommanderState cmd : ctx.commanders.values()) {
			if (cmd.baseSnapshot != null) {
				cmd.eff90000 = Math.max(cmd.eff90000, Math.max(0, cmd.baseSnapshot.getControl()));
				for (EffectValue ev : cmd.baseSnapshot.getEffectsList()) {
					switch (ev.getEffectId()) {
					case EffType.EFF_91001_VALUE:
						cmd.eff91001 = Math.max(cmd.eff91001, Math.max(0, ev.getValue()));
						break;
					case EffType.EFF_91002_VALUE:
						cmd.eff91002 = Math.max(cmd.eff91002, Math.max(0, ev.getValue()));
						break;
					case EffType.EFF_91003_VALUE:
						cmd.eff91003 = Math.max(cmd.eff91003, Math.max(0, ev.getValue()));
						break;
					case EffType.EFF_91004_VALUE:
						cmd.eff91004 = Math.max(cmd.eff91004, Math.max(0, ev.getValue()));
						break;
					case EffType.EFF_91005_VALUE:
						cmd.eff91005 = Math.max(cmd.eff91005, Math.max(0, ev.getValue()));
						break;
					default:
						break;
					}
				}
			}
		}

		// 按个人 EFF_90000 降序选取最多前 min(16, maxCommanders) 名参战指挥官作为生效指挥官
		List<CommanderState> participants = new ArrayList<>(ctx.commanders.size());
		for (CommanderState cmd : ctx.commanders.values()) {
			if (cmd.hasStarsPlaneParticipation()) {
				participants.add(cmd);
			}
		}
		participants.sort((a, b) -> {
			int cmp = Integer.compare(b.eff90000, a.eff90000);
			if (cmp != 0) {
				return cmp;
			}
			int fa = a.baseSnapshot != null ? a.baseSnapshot.getFightersCount() : 0;
			int fb = b.baseSnapshot != null ? b.baseSnapshot.getFightersCount() : 0;
			cmp = Integer.compare(fb, fa);
			if (cmp != 0) {
				return cmp;
			}
			return a.playerId.compareTo(b.playerId);
		});

		int limit = Math.min(StarsPlaneSnapshotService.COMMANDER_LIMIT, Math.max(1, cfg.getMaxCommanders()));
		long total = 0L;
		int controlCount = 0;
		for (int i = 0; i < participants.size(); i++) {
			CommanderState cmd = participants.get(i);
			if (i < limit) {
				cmd.active = true;
				ctx.activeCommanderIds.add(cmd.playerId);
				if (cmd.eff90000 > 0) {
					total += cmd.eff90000;
					controlCount++;
				}
			} else {
				cmd.active = false;
			}
		}
		ctx.controlValue = total;
		ctx.controlCommanderCount = controlCount;
		return ctx;
	}

	private static void finalizeSideSnapshots(SideContext ctx) {
		List<MemberSnapshot> allMembers = new ArrayList<>();
		for (CommanderState cmd : ctx.commanders.values()) {
			if (!cmd.hasStarsPlaneParticipation()) {
				continue;
			}
			MemberSnapshot snap;
			if (cmd.baseSnapshot != null) {
				snap = StarsPlaneSnapshotService.withFinalStatus(
						cmd.baseSnapshot, cmd.active, ctx.controlTriggered, cmd.eff90001, cmd.eff90002, ctx.cfg);
			} else {
				MemberSnapshot.Builder sb = MemberSnapshot.newBuilder()
						.setContractVersion(StarsPlaneSnapshotService.CONTRACT_VERSION)
						.setPlayerId(cmd.playerId)
						.setPlanId(1)
						.setRevision(0)
						.setActive(cmd.active)
						.setControl(Math.max(0, cmd.eff90000))
						.setMastery(StarsPlaneSnapshotService.calcMasteryValue(
								ctx.cfg, ctx.controlTriggered, cmd.eff90001, cmd.eff90002))
						.setActivationPpm(cmd.hasAnySkillEff()
								? StarsPlaneSnapshotService.calcActivationPpm(ctx.cfg, ctx.controlTriggered, cmd.eff90001)
								: 0);
				addIfPositive(sb, EffType.EFF_91001_VALUE, cmd.eff91001);
				addIfPositive(sb, EffType.EFF_91002_VALUE, cmd.eff91002);
				addIfPositive(sb, EffType.EFF_91003_VALUE, cmd.eff91003);
				addIfPositive(sb, EffType.EFF_91004_VALUE, cmd.eff91004);
				addIfPositive(sb, EffType.EFF_91005_VALUE, cmd.eff91005);
				snap = sb.build();
			}
			ctx.memberSnapshots.put(cmd.playerId, snap);
			allMembers.add(snap);
		}
		if (allMembers.isEmpty()) {
			ctx.teamSnapshot = null;
			return;
		}
		TeamSnapshot team = StarsPlaneSnapshotService.buildTeamSnapshot(allMembers, ctx.controlTriggered, ctx.cfg);
		ctx.teamSnapshot = team;
		Map<String, MemberSnapshot> activeByPlayer = new HashMap<>(team.getContributorsCount() * 2 + 1);
		for (MemberSnapshot c : team.getContributorsList()) {
			activeByPlayer.put(c.getPlayerId(), c);
		}
		for (Map.Entry<String, MemberSnapshot> e : ctx.memberSnapshots.entrySet()) {
			MemberSnapshot activeSnap = activeByPlayer.get(e.getKey());
			if (activeSnap != null) {
				e.setValue(activeSnap);
			} else if (e.getValue().getActive()) {
				e.setValue(e.getValue().toBuilder().setActive(false).build());
			}
		}
	}

	private static void addIfPositive(MemberSnapshot.Builder sb, int effId, int val) {
		if (val > 0) {
			sb.addEffects(EffectValue.newBuilder().setEffectId(effId).setValue(val));
		}
	}

	private static SideContext getSideContext(BattleTroop troop) {
		if (troop == null) {
			return null;
		}
		Object raw = troop.getExtryParam(SIDE_CTX_KEY).orElse(null);
		return raw instanceof SideContext ? (SideContext) raw : null;
	}

	public static int calcTriggerProb(StarsPlaneBattleConstCfg cfg, boolean controlTriggered, int extraEff90001) {
		int prob = cfg.getBaseTriggerProb();
		if (controlTriggered) {
			prob += cfg.getControlProbBonus() + Math.max(0, extraEff90001);
		}
		return Math.max(0, Math.min(GsConst.RANDOM_MYRIABIT_BASE, prob));
	}

	public static double calcControlDamageScale(StarsPlaneBattleConstCfg cfg, boolean controlTriggered, int extraEff90002) {
		if (!controlTriggered) {
			return 1.0;
		}
		int bonus = cfg.getControlDamageBonus() + Math.max(0, extraEff90002);
		return 1.0 + Math.max(0, bonus) * GsConst.EFF_PER;
	}

	private static boolean rollTrigger(int prob) {
		if (prob <= 0) {
			return false;
		}
		if (prob >= GsConst.RANDOM_MYRIABIT_BASE) {
			return true;
		}
		return HawkRand.randInt(1, GsConst.RANDOM_MYRIABIT_BASE) <= prob;
	}

	private static double clampRatio(double val) {
		if (!Double.isFinite(val) || val <= 0.0) {
			return 0.0;
		}
		return Math.min(MAX_RATIO_CAP, val);
	}

	/**
	 * 回合开始时执行：
	 * - 1002 玉衡（EFF_91001 自身+1名友军增伤；EFF_91002 敌方1名指挥官易伤）；
	 * - 1003 荧惑（EFF_91005 每回合追加伤害）。
	 */
	public static void roundStart(BattleTroop attackerTroop, BattleTroop defencerTroop) {
		SideContext atkCtx = getSideContext(attackerTroop);
		SideContext defCtx = getSideContext(defencerTroop);
		if (atkCtx != null) {
			atkCtx.roundYuhengDamageBonus.clear();
			atkCtx.roundYuhengVulnDebuff.clear();
		}
		if (defCtx != null) {
			defCtx.roundYuhengDamageBonus.clear();
			defCtx.roundYuhengVulnDebuff.clear();
		}
		if (atkCtx != null && atkCtx.enabled && defCtx != null) {
			processSideRoundStart(atkCtx, defCtx, attackerTroop, defencerTroop);
		}
		if (defCtx != null && defCtx.enabled && atkCtx != null) {
			processSideRoundStart(defCtx, atkCtx, defencerTroop, attackerTroop);
		}
	}

	private static void processSideRoundStart(SideContext selfCtx, SideContext enemyCtx,
			BattleTroop selfTroop, BattleTroop enemyTroop) {
		StarsPlaneBattleConstCfg cfg = selfCtx.cfg;
		for (CommanderState cmd : selfCtx.commanders.values()) {
			if (!cmd.active || !cmd.hasLivingUnit()) {
				continue;
			}
			// 1002 玉衡：自身 + 1 队友增伤（91001）与敌方易伤（91002）
			if (cmd.eff91001 > 0 || cmd.eff91002 > 0) {
				int prob = calcTriggerProb(cfg, selfCtx.controlTriggered, cmd.eff90001);
				if (rollTrigger(prob)) {
					selfCtx.trigger1002Count++;
					double scale = calcControlDamageScale(cfg, selfCtx.controlTriggered, cmd.eff90002);
					double divisor = Math.max(1.0, cfg.getYuhengScaleDivisor());
					if (cmd.eff91001 > 0) {
						double dmgBonus = clampRatio((cmd.eff91001 / divisor) * scale);
						selfCtx.roundYuhengDamageBonus.merge(cmd.playerId, dmgBonus, Math::max);
						String allyId = pickLivingCommander(selfCtx, cmd.playerId);
						if (allyId != null) {
							selfCtx.roundYuhengDamageBonus.merge(allyId, dmgBonus, Math::max);
						}
						if (selfTroop.getBattle() != null) {
							selfTroop.getBattle().addDebugLog(
									"### [StarsPlane] 1002(91001) self={} ally={} bonus={}",
									cmd.playerId, allyId, dmgBonus);
						}
					}
					if (cmd.eff91002 > 0) {
						double vulnBonus = clampRatio((cmd.eff91002 / divisor) * scale);
						String enemyId = pickLivingCommander(enemyCtx, null);
						if (enemyId != null) {
							enemyCtx.roundYuhengVulnDebuff.merge(enemyId, vulnBonus, Math::max);
							if (selfTroop.getBattle() != null) {
								selfTroop.getBattle().addDebugLog(
										"### [StarsPlane] 1002(91002) caster={} enemy={} vuln={}",
										cmd.playerId, enemyId, vulnBonus);
							}
						}
					}
				}
			}

			// 1003 荧惑：每回合伤害（91005）
			if (cmd.eff91005 > 0 && living(cmd.carrier)) {
				int prob = calcTriggerProb(cfg, selfCtx.controlTriggered, cmd.eff90001);
				if (rollTrigger(prob)) {
					BattleSoldier target = findTarget(cmd.carrier, enemyTroop);
					if (target != null) {
						selfCtx.trigger1003Count++;
						double scale = calcControlDamageScale(cfg, selfCtx.controlTriggered, cmd.eff90002);
						int rate = (int) Math.round(cmd.eff91005 * scale);
						if (rate > 0) {
							safeAdditionalAttack(cmd.carrier, target, rate, "### StarsPlane 1003(91005) ");
						}
					}
				}
			}
		}
	}

	private static String pickLivingCommander(SideContext ctx, String excludePlayerId) {
		List<String> candidates = new ArrayList<>();
		for (CommanderState c : ctx.commanders.values()) {
			if (excludePlayerId != null && excludePlayerId.equals(c.playerId)) {
				continue;
			}
			if (c.hasLivingUnit()) {
				candidates.add(c.playerId);
			}
		}
		if (candidates.isEmpty()) {
			return null;
		}
		if (candidates.size() == 1) {
			return candidates.get(0);
		}
		return candidates.get(HawkRand.randInt(0, candidates.size() - 1));
	}

	private static BattleSoldier findTarget(BattleSoldier attacker, BattleTroop enemyTroop) {
		if (enemyTroop == null) {
			return null;
		}
		BattleSoldier target = attacker.getTargetSoldier(enemyTroop);
		if (target != null && target.isAlive() && target.canBeAttack()) {
			return target;
		}
		for (BattleSoldier s : enemyTroop.getSoldierList()) {
			if (living(s)) {
				return s;
			}
		}
		return null;
	}

	private static void safeAdditionalAttack(BattleSoldier attacker, BattleSoldier target, int rate, String tag) {
		if (IN_EXTRA_ATTACK.get()) {
			return;
		}
		IN_EXTRA_ATTACK.set(Boolean.TRUE);
		try {
			attacker.additionalAttack(target, rate, true, true, tag);
		} finally {
			IN_EXTRA_ATTACK.set(Boolean.FALSE);
		}
	}

	/**
	 * 攻击方增伤：1002 玉衡（91001 自身+1队友增伤）+ 1003 荧惑（91004 自身增伤）。
	 */
	public static double outgoingDamage(BattleSoldier attacker, BattleSoldier defender, double hurtVal) {
		if (hurtVal <= 0 || !realTroop(attacker) || attacker.getTroop() == null) {
			return hurtVal;
		}
		SideContext selfCtx = getSideContext(attacker.getTroop());
		if (selfCtx == null || !selfCtx.enabled) {
			return hurtVal;
		}
		double bonus = selfCtx.roundYuhengDamageBonus.getOrDefault(attacker.getPlayerId(), 0.0);
		CommanderState cmd = selfCtx.commanders.get(attacker.getPlayerId());
		if (cmd != null && cmd.active && cmd.eff91004 > 0) {
			double scale = calcControlDamageScale(selfCtx.cfg, selfCtx.controlTriggered, cmd.eff90002);
			bonus += clampRatio((cmd.eff91004 * GsConst.EFF_PER) * scale);
		}
		if (bonus > 0.0) {
			return hurtVal * (1.0 + clampRatio(bonus));
		}
		return hurtVal;
	}

	/**
	 * 防守方受击易伤：1002 玉衡（91002 易伤效果）。
	 */
	public static double incomingDamage(BattleSoldier defender, BattleSoldier attacker, double hurtVal) {
		if (hurtVal <= 0 || !realTroop(defender) || defender.getTroop() == null) {
			return hurtVal;
		}
		SideContext defCtx = getSideContext(defender.getTroop());
		if (defCtx == null || !defCtx.enabled) {
			return hurtVal;
		}
		double vuln = defCtx.roundYuhengVulnDebuff.getOrDefault(defender.getPlayerId(), 0.0);
		if (vuln > 0.0) {
			return hurtVal * (1.0 + clampRatio(vuln));
		}
		return hurtVal;
	}

	/**
	 * 普通攻击结束后触发：1001 摇光（EFF_91003 追加伤害）。
	 */
	public static void onAttackOver(BattleSoldier attacker, BattleSoldier defSoldier, int killCnt, double hurtVal) {
		if (IN_EXTRA_ATTACK.get() || !realTroop(attacker) || defSoldier == null
				|| !defSoldier.isAlive() || !defSoldier.canBeAttack() || attacker.getTroop() == null) {
			return;
		}
		SideContext selfCtx = getSideContext(attacker.getTroop());
		if (selfCtx == null || !selfCtx.enabled) {
			return;
		}
		CommanderState cmd = selfCtx.commanders.get(attacker.getPlayerId());
		if (cmd == null || !cmd.active || cmd.eff91003 <= 0) {
			return;
		}
		int prob = calcTriggerProb(selfCtx.cfg, selfCtx.controlTriggered, cmd.eff90001);
		if (rollTrigger(prob)) {
			selfCtx.trigger1001Count++;
			double scale = calcControlDamageScale(selfCtx.cfg, selfCtx.controlTriggered, cmd.eff90002);
			int rate = (int) Math.round(cmd.eff91003 * scale);
			if (rate > 0) {
				safeAdditionalAttack(attacker, defSoldier, rate, "### StarsPlane 1001(91003) ");
			}
		}
	}

	// ==================== 战报及单测查询接口 ====================

	public static long getSideControlValue(BattleTroop troop) {
		SideContext ctx = getSideContext(troop);
		return ctx == null ? 0L : ctx.controlValue;
	}

	public static int getSideTriggerValue(BattleTroop troop) {
		SideContext ctx = getSideContext(troop);
		return (ctx != null && ctx.controlTriggered) ? 1 : 0;
	}

	public static int getControlCommanderCount(BattleTroop troop) {
		SideContext ctx = getSideContext(troop);
		return ctx == null ? 0 : ctx.controlCommanderCount;
	}

	public static int getTriggerCount(BattleTroop troop, int fighterCfgId) {
		SideContext ctx = getSideContext(troop);
		if (ctx == null) {
			return 0;
		}
		switch (fighterCfgId) {
		case 1001:
			return ctx.trigger1001Count;
		case 1002:
			return ctx.trigger1002Count;
		case 1003:
			return ctx.trigger1003Count;
		default:
			return 0;
		}
	}

	public static double getRoundYuhengDamageBonus(BattleTroop troop, String playerId) {
		SideContext ctx = getSideContext(troop);
		return ctx == null ? 0.0 : ctx.roundYuhengDamageBonus.getOrDefault(playerId, 0.0);
	}

	public static double getRoundYuhengVulnDebuff(BattleTroop troop, String playerId) {
		SideContext ctx = getSideContext(troop);
		return ctx == null ? 0.0 : ctx.roundYuhengVulnDebuff.getOrDefault(playerId, 0.0);
	}

	public static TeamSnapshot getTeamSnapshot(BattleTroop troop) {
		SideContext ctx = getSideContext(troop);
		return ctx == null ? null : ctx.teamSnapshot;
	}

	public static MemberSnapshot getMemberSnapshot(BattleTroop troop, String playerId) {
		SideContext ctx = getSideContext(troop);
		if (ctx == null || playerId == null) {
			return null;
		}
		return ctx.memberSnapshots.get(playerId);
	}
}
