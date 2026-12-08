package com.hawk.activity.type.impl.seasonImmgration;

import com.alibaba.fastjson.JSONObject;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationServerData;
import org.hawk.os.HawkOSOperator;

/**
 * 活动410（赛季移民）区服实时快照数据（持久化于全局 Redis）
 */
public class SeasonImmgrationServerData {

	private String serverId = "";

	/** 预热阶段锁定的区服初始实力强度（当期内不再变更） */
	private long serverStrength;

	/** 区服实力强度上限（serverPowerCap） */
	private long serverStrengthMax;

	/** 执行官设置的转入最低实力强度门槛 */
	private long immgrationStrengthLimit;

	/** 当前可迁入实力额度（初始 = serverStrengthMax - serverStrength，随迁入/前50迁出动态增减） */
	private long immgrationValue;

	/** 当期转入人数上限（immigrationJoinCnt） */
	private int immgrationCntLimit;

	/** 已成功转入人数 */
	private int immgrationCnt;

	/** 两阶段预占中人数（防止并发超卖） */
	private int reservedCnt;

	/** 两阶段预占中实力额度（防止并发超卖） */
	private long reservedStrength;

	/** 移民执行官玩家ID */
	private String leaderId = "";

	/** 移民执行官玩家名 */
	private String leaderName = "";

	/** 预热阶段初始实力强度是否已锁定 */
	private boolean strengthLocked;

	/** 执行官是否已锁定（开服前1小时锁定，当期内不再变更） */
	private boolean leaderLocked;

	/** 最近更新时间戳（ms） */
	private long updateTime;

	public SeasonImmgrationServerData() {
	}

	public long getAvailableImmgrationValue() {
		return Math.max(0L, immgrationValue - Math.max(0L, reservedStrength));
	}

	public int getEffectiveImmgrationCnt() {
		return Math.max(0, immgrationCnt) + Math.max(0, reservedCnt);
	}

	public boolean hasRemainingCapacity(long playerStrength) {
		return getEffectiveImmgrationCnt() < immgrationCntLimit
				&& getAvailableImmgrationValue() >= Math.max(0L, playerStrength);
	}

	public PBSeasonImmgrationServerData.Builder toPB() {
		PBSeasonImmgrationServerData.Builder builder = PBSeasonImmgrationServerData.newBuilder();
		builder.setServerId(serverId == null ? "" : serverId);
		builder.setServerStrength(Math.max(0L, serverStrength));
		builder.setServerStrengthMax(Math.max(0L, serverStrengthMax));
		builder.setImmgrationStrengthLimit(Math.max(0L, immgrationStrengthLimit));
		builder.setImmgrationValue(getAvailableImmgrationValue());
		builder.setImmgrationCntLimit(Math.max(0, immgrationCntLimit));
		builder.setImmgrationCnt(Math.min(Math.max(0, immgrationCntLimit), getEffectiveImmgrationCnt()));
		builder.setLeaderId(leaderId == null ? "" : leaderId);
		builder.setLeaderName(leaderName == null ? "" : leaderName);
		return builder;
	}

	public String serialize() {
		JSONObject obj = new JSONObject();
		obj.put("serverId", serverId);
		obj.put("serverStrength", serverStrength);
		obj.put("serverStrengthMax", serverStrengthMax);
		obj.put("immgrationStrengthLimit", immgrationStrengthLimit);
		obj.put("immgrationValue", immgrationValue);
		obj.put("immgrationCntLimit", immgrationCntLimit);
		obj.put("immgrationCnt", immgrationCnt);
		obj.put("reservedCnt", reservedCnt);
		obj.put("reservedStrength", reservedStrength);
		obj.put("leaderId", leaderId);
		obj.put("leaderName", leaderName);
		obj.put("strengthLocked", strengthLocked);
		obj.put("leaderLocked", leaderLocked);
		obj.put("updateTime", updateTime);
		return obj.toJSONString();
	}

