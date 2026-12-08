package com.hawk.game.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/**
 * 星轨战机战斗结算与出征能力常数配置（可热更配置，避免硬编码未确认战斗参数）。
 */
@HawkConfigManager.KVResource(file = "xml/stars_plane_battle_const.xml")
public class StarsPlaneBattleConstCfg extends HawkConfigBase {
	public static final String DEFAULT_ALLOWED_MARCH_TYPES =
			"2,3,4,5,7,8,11,12,13,14,15,17,18,19,20,21,22,23,24,25,"
			+ "41,42,43,44,46,47,48,50,51,52,53,58,59,60,61,62,63,66,67,68,70,71,72,"
			+ "139,140,141,146,188,189,231,232,233,274,275,276,277,280,281,282,295,296";

	private static final StarsPlaneBattleConstCfg DEFAULT_INSTANCE = new StarsPlaneBattleConstCfg(
			1, 16, 3500, 1, 1500, 1500, 100, 1, DEFAULT_ALLOWED_MARCH_TYPES);

	private final int battleEnabled;
	private final int maxCommanders;
	private final int baseTriggerProb;
	private final int controlTriggerDiff;
	private final int controlProbBonus;
	private final int controlDamageBonus;
	private final int yuhengScaleDivisor;
	private final int marchAvailable;
	private final String allowedMarchTypes;

	private List<Integer> allowedMarchTypeList = Collections.emptyList();
	private Set<Integer> allowedMarchTypeSet = Collections.emptySet();
	private boolean allowedMarchTypesValid = true;

	public StarsPlaneBattleConstCfg() {
		this.battleEnabled = 1;
		this.maxCommanders = 16;
		this.baseTriggerProb = 3500;
		this.controlTriggerDiff = 1;
		this.controlProbBonus = 1500;
		this.controlDamageBonus = 1500;
		this.yuhengScaleDivisor = 100;
		this.marchAvailable = 1;
		this.allowedMarchTypes = DEFAULT_ALLOWED_MARCH_TYPES;
		assemble();
	}

	public StarsPlaneBattleConstCfg(int battleEnabled, int maxCommanders, int baseTriggerProb,
			int controlTriggerDiff, int controlProbBonus, int controlDamageBonus, int yuhengScaleDivisor) {
		this(battleEnabled, maxCommanders, baseTriggerProb, controlTriggerDiff,
				controlProbBonus, controlDamageBonus, yuhengScaleDivisor, 1, DEFAULT_ALLOWED_MARCH_TYPES);
	}

	public StarsPlaneBattleConstCfg(int battleEnabled, int maxCommanders, int baseTriggerProb,
			int controlTriggerDiff, int controlProbBonus, int controlDamageBonus, int yuhengScaleDivisor,
			int marchAvailable, String allowedMarchTypes) {
		this.battleEnabled = battleEnabled;
		this.maxCommanders = maxCommanders;
		this.baseTriggerProb = baseTriggerProb;
		this.controlTriggerDiff = controlTriggerDiff;
		this.controlProbBonus = controlProbBonus;
		this.controlDamageBonus = controlDamageBonus;
		this.yuhengScaleDivisor = yuhengScaleDivisor;
		this.marchAvailable = marchAvailable;
		this.allowedMarchTypes = allowedMarchTypes == null ? "" : allowedMarchTypes;
		assemble();
	}

	public static StarsPlaneBattleConstCfg getInstance() {
		StarsPlaneBattleConstCfg cfg = HawkConfigManager.getInstance().getKVInstance(StarsPlaneBattleConstCfg.class);
		return cfg != null ? cfg : DEFAULT_INSTANCE;
	}

	@Override
	protected boolean assemble() {
		TreeSet<Integer> sorted = new TreeSet<>();
		boolean valid = true;
		if (allowedMarchTypes != null && !allowedMarchTypes.trim().isEmpty()) {
			String[] parts = allowedMarchTypes.split(",");
			for (String raw : parts) {
				String token = raw == null ? "" : raw.trim();
				if (token.isEmpty()) {
					continue;
				}
				try {
					int val = Integer.parseInt(token);
					if (val <= 0) {
						valid = false;
						break;
					}
					sorted.add(val);
				} catch (NumberFormatException e) {
					valid = false;
					break;
				}
			}
		}
		this.allowedMarchTypesValid = valid;
		this.allowedMarchTypeList = Collections.unmodifiableList(new ArrayList<>(sorted));
		this.allowedMarchTypeSet = Collections.unmodifiableSet(new LinkedHashSet<>(sorted));
		return valid;
	}

	public int getBattleEnabled() {
		return battleEnabled;
	}

	public boolean isBattleEnabled() {
		return battleEnabled > 0;
	}

	public int getMaxCommanders() {
		return maxCommanders;
	}

	public int getBaseTriggerProb() {
		return baseTriggerProb;
	}

	public int getControlTriggerDiff() {
		return controlTriggerDiff;
	}

	public int getControlProbBonus() {
		return controlProbBonus;
	}

	public int getControlDamageBonus() {
		return controlDamageBonus;
	}

	public int getYuhengScaleDivisor() {
		return yuhengScaleDivisor;
	}

	public int getMarchAvailable() {
		return marchAvailable;
	}

	public boolean isMarchAvailable() {
		return battleEnabled > 0 && marchAvailable > 0;
	}

	public String getAllowedMarchTypes() {
		return allowedMarchTypes;
	}

	public List<Integer> getAllowedMarchTypeList() {
		return allowedMarchTypeList;
	}

	public boolean isMarchTypeAllowed(int marchType) {
		return isMarchAvailable() && allowedMarchTypeSet.contains(marchType);
	}

	@Override
	protected boolean checkValid() {
		return (battleEnabled == 0 || battleEnabled == 1)
				&& (marchAvailable == 0 || marchAvailable == 1)
				&& allowedMarchTypesValid
				&& maxCommanders >= 1 && maxCommanders <= 64
				&& baseTriggerProb >= 0 && baseTriggerProb <= 10000
				&& controlTriggerDiff >= 1
				&& controlProbBonus >= 0 && controlProbBonus <= 10000
				&& controlDamageBonus >= 0 && controlDamageBonus <= 20000
				&& yuhengScaleDivisor >= 1 && yuhengScaleDivisor <= 100000;
	}
}
