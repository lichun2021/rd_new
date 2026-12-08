package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 红警币充值到账事件（仅投递给活动409币享周年，与普通钻石/直购充值事件彻底隔离）
 */
public class CoinFestivalRechargeEvent extends ActivityEvent {

	/** 充值获得的红警币数量 */
	private int coinAmount;

	/** 红警币充值订单号 */
	private String billno;

	public CoinFestivalRechargeEvent() {
		super(null);
	}

	public CoinFestivalRechargeEvent(String playerId, int coinAmount) {
		this(playerId, coinAmount, "");
	}

	public CoinFestivalRechargeEvent(String playerId, int coinAmount, String billno) {
		super(playerId, true);
		this.coinAmount = coinAmount;
		this.billno = billno == null ? "" : billno;
	}

	public int getCoinAmount() {
		return coinAmount;
	}

	public void setCoinAmount(int coinAmount) {
		this.coinAmount = coinAmount;
	}

	public String getBillno() {
		return billno;
	}

	public void setBillno(String billno) {
		this.billno = billno == null ? "" : billno;
	}

	@Override
	public boolean isSkip() {
		return true;
	}
}
