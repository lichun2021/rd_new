package com.hawk.game.module.starsplane;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;
import org.hawk.os.HawkOSOperator;
import org.hawk.uuid.HawkUUIDGenerator;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.google.common.collect.ImmutableMap;
import com.google.protobuf.ByteString;
import com.hawk.game.config.StarsPlaneBattleConstCfg;
import com.hawk.game.config.StarsPlaneFighterStarCfg;
import com.hawk.game.entity.StarsPlaneEntity;
import com.hawk.game.item.AwardItems;
import com.hawk.game.item.ConsumeItems;
import com.hawk.game.item.ItemInfo;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.StarsPlaneLocalV1;
import com.hawk.game.protocol.Starsplane.DeployFighterPB;
import com.hawk.game.protocol.Starsplane.PBFighterInfo;
import com.hawk.game.protocol.Starsplane.PBStarsplaneInfo;
import com.hawk.game.protocol.Starsplane.StarsplaneInfoSync;
import com.hawk.game.protocol.Starsplane.StarsplaneSuit;
import com.hawk.game.protocol.Status;
import com.hawk.game.util.EffectParams;
import com.hawk.log.Action;
import com.hawk.log.LogConst.PowerChangeReason;

/**
 * 星轨战机持久化业务对象：承载机场等级、战机养成、8套×3槽编队、属性/战力缓存与事务回滚。
 */
public class PlayerStarsPlane {
	public static final int DEFAULT_PLAN_NUM = 8;
	public static final int SLOT_COUNT = StarsPlaneRules.SLOT_COUNT;
	public static final int MAX_SUIT_NAME_CODE_POINTS = 12;
	public static final int MAX_SUIT_NAME_UTF8_BYTES = 48;

	private static final EffType[] SYNC_EFF_TYPES = new EffType[] {
			EffType.WAR_TROOP_ATK_PER,
			EffType.WAR_ALL_DEF,
			EffType.WAR_TROOP_HP_PER,
			EffType.EFF_90000,
			EffType.EFF_90001,
			EffType.EFF_90002,
			EffType.EFF_91001,
			EffType.EFF_91002,
			EffType.EFF_91003,
			EffType.EFF_91004,
			EffType.EFF_91005
	};

	/**
	 * 扣费回调（线上接入 ConsumeItems，单测可注入模拟背包实现原子扣费与失败回滚验证）。
	 */
	@FunctionalInterface
	public interface CostConsumer {
		/**
		 * @return 0=扣费成功；-1=已由 ConsumeItems 发送错误码；>0=指定 Status.Error 错误码
		 */
		int consume(List<StarsPlaneRules.Cost> costs, Action action);
	}

	/**
	 * 异常回滚退款回调。
	 */
	@FunctionalInterface
	public interface CostRefunder {
		void refund(List<StarsPlaneRules.Cost> costs, Action action);
	}

	public static final class FighterData {
		private String uuid;
		private int cfgId;
		private int level;
		private int starLevel;
		private int stepLevel;

		public FighterData(String uuid, int cfgId, int level, int starLevel, int stepLevel) {
			this.uuid = uuid;
			this.cfgId = cfgId;
			this.level = level;
			this.starLevel = starLevel;
			this.stepLevel = stepLevel;
		}

		public String getUuid() {
			return uuid;
		}

		public int getCfgId() {
			return cfgId;
		}

		public int getLevel() {
			return level;
		}

		public void setLevel(int level) {
			this.level = level;
		}

		public int getStarLevel() {
			return starLevel;
		}

		public void setStarLevel(int starLevel) {
			this.starLevel = starLevel;
		}

		public int getStepLevel() {
			return stepLevel;
		}

		public void setStepLevel(int stepLevel) {
			this.stepLevel = stepLevel;
		}

		public StarsPlaneRules.Fighter toRuleFighter() {
			return new StarsPlaneRules.Fighter(cfgId, level, starLevel, stepLevel);
		}
	}

	public static final class SuitData {
		private final int suitId;
		private String suitName;
		private final int[] slots;

		public SuitData(int suitId, String suitName, int[] slots) {
			this.suitId = suitId;
			this.suitName = suitName == null ? "" : suitName;
			this.slots = new int[SLOT_COUNT];
			if (slots != null) {
				System.arraycopy(slots, 0, this.slots, 0, Math.min(SLOT_COUNT, slots.length));
			}
		}

		public int getSuitId() {
			return suitId;
		}

		public String getSuitName() {
			return suitName;
		}

		public void setSuitName(String suitName) {
			this.suitName = suitName == null ? "" : suitName;
		}

		public int[] getSlots() {
			return slots;
		}

		public int getSlotFighter(int slotId) {
			if (slotId < 1 || slotId > SLOT_COUNT) {
				return 0;
			}
			return slots[slotId - 1];
		}

		public void setSlotFighter(int slotId, int cfgId) {
			if (slotId >= 1 && slotId <= SLOT_COUNT) {
				slots[slotId - 1] = cfgId;
			}
		}

		public int findSlotByCfgId(int cfgId) {
			if (cfgId <= 0) {
				return 0;
			}
			for (int i = 0; i < SLOT_COUNT; i++) {
				if (slots[i] == cfgId) {
					return i + 1;
				}
			}
			return 0;
		}

		public int deployedCount() {
			int count = 0;
			for (int cfgId : slots) {
				if (cfgId > 0) {
					count++;
				}
			}
			return count;
		}
	}

	private static final class Snapshot {
		final int airportLevel;
		final int currSuit;
		final String fightersJson;
		final String suitsJson;

		Snapshot(int airportLevel, int currSuit, String fightersJson, String suitsJson) {
			this.airportLevel = airportLevel;
			this.currSuit = currSuit;
			this.fightersJson = fightersJson;
			this.suitsJson = suitsJson;
		}
	}

	public static final class LocalCommandResult {
		public final StarsPlaneLocalV1.Result result;
		public final boolean changed;
		public final StarsPlaneLocalV1.State state;

		public LocalCommandResult(StarsPlaneLocalV1.Result result, boolean changed, StarsPlaneLocalV1.State state) {
			this.result = result;
			this.changed = changed;
			this.state = state;
		}
	}

	private StarsPlaneEntity entity;
	private int airportLevel = 1;
	private int currSuit = 1;
	private int revision = 0;
	private final Map<Integer, FighterData> fightersByCfgId = new TreeMap<>();
	private final Map<Integer, SuitData> suitsById = new TreeMap<>();
	private final List<StarsPlaneLocalV1.Receipt> receipts = new ArrayList<>();

	private volatile ImmutableMap<Integer, Integer> staticEffValMap = ImmutableMap.of();
	private volatile int airportPower = 0;
	private volatile int fightPower = 0;
	private volatile boolean effValLoaded = false;

