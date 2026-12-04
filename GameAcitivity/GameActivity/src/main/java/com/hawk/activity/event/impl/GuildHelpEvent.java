package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;
import com.hawk.activity.event.speciality.EvolutionEvent;
import com.hawk.activity.event.speciality.OrderEvent;

/**
 * 联盟帮助事件
 * @author PhilChen
 *
 */
public class GuildHelpEvent extends ActivityEvent implements EvolutionEvent,OrderEvent {

	private int multiply;
	public GuildHelpEvent(){ super(null);}

	public GuildHelpEvent(String playerId, int multiply) {
		super(playerId);
		this.multiply = multiply;
	}

	public int getMultiply() {
		return multiply;
	}
}
