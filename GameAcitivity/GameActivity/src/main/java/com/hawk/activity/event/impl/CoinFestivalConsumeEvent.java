package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 红警币消耗事件（直购礼包或活动409商城消费红警币后触发）
 */
public class CoinFestivalConsumeEvent extends ActivityEvent {

	/** 消耗的红警币数量 */
	private int coinAmount;

	/** 消费目标商品/礼包ID */
	private String goodsId;

	public CoinFestivalConsumeEvent() {
		super(null);
	}

	public CoinFestivalConsumeEvent(String playerId, int coinAmount) {
		this(playerId, coinAmount, "");
	}

	public CoinFestivalConsumeEvent(String playerId, int coinAmount, String goodsId) {
		super(playerId, true);
		this.coinAmount = coinAmount;
		this.goodsId = goodsId == null ? "" : goodsId;
	}

	public int getCoinAmount() {
		return coinAmount;
	}

	public void setCoinAmount(int coinAmount) {
		this.coinAmount = coinAmount;
	}

	public String getGoodsId() {
		return goodsId;
	}

	public void setGoodsId(String goodsId) {
		this.goodsId = goodsId == null ? "" : goodsId;
	}

	@Override
	public boolean isSkip() {
		return true;
	}
}