	public static PlayerStarsPlane create(StarsPlaneEntity entity) {
		PlayerStarsPlane obj = new PlayerStarsPlane();
		obj.init(entity);
		entity.recordStarsPlaneObj(obj);
		return obj;
	}

	private synchronized void init(StarsPlaneEntity entity) {
		this.entity = entity;
		this.effValLoaded = false;
		this.staticEffValMap = ImmutableMap.of();
		this.fightersByCfgId.clear();
		this.suitsById.clear();
		this.receipts.clear();
		this.revision = 0;

		StarsPlaneRules rules = safeRules();
		int planNum = rules != null ? rules.planCount() : DEFAULT_PLAN_NUM;
		int maxAirport = rules != null ? rules.maxAirportLevel() : 300;

		int rawAirport = entity.getAirportLevel();
		this.airportLevel = Math.max(1, Math.min(rawAirport <= 0 ? 1 : rawAirport, maxAirport));
		int rawSuit = entity.getCurrSuit();
		this.currSuit = (rawSuit >= 1 && rawSuit <= planNum) ? rawSuit : 1;

		parseFightersJson(entity.getFightersJson(), rules);
		parseSuitsJson(entity.getSuitsJson(), planNum, rules);

		// 确保 1..planNum 套方案均已完整存在
		for (int i = 1; i <= planNum; i++) {
			suitsById.computeIfAbsent(i, id -> new SuitData(id, "", new int[SLOT_COUNT]));
		}
		normalizeReceipts();
	}

