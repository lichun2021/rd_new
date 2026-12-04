package com.hawk.activity.type.impl.aftercompetition.data;

import java.util.Set;

import org.hawk.collection.ConcurrentHashSet;

import com.hawk.activity.type.impl.aftercompetition.AfterCompetitionConst;

/**
 * 大奖信息
 * 
 * @author lating
 *
 */
public class GiftBigAwardInfo {
	
	private int giftId;
	private long unlockTime;
	private int globalBuyCount;
	private Set<String> race2SendAwardIds = new ConcurrentHashSet<>();
	private Set<String> race1SendAwardIds = new ConcurrentHashSet<>();
	
	public GiftBigAwardInfo() {
	}
	
	public GiftBigAwardInfo(int giftId, long unlockTime, int globalBuyCount) {
		this.giftId = giftId;
		this.unlockTime = unlockTime;
		this.globalBuyCount = globalBuyCount;
	}

	public int getGiftId() {
		return giftId;
	}

	public void setGiftId(int giftId) {
		this.giftId = giftId;
	}

	public long getUnlockTime() {
		return unlockTime;
	}

	public void setUnlockTime(long unlockTime) {
		this.unlockTime = unlockTime;
	}

	public int getGlobalBuyCount() {
		return globalBuyCount;
	}

	public void setGlobalBuyCount(int globalBuyCount) {
		this.globalBuyCount = globalBuyCount;
	}

	public Set<String> getRace2SendAwardIds() {
		return race2SendAwardIds;
	}

	public Set<String> getRace1SendAwardIds() {
		return race1SendAwardIds;
	}
	
	public Set<String> getSendAwardIds(int race) {
		return race == AfterCompetitionConst.RACE_TYPE_2 ? this.getRace2SendAwardIds() : this.getRace1SendAwardIds();
	}
}
