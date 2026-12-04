package com.hawk.activity.type.impl.luxurydress.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.persistence.Column;
import org.hawk.annotation.IndexProp;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;
import org.hawk.db.HawkDBEntity;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;
import org.hibernate.annotations.GenericGenerator;
import com.hawk.activity.type.IActivityDataEntity;
import com.hawk.activity.type.impl.exchangeTip.IExchangeTipEntity;
import com.hawk.serialize.string.SerializeHelper;

@Entity
@Table(name = "activity_luxury_dress")
public class LuxuryDressEntity extends HawkDBEntity implements IActivityDataEntity, IExchangeTipEntity{
	
	@Id
    @IndexProp(id = 1)
	@Column(name = "id", unique = true, nullable = false)
	@GenericGenerator(name = "uuid", strategy = "org.hawk.uuid.HawkUUIDGenerator")
	@GeneratedValue(generator = "uuid")
	private String id;

    @IndexProp(id = 2)
	@Column(name="playerId", nullable = false)
	private String playerId;

    @IndexProp(id = 3)
	@Column(name="termId", nullable = false)
	private int termId;
    
    /** 付费商店数据  */
    @IndexProp(id = 4)
   	@Column(name = "shopItems", nullable = false)
   	private String shopItems = "";
    
    /** 兑换商店数据  */
    @IndexProp(id = 5)
   	@Column(name = "exchangeItems", nullable = false)
   	private String exchangeItems = "";
    
    @IndexProp(id = 6)
   	@Column(name = "tips", nullable = false)
   	private String tips;
    
    /**
     * 本期活动那个的抽奖次数
     */
    @IndexProp(id = 7)
   	@Column(name="drawTimes", nullable = false)
   	private int drawTimes;

	/**
     * 记录已获得哪些永久装扮道具
     */
    @IndexProp(id = 8)
    @Column(name = "collectDressItems", nullable = false)
    private String collectDressItems;
    
    /**
     * 每日免费奖励领取时间
     */
    @IndexProp(id = 9)
   	@Column(name="dailyRecieveTime", nullable = false)
   	private long dailyRecieveTime;
    
    @IndexProp(id = 10)
   	@Column(name="dayTime", nullable = false)
   	private long dayTime;
    
	@IndexProp(id = 11)
	@Column(name="createTime", nullable = false)
	private long createTime;

    @IndexProp(id = 12)
	@Column(name="updateTime", nullable = false)
	private long updateTime;

    @IndexProp(id = 13)
	@Column(name="invalid", nullable = false)
	private boolean invalid;
   
    /** 
     * 付费商店购买数据  
     */
	@Transient
	private Map<Integer, Integer> shopItemMap = new HashMap<>();
	 /** 
     * 兑换商店兑换数据  
     */
	@Transient
	private Map<Integer, Integer> exchangeItemMap = new HashMap<>();
	
    @Transient
	private Set<Integer> tipSet = new HashSet<>();
    
    /** 
     * 装扮类型：map结构value为0表示收集的是限时装扮道具，1表示永久装扮道具 
     */
    @Transient
    private Map<Integer, Integer> collectDressItemMap = new HashMap<>();
    
	
	public LuxuryDressEntity(){}
	
	public LuxuryDressEntity(String playerId, int termId){
		this.playerId = playerId;
		this.termId = termId;
	}
	
	@Override
	public void beforeWrite() {
		this.shopItems = SerializeHelper.mapToString(this.shopItemMap);
		this.exchangeItems = SerializeHelper.mapToString(this.exchangeItemMap);
		this.tips = SerializeHelper.collectionToString(this.tipSet, SerializeHelper.ATTRIBUTE_SPLIT);
		
		//this.collectDressItems = SerializeHelper.collectionToString(this.collectDressItemSet, SerializeHelper.ATTRIBUTE_SPLIT);
		this.collectDressItems = SerializeHelper.mapToString(this.collectDressItemMap);
	}
	
