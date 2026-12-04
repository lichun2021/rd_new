package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 建筑分享事件
 * 
 * @author PhilChen
 *
 */
public class HomeLandBuildingShareEvent extends ActivityEvent{

	public HomeLandBuildingShareEvent(){ super(null);}
	public HomeLandBuildingShareEvent(String playerId) {
		super(playerId);
	}

}
