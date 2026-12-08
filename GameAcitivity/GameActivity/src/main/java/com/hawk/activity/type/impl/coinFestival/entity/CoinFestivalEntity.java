package com.hawk.activity.type.impl.coinFestival.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;

import org.hawk.annotation.IndexProp;
import org.hawk.db.HawkDBEntity;
import org.hawk.os.HawkOSOperator;
import org.hibernate.annotations.GenericGenerator;

import com.hawk.activity.type.IActivityDataEntity;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.exchangeTip.IExchangeTipEntity;
import com.hawk.serialize.string.SerializeHelper;

/**
 * 活动409（币享周年）玩家持久化实体
 */
@Entity
@Table(name = "activity_coin_festival")
public class CoinFestivalEntity extends HawkDBEntity implements IActivityDataEntity, IExchangeTipEntity {

	@Id
	@IndexProp(id = 1)
	@Column(name = "id", unique = true, nullable = false)
	@GenericGenerator(name = "uuid", strategy = "org.hawk.uuid.HawkUUIDGenerator")
	@GeneratedValue(generator = "uuid")
	private String id;

	@IndexProp(id = 2)
	@Column(name = "playerId", nullable = false)
	private String playerId = "";

	@IndexProp(id = 3)
	@Column(name = "termId", nullable = false)
	private int termId = 0;

	@IndexProp(id = 4)
	@Column(name = "rechargeCoin", nullable = false)
	private long rechargeCoin = 0L;

	@IndexProp(id = 5)
	@Column(name = "consumeCoin", nullable = false)
	private long consumeCoin = 0L;

	@IndexProp(id = 6)
	@Column(name = "rechargeScore", nullable = false)
	private long rechargeScore = 0L;

	@IndexProp(id = 7)
	@Column(name = "consumeScore", nullable = false)
	private long consumeScore = 0L;

	@IndexProp(id = 8)
	@Column(name = "passExp", nullable = false)
	private long passExp = 0L;

	@IndexProp(id = 9)
	@Column(name = "passLevel", nullable = false)
	private int passLevel = 1;

	@IndexProp(id = 10)
	@Column(name = "authorityId", nullable = false)
	private int authorityId = 0;

	@IndexProp(id = 11)
	@Column(name = "rewardNormalLevels", nullable = true)
	private String rewardNormalLevels = "";

	@IndexProp(id = 12)
	@Column(name = "rewardAdvancedLevels", nullable = true)
	private String rewardAdvancedLevels = "";

	@IndexProp(id = 13)
	@Column(name = "buyExpIds", nullable = true)
	private String buyExpIds = "";

	@IndexProp(id = 14)
	@Column(name = "shopItems", nullable = true)
	private String shopItems = "";

	@IndexProp(id = 15)
	@Column(name = "achieveItems", nullable = true)
	private String achieveItems = "";

	@IndexProp(id = 16)
	@Column(name = "tips", nullable = true)
	private String tips = "";

	@IndexProp(id = 17)
	@Column(name = "createTime", nullable = false)
	private long createTime = 0L;

	@IndexProp(id = 18)
	@Column(name = "updateTime", nullable = false)
	private long updateTime = 0L;

	@IndexProp(id = 19)
	@Column(name = "invalid", nullable = false)
	private boolean invalid = false;

	@Transient
	private Set<Integer> rewardNormalLevelSet = new HashSet<>();

	@Transient
	private Set<Integer> rewardAdvancedLevelSet = new HashSet<>();

	@Transient
	private List<Integer> buyExpIdList = new ArrayList<>();

	@Transient
	private Map<Integer, Integer> shopItemMap = new HashMap<>();

	@Transient
	private List<AchieveItem> achieveItemList = new CopyOnWriteArrayList<>();

	@Transient
	private Set<Integer> tipSet = new HashSet<>();

	public CoinFestivalEntity() {
	}

	public CoinFestivalEntity(String playerId, int termId) {
		this.playerId = playerId;
		this.termId = termId;
		this.passLevel = 1;
	}

	@Override
	public void beforeWrite() {
		this.rewardNormalLevels = SerializeHelper.collectionToString(this.rewardNormalLevelSet, SerializeHelper.ATTRIBUTE_SPLIT);
		this.rewardAdvancedLevels = SerializeHelper.collectionToString(this.rewardAdvancedLevelSet, SerializeHelper.ATTRIBUTE_SPLIT);
		this.buyExpIds = SerializeHelper.collectionToString(this.buyExpIdList, SerializeHelper.ATTRIBUTE_SPLIT);
		this.shopItems = SerializeHelper.mapToString(this.shopItemMap);
		this.achieveItems = SerializeHelper.collectionToString(this.achieveItemList, SerializeHelper.ELEMENT_DELIMITER);
		this.tips = SerializeHelper.collectionToString(this.tipSet, SerializeHelper.ATTRIBUTE_SPLIT);
	}

