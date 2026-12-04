package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 386赠送碎片
 * @author zhy
 */
public class FindStoreHouseSendItemEvent extends ActivityEvent {

	private String callHelpId;
	private int itemId;

	public FindStoreHouseSendItemEvent(){ super(null);}
	public FindStoreHouseSendItemEvent(String playerId, String callHelpId, int itemId) {
		super(playerId);
		this.callHelpId = callHelpId;
		this.itemId = itemId;
	}
	
	public int getItemId() {
		return itemId;
	}
	
	public void setItemId(int itemId) {
		this.itemId = itemId;
	}
	
	public String getCallHelpId() {
		return callHelpId;
	}
	
	public void setCallHelpId(String callHelpId) {
		this.callHelpId = callHelpId;
	}
	
}
