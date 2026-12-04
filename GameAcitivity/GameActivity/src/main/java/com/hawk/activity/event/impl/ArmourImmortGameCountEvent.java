package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 使用道具加速分钟数
 * @author golden
 *
 */
public class ArmourImmortGameCountEvent extends ActivityEvent{

	private int gameCount;

	public ArmourImmortGameCountEvent(){ super(null);}
	public ArmourImmortGameCountEvent(String playerId, int gameCount) {
		super(playerId);
		this.gameCount = gameCount;
	}

	public int getGameCount() {
		return gameCount;
	}
}