	@Override
	public void afterRead() {
		this.rewardNormalLevelSet = new HashSet<>();
		if (!HawkOSOperator.isEmptyString(this.rewardNormalLevels)) {
			SerializeHelper.stringToSet(Integer.class, this.rewardNormalLevels, SerializeHelper.ATTRIBUTE_SPLIT, null, this.rewardNormalLevelSet);
		}
		this.rewardAdvancedLevelSet = new HashSet<>();
		if (!HawkOSOperator.isEmptyString(this.rewardAdvancedLevels)) {
			SerializeHelper.stringToSet(Integer.class, this.rewardAdvancedLevels, SerializeHelper.ATTRIBUTE_SPLIT, null, this.rewardAdvancedLevelSet);
		}
		this.buyExpIdList = new ArrayList<>();
		if (!HawkOSOperator.isEmptyString(this.buyExpIds)) {
			this.buyExpIdList = SerializeHelper.stringToList(Integer.class, this.buyExpIds, SerializeHelper.ATTRIBUTE_SPLIT);
		}
		this.shopItemMap = HawkOSOperator.isEmptyString(this.shopItems)
				? new HashMap<>()
				: SerializeHelper.stringToMap(this.shopItems, Integer.class, Integer.class);
		this.achieveItemList = new CopyOnWriteArrayList<>();
		if (!HawkOSOperator.isEmptyString(this.achieveItems)) {
			SerializeHelper.stringToList(AchieveItem.class, this.achieveItems, this.achieveItemList);
		}
		this.tipSet = new HashSet<>();
		if (!HawkOSOperator.isEmptyString(this.tips)) {
			SerializeHelper.stringToSet(Integer.class, this.tips, SerializeHelper.ATTRIBUTE_SPLIT, null, this.tipSet);
		}
		if (this.passLevel <= 0) {
			this.passLevel = 1;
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

	@Override
	public int getTermId() {
		return termId;
	}

	public void setTermId(int termId) {
		this.termId = termId;
	}

	public long getRechargeCoin() {
		return rechargeCoin;
	}

	public void setRechargeCoin(long rechargeCoin) {
		this.rechargeCoin = rechargeCoin;
	}

	public long getConsumeCoin() {
		return consumeCoin;
	}

	public void setConsumeCoin(long consumeCoin) {
		this.consumeCoin = consumeCoin;
	}

	public long getRechargeScore() {
		return rechargeScore;
	}

	public void setRechargeScore(long rechargeScore) {
		this.rechargeScore = rechargeScore;
	}

	public long getConsumeScore() {
		return consumeScore;
	}

	public void setConsumeScore(long consumeScore) {
		this.consumeScore = consumeScore;
	}

	public long getTotalScore() {
		return rechargeScore + consumeScore;
	}

	public long getPassExp() {
		return passExp;
	}

	public void setPassExp(long passExp) {
		this.passExp = passExp;
	}

	public int getPassLevel() {
		return passLevel;
	}

	public void setPassLevel(int passLevel) {
		this.passLevel = passLevel;
	}

	public int getAuthorityId() {
		return authorityId;
	}

	public void setAuthorityId(int authorityId) {
		this.authorityId = authorityId;
	}

	public boolean isAdvancedUnlocked() {
		return authorityId > 0;
	}

	public Set<Integer> getRewardNormalLevelSet() {
		return rewardNormalLevelSet;
	}

	public Set<Integer> getRewardAdvancedLevelSet() {
		return rewardAdvancedLevelSet;
	}

	public List<Integer> getBuyExpIdList() {
		return buyExpIdList;
	}

	public Map<Integer, Integer> getShopItemMap() {
		return shopItemMap;
	}

	public int getShopBuyCount(int cfgId) {
		return shopItemMap.getOrDefault(cfgId, 0);
	}

	public void addShopBuyCount(int cfgId, int count) {
		shopItemMap.put(cfgId, getShopBuyCount(cfgId) + count);
		notifyUpdate();
	}

	public List<AchieveItem> getAchieveItemList() {
		return achieveItemList;
	}

	public void addAchieveItem(AchieveItem item) {
		this.achieveItemList.add(item);
		notifyUpdate();
	}

	@Override
	public Set<Integer> getTipSet() {
		return tipSet;
	}

	@Override
	public void setTipSet(Set<Integer> tips) {
		this.tipSet = tips == null ? new HashSet<>() : tips;
		notifyUpdate();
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
}
