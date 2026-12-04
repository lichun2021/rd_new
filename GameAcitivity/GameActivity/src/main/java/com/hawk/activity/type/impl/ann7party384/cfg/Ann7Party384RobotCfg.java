
package com.hawk.activity.type.impl.ann7party384.cfg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

@HawkConfigManager.XmlResource(file = "activity/act_ann7party384/act_ann7party384_Robot.xml")
public class Ann7Party384RobotCfg extends HawkConfigBase {
	
	@Id
	private final int robotId;
	
	/** 1.房主机器人 2.普通机器人 */
	private final int type;
	
	private final int list;
	
	/** 1.大于x个排队游客，生成房主机器人  2.大于x个没有满员的房间，生成普通机器人 */
	private final int robotCreateCondition;

	/** 生成机器人数量 min,max */
	private final String robotValue;
	
	/** 不再生成机器人数量 */
	private final int notCreateRobotLimit;
	
	
	private int robotValueMin, robotValueMax;
	
	private static List<Integer> roomCondList = new ArrayList<>();
	private static Map<Integer, Ann7Party384RobotCfg> roomCondConfigMap = new HashMap<>();
	
	private static List<Integer> guestCondList = new ArrayList<>();
	private static Map<Integer, Ann7Party384RobotCfg> guestCondConfigMap = new HashMap<>();
	
	public Ann7Party384RobotCfg() {
		robotId = 0;
		type = 1;
		list = 0;
		robotCreateCondition = 0;
		robotValue = "";
		notCreateRobotLimit = 0;
	}
	
	public boolean assemble() {
		if (type == 1) {
			roomCondList.add(robotCreateCondition);
			roomCondConfigMap.put(robotCreateCondition, this);
			Collections.sort(roomCondList);
		} else {
			guestCondList.add(robotCreateCondition);
			guestCondConfigMap.put(robotCreateCondition, this);
			Collections.sort(guestCondList);
		}
		
		String[] vals = robotValue.split(",");
		robotValueMin = Integer.parseInt(vals[0]);
		robotValueMax = Integer.parseInt(vals[1]);
		return true;
	}

	public int getRobotId() {
		return robotId;
	}

	public int getType() {
		return type;
	}

	public int getList() {
		return list;
	}

	public int getRobotCreateCondition() {
		return robotCreateCondition;
	}

	public String getRobotValue() {
		return robotValue;
	}

	public int getNotCreateRobotLimit() {
		return notCreateRobotLimit;
	}
	
	public int getRobotValueMin() {
		return robotValueMin;
	}

	public int getRobotValueMax() {
		return robotValueMax;
	}

	/**
	 * 生成房主机器人：小于最小的，不出；大于最大的，按最大的出；否则按紧挨的两个中较小的那个出（这里的最小或最大是指总排队人数）
	 * @param val
	 * @return
	 */
	public static Ann7Party384RobotCfg getConfigByRoomCondVal(int val) {
		if (val <= 0 || roomCondList.isEmpty()) {
			return null;
		}
		int maxVal = roomCondList.get(roomCondList.size() - 1);
		if (val >= maxVal) {
			return roomCondConfigMap.get(maxVal);
		}
		for (int i = 0; i < roomCondList.size() - 1; i++) {
			if (roomCondList.get(i) <= val && roomCondList.get(i+1) >= val) {
				return roomCondConfigMap.get(roomCondList.get(i));
			}
		}
		return null;
	}
	
	/**
	 * 生成房客机器人：小于最小的，或大于最大的，不出；否则按紧挨的两个中较小的那个出（这里的最小或最大是指真实玩家排队人数）
	 * @param val
	 * @return
	 */
	public static Ann7Party384RobotCfg getConfigByGuestCondVal(int val) {
		if (guestCondList.isEmpty() || val < guestCondList.get(0)) {
			return null;
		}
		int maxVal = guestCondList.get(guestCondList.size() - 1);
		if (val > maxVal) {
			return null;
		}
		if (guestCondList.size() == 1 && val >= guestCondList.get(0)) {
			return guestCondConfigMap.get(guestCondList.get(0));
		}
		for (int i = 0; i < guestCondList.size() - 1; i++) {
			if (guestCondList.get(i) <= val && guestCondList.get(i+1) >= val) {
				return guestCondConfigMap.get(guestCondList.get(i));
			}
		}
		return null;
	}
	
}
