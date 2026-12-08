package com.hawk.game.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;

import org.hawk.annotation.IndexProp;
import org.hawk.db.HawkDBEntity;
import org.hibernate.annotations.GenericGenerator;

import com.hawk.game.GsConfig;
import com.hawk.game.module.starsplane.PlayerStarsPlane;

/**
 * 星轨战机系统持久化实体（支持本服落库与跨服/移民二进制序列化）。
 */
@Entity
@Table(name = "stars_plane")
public class StarsPlaneEntity extends HawkDBEntity {
	@Id
	@GenericGenerator(name = "uuid", strategy = "org.hawk.uuid.HawkUUIDGenerator")
	@GeneratedValue(generator = "uuid")
	@Column(name = "id", unique = true, nullable = false)
	@IndexProp(id = 1)
	private String id;

	@Column(name = "playerId", nullable = false)
	@IndexProp(id = 2)
	private String playerId = "";

	@Column(name = "airportLevel", nullable = false)
	@IndexProp(id = 3)
	private int airportLevel = 1;

	@Column(name = "currSuit", nullable = false)
	@IndexProp(id = 4)
	private int currSuit = 1;

	@Column(name = "fightersJson")
	@IndexProp(id = 5)
	private String fightersJson = "";

	@Column(name = "suitsJson")
	@IndexProp(id = 6)
	private String suitsJson = "";

	@Column(name = "createTime", nullable = false)
	@IndexProp(id = 7)
	protected long createTime = 0;

	@Column(name = "updateTime")
	@IndexProp(id = 8)
	protected long updateTime = 0;

	@Column(name = "invalid")
	@IndexProp(id = 9)
	protected boolean invalid;

	@Transient
	private PlayerStarsPlane starsPlaneObj;

	public StarsPlaneEntity() {
		asyncLandPeriod(GsConfig.getInstance().getEntitySyncPeriod());
	}

	@Override
	public void beforeWrite() {
		if (starsPlaneObj != null) {
			airportLevel = starsPlaneObj.getAirportLevel();
			currSuit = starsPlaneObj.getCurrSuit();
			fightersJson = starsPlaneObj.serializeFighters();
			suitsJson = starsPlaneObj.serializeSuits();
		}
		super.beforeWrite();
	}

	@Override
	public void afterRead() {
		PlayerStarsPlane.create(this);
		super.afterRead();
	}

	public void recordStarsPlaneObj(PlayerStarsPlane starsPlaneObj) {
		this.starsPlaneObj = starsPlaneObj;
	}

	public PlayerStarsPlane getStarsPlaneObj() {
		return getStarsPlaneObj(true);
	}

	public PlayerStarsPlane getStarsPlaneObj(boolean effValLoad) {
		if (starsPlaneObj == null) {
			PlayerStarsPlane.create(this);
		}
		if (effValLoad && !starsPlaneObj.isEffValLoaded()) {
			starsPlaneObj.loadEffVal();
		}
		return starsPlaneObj;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getPlayerId() {
		return playerId;
	}

	public void setPlayerId(String playerId) {
		this.playerId = playerId;
	}

	public int getAirportLevel() {
		return airportLevel;
	}

	public void setAirportLevel(int airportLevel) {
		this.airportLevel = airportLevel;
	}

	public int getCurrSuit() {
		return currSuit;
	}

	public void setCurrSuit(int currSuit) {
		this.currSuit = currSuit;
	}

	public String getFightersJson() {
		return fightersJson;
	}

	public void setFightersJson(String fightersJson) {
		this.fightersJson = fightersJson;
	}

	public String getSuitsJson() {
		return suitsJson;
	}

	public void setSuitsJson(String suitsJson) {
		this.suitsJson = suitsJson;
	}

	@Override
	public long getCreateTime() {
		return createTime;
	}

	@Override
	public void setCreateTime(long createTime) {
		this.createTime = createTime;
	}

	@Override
	public long getUpdateTime() {
		return updateTime;
	}

	@Override
	public void setUpdateTime(long updateTime) {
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
		return id;
	}

	@Override
	public void setPrimaryKey(String primaryKey) {
		this.id = primaryKey;
	}

	public String getOwnerKey() {
		return playerId;
	}
}
