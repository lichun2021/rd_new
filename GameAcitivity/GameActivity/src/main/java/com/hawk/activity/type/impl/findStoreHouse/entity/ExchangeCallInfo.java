package com.hawk.activity.type.impl.findStoreHouse.entity;

import com.alibaba.fastjson.JSONObject;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeCallInfoPB;
import org.hawk.uuid.HawkUUIDGenerator;

public class ExchangeCallInfo {
    /**
     * uuid
     */
    private String uuid;
    /**
     * 发起求助的时间
     */
    private long time;
    /**
     * 求助的道具ID
     */
    private int itemId;

    /**
     * 发起求助者的玩家id
     */
    private String playerId;
    /**
     * 发起求助者的玩家名字
     */
    private String playerName;
    /**
     * 发起求助者的玩家头像
     */
    private int icon;
    /**
     * 发起求助者的玩家平台头像
     */
    private String pfIcon;
    /**
     * 是否已获得帮助（1是0否）
     */
    private int complete;

    public ExchangeCallInfo() {
    }

    public ExchangeCallInfo(long time, int itemId, String playerName, int icon, String pfIcon, String playerId) {
        this.time = time;
        this.itemId = itemId;
        this.uuid = HawkUUIDGenerator.genUUID();
        this.playerName = playerName;
        this.icon = icon;
        this.pfIcon = pfIcon;
        this.playerId = playerId;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    public int getItemId() {
        return itemId;
    }

    public void setItemId(int itemId) {
        this.itemId = itemId;
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public int getComplete() {
        return complete;
    }

    public void setComplete(int complete) {
        this.complete = complete;
    }

    public void mergeFrom(String jsonStr) {
        JSONObject result = JSONObject.parseObject(jsonStr);
        this.uuid = result.getString("uuid");
        this.time = result.getLongValue("time");
        this.itemId = result.getIntValue("itemId");
        this.playerId = result.getString("playerId");
        this.playerName = result.getString("playerName");
        this.icon = result.getIntValue("icon");
        this.pfIcon = result.getString("pfIcon");
        this.complete = result.getIntValue("complete");
    }

    public String serialize() {
        JSONObject obj = new JSONObject();
        obj.put("uuid", this.uuid);
        obj.put("time", this.time);
        obj.put("itemId", this.itemId);
        obj.put("playerId", this.playerId);
        obj.put("playerName", this.playerName);
        obj.put("icon", this.icon);
        obj.put("pfIcon", this.pfIcon);
        obj.put("complete", this.complete);
        return obj.toJSONString();
    }

    public ExchangeCallInfoPB.Builder toBuilder() {
        ExchangeCallInfoPB.Builder builder = ExchangeCallInfoPB.newBuilder();
        builder.setUuid(uuid);
        builder.setTime(time);
        builder.setItemId(itemId);
        builder.setPlayerName(playerName);
        builder.setIcon(icon);
        builder.setPfIcon(pfIcon == null ? "" : pfIcon);
        builder.setPlayerId(playerId);
        builder.setComplete(complete);
        return builder;
    }

}
