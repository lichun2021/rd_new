package com.hawk.activity.event.impl;

import java.util.HashMap;
import java.util.Map;

import com.hawk.activity.event.ActivityEvent;
import com.hawk.activity.event.speciality.OrderEvent;

/**
 * 建筑等级提升事件
 * 
 * @author PhilChen
 *
 */
public class HomeLandBuildingLevelUpEvent extends ActivityEvent{

	//建筑类型-等级
	private Map<Integer,Integer> levels = new HashMap<>();



	public HomeLandBuildingLevelUpEvent(){ super(null);}
	public HomeLandBuildingLevelUpEvent(String playerId) {
		super(playerId);
	}

	
	public HomeLandBuildingLevelUpEvent(String playerId,Map<Integer,Integer> levels) {
		super(playerId);
		this.levels = levels;
	}

	
	public void addBuildLevel(int type,int level){
		int lv = this.levels.getOrDefault(type, 0);
		if(level > lv){
			this.levels.put(type, level);
		}
	}
	
	public Map<Integer, Integer> getLevelMap() {
		return levels;
	}

}