	private void parseFightersJson(String raw, StarsPlaneRules rules) {
		if (HawkOSOperator.isEmptyString(raw)) {
			return;
		}
		try {
			JSONArray arr = JSON.parseArray(raw);
			if (arr == null) {
				return;
			}
			for (int i = 0; i < arr.size(); i++) {
				JSONObject o = arr.getJSONObject(i);
				if (o == null) {
					continue;
				}
				int cfgId = o.getIntValue("cfgId");
				if (cfgId <= 0 || (rules != null && !rules.hasFighter(cfgId))) {
					continue;
				}
				String uuid = o.getString("uuid");
				if (HawkOSOperator.isEmptyString(uuid)) {
					uuid = genFighterUuid();
				}
				int level = Math.max(1, o.getIntValue("level"));
				int starLevel = Math.max(0, o.getIntValue("starLevel"));
				int stepLevel = Math.max(0, o.getIntValue("stepLevel"));
				if (rules != null) {
					level = Math.min(level, rules.maxFighterLevel(cfgId));
					try {
						rules.fighter(new StarsPlaneRules.Fighter(cfgId, level, starLevel, stepLevel));
					} catch (IllegalArgumentException ex) {
						HawkLog.errPrintln("starsplane repair invalid fighter state, playerId: {}, cfgId: {}, lv: {}, star: {}, step: {}",
								entity.getPlayerId(), cfgId, level, starLevel, stepLevel);
						starLevel = 0;
						stepLevel = 0;
					}
				}
				fightersByCfgId.put(cfgId, new FighterData(uuid, cfgId, level, starLevel, stepLevel));
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private void parseSuitsJson(String raw, int planNum, StarsPlaneRules rules) {
		if (HawkOSOperator.isEmptyString(raw)) {
			return;
		}
		try {
			String trimmed = raw.trim();
			JSONArray arr;
			if (trimmed.startsWith("{")) {
				JSONObject root = JSON.parseObject(trimmed);
				if (root == null) {
					return;
				}
				arr = root.getJSONArray("suits");
				this.revision = Math.max(0, root.getIntValue("rev"));
				JSONArray recArr = root.getJSONArray("receipts");
				if (recArr != null) {
					for (int i = 0; i < recArr.size(); i++) {
						JSONObject ro = recArr.getJSONObject(i);
						if (ro == null) {
							continue;
						}
						String reqId = ro.getString("id");
						String shaB64 = ro.getString("sha");
						int rev = ro.getIntValue("rev");
						if (reqId == null || !reqId.matches("[A-Za-z0-9_-]{1,64}") || shaB64 == null || rev <= 0) {
							continue;
						}
						byte[] shaBytes = Base64.getDecoder().decode(shaB64);
						if (shaBytes.length != 32) {
							continue;
						}
						receipts.add(StarsPlaneLocalV1.Receipt.newBuilder()
								.setRequestId(reqId)
								.setCommandSha256(ByteString.copyFrom(shaBytes))
								.setRevision(rev)
								.build());
					}
				}
			} else {
				// 兼容旧版纯 JSONArray 格式，自动无缝升级
				arr = JSON.parseArray(trimmed);
			}
			if (arr == null) {
				return;
			}
			for (int i = 0; i < arr.size(); i++) {
				JSONObject o = arr.getJSONObject(i);
				if (o == null) {
					continue;
				}
				int suitId = o.getIntValue("suitId");
				if (suitId < 1 || suitId > planNum) {
					continue;
				}
				String suitName = o.getString("suitName");
				int[] slots = new int[SLOT_COUNT];
				JSONArray slotArr = o.getJSONArray("slots");
				Set<Integer> used = new HashSet<>();
				if (slotArr != null) {
					for (int s = 0; s < Math.min(SLOT_COUNT, slotArr.size()); s++) {
						int cfgId = slotArr.getIntValue(s);
						if (cfgId <= 0 || !fightersByCfgId.containsKey(cfgId) || !used.add(cfgId)) {
							continue;
						}
						if (rules != null && !rules.slotUnlocked(airportLevel, s + 1)) {
							continue;
						}
						slots[s] = cfgId;
					}
				}
				suitsById.put(suitId, new SuitData(suitId, suitName == null ? "" : suitName, slots));
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}

	private void normalizeReceipts() {
		if (revision <= 0) {
			revision = 0;
			receipts.clear();
			return;
		}
		int expectedCount = Math.min(revision, StarsPlaneState.MAX_RECEIPTS);
		int minRev = revision - expectedCount + 1;
		Map<Integer, StarsPlaneLocalV1.Receipt> byRev = new TreeMap<>();
		Set<String> seenIds = new HashSet<>();
		for (StarsPlaneLocalV1.Receipt r : receipts) {
			int rev = r.getRevision();
			if (rev >= minRev && rev <= revision && seenIds.add(r.getRequestId()) && r.getCommandSha256().size() == 32) {
				byRev.put(rev, r);
			}
		}
		receipts.clear();
		for (int rev = minRev; rev <= revision; rev++) {
			StarsPlaneLocalV1.Receipt existing = byRev.get(rev);
			if (existing != null) {
				receipts.add(existing);
			} else {
				String synthId = uniqueInternalRequestId(rev, "sync", seenIds);
				seenIds.add(synthId);
				receipts.add(StarsPlaneLocalV1.Receipt.newBuilder()
						.setRequestId(synthId)
						.setCommandSha256(sha256(synthId))
						.setRevision(rev)
						.build());
			}
		}
	}

	private static String uniqueInternalRequestId(int rev, String tag, Set<String> usedIds) {
		String safeTag = (tag == null ? "srv" : tag).replaceAll("[^A-Za-z0-9_-]", "");
		if (safeTag.isEmpty()) {
			safeTag = "srv";
		}
		if (safeTag.length() > 24) {
			safeTag = safeTag.substring(0, 24);
		}
		String candidate = "srv_" + rev + "_" + safeTag;
		int suffix = 1;
		while (usedIds != null && usedIds.contains(candidate)) {
			candidate = "srv_" + rev + "_" + safeTag + "_" + (suffix++);
		}
		return candidate.length() > 64 ? candidate.substring(0, 64) : candidate;
	}

	private static ByteString sha256(String text) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			return ByteString.copyFrom(md.digest(text.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private void bumpRevisionInternal(String tag) {
		if (revision >= Integer.MAX_VALUE) {
			return;
		}
		revision++;
		Set<String> usedIds = new HashSet<>();
		for (StarsPlaneLocalV1.Receipt r : receipts) {
			usedIds.add(r.getRequestId());
		}
		String reqId = uniqueInternalRequestId(revision, tag, usedIds);
		receipts.add(StarsPlaneLocalV1.Receipt.newBuilder()
				.setRequestId(reqId)
				.setCommandSha256(sha256(reqId))
				.setRevision(revision)
				.build());
		while (receipts.size() > StarsPlaneState.MAX_RECEIPTS) {
			receipts.remove(0);
		}
	}

	public synchronized String serializeFighters() {
		JSONArray arr = new JSONArray();
		for (FighterData f : fightersByCfgId.values()) {
			JSONObject o = new JSONObject(true);
			o.put("uuid", f.getUuid());
			o.put("cfgId", f.getCfgId());
			o.put("level", f.getLevel());
			o.put("starLevel", f.getStarLevel());
			o.put("stepLevel", f.getStepLevel());
			arr.add(o);
		}
		return arr.toJSONString();
	}

	public synchronized String serializeSuits() {
		JSONArray arr = new JSONArray();
		for (SuitData suit : suitsById.values()) {
			JSONObject o = new JSONObject(true);
			o.put("suitId", suit.getSuitId());
			o.put("suitName", suit.getSuitName());
			JSONArray slots = new JSONArray();
			for (int cfgId : suit.getSlots()) {
				slots.add(cfgId);
			}
			o.put("slots", slots);
			arr.add(o);
		}
		JSONArray recArr = new JSONArray();
		for (StarsPlaneLocalV1.Receipt r : receipts) {
			JSONObject ro = new JSONObject(true);
			ro.put("id", r.getRequestId());
			ro.put("sha", Base64.getEncoder().encodeToString(r.getCommandSha256().toByteArray()));
			ro.put("rev", r.getRevision());
			recArr.add(ro);
		}
		JSONObject root = new JSONObject(true);
		root.put("rev", revision);
		root.put("suits", arr);
		root.put("receipts", recArr);
		return root.toJSONString();
	}

	private static String genFighterUuid() {
		try {
			String id = HawkUUIDGenerator.genUUID();
			if (!HawkOSOperator.isEmptyString(id)) {
				return id;
			}
		} catch (Throwable ignored) {
			// 单测无 Hawk 引擎初始化时回退标准 UUID
		}
		return UUID.randomUUID().toString().replace("-", "");
	}

	private static StarsPlaneRules safeRules() {
		try {
			return StarsPlaneRules.current();
		} catch (Exception e) {
			return null;
		}
	}

	public boolean isEffValLoaded() {
		return effValLoaded;
	}

	public synchronized void loadEffVal() {
		StarsPlaneRules rules = safeRules();
		if (rules == null) {
			staticEffValMap = ImmutableMap.of();
			airportPower = 0;
			fightPower = 0;
			effValLoaded = true;
			return;
		}
		Map<Integer, Double> totals = new HashMap<>();
		for (Map.Entry<Integer, Double> e : rules.airportAttributes(airportLevel).entrySet()) {
			totals.merge(e.getKey(), e.getValue(), Double::sum);
		}
		int aPower = rules.airport(airportLevel).getPower();
		int fPower = 0;
		for (FighterData f : fightersByCfgId.values()) {
			StarsPlaneRules.Stats stats = rules.fighter(f.toRuleFighter());
			fPower = Math.addExact(fPower, stats.power);
			for (Map.Entry<Integer, Double> e : stats.attributes.entrySet()) {
				totals.merge(e.getKey(), e.getValue(), Double::sum);
			}
		}
		Map<Integer, Integer> intMap = new HashMap<>();
		for (Map.Entry<Integer, Double> e : totals.entrySet()) {
			int val = (int) Math.round(e.getValue());
			if (val != 0) {
				intMap.put(e.getKey(), val);
			}
		}
		this.staticEffValMap = ImmutableMap.copyOf(intMap);
		this.airportPower = aPower;
		this.fightPower = fPower;
		this.effValLoaded = true;
	}

	public synchronized void reloadCache() {
		this.effValLoaded = false;
		loadEffVal();
	}

	public int getAirportPower() {
		if (!effValLoaded) {
			loadEffVal();
		}
		return airportPower;
	}

	public int getFightPower() {
		if (!effValLoaded) {
			loadEffVal();
		}
		return fightPower;
	}

	public int getTotalPower() {
		return getAirportPower() + getFightPower();
	}

	/**
	 * 汇入玩家属性（静态属性：机场 + 已拥有战机全量生效；战机战斗技能 91001~91005：优先冻结行军快照 > 显式不携带归零 > 显式列表/当前方案）。
	 */
	public int getEffVal(int effId, EffectParams effParams) {
		if (!effValLoaded) {
			loadEffVal();
		}
		if (effParams != null && effParams.getStarsPlaneSnapshot() != null) {
			StarsPlaneLocalV1.MemberSnapshot snap = effParams.getStarsPlaneSnapshot();
			if (effId == EffType.EFF_90000_VALUE) {
				return Math.max(0, snap.getControl());
			}
			if (isFighterSkillEff(effId)) {
				for (StarsPlaneLocalV1.EffectValue ev : snap.getEffectsList()) {
					if (ev.getEffectId() == effId) {
						return ev.getValue();
					}
				}
				return 0;
			}
		} else if (effParams != null && effParams.isStarsPlaneExplicitlyCleared()) {
			if (effId == EffType.EFF_90000_VALUE
					|| effId == EffType.EFF_90001_VALUE
					|| effId == EffType.EFF_90002_VALUE
					|| isFighterSkillEff(effId)) {
				return 0;
			}
		}
		int val = staticEffValMap.getOrDefault(effId, 0);
		if (isFighterSkillEff(effId)) {
			val += getDeployedFighterSkillEff(effId, effParams);
		}
		return val;
	}

	public static boolean isFighterSkillEff(int effId) {
		return effId >= EffType.EFF_91001_VALUE && effId <= EffType.EFF_91005_VALUE;
	}

	private synchronized int getDeployedFighterSkillEff(int effId, EffectParams effParams) {
		StarsPlaneRules rules = safeRules();
		if (rules == null || fightersByCfgId.isEmpty()) {
			return 0;
		}
		List<FighterData> active = resolveActiveFighters(effParams, rules);
		double sum = 0.0;
		for (FighterData f : active) {
			StarsPlaneRules.Stats stats = rules.fighter(f.toRuleFighter());
			sum += stats.skillEffects.getOrDefault(effId, 0.0);
		}
		return (int) Math.round(sum);
	}

	/**
	 * 解析本次出征/守城实际生效的战机列表（优先级：显式 starsFighterId > 编队方案 starsplaneSuit > 当前默认方案 currSuit）。
	 */
	public synchronized List<FighterData> resolveActiveFighters(EffectParams effParams) {
		return resolveActiveFighters(effParams, safeRules());
	}

	private List<FighterData> resolveActiveFighters(EffectParams effParams, StarsPlaneRules rules) {
		if (fightersByCfgId.isEmpty()) {
			return Collections.emptyList();
		}
		int maxSlots = rules != null ? rules.unlockedSlotCount(airportLevel) : SLOT_COUNT;
		if (maxSlots <= 0) {
			return Collections.emptyList();
		}
		List<FighterData> result = new ArrayList<>(maxSlots);
		if (effParams != null && effParams.getStarsFighterIds() != null && !effParams.getStarsFighterIds().isEmpty()) {
			Set<Integer> seen = new LinkedHashSet<>();
			for (Integer cfgId : effParams.getStarsFighterIds()) {
				if (cfgId == null || cfgId <= 0 || !seen.add(cfgId)) {
					continue;
				}
				FighterData f = fightersByCfgId.get(cfgId);
				if (f != null) {
					result.add(f);
					if (result.size() >= maxSlots) {
						break;
					}
				}
			}
			return result;
		}
		int targetSuitId = (effParams != null && effParams.getStarsplaneSuit() >= 1 && suitsById.containsKey(effParams.getStarsplaneSuit()))
				? effParams.getStarsplaneSuit()
				: currSuit;
		SuitData suit = suitsById.get(targetSuitId);
		if (suit == null) {
			return Collections.emptyList();
		}
		for (int slot = 1; slot <= SLOT_COUNT; slot++) {
			if (rules != null && !rules.slotUnlocked(airportLevel, slot)) {
				continue;
			}
			int cfgId = suit.getSlotFighter(slot);
			if (cfgId > 0) {
				FighterData f = fightersByCfgId.get(cfgId);
				if (f != null) {
					result.add(f);
				}
			}
		}
		return result;
	}

	public synchronized int getAirportLevel() {
		return airportLevel;
	}

	public synchronized int getCurrSuit() {
		return currSuit;
	}

	public synchronized int getRevision() {
		return revision;
	}

	public synchronized List<StarsPlaneLocalV1.Receipt> getReceipts() {
		return Collections.unmodifiableList(new ArrayList<>(receipts));
	}

	public synchronized FighterData getFighter(int cfgId) {
		return fightersByCfgId.get(cfgId);
	}

	public synchronized Collection<FighterData> getFighters() {
		return Collections.unmodifiableCollection(new ArrayList<>(fightersByCfgId.values()));
	}

	public synchronized SuitData getSuit(int suitId) {
		return suitsById.get(suitId);
	}

	public synchronized List<SuitData> getSuits() {
		return Collections.unmodifiableList(new ArrayList<>(suitsById.values()));
	}

	public static boolean isFuncUnlocked(int cityLevel) {
		StarsPlaneRules rules = safeRules();
		return rules != null && rules.baseUnlocked(cityLevel);
	}

	private Snapshot captureSnapshot() {
		return new Snapshot(airportLevel, currSuit, serializeFighters(), serializeSuits());
	}

	private void restoreSnapshot(Snapshot snap) {
		entity.setAirportLevel(snap.airportLevel);
		entity.setCurrSuit(snap.currSuit);
		entity.setFightersJson(snap.fightersJson);
		entity.setSuitsJson(snap.suitsJson);
		init(entity);
		reloadCache();
	}

	private void persist() {
		entity.setAirportLevel(airportLevel);
		entity.setCurrSuit(currSuit);
		entity.setFightersJson(serializeFighters());
		entity.setSuitsJson(serializeSuits());
		if (entity.isPersistable()) {
			entity.notifyUpdate();
		}
		reloadCache();
	}

	public static CostConsumer playerCostConsumer(Player player, int protocolCode) {
		return (costs, action) -> {
			ConsumeItems consume = ConsumeItems.valueOf();
			List<ItemInfo> itemInfos = toItemInfos(costs);
			consume.addConsumeInfo(itemInfos);
			if (!consume.checkConsume(player, protocolCode)) {
				return -1;
			}
			consume.consumeAndPush(player, action);
			return 0;
		};
	}

	/**
	 * StarsPlaneLocalV1 (310802) 专用静默扣费器：材料不足时不额外发送旧错误弹窗，由 310803 返回 INSUFFICIENT_ITEMS。
	 */
	public static CostConsumer silentPlayerCostConsumer(Player player) {
		return (costs, action) -> {
			ConsumeItems consume = ConsumeItems.valueOf();
			List<ItemInfo> itemInfos = toItemInfos(costs);
			consume.addConsumeInfo(itemInfos);
			if (!consume.checkConsume(player)) {
				return -1;
			}
			consume.consumeAndPush(player, action);
			return 0;
		};
	}

	public static CostRefunder playerCostRefunder(Player player) {
		return (costs, action) -> {
			try {
				AwardItems refund = AwardItems.valueOf();
				refund.addItemInfos(toItemInfos(costs));
				refund.rewardTakeAffectAndPush(player, Action.SYS_MAIL_AWARD, false);
				HawkLog.errPrintln("starsplane rollback refunded items, playerId: {}, action: {}, costs: {}",
						player.getId(), action, costs.size());
			} catch (Exception ex) {
				HawkException.catchException(ex);
			}
		};
	}

	public static List<ItemInfo> toItemInfos(List<StarsPlaneRules.Cost> costs) {
		List<ItemInfo> list = new ArrayList<>(costs.size());
		for (StarsPlaneRules.Cost c : costs) {
			list.add(new ItemInfo(c.type, c.id, c.count));
		}
		return list;
	}

	private int commitWithCost(List<StarsPlaneRules.Cost> costs, Action action,
			CostConsumer costConsumer, CostRefunder costRefunder, Runnable mutator) {
		Snapshot before = captureSnapshot();
		int consumeRet = costConsumer.consume(costs, action);
		if (consumeRet != 0) {
			return consumeRet;
		}
		try {
			mutator.run();
			persist();
			return 0;
		} catch (RuntimeException ex) {
			restoreSnapshot(before);
			if (costRefunder != null) {
				costRefunder.refund(costs, action);
			}
			HawkLog.errPrintln("starsplane state commit failed and rolled back, playerId: {}, action: {}",
					entity.getPlayerId(), action);
			throw ex;
		}
	}

	/**
	 * 1. 升级星轨机场 (STARSPLANE_AIRPORT_LEVEL_UP_C = 202101)
	 */
	public synchronized int upgradeAirport(int cityLevel, CostConsumer costConsumer, CostRefunder costRefunder) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (!rules.hasAirport(airportLevel)) {
			return Status.Error.STARSPLANE_AIRPORT_NOT_EXIST_VALUE;
		}
		if (!rules.hasAirport(airportLevel + 1)) {
			return Status.Error.STARSPLANE_AIRPORT_MAX_LEVEL_VALUE;
		}
		List<StarsPlaneRules.Cost> costs = rules.airportCost(airportLevel);
		int prevLevel = airportLevel;
		int ret = commitWithCost(costs, Action.MANHATTAN_BASE_LEVEL_UP, costConsumer, costRefunder, () -> {
			airportLevel = prevLevel + 1;
			bumpRevisionInternal("airport_up");
		});
		if (ret == 0) {
			HawkLog.logPrintln("starsplane airport levelup success, playerId: {}, level: {} -> {}",
					entity.getPlayerId(), prevLevel, airportLevel);
		}
		return ret;
	}

	/**
	 * 2. 解锁战机 (STARSPLANE_FIGHTER_UNLOCK_C = 202002)
	 */
	public synchronized int unlockFighter(int cityLevel, int fighterCfgId, CostConsumer costConsumer, CostRefunder costRefunder) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (!rules.hasFighter(fighterCfgId)) {
			return Status.Error.STARSPLANE_FIGHTER_NOT_EXIST_VALUE;
		}
		if (fightersByCfgId.containsKey(fighterCfgId)) {
			return Status.Error.STARSPLANE_FIGHTER_UNLOCKED_VALUE;
		}
		List<StarsPlaneRules.Cost> costs = rules.unlockCost(fighterCfgId);
		int ret = commitWithCost(costs, Action.MANHATTAN_SW_UNLOCK, costConsumer, costRefunder, () -> {
			fightersByCfgId.put(fighterCfgId, new FighterData(genFighterUuid(), fighterCfgId, 1, 0, 0));
			bumpRevisionInternal("fighter_unlock");
		});
		if (ret == 0) {
			HawkLog.logPrintln("starsplane fighter unlock success, playerId: {}, cfgId: {}",
					entity.getPlayerId(), fighterCfgId);
		}
		return ret;
	}

	/**
	 * 3. 战机升级 (STARSPLANE_FIGHTER_LEVEL_UP_C = 202103)
	 * 注意：满级（level+1 不存在）时严格跳过扣费并返回 STARSPLANE_FIGHTER_MAX_LEVEL。
	 */
	public synchronized int upgradeFighterLevel(int cityLevel, int fighterCfgId, CostConsumer costConsumer, CostRefunder costRefunder) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (!rules.hasFighter(fighterCfgId)) {
			return Status.Error.STARSPLANE_FIGHTER_NOT_EXIST_VALUE;
		}
		FighterData fighter = fightersByCfgId.get(fighterCfgId);
		if (fighter == null) {
			return Status.Error.STARSPLANE_FIGHTER_LOCKED_VALUE;
		}
		StarsPlaneRules.Stats stats = rules.fighter(fighter.toRuleFighter());
		if (stats.levelMax) {
			return Status.Error.STARSPLANE_FIGHTER_MAX_LEVEL_VALUE;
		}
		List<StarsPlaneRules.Cost> costs = rules.levelCost(fighterCfgId, fighter.getLevel());
		int prevLevel = fighter.getLevel();
		int ret = commitWithCost(costs, Action.MANHATTAN_SW_LEVEL_UP, costConsumer, costRefunder, () -> {
			fighter.setLevel(prevLevel + 1);
			bumpRevisionInternal("fighter_lvup");
		});
		if (ret == 0) {
			HawkLog.logPrintln("starsplane fighter levelup success, playerId: {}, cfgId: {}, level: {} -> {}",
					entity.getPlayerId(), fighterCfgId, prevLevel, fighter.getLevel());
		}
		return ret;
	}

	/**
	 * 4. 战机进阶/升星 (STARSPLANE_FIGHTER_STEP_UP_C = 202104)
	 */
	public synchronized int upgradeFighterStep(int cityLevel, int fighterCfgId, CostConsumer costConsumer, CostRefunder costRefunder) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (!rules.hasFighter(fighterCfgId)) {
			return Status.Error.STARSPLANE_FIGHTER_NOT_EXIST_VALUE;
		}
		FighterData fighter = fightersByCfgId.get(fighterCfgId);
		if (fighter == null) {
			return Status.Error.STARSPLANE_FIGHTER_LOCKED_VALUE;
		}
		StarsPlaneRules.Stats stats = rules.fighter(fighter.toRuleFighter());
		if (stats.starMax) {
			return Status.Error.STARSPLANE_FIGHTER_MAX_STAGE_VALUE;
		}
		List<StarsPlaneRules.Cost> costs = rules.starCost(fighterCfgId, fighter.getStarLevel(), fighter.getStepLevel());
		int prevStar = fighter.getStarLevel();
		int prevStep = fighter.getStepLevel();
		int ret = commitWithCost(costs, Action.MANHATTAN_SW_STAGE_UP, costConsumer, costRefunder, () -> {
			fighter.setStarLevel(stats.nextStar);
			fighter.setStepLevel(stats.nextStage);
			bumpRevisionInternal("fighter_star");
		});
		if (ret == 0) {
			HawkLog.logPrintln("starsplane fighter stepup success, playerId: {}, cfgId: {}, star/step: {}/{} -> {}/{}",
					entity.getPlayerId(), fighterCfgId, prevStar, prevStep, fighter.getStarLevel(), fighter.getStepLevel());
		}
		return ret;
	}

	/**
	 * 5. 战机编队部署 (STARSPLANE_FIGHTER_DEPLOY_C = 202105)
	 */
	public synchronized int deployFighter(int cityLevel, int fighterCfgId, int slotId) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (!rules.hasFighter(fighterCfgId)) {
			return Status.Error.STARSPLANE_FIGHTER_NOT_EXIST_VALUE;
		}
		if (!fightersByCfgId.containsKey(fighterCfgId)) {
			return Status.Error.STARSPLANE_FIGHTER_LOCKED_VALUE;
		}
		if (slotId < 1 || slotId > SLOT_COUNT) {
			return Status.Error.STARSPLANE_SLOT_ERROR_VALUE;
		}
		if (!rules.slotUnlocked(airportLevel, slotId)) {
			return Status.Error.STARSPLANE_DEPLOY_LEVEL_LOW_VALUE;
		}
		SuitData suit = suitsById.get(currSuit);
		if (suit == null) {
			return Status.Error.STARSPLANE_SUIT_ERROR_VALUE;
		}
		if (suit.findSlotByCfgId(fighterCfgId) > 0) {
			return Status.Error.STARSPLANE_FIGHTER_DEPLOYED_VALUE;
		}
		if (suit.getSlotFighter(slotId) > 0) {
			return Status.Error.STARSPLANE_SLOT_OCCUPY_VALUE;
		}
		if (suit.deployedCount() >= rules.unlockedSlotCount(airportLevel)) {
			return Status.Error.STARSPLANE_DEPLOY_COUNT_MAX_VALUE;
		}
		suit.setSlotFighter(slotId, fighterCfgId);
		bumpRevisionInternal("deploy");
		persist();
		HawkLog.logPrintln("starsplane deploy success, playerId: {}, suitId: {}, slotId: {}, cfgId: {}",
				entity.getPlayerId(), currSuit, slotId, fighterCfgId);
		return 0;
	}

	/**
	 * 6. 战机编队卸下 (STARSPLANE_FIGHTER_UNDEPLOY_C = 202106)
	 */
	public synchronized int undeployFighter(int cityLevel, int fighterCfgId, int slotId) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		SuitData suit = suitsById.get(currSuit);
		if (suit == null) {
			return Status.Error.STARSPLANE_SUIT_ERROR_VALUE;
		}
		if (fighterCfgId <= 0 && slotId <= 0) {
			return Status.Error.STARSPLANE_UNDEPLOY_FAILED_VALUE;
		}
		if (fighterCfgId > 0) {
			if (!rules.hasFighter(fighterCfgId)) {
				return Status.Error.STARSPLANE_FIGHTER_NOT_EXIST_VALUE;
			}
			if (!fightersByCfgId.containsKey(fighterCfgId)) {
				return Status.Error.STARSPLANE_FIGHTER_LOCKED_VALUE;
			}
		}
		int targetSlot = slotId;
		if (targetSlot > 0) {
			if (targetSlot > SLOT_COUNT) {
				return Status.Error.STARSPLANE_SLOT_ERROR_VALUE;
			}
			int occupied = suit.getSlotFighter(targetSlot);
			if (occupied <= 0 || (fighterCfgId > 0 && occupied != fighterCfgId)) {
				return Status.Error.STARSPLANE_FIGHTER_UNDEPLOY_VALUE;
			}
		} else {
			targetSlot = suit.findSlotByCfgId(fighterCfgId);
			if (targetSlot <= 0) {
				return Status.Error.STARSPLANE_FIGHTER_UNDEPLOY_VALUE;
			}
		}
		int removedCfgId = suit.getSlotFighter(targetSlot);
		suit.setSlotFighter(targetSlot, 0);
		bumpRevisionInternal("undeploy");
		persist();
		HawkLog.logPrintln("starsplane undeploy success, playerId: {}, suitId: {}, slotId: {}, cfgId: {}",
				entity.getPlayerId(), currSuit, targetSlot, removedCfgId);
		return 0;
	}

	/**
	 * 7. 切换编队方案 (STARSPLANE_SUIT_SWITCH_C = 202107)
	 */
	public synchronized int switchSuit(int cityLevel, int suitId) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (suitId < 1 || suitId > rules.planCount() || !suitsById.containsKey(suitId)) {
			return Status.Error.STARSPLANE_SUIT_ERROR_VALUE;
		}
		if (suitId == currSuit) {
			return Status.Error.STARSPLANE_SUIT_SAME_VALUE;
		}
		int prevSuit = currSuit;
		currSuit = suitId;
		bumpRevisionInternal("switch");
		persist();
		HawkLog.logPrintln("starsplane suit switch success, playerId: {}, suit: {} -> {}",
				entity.getPlayerId(), prevSuit, currSuit);
		return 0;
	}

