package com.hawk.activity.type.impl.findStoreHouse.entity;

import com.alibaba.fastjson.JSONArray;
import com.hawk.activity.type.ActivityDataEntity;
import com.hawk.activity.type.IActivityDataEntity;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.serialize.string.SerializeHelper;
import org.hawk.annotation.IndexProp;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Entity
@Table(name = "activity_find_store_house")
public class FindStoreHouseEntity extends ActivityDataEntity implements IActivityDataEntity {
    @Id
    @GenericGenerator(name = "uuid", strategy = "org.hawk.uuid.HawkUUIDGenerator")
    @GeneratedValue(generator = "uuid")
    @IndexProp(id = 1)
    @Column(name = "id", unique = true, nullable = false)
    private String id;

    @IndexProp(id = 2)
    @Column(name = "playerId", nullable = false)
    private String playerId;

    @IndexProp(id = 3)
    @Column(name = "termId", nullable = false)
    private int termId;

    @IndexProp(id = 4)
    @Column(name = "loginDays", nullable = false)
    private String loginDays;
    /**
     * 活动成就项数据
     */
    @IndexProp(id = 5)
    @Column(name = "achieveItems", nullable = false)
    private String achieveItems;
    /**
     * 请求交换碎片数据
     */
    @IndexProp(id = 6)
    @Column(name = "exchangeCallInfo", nullable = false)
    private String exchangeCallInfo;

    /**
     * 寻宝次数
     */
    @IndexProp(id = 7)
    @Column(name = "searchTimes", nullable = false)
    private int searchTimes;
    /**
     * 攻击次数
     */
    @IndexProp(id = 8)
    @Column(name = "takeTreasureTimes", nullable = false)
    private int takeTreasureTimes;
    /**
     * 赠送次数
     */
    @IndexProp(id = 9)
    @Column(name = "sendItemTimes", nullable = false)
    private int sendItemTimes;
    /**
     * 占领记录
     */
    @IndexProp(id = 10)
    @Column(name = "occupyInfo", nullable = false)
    private String occupyInfo;

    @IndexProp(id = 11)
    @Column(name = "createTime", nullable = false)
    private long createTime;

    @IndexProp(id = 12)
    @Column(name = "updateTime", nullable = false)
    private long updateTime;

    @IndexProp(id = 13)
    @Column(name = "invalid", nullable = false)
    private boolean invalid;
    /**
     * 每日获得赠送次数
     */
    @IndexProp(id = 14)
    @Column(name = "helpTime", nullable = false)
    private int helpTime;
    /**
     * 每日帮助次数
     */
    @IndexProp(id = 15)
    @Column(name = "callHelpTime", nullable = false)
    private int callHelpTime;

    @Transient
    private List<AchieveItem> itemList = new ArrayList<>();
    @Transient
    private final Map<String, ExchangeCallInfo> exchangeCallInfoMap = new ConcurrentHashMap<>();
    @Transient
    private final TreeMap<Long, OccupyTreasureInfo> occupyMap = new TreeMap<>();


    public FindStoreHouseEntity() {

    }

    public void loadExchangeCall() {
        JSONArray arr = JSONArray.parseArray(exchangeCallInfo);
        if (arr == null) {
            return;
        }
        arr.forEach(str -> {
            ExchangeCallInfo callInfo = new ExchangeCallInfo();
            callInfo.mergeFrom(str.toString());
            exchangeCallInfoMap.put(callInfo.getUuid(), callInfo);
        });
    }

    public String occupyInfoSerialize() {
        JSONArray arr = new JSONArray();
        occupyMap.values().stream().map(OccupyTreasureInfo::serialize).forEach(arr::add);
        return arr.toJSONString();
    }

    public void loadOccupyInfo() {
        JSONArray arr = JSONArray.parseArray(occupyInfo);
        if (arr == null) {
            return;
        }
        arr.forEach(str -> {
            OccupyTreasureInfo occupyTreasureInfo = new OccupyTreasureInfo();
            occupyTreasureInfo.mergeFrom(str.toString());
            occupyMap.put(occupyTreasureInfo.getTime(), occupyTreasureInfo);
        });
    }

    public String exchangeCallInfoSerialize() {
        JSONArray arr = new JSONArray();
        exchangeCallInfoMap.values().stream().map(ExchangeCallInfo::serialize).forEach(arr::add);
        return arr.toJSONString();
    }

    public FindStoreHouseEntity(String playerId, int termId) {
        this.playerId = playerId;
        this.termId = termId;
        this.loginDays = "";
        this.achieveItems = "";
        this.exchangeCallInfo = "";
    }

    @Override
    public void beforeWrite() {
        this.achieveItems = SerializeHelper.collectionToString(this.itemList);
        this.exchangeCallInfo = exchangeCallInfoSerialize();
        this.occupyInfo = occupyInfoSerialize();
    }

    @Override
    public void afterRead() {
        loadExchangeCall();
        loadOccupyInfo();
        this.itemList = SerializeHelper.stringToList(AchieveItem.class, this.achieveItems);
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

    @Override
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
    public void setInvalid(boolean invalid) {
        this.invalid = invalid;
    }

    @Override
    public String getPrimaryKey() {
        return this.id;
    }

    @Override
    public void setPrimaryKey(String primaryKey) {
        this.id = primaryKey;
    }

    @Override
    public void setLoginDaysStr(String loginDays) {
        this.loginDays = loginDays;
    }

    @Override
    public String getLoginDaysStr() {
        return loginDays;
    }


    public List<AchieveItem> getItemList() {
        return itemList;
    }

    public void setItemList(List<AchieveItem> itemList) {
        this.itemList = itemList;
    }

    public Map<String, ExchangeCallInfo> getExchangeCallInfoMap() {
        return exchangeCallInfoMap;
    }

    public int getSearchTimes() {
        return searchTimes;
    }

    public void setSearchTimes(int searchTimes) {
        this.searchTimes = searchTimes;
    }

    public int getTakeTreasureTimes() {
        return takeTreasureTimes;
    }

    public void setTakeTreasureTimes(int takeTreasureTimes) {
        this.takeTreasureTimes = takeTreasureTimes;
    }

    public TreeMap<Long, OccupyTreasureInfo> getOccupyMap() {
        return occupyMap;
    }

    public int getSendItemTimes() {
        return sendItemTimes;
    }

    public void setSendItemTimes(int sendItemTimes) {
        this.sendItemTimes = sendItemTimes;
    }

    public int getHelpTime() {
        return helpTime;
    }

    public void setHelpTime(int helpTime) {
        this.helpTime = helpTime;
    }

    public int getCallHelpTime() {
        return callHelpTime;
    }

    public void setCallHelpTime(int callHelpTime) {
        this.callHelpTime = callHelpTime;
    }
}
