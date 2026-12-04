package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 386占领时间
 *
 * @author zhy
 */
public class FindStoreHouseOccupyEvent extends ActivityEvent {

    private int pointId;
    private int resourceId;
    private long startTime;

    public FindStoreHouseOccupyEvent() {
        super(null);
    }

    public FindStoreHouseOccupyEvent(String playerId, int pointId, int resourceId,long startTime) {
        super(playerId);
        this.pointId = pointId;
        this.resourceId = resourceId;
        this.startTime = startTime;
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

    public long getStartTime() {
        return startTime;
    }
}
