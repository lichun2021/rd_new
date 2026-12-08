package com.hawk.activity.type.impl.seasonImmgration;

import com.alibaba.fastjson.JSONObject;
import com.hawk.game.protocol.Activity.PBSeasonImmgrationMemberApplyData;
import org.hawk.os.HawkOSOperator;

/**
 * 活动410（赛季移民）目标服待审批申请条目
 */
public class SeasonImmgrationApplyEntry {

	private String playerId = "";
	private String serverId = "";
	private String name = "";
	private int icon;
	private String pfIcon = "";
	private int cityLevel;
	private long strength;
	private long power;
	private long applyTime;

	public SeasonImmgrationApplyEntry() {
	}

	public PBSeasonImmgrationMemberApplyData.Builder toPB() {
		PBSeasonImmgrationMemberApplyData.Builder builder = PBSeasonImmgrationMemberApplyData.newBuilder();
		builder.setPlayerId(playerId == null ? "" : playerId);
		builder.setServerId(serverId == null ? "" : serverId);
		builder.setName(name == null ? "" : name);
		builder.setIcon(icon);
		builder.setPfIcon(pfIcon == null ? "" : pfIcon);
		builder.setCityLevel(cityLevel);
		builder.setStrength(Math.max(0L, strength));
		builder.setPower(Math.max(0L, power));
		return builder;
	}

	public String serialize() {
		JSONObject obj = new JSONObject();
		obj.put("playerId", playerId);
		obj.put("serverId", serverId);
		obj.put("name", name);
		obj.put("icon", icon);
		obj.put("pfIcon", pfIcon);
		obj.put("cityLevel", cityLevel);
		obj.put("strength", strength);
		obj.put("power", power);
		obj.put("applyTime", applyTime);
		return obj.toJSONString();
	}

	public static SeasonImmgrationApplyEntry parseFrom(String json) {
		if (HawkOSOperator.isEmptyString(json)) {
			return null;
		}
		JSONObject obj = JSONObject.parseObject(json);
		if (obj == null) {
			return null;
		}
		SeasonImmgrationApplyEntry entry = new SeasonImmgrationApplyEntry();
		entry.playerId = obj.getString("playerId") == null ? "" : obj.getString("playerId");
		entry.serverId = obj.getString("serverId") == null ? "" : obj.getString("serverId");
		entry.name = obj.getString("name") == null ? "" : obj.getString("name");
		entry.icon = obj.getIntValue("icon");
		entry.pfIcon = obj.getString("pfIcon") == null ? "" : obj.getString("pfIcon");
		entry.cityLevel = obj.getIntValue("cityLevel");
		entry.strength = obj.getLongValue("strength");
		entry.power = obj.getLongValue("power");
		entry.applyTime = obj.getLongValue("applyTime");
		return entry;
	}

	public String getPlayerId() {
		return playerId;
	}

	public void setPlayerId(String playerId) {
		this.playerId = playerId == null ? "" : playerId;
	}

	public String getServerId() {
		return serverId;
	}

	public void setServerId(String serverId) {
		this.serverId = serverId == null ? "" : serverId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name == null ? "" : name;
	}

	public int getIcon() {
		return icon;
	}

	public void setIcon(int icon) {
		this.icon = icon;
	}

	public String getPfIcon() {
		return pfIcon;
	}

	public void setPfIcon(String pfIcon) {
		this.pfIcon = pfIcon == null ? "" : pfIcon;
	}

	public int getCityLevel() {
		return cityLevel;
	}

	public void setCityLevel(int cityLevel) {
		this.cityLevel = cityLevel;
	}

	public long getStrength() {
		return strength;
	}

	public void setStrength(long strength) {
		this.strength = Math.max(0L, strength);
	}

	public long getPower() {
		return power;
	}

	public void setPower(long power) {
		this.power = Math.max(0L, power);
	}

	public long getApplyTime() {
		return applyTime;
	}

	public void setApplyTime(long applyTime) {
		this.applyTime = applyTime;
	}
}
