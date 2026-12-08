package com.hawk.activity.type.impl.seasonImmgration;

import com.alibaba.fastjson.JSONObject;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationServerRecord;
import org.hawk.os.HawkOSOperator;

/**
 * 活动410（赛季移民）区服迁入/迁出流水记录
 * 对齐客户端 RAActivity410RecordPopUp：
 *   immgrationType == 0 -> 迁出（展示 sourceRank）
 *   immgrationType == 1 -> 迁入（展示 immgrationRank）
 */
public class SeasonImmgrationRecord {

	/** 迁出记录（对齐客户端 immgrationType == 0 使用 sourceRank） */
	public static final int TYPE_EXPORT = 0;

	/** 迁入记录（对齐客户端 immgrationType != 0 使用 immgrationRank） */
	public static final int TYPE_IMPORT = 1;

	private String playerId = "";
	private String playerName = "";
	private String playerServer = "";
	private long playerStrength;
	private long immgrationValue;
	private int sourceRank;
	private int immgrationRank;
	private long recordTime;
	private int immgrationType;

	public SeasonImmgrationRecord() {
	}

	public PBSeasonImmgrationServerRecord.Builder toPB() {
		PBSeasonImmgrationServerRecord.Builder builder = PBSeasonImmgrationServerRecord.newBuilder();
		builder.setPlayerId(playerId == null ? "" : playerId);
		builder.setPlayerName(playerName == null ? "" : playerName);
		builder.setPlayerServer(playerServer == null ? "" : playerServer);
		builder.setPlayerStrength(Math.max(0L, playerStrength));
		builder.setImmgrationValue(Math.max(0L, immgrationValue));
		builder.setSourceRank(Math.max(0, sourceRank));
		builder.setImmgrationRank(Math.max(0, immgrationRank));
		builder.setRecordTime(recordTime);
		builder.setImmgrationType(immgrationType);
		return builder;
	}

	public String serialize() {
		JSONObject obj = new JSONObject();
		obj.put("playerId", playerId);
		obj.put("playerName", playerName);
		obj.put("playerServer", playerServer);
		obj.put("playerStrength", playerStrength);
		obj.put("immgrationValue", immgrationValue);
		obj.put("sourceRank", sourceRank);
		obj.put("immgrationRank", immgrationRank);
		obj.put("recordTime", recordTime);
		obj.put("immgrationType", immgrationType);
		return obj.toJSONString();
	}

	public static SeasonImmgrationRecord parseFrom(String json) {
		if (HawkOSOperator.isEmptyString(json)) {
			return null;
		}
		JSONObject obj = JSONObject.parseObject(json);
		if (obj == null) {
			return null;
		}
		SeasonImmgrationRecord record = new SeasonImmgrationRecord();
		record.playerId = obj.getString("playerId") == null ? "" : obj.getString("playerId");
		record.playerName = obj.getString("playerName") == null ? "" : obj.getString("playerName");
		record.playerServer = obj.getString("playerServer") == null ? "" : obj.getString("playerServer");
		record.playerStrength = obj.getLongValue("playerStrength");
		record.immgrationValue = obj.getLongValue("immgrationValue");
		record.sourceRank = obj.getIntValue("sourceRank");
		record.immgrationRank = obj.getIntValue("immgrationRank");
		record.recordTime = obj.getLongValue("recordTime");
		record.immgrationType = obj.getIntValue("immgrationType");
		return record;
	}

	public String getPlayerId() {
		return playerId;
	}

	public void setPlayerId(String playerId) {
		this.playerId = playerId == null ? "" : playerId;
	}

	public String getPlayerName() {
		return playerName;
	}

	public void setPlayerName(String playerName) {
		this.playerName = playerName == null ? "" : playerName;
	}

	public String getPlayerServer() {
		return playerServer;
	}

	public void setPlayerServer(String playerServer) {
		this.playerServer = playerServer == null ? "" : playerServer;
	}

	public long getPlayerStrength() {
		return playerStrength;
	}

	public void setPlayerStrength(long playerStrength) {
		this.playerStrength = Math.max(0L, playerStrength);
	}

	public long getImmgrationValue() {
		return immgrationValue;
	}

	public void setImmgrationValue(long immgrationValue) {
		this.immgrationValue = Math.max(0L, immgrationValue);
	}

	public int getSourceRank() {
		return sourceRank;
	}

	public void setSourceRank(int sourceRank) {
		this.sourceRank = Math.max(0, sourceRank);
	}

	public int getImmgrationRank() {
		return immgrationRank;
	}

	public void setImmgrationRank(int immgrationRank) {
		this.immgrationRank = Math.max(0, immgrationRank);
	}

	public long getRecordTime() {
		return recordTime;
	}

	public void setRecordTime(long recordTime) {
		this.recordTime = recordTime;
	}

	public int getImmgrationType() {
		return immgrationType;
	}

	public void setImmgrationType(int immgrationType) {
		this.immgrationType = immgrationType;
	}
}
