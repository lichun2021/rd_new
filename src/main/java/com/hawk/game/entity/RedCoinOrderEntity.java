package com.hawk.game.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

import org.hawk.annotation.IndexProp;
import org.hawk.db.HawkDBEntity;

import com.hawk.game.GsConfig;

/**
 * 红警币独立订单账本实体（充值与直购消费审计、幂等与补单回滚依据）
 */
@Entity
@Table(name = "red_coin_order")
public class RedCoinOrderEntity extends HawkDBEntity {

	public static final String TYPE_RECHARGE = "RECHARGE";
	public static final String TYPE_CONSUME = "CONSUME";

	public static final String STATUS_INIT = "INIT";
	public static final String STATUS_PENDING = "PENDING";
	public static final String STATUS_PAID = "PAID";
	public static final String STATUS_DELIVERED = "DELIVERED";
	public static final String STATUS_ROLLED_BACK = "ROLLED_BACK";
	public static final String STATUS_REPAIRED = "REPAIRED";

	@Id
	@Column(name = "billno", unique = true, nullable = false)
	@IndexProp(id = 1)
	private String billno = "";

	@Column(name = "orderType", nullable = false)
	@IndexProp(id = 2)
	private String orderType = TYPE_RECHARGE;

	@Column(name = "status", nullable = false)
	@IndexProp(id = 3)
	private String status = STATUS_INIT;

	@Column(name = "playerId", nullable = false)
	@IndexProp(id = 4)
	private String playerId = "";

	@Column(name = "puid", nullable = false)
	@IndexProp(id = 5)
	private String puid = "";

	@Column(name = "serverId", nullable = false)
	@IndexProp(id = 6)
	private String serverId = "";

	@Column(name = "goodsId", nullable = false)
	@IndexProp(id = 7)
	private String goodsId = "";

	@Column(name = "payMoney", nullable = false)
	@IndexProp(id = 8)
	private int payMoney = 0;

	@Column(name = "coinAmount", nullable = false)
	@IndexProp(id = 9)
	private int coinAmount = 0;

	@Column(name = "token", nullable = false)
	@IndexProp(id = 10)
	private String token = "";

	@Column(name = "riskNote", nullable = false)
	@IndexProp(id = 11)
	private String riskNote = "";

	@Column(name = "orderTime", nullable = false)
	@IndexProp(id = 12)
	private long orderTime = 0L;

	@Column(name = "createTime", nullable = false)
	@IndexProp(id = 13)
	private long createTime = 0L;

	@Column(name = "updateTime", nullable = false)
	@IndexProp(id = 14)
	private long updateTime = 0L;

	@Column(name = "invalid", nullable = false)
	@IndexProp(id = 15)
	private boolean invalid = false;

	public RedCoinOrderEntity() {
		if (GsConfig.getInstance() != null) {
			asyncLandPeriod(GsConfig.getInstance().getEntitySyncPeriod());
		}
	}

	public String getBillno() {
		return billno;
	}

	public void setBillno(String billno) {
		this.billno = billno == null ? "" : billno;
	}

	public String getOrderType() {
		return orderType;
	}

	public void setOrderType(String orderType) {
		this.orderType = orderType == null ? "" : orderType;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status == null ? "" : status;
	}

	public String getPlayerId() {
		return playerId;
	}

	public void setPlayerId(String playerId) {
		this.playerId = playerId == null ? "" : playerId;
	}

	public String getPuid() {
		return puid;
	}

	public void setPuid(String puid) {
		this.puid = puid == null ? "" : puid;
	}

	public String getServerId() {
		return serverId;
	}

	public void setServerId(String serverId) {
		this.serverId = serverId == null ? "" : serverId;
	}

	public String getGoodsId() {
		return goodsId;
	}

	public void setGoodsId(String goodsId) {
		this.goodsId = goodsId == null ? "" : goodsId;
	}

	public int getPayMoney() {
		return payMoney;
	}

	public void setPayMoney(int payMoney) {
		this.payMoney = payMoney;
	}

	public int getCoinAmount() {
		return coinAmount;
	}

	public void setCoinAmount(int coinAmount) {
		this.coinAmount = coinAmount;
	}

	public String getToken() {
		return token;
	}

	public void setToken(String token) {
		this.token = token == null ? "" : token;
	}

	public String getRiskNote() {
		return riskNote;
	}

	public void setRiskNote(String riskNote) {
		this.riskNote = riskNote == null ? "" : riskNote;
	}

	public long getOrderTime() {
		return orderTime;
	}

	public void setOrderTime(long orderTime) {
		this.orderTime = orderTime;
	}

	public boolean isTerminalDelivered() {
		return STATUS_DELIVERED.equals(status) || STATUS_REPAIRED.equals(status);
	}

	@Override
	public long getCreateTime() {
		return createTime;
	}

	@Override
	protected void setCreateTime(long createTime) {
		this.createTime = createTime;
	}

	@Override
	public long getUpdateTime() {
		return updateTime;
	}

	@Override
	protected void setUpdateTime(long updateTime) {
		this.updateTime = updateTime;
	}

	@Override
	public boolean isInvalid() {
		return invalid;
	}

	@Override
	public void setInvalid(boolean invalid) {
		this.invalid = invalid;
	}

	@Override
	public String getPrimaryKey() {
		return billno;
	}

	@Override
	public void setPrimaryKey(String primaryKey) {
		this.billno = primaryKey == null ? "" : primaryKey;
	}

	public String getOwnerKey() {
		return playerId;
	}
}