	/**
	 * 8. 修改编队方案名 (STARSPLANE_SUIT_NAME_CHANGE_C = 202108)
	 */
	public synchronized int changeSuitName(int cityLevel, int suitId, String suitName) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.baseUnlocked(cityLevel)) {
			return Status.Error.STARSPLANE_LOCK_STATE_VALUE;
		}
		if (suitId < 1 || suitId > rules.planCount() || !suitsById.containsKey(suitId)) {
			return Status.Error.STARSPLANE_SUIT_ERROR_VALUE;
		}
		int nameErr = validateSuitName(suitName);
		if (nameErr != 0) {
			return nameErr;
		}
		suitsById.get(suitId).setSuitName(suitName);
		bumpRevisionInternal("rename");
		persist();
		HawkLog.logPrintln("starsplane suit rename success, playerId: {}, suitId: {}, name: {}",
				entity.getPlayerId(), suitId, suitName);
		return 0;
	}

	public static int validateSuitName(String suitName) {
		if (suitName == null || suitName.isEmpty() || suitName.trim().isEmpty()) {
			return Status.NameError.NAME_BLANK_ERROR_VALUE;
		}
		if (!suitName.equals(suitName.trim())) {
			return Status.NameError.CONTAIN_ILLEGAL_CHART_VALUE;
		}
		if (suitName.codePointCount(0, suitName.length()) > MAX_SUIT_NAME_CODE_POINTS
				|| suitName.getBytes(StandardCharsets.UTF_8).length > MAX_SUIT_NAME_UTF8_BYTES) {
			return Status.NameError.NAME_LENGTH_ERROR_VALUE;
		}
		for (int i = 0; i < suitName.length();) {
			int cp = suitName.codePointAt(i);
			if (Character.isISOControl(cp) || (cp >= 0xD800 && cp <= 0xDFFF) || cp == ',' || cp == '_') {
				return Status.NameError.CONTAIN_ILLEGAL_CHART_VALUE;
			}
			i += Character.charCount(cp);
		}
		return 0;
	}

	// ==================== StarsPlaneLocalV1 (310801-310803) 权威写入与幂等执行 ====================

	public synchronized StarsPlaneLocalV1.State buildLocalState() {
		StarsPlaneRules rules = safeRules();
		int planCount = rules != null ? rules.planCount() : DEFAULT_PLAN_NUM;
		StarsPlaneLocalV1.State.Builder sb = StarsPlaneLocalV1.State.newBuilder()
				.setSchemaVersion(StarsPlaneState.VERSION)
				.setRevision(Math.max(0, revision))
				.setAirportLevel(airportLevel)
				.setCurrentPlan(currSuit);
		for (FighterData f : fightersByCfgId.values()) {
			sb.addFighters(StarsPlaneLocalV1.Fighter.newBuilder()
					.setCfgId(f.getCfgId())
					.setLevel(f.getLevel())
					.setStarLevel(f.getStarLevel())
					.setStepLevel(f.getStepLevel()));
		}
		for (int planId = 1; planId <= planCount; planId++) {
			SuitData suit = suitsById.get(planId);
			String name = suit == null ? "" : suit.getSuitName();
			int[] slots = suit == null ? new int[SLOT_COUNT] : suit.getSlots();
			StarsPlaneLocalV1.Plan.Builder pb = StarsPlaneLocalV1.Plan.newBuilder()
					.setId(planId)
					.setName(name == null ? "" : name);
			for (int s = 0; s < SLOT_COUNT; s++) {
				pb.addFighterIds(s < slots.length ? slots[s] : 0);
			}
			sb.addPlans(pb);
		}
		return sb.build();
	}

	public synchronized StarsPlaneLocalV1.StoredState buildStoredState() {
		normalizeReceipts();
		StarsPlaneLocalV1.StoredState.Builder stored = StarsPlaneLocalV1.StoredState.newBuilder()
				.setSchemaVersion(StarsPlaneState.VERSION)
				.setState(buildLocalState());
		for (StarsPlaneLocalV1.Receipt r : receipts) {
			stored.addReceipts(r);
		}
		return stored.build();
	}

	private void applyStoredState(StarsPlaneLocalV1.StoredState stored) {
		StarsPlaneLocalV1.State s = stored.getState();
		Map<Integer, String> existingUuids = new HashMap<>();
		for (FighterData old : fightersByCfgId.values()) {
			existingUuids.put(old.getCfgId(), old.getUuid());
		}
		this.airportLevel = s.getAirportLevel();
		this.currSuit = s.getCurrentPlan();
		this.revision = s.getRevision();
		this.fightersByCfgId.clear();
		for (StarsPlaneLocalV1.Fighter f : s.getFightersList()) {
			String uuid = existingUuids.getOrDefault(f.getCfgId(), genFighterUuid());
			this.fightersByCfgId.put(f.getCfgId(), new FighterData(
					uuid, f.getCfgId(), f.getLevel(), f.getStarLevel(), f.getStepLevel()));
		}
		this.suitsById.clear();
		for (StarsPlaneLocalV1.Plan p : s.getPlansList()) {
			int[] slots = new int[SLOT_COUNT];
			for (int i = 0; i < Math.min(SLOT_COUNT, p.getFighterIdsCount()); i++) {
				slots[i] = p.getFighterIds(i);
			}
			this.suitsById.put(p.getId(), new SuitData(p.getId(), p.getName(), slots));
		}
		this.receipts.clear();
		this.receipts.addAll(stored.getReceiptsList());
	}

	private static Action resolveLocalAction(StarsPlaneLocalV1.Operation op) {
		if (op == null) {
			return Action.MANHATTAN_BASE_LEVEL_UP;
		}
		switch (op) {
		case AIRPORT_UPGRADE:
			return Action.MANHATTAN_BASE_LEVEL_UP;
		case FIGHTER_UNLOCK:
			return Action.MANHATTAN_SW_UNLOCK;
		case FIGHTER_UPGRADE:
			return Action.MANHATTAN_SW_LEVEL_UP;
		case FIGHTER_STAR_UP:
			return Action.MANHATTAN_SW_STAGE_UP;
		default:
			return Action.MANHATTAN_BASE_LEVEL_UP;
		}
	}

	/**
	 * 原子执行 StarsPlaneLocalV1 (310802) 写入指令：
	 * 支持幂等重试（同 requestId 同内容直接返回 OK 且不重复扣材）、REQUEST_CONFLICT、REVISION_CONFLICT、
	 * 材料校验扣费与持久化失败自动回滚退款。
	 */
	public synchronized LocalCommandResult executeLocalCommand(int cityLevel, StarsPlaneLocalV1.Command command,
			CostConsumer costConsumer, CostRefunder costRefunder) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		StarsPlaneState model = new StarsPlaneState(rules);
		StarsPlaneLocalV1.StoredState current = buildStoredState();
		StarsPlaneState.Transition tx = model.plan(current, command, cityLevel);
		if (!tx.changed) {
			return new LocalCommandResult(tx.result, false, current.getState());
		}

		Action action = resolveLocalAction(command.getOperation());
		Snapshot before = captureSnapshot();
		boolean consumed = false;
		if (!tx.costs.isEmpty()) {
			if (costConsumer == null) {
				return new LocalCommandResult(StarsPlaneLocalV1.Result.STORAGE_UNAVAILABLE, false, current.getState());
			}
			int consumeRet = costConsumer.consume(tx.costs, action);
			if (consumeRet != 0) {
				return new LocalCommandResult(StarsPlaneLocalV1.Result.INSUFFICIENT_ITEMS, false, current.getState());
			}
			consumed = true;
		}

		try {
			applyStoredState(tx.after);
			persist();
			HawkLog.logPrintln("starsplane local command ok, playerId: {}, op: {}, reqId: {}, rev: {} -> {}",
					entity.getPlayerId(), command.getOperation(), command.getRequestId(),
					current.getState().getRevision(), this.revision);
			return new LocalCommandResult(StarsPlaneLocalV1.Result.OK, true, buildLocalState());
		} catch (RuntimeException ex) {
			restoreSnapshot(before);
			if (consumed && costRefunder != null) {
				costRefunder.refund(tx.costs, action);
			}
			HawkLog.errPrintln("starsplane local command failed and rolled back, playerId: {}, op: {}, reqId: {}",
					entity.getPlayerId(), command.getOperation(), command.getRequestId());
			HawkException.catchException(ex);
			return new LocalCommandResult(StarsPlaneLocalV1.Result.STORAGE_UNAVAILABLE, false, buildLocalState());
		}
	}

	public synchronized StarsPlaneLocalV1.Sync.Builder buildLocalSync(int cityLevel, StarsPlaneLocalV1.Result result,
			String requestId, StarsPlaneBattleConstCfg battleCfg) {
		StarsPlaneLocalV1.Sync.Builder sync = StarsPlaneLocalV1.Sync.newBuilder()
				.setSchemaVersion(StarsPlaneState.VERSION)
				.setResult(result == null ? StarsPlaneLocalV1.Result.OK : result)
				.setAvailable(true)
				.setBaseUnlocked(isFuncUnlocked(cityLevel))
				.setState(buildLocalState())
				.setCombatCapabilities(StarsPlaneSnapshotService.buildCombatCapabilities(battleCfg));
		if (requestId != null && requestId.matches("[A-Za-z0-9_-]{1,64}")) {
			sync.setRequestId(requestId);
		}
		return sync;
	}

	public void syncLocalToPlayer(Player player, StarsPlaneLocalV1.Result result, String requestId) {
		if (player == null) {
			return;
		}
		StarsPlaneLocalV1.Sync.Builder sync = buildLocalSync(
				player.getCityLevel(), result, requestId, StarsPlaneBattleConstCfg.getInstance());
		player.sendProtocol(HawkProtocol.valueOf(StarsPlaneLocalV1.WireCode.STARS_LOCAL_SYNC_S_VALUE, sync));
	}

	// ==================== GM 辅助接口 ====================

	public synchronized void gmSetAirportLevel(int level) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		int clamped = Math.max(1, Math.min(level, rules.maxAirportLevel()));
		this.airportLevel = clamped;
		// 若降低机场等级，清理不再解锁的槽位
		for (SuitData suit : suitsById.values()) {
			for (int s = 1; s <= SLOT_COUNT; s++) {
				if (!rules.slotUnlocked(this.airportLevel, s)) {
					suit.setSlotFighter(s, 0);
				}
			}
		}
		bumpRevisionInternal("gm_airport");
		persist();
	}

	public synchronized boolean gmUnlockFighter(int cfgId) {
		StarsPlaneRules rules = StarsPlaneRules.current();
		if (!rules.hasFighter(cfgId)) {
			return false;
		}
		fightersByCfgId.computeIfAbsent(cfgId, id -> new FighterData(genFighterUuid(), id, 1, 0, 0));
		bumpRevisionInternal("gm_unlock");
		persist();
		return true;
	}

	public synchronized void gmMaxAll() {
		StarsPlaneRules rules = StarsPlaneRules.current();
		this.airportLevel = rules.maxAirportLevel();
		int slotIdx = 1;
		SuitData activeSuit = suitsById.computeIfAbsent(currSuit, id -> new SuitData(id, "", new int[SLOT_COUNT]));
		for (int cfgId : rules.allFighterIds()) {
			FighterData f = fightersByCfgId.computeIfAbsent(cfgId, id -> new FighterData(genFighterUuid(), id, 1, 0, 0));
			f.setLevel(rules.maxFighterLevel(cfgId));
			StarsPlaneFighterStarCfg maxStar = rules.maxStarCfg(cfgId);
			f.setStarLevel(maxStar.getStars());
			f.setStepLevel(maxStar.getStage());
			if (slotIdx <= SLOT_COUNT && rules.slotUnlocked(airportLevel, slotIdx)) {
				activeSuit.setSlotFighter(slotIdx, cfgId);
				slotIdx++;
			}
		}
		bumpRevisionInternal("gm_maxall");
		persist();
	}

	public synchronized void gmReset() {
		StarsPlaneRules rules = safeRules();
		int planNum = rules != null ? rules.planCount() : DEFAULT_PLAN_NUM;
		this.airportLevel = 1;
		this.currSuit = 1;
		this.fightersByCfgId.clear();
		this.suitsById.clear();
		for (int i = 1; i <= planNum; i++) {
			this.suitsById.put(i, new SuitData(i, "", new int[SLOT_COUNT]));
		}
		if (this.revision > 0) {
			bumpRevisionInternal("gm_reset");
		}
		persist();
	}

	// ==================== 协议序列化与玩家同步 ====================

	public synchronized PBStarsplaneInfo.Builder buildPBStarsplaneInfo() {
		PBStarsplaneInfo.Builder info = PBStarsplaneInfo.newBuilder();
		info.setAirportLevel(airportLevel);
		info.setPower(getTotalPower());
		SuitData activeSuit = suitsById.get(currSuit);
		for (FighterData f : fightersByCfgId.values()) {
			boolean deployed = activeSuit != null && activeSuit.findSlotByCfgId(f.getCfgId()) > 0;
			info.addFighterInfos(buildPBFighterInfo(f, deployed));
		}
		return info;
	}

	/**
	 * 构建战报用星轨战机摘要（携带本场出征实际参战的战机列表）。
	 */
	public synchronized PBStarsplaneInfo.Builder buildBattleStarsplaneInfo(EffectParams effParams) {
		PBStarsplaneInfo.Builder info = PBStarsplaneInfo.newBuilder();
		info.setAirportLevel(airportLevel);
		info.setPower(getTotalPower());
		List<FighterData> active = resolveActiveFighters(effParams);
		for (FighterData f : active) {
			info.addFighterInfos(buildPBFighterInfo(f, true));
		}
		return info;
	}

	private PBFighterInfo.Builder buildPBFighterInfo(FighterData f, boolean deployed) {
		return PBFighterInfo.newBuilder()
				.setUuid(f.getUuid())
				.setCfgId(f.getCfgId())
				.setLevel(f.getLevel())
				.setStepLevel(f.getStepLevel())
				.setStarLevel(f.getStarLevel())
				.setDeployed(deployed ? 1 : 0);
	}

	public synchronized StarsplaneInfoSync.Builder buildInfoSync(boolean funcUnlocked) {
		StarsplaneInfoSync.Builder sync = StarsplaneInfoSync.newBuilder();
		sync.setFuncUnlocked(funcUnlocked ? 1 : 0);
		sync.setStarsplaneInfo(buildPBStarsplaneInfo());
		sync.setCurrSuit(currSuit);
		for (SuitData suit : suitsById.values()) {
			StarsplaneSuit.Builder suitPb = StarsplaneSuit.newBuilder();
			suitPb.setSuitId(suit.getSuitId());
			suitPb.setSuitName(suit.getSuitName());
			for (int slot = 1; slot <= SLOT_COUNT; slot++) {
				int cfgId = suit.getSlotFighter(slot);
				if (cfgId > 0) {
					FighterData f = fightersByCfgId.get(cfgId);
					if (f != null) {
						// 注意：DeployFighterPB.fighterId 为 string（对应 PBFighterInfo.uuid）
						suitPb.addFighters(DeployFighterPB.newBuilder()
								.setFighterId(f.getUuid())
								.setSlotId(slot));
					}
				}
			}
			sync.addSuitList(suitPb);
		}
		return sync;
	}

	public void syncToPlayer(Player player) {
		if (player == null) {
			return;
		}
		boolean unlocked = isFuncUnlocked(player.getCityLevel());
		player.sendProtocol(HawkProtocol.valueOf(HP.code2.STARSPLANE_INFO_SYNC_S_VALUE, buildInfoSync(unlocked)));
		syncLocalToPlayer(player, StarsPlaneLocalV1.Result.OK, null);
	}

	public void notifyChange(Player player, PowerChangeReason reason) {
		reloadCache();
		if (player == null) {
			return;
		}
		player.getEffect().syncEffect(player, SYNC_EFF_TYPES);
		if (reason != null) {
			player.refreshPowerElectric(reason);
		}
	}
}
