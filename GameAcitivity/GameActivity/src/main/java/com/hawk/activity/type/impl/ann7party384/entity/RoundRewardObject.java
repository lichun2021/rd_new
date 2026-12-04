package com.hawk.activity.type.impl.ann7party384.entity;

import java.util.List;
import com.hawk.serialize.string.DataArray;
import com.hawk.serialize.string.SplitEntity;

public class RoundRewardObject implements SplitEntity {
	/**
	 * 轮次
	 */
	private int round;
	/**
	 * 奖励序号
	 */
	private int index;
	/**
	 * 奖励内容
	 */
	private String reward;
	
	public RoundRewardObject(){
	}
	
	public RoundRewardObject(int round, String reward, int index) {
		this.round = round;
		this.reward = reward;
		this.index = index;
	}

	public int getRound() {
		return round;
	}

	public void setRound(int round) {
		this.round = round;
	}

	public int getIndex() {
		return index;
	}

	public void setIndex(int index) {
		this.index = index;
	}

	public String getReward() {
		return reward;
	}

	public void setReward(String reward) {
		this.reward = reward;
	}

	@Override
	public SplitEntity newInstance() {
		return new RoundRewardObject();
	}

	@Override
	public void serializeData(List<Object> dataList) {
		dataList.add(round);
		dataList.add(index);
		dataList.add(reward);
	}

	@Override
	public void fullData(DataArray dataArray) {
		dataArray.setSize(3);
		round = dataArray.getInt();
		index = dataArray.getInt();
		reward = dataArray.getString();
	}
	
}