	@Override
	public void afterRead() {
		this.shopItemMap = SerializeHelper.stringToMap(this.shopItems, Integer.class, Integer.class);
		this.exchangeItemMap = SerializeHelper.stringToMap(this.exchangeItems, Integer.class, Integer.class);
		SerializeHelper.stringToSet(Integer.class, this.tips, SerializeHelper.ATTRIBUTE_SPLIT, null, this.tipSet);
	
		//SerializeHelper.stringToSet(Integer.class, this.collectDressItems, SerializeHelper.ATTRIBUTE_SPLIT, null, this.collectDressItemSet);
		//兼容历史数据（原来将collectDressItems解析成set结构，修改后将其解析成map结构，value默认为1）
		if (!HawkOSOperator.isEmptyString(this.collectDressItems)) {
			if (this.collectDressItems.indexOf("_") > 0) {
				for (String itemId : this.collectDressItems.split("_")) {
					this.collectDressItemMap.put(Integer.parseInt(itemId), 1);
				}
				notifyUpdate();
			} else {
				this.collectDressItemMap = SerializeHelper.stringToMap(this.collectDressItems, Integer.class, Integer.class);
			}
		}
	}
	
	@Override
	public String getPrimaryKey() {
		return id;
	}
	
	@Override
	public void setPrimaryKey(String primaryKey) {
		this.id = primaryKey;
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

	public int getTermId() {
		return termId;
	}

	public void setTermId(int termId) {
		this.termId = termId;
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
	public Set<Integer> getTipSet() {
		return this.tipSet;
	}

	@Override
	public void setTipSet(Set<Integer> tips) {
		this.tipSet = tips;
	}

	public String getShopItems() {
		return shopItems;
	}

	public void setShopItems(String shopItems) {
		this.shopItems = shopItems;
	}

	public String getTips() {
		return tips;
	}

	public void setTips(String tips) {
		this.tips = tips;
	}

	public Map<Integer, Integer> getShopItemMap() {
		return shopItemMap;
	}
	
	public int getShopBuyCount(int shopId) {
		return shopItemMap.getOrDefault(shopId, 0);
	}
	
	public void shopBuyAdd(int shopId, int count) {
		int oldCount = getShopBuyCount(shopId);
		shopItemMap.put(shopId, oldCount + count);
		notifyUpdate();
		if (dayTime == 0) {
			setDayTime(HawkTime.getMillisecond());
		}
	}

	public String getExchangeItems() {
		return exchangeItems;
	}

	public void setExchangeItems(String exchangeItems) {
		this.exchangeItems = exchangeItems;
	}

	public Map<Integer, Integer> getExchangeItemMap() {
		return exchangeItemMap;
	}

	public int getExchangeCount(int shopId) {
		return exchangeItemMap.getOrDefault(shopId, 0);
	}
	
	public void exchangeAdd(int shopId, int count) {
		int oldCount = getExchangeCount(shopId);
		exchangeItemMap.put(shopId, oldCount + count);
		notifyUpdate();
	}
	
	public int getDrawTimes() {
		return drawTimes;
	}

	public void setDrawTimes(int drawTimes) {
		this.drawTimes = drawTimes;
	}

	public String getCollectDressItems() {
		return collectDressItems;
	}

	public void setCollectDressItems(String collectDressItems) {
		this.collectDressItems = collectDressItems;
	}

	public Map<Integer, Integer> getCollectDressItemMap() {
		return collectDressItemMap;
	}
	
	public void addCollectDressItem(int itemId, int flag) {
		collectDressItemMap.put(itemId, flag);
		this.notifyUpdate();
	}
	
	public int getCollectDressItemFlag(int itemId) {
		if (!collectDressItemMap.containsKey(itemId)) {
			return -1;
		}
		return collectDressItemMap.get(itemId);
	}
	
	public long getDailyRecieveTime() {
		return dailyRecieveTime;
	}

	public void setDailyRecieveTime(long dailyRecieveTime) {
		this.dailyRecieveTime = dailyRecieveTime;
	}
	
	public long getDayTime() {
		return dayTime;
	}

	public void setDayTime(long dayTime) {
		this.dayTime = dayTime;
	}
}
