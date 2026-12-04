package com.hawk.activity.type.impl.armourImmort.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;

import org.hawk.annotation.IndexProp;
import org.hibernate.annotations.GenericGenerator;

import com.hawk.activity.type.ActivityDataEntity;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.serialize.string.SerializeHelper;

/**
 * @author LENOVO
 *
 */
/**
 * @author LENOVO
 *
 */
@Entity
@Table(name="activity_armour_immort")
public class ArmourImmortEntity extends ActivityDataEntity{

	@Id
	@GenericGenerator(name = "uuid", strategy = "org.hawk.uuid.HawkUUIDGenerator")
    @GeneratedValue(generator = "uuid")
    @IndexProp(id = 1)
	@Column(name = "id", unique = true, nullable = false)
	private String id;
	
    @IndexProp(id = 2)
	@Column(name = "playerId", nullable = false)
	private String playerId = null;
	
    @IndexProp(id = 3)
	@Column(name = "termId", nullable = false)
	private int termId;
	
    @IndexProp(id = 4)
  	@Column(name = "gameInfo", nullable = false)
  	private String gameInfo;
    
    @IndexProp(id = 5)
  	@Column(name = "gameCount", nullable = false)
    private int gameCount;
    
    @IndexProp(id = 6)
    @Column(name = "buyInfo", nullable = false)
    private String buyInfo;
    
    @IndexProp(id = 7)
    @Column(name = "loginDays", nullable = false)
    private String loginDays;
    
	/** 活动成就项数据 */
    @IndexProp(id = 8)
	@Column(name = "achieveItems", nullable = false)
	private String achieveItems;
    
    @IndexProp(id = 9)
   	@Column(name = "initTime", nullable = false)
    private long initTime;
	
    @IndexProp(id = 10)
	@Column(name = "createTime", nullable = false)
	private long createTime;

    @IndexProp(id = 11)
	@Column(name = "updateTime", nullable = false)
	private long updateTime;

    @IndexProp(id = 12)
	@Column(name = "invalid", nullable = false)
	private boolean invalid;
	
	@Transient
	private List<AchieveItem> itemList = new ArrayList<AchieveItem>();
	
	@Transient
	private Map<Integer,Integer> buyInfoMap = new ConcurrentHashMap<>();
	
	@Transient
	ArmourImmortGameData gameData = new ArmourImmortGameData();
	
	
	
	public ArmourImmortEntity() {
		
	}
	
	public ArmourImmortEntity(String playerId, int termId) {
		this.playerId = playerId;
		this.termId = termId;
		this.achieveItems = "";
		this.loginDays = "";
		this.gameInfo = "";
		this.buyInfo = "";
	}
	
	
	@Override
	public void beforeWrite() {
		this.achieveItems = SerializeHelper.collectionToString(this.itemList);
		this.buyInfo = SerializeHelper.mapToString(this.buyInfoMap);
		this.gameInfo = this.gameData.serializeData();
	}

	@Override
	public void afterRead() {
		this.itemList.clear();
		SerializeHelper.stringToList(AchieveItem.class, this.achieveItems, this.itemList);
		this.buyInfoMap = SerializeHelper.stringToMap(this.buyInfo, Integer.class, Integer.class);
		this.gameData.unSerializeData(this.gameInfo);
	}
	
	
	@Override
	public String getPrimaryKey() {
		return id;
	}

	@Override
	public void setPrimaryKey(String primaryKey) {
		this.id = primaryKey;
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
	protected void setInvalid(boolean invalid) {
		this.invalid = invalid;
	}
	
	@Override
	public void setLoginDaysStr(String loginDays) {
        this.loginDays = loginDays;
    }
    
    @Override
	public String getLoginDaysStr() {
		return this.loginDays;
	}
	
    
    
	public String getPlayerId() {
		return playerId;
	}

	public int getTermId() {
		return termId;
	}

	public void setTermId(int termId) {
		this.termId = termId;
	}
	
	
	public List<AchieveItem> getItemList() {
		return itemList;
	}

	public void setItemList(List<AchieveItem> itemList) {
		this.itemList = itemList;
	}
	
	public long getInitTime() {
		return initTime;
	}
	
	public void setInitTime(long initTime) {
		this.initTime = initTime;
	}
	
	public int getGameCount() {
		return gameCount;
	}
	
	
	public void setGameCount(int gameCount) {
		this.gameCount = gameCount;
	}
	

	public ArmourImmortGameData getGameData() {
		return gameData;
	}
	
	public void setGameData(ArmourImmortGameData gameData) {
		this.gameData = gameData;
	}
	
	
    public Map<Integer, Integer> getBuyInfoMap() {
        return buyInfoMap;
    }
    
    public void setBuyInfoMap(Map<Integer, Integer> buyInfoMap) {
		this.buyInfoMap = buyInfoMap;
	}


    public int getBuyCount(int buyId) {
        return this.buyInfoMap.getOrDefault(buyId, 0);
    }

    public void addBuyCount(int eid, int count) {
        if (count <= 0) {
            return;
        }
        count += this.getBuyCount(eid);
        this.buyInfoMap.put(eid, count);
        this.notifyUpdate();
    }
}
