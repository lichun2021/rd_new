package com.hawk.activity.type.impl.findStoreHouse.entity;

import com.alibaba.fastjson.JSONObject;
import com.hawk.game.protocol.ActityFindStoreHouse.OccupyState;
import com.hawk.game.protocol.ActityFindStoreHouse.OccupyTreasureInfoPB;

/**
 * 占领宝藏记录
 */
public class OccupyTreasureInfo {

    private String playerId;
    /**
     * 占领点
     */
    private int pointId;
    /**
     * 宝藏cfgId
     */
    private int resourceId;

    /**
     * 占领时间
     */
    private long time;

    public OccupyTreasureInfo() {
    }

    public OccupyTreasureInfo(String playerId, long time, int pointId, int resourceId) {
        this.time = time;
        this.pointId = pointId;
        this.resourceId = resourceId;
        this.playerId = playerId;
    }

    public static OccupyTreasureInfo valueOf(String playerId, long time, int pointId, int resourceId) {
        return new OccupyTreasureInfo(playerId, time, pointId, resourceId);
    }

    public int getPointId() {
        return pointId;
    }

    public void setPointId(int pointId) {
        this.pointId = pointId;
    }

    public int getResourceId() {
        return resourceId;
    }

    public void setResourceId(int resourceId) {
        this.resourceId = resourceId;
    }

    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public void mergeFrom(String jsonStr) {
        JSONObject result = JSONObject.parseObject(jsonStr);
        this.time = result.getLongValue("time");
        this.resourceId = result.getIntValue("resourceId");
        this.pointId = result.getIntValue("pointId");
        this.playerId = result.getString("playerId");
    }

    public String serialize() {
        JSONObject obj = new JSONObject();
        obj.put("time", this.time);
        obj.put("resourceId", this.resourceId);
        obj.put("pointId", this.pointId);
        obj.put("playerId", this.playerId);
        return obj.toJSONString();
    }

    public OccupyTreasureInfoPB.Builder toBuilder() {
        OccupyTreasureInfoPB.Builder builder = OccupyTreasureInfoPB.newBuilder();
        builder.setTime(time);
        builder.setPointId(pointId);
        builder.setResourceId(resourceId);
        builder.setOwnerId(playerId);
        builder.setStatus(OccupyState.FINISH_OCCUPY);
        return builder;
    }

}
