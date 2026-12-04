package com.hawk.activity.type.impl.alliancerush.entity;

import com.hawk.activity.type.ActivityDataEntity;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.serialize.string.SerializeHelper;
import org.hawk.annotation.IndexProp;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 联盟冲刺活动数据库实体
 *
 * @author Frank
 * @date 2025/9/5
 */
@Entity
@Table(name = "activity_alliance_rush")
public class AllianceRushEntity extends ActivityDataEntity {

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
    @Column(name = "initTime", nullable = false)
    private long initTime;

    /** 活动成就项数据 */
    @IndexProp(id = 5)
    @Column(name = "achieveItems", nullable = false)
    private String achieveItems;

    /** 活动成就项数据 */
    @IndexProp(id = 6)
    @Column(name = "achieveItemsDaily", nullable = false)
    private String achieveItemsDaily;

    @IndexProp(id = 7)
    @Column(name = "loginDays", nullable = false)
    private String loginDays;

    @IndexProp(id = 8)
    @Column(name = "createTime", nullable = false)
    private long createTime;

    @IndexProp(id = 9)
    @Column(name = "updateTime", nullable = false)
    private long updateTime;

    @IndexProp(id = 10)
    @Column(name = "invalid", nullable = false)
    private boolean invalid;

    @IndexProp(id = 11)
    @Column(name = "personalPoints", nullable = false)
    private int personalPoints;

    @IndexProp(id = 12)
    @Column(name = "luckyValue", nullable = false)
    private int luckyValue;

    @IndexProp(id = 13)
    @Column(name = "rewardedPersonalLvl", nullable = false)
    private int rewardedPersonalLvl;

    @IndexProp(id = 14)
    @Column(name = "rewardedAllianceLvl", nullable = false)
    private int rewardedAllianceLvl;

    @IndexProp(id = 15)
    @Column(name = "rewardedUpgradeLvl", nullable = false)
    private int rewardedUpgradeLvl;

    /** 当期活动抽奖次数 */
    @IndexProp(id = 16)
    @Column(name = "drawCount", nullable = false)
    private int drawCount;

    /** 当期抽奖中奖id信息 */
    @IndexProp(id = 17)
    @Column(name = "drawGachaIds", nullable = false)
    private String drawGachaIds;

    @Transient
    private List<AchieveItem> achieveItemList = new CopyOnWriteArrayList<AchieveItem>();
    @Transient
    private List<AchieveItem> dailyAchieveItemList = new CopyOnWriteArrayList<AchieveItem>();
    @Transient
    private Map<Integer, Integer> drawGachaIdsMap = new HashMap<>();

    public AllianceRushEntity() {

    }

    public AllianceRushEntity(String playerId) {
       this(playerId, 0);
    }

    public AllianceRushEntity(String playerId, int termId) {
        this.playerId = playerId;
        this.termId = termId;
        this.achieveItems = "";
        this.achieveItemsDaily = "";
        this.loginDays = "";
        this.personalPoints = 0;
        this.luckyValue = 0;
        this.rewardedPersonalLvl = 0;
        this.rewardedAllianceLvl = 0;
        this.rewardedUpgradeLvl = 0;
        this.drawCount = 0;
        this.drawGachaIds = "";
    }

    @Override
    public void beforeWrite() {
        this.achieveItems = SerializeHelper.collectionToString(this.achieveItemList, SerializeHelper.ELEMENT_DELIMITER);
        this.achieveItemsDaily = SerializeHelper.collectionToString(this.dailyAchieveItemList, SerializeHelper.ELEMENT_DELIMITER);
        this.drawGachaIds = SerializeHelper.mapToString(drawGachaIdsMap);

    }

    @Override
    public void afterRead() {
        this.achieveItemList.clear();
        this.dailyAchieveItemList.clear();
        SerializeHelper.stringToList(AchieveItem.class, this.achieveItems, this.achieveItemList);
        SerializeHelper.stringToList(AchieveItem.class, this.achieveItemsDaily, this.dailyAchieveItemList);
        this.drawGachaIdsMap = SerializeHelper.stringToMap(drawGachaIds);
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

    public long getInitTime() {
        return initTime;
    }

    public void setInitTime(long initTime) {
        this.initTime = initTime;
    }

    public void setAchieveItemList(List<AchieveItem> achieveItemList) {
        this.achieveItemList = achieveItemList;
    }

    public List<AchieveItem> getAchieveItemList() {
        return achieveItemList;
    }

    public List<AchieveItem> getDailyAchieveItemList() {
        return dailyAchieveItemList;
    }

    public void setDailyAchieveItemList(List<AchieveItem> dailyAchieveItemList) {
        this.dailyAchieveItemList = dailyAchieveItemList;
    }

    public List<AchieveItem> getAllAchieveList() {
        List<AchieveItem> list = new ArrayList<>();
        list.addAll(this.achieveItemList);
        list.addAll(this.dailyAchieveItemList);
        return list;
    }

    @Override
    public List<Integer> getLoginDaysList() {
        return super.getLoginDaysList();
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
        return this.loginDays;
    }

    public int getPersonalPoints() {
        return personalPoints;
    }

    public void setPersonalPoints(int personalPoints) {
        this.personalPoints = personalPoints;
    }

    public int getLuckyValue() {
        return luckyValue;
    }

    public void setLuckyValue(int luckyValue) {
        this.luckyValue = luckyValue;
    }

    public int getRewardedPersonalLvl() {
        return rewardedPersonalLvl;
    }

    public void setRewardedPersonalLvl(int rewardedPersonalLvl) {
        this.rewardedPersonalLvl = rewardedPersonalLvl;
    }

    public int getRewardedAllianceLvl() {
        return rewardedAllianceLvl;
    }

    public void setRewardedAllianceLvl(int rewardedAllianceLvl) {
        this.rewardedAllianceLvl = rewardedAllianceLvl;
    }

    public int getRewardedUpgradeLvl() {
        return rewardedUpgradeLvl;
    }

    public void setRewardedUpgradeLvl(int rewardedUpgradeLvl) {
        this.rewardedUpgradeLvl = rewardedUpgradeLvl;
    }

    public int getDrawCount() {
        return drawCount;
    }

    public void setDrawCount(int drawCount) {
        this.drawCount = drawCount;
    }

    public String getDrawGachaIds() {
        return drawGachaIds;
    }

    public void setDrawGachaIds(String drawGachaIds) {
        this.drawGachaIds = drawGachaIds;
    }

    public Map<Integer, Integer> getDrawGachaIdsMap() {
        return drawGachaIdsMap;
    }

    public int getDrawGachaIdCount(int gachaId){
        return this.drawGachaIdsMap.getOrDefault(gachaId,0);
    }

    public void incDrawGachaIdCount(int gachaId){
        int count = this.getDrawGachaIdCount(gachaId);
        this.drawGachaIdsMap.put(gachaId, ++count);
        this.notifyUpdate();
    }
}
