package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 家园建筑收货事件
 * @author PhilChen
 *
 */
public class HomeLandBuildingAchieveEvent extends ActivityEvent {
	
	/** 建筑类型*/
	private int buildType;
	

	public HomeLandBuildingAchieveEvent(){ super(null);}
	public HomeLandBuildingAchieveEvent(String playerId, int buildType) {
		super(playerId);
		this.buildType = buildType;
	}
	
	public int getBuildType() {
		return buildType;
	}
	

}