	public static SeasonImmgrationServerData parseFrom(String json) {
		if (HawkOSOperator.isEmptyString(json)) {
			return null;
		}
		JSONObject obj = JSONObject.parseObject(json);
		if (obj == null) {
			return null;
		}
		SeasonImmgrationServerData data = new SeasonImmgrationServerData();
		data.serverId = obj.getString("serverId") == null ? "" : obj.getString("serverId");
		data.serverStrength = obj.getLongValue("serverStrength");
		data.serverStrengthMax = obj.getLongValue("serverStrengthMax");
		data.immgrationStrengthLimit = obj.getLongValue("immgrationStrengthLimit");
		data.immgrationValue = obj.getLongValue("immgrationValue");
		data.immgrationCntLimit = obj.getIntValue("immgrationCntLimit");
		data.immgrationCnt = obj.getIntValue("immgrationCnt");
		data.reservedCnt = Math.max(0, obj.getIntValue("reservedCnt"));
		data.reservedStrength = Math.max(0L, obj.getLongValue("reservedStrength"));
		data.leaderId = obj.getString("leaderId") == null ? "" : obj.getString("leaderId");
		data.leaderName = obj.getString("leaderName") == null ? "" : obj.getString("leaderName");
		data.strengthLocked = obj.getBooleanValue("strengthLocked");
		data.leaderLocked = obj.getBooleanValue("leaderLocked");
		data.updateTime = obj.getLongValue("updateTime");
		return data;
	}

	public String getServerId() {
		return serverId;
	}

	public void setServerId(String serverId) {
		this.serverId = serverId == null ? "" : serverId;
	}

	public long getServerStrength() {
		return serverStrength;
	}

	public void setServerStrength(long serverStrength) {
		this.serverStrength = Math.max(0L, serverStrength);
	}

	public long getServerStrengthMax() {
		return serverStrengthMax;
	}

	public void setServerStrengthMax(long serverStrengthMax) {
		this.serverStrengthMax = Math.max(0L, serverStrengthMax);
	}

	public long getImmgrationStrengthLimit() {
		return immgrationStrengthLimit;
	}

	public void setImmgrationStrengthLimit(long immgrationStrengthLimit) {
		this.immgrationStrengthLimit = Math.max(0L, immgrationStrengthLimit);
	}

	public long getImmgrationValue() {
		return immgrationValue;
	}

	public void setImmgrationValue(long immgrationValue) {
		this.immgrationValue = Math.max(0L, immgrationValue);
	}

	public int getImmgrationCntLimit() {
		return immgrationCntLimit;
	}

	public void setImmgrationCntLimit(int immgrationCntLimit) {
		this.immgrationCntLimit = Math.max(0, immgrationCntLimit);
	}

	public int getImmgrationCnt() {
		return immgrationCnt;
	}

	public void setImmgrationCnt(int immgrationCnt) {
		this.immgrationCnt = Math.max(0, immgrationCnt);
	}

	public int getReservedCnt() {
		return reservedCnt;
	}

	public void setReservedCnt(int reservedCnt) {
		this.reservedCnt = Math.max(0, reservedCnt);
	}

	public long getReservedStrength() {
		return reservedStrength;
	}

	public void setReservedStrength(long reservedStrength) {
		this.reservedStrength = Math.max(0L, reservedStrength);
	}

	public String getLeaderId() {
		return leaderId;
	}

	public void setLeaderId(String leaderId) {
		this.leaderId = leaderId == null ? "" : leaderId;
	}

	public String getLeaderName() {
		return leaderName;
	}

	public void setLeaderName(String leaderName) {
		this.leaderName = leaderName == null ? "" : leaderName;
	}

	public boolean isStrengthLocked() {
		return strengthLocked;
	}

	public void setStrengthLocked(boolean strengthLocked) {
		this.strengthLocked = strengthLocked;
	}

	public boolean isLeaderLocked() {
		return leaderLocked;
	}

	public void setLeaderLocked(boolean leaderLocked) {
		this.leaderLocked = leaderLocked;
	}

	public long getUpdateTime() {
		return updateTime;
	}

	public void setUpdateTime(long updateTime) {
		this.updateTime = updateTime;
	}
}
