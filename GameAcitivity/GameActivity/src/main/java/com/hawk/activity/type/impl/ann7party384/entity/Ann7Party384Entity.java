package com.hawk.activity.type.impl.ann7party384.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;

import org.hawk.annotation.IndexProp;
import org.hawk.collection.ConcurrentHashSet;
import org.hawk.config.HawkConfigManager;
import org.hawk.db.HawkDBEntity;
import org.hawk.os.HawkException;
import org.hawk.os.HawkTime;
import org.hibernate.annotations.GenericGenerator;
import com.hawk.activity.type.IActivityDataEntity;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.helper.AchievePushHelper;
import com.hawk.activity.type.impl.ann7party384.cfg.Ann7Party384AchieveCfg;
import com.hawk.activity.type.impl.ann7party384.cfg.Ann7Party384ShopCfg;
import com.hawk.game.protocol.Act384Ann7Party.PartyRoundRewardPB;
import com.hawk.game.protocol.Act384Ann7Party.PartyShopInfoPB;
import com.hawk.game.protocol.Act384Ann7Party.PlayerPartyInfo;
import com.hawk.serialize.string.SerializeHelper;

@Entity
@Table(name = "activity_ann7_party")
public class Ann7Party384Entity extends HawkDBEntity implements IActivityDataEntity {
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
	
	/** 聚会礼物  */
	@IndexProp(id = 4)
	@Column(name = "partyReward", nullable = false)
	private String partyReward = "";
	
	/** 创建房间个数 */
	@IndexProp(id = 5)
	@Column(name = "createRoomCount", nullable = false)
	private int createRoomCount;
	
	/** 加入房间个数 */
	@IndexProp(id = 6)
	@Column(name = "joinRoomCount", nullable = false)
	private int joinRoomCount;
	
	/** 作为房客奖励次数 */
	@IndexProp(id = 7)
	@Column(name = "recAwardTimes", nullable = false)
	private int recAwardTimes; //TODO
	
	/** 房主单日可获得好友邀请礼物数量 */
	@IndexProp(id = 8)
	@Column(name = "inviteAwardCount", nullable = false)
	private int inviteAwardCount;
	
	/** 房主单日获得箱子奖励上限 */
	@IndexProp(id = 9)
	@Column(name = "masterAwardCount", nullable = false)
	private int masterAwardCount;
	
	/** 房客单日获得箱子奖励上限 */
	@IndexProp(id = 10)
	@Column(name = "memberAwardCount", nullable = false)
	private int memberAwardCount;  //TODO
	
	
	/** 作为向哪些房间发出过申请加入  */
	@IndexProp(id = 11)
	@Column(name = "applyJoinRooms", nullable = false)
	private String applyJoinRooms = "";
	
	/** 哪些房间向自己发出过邀请 */
	@IndexProp(id = 12)
	@Column(name = "inviteMeRooms", nullable = false)
	private String inviteMeRooms = "";
	
	/** 活动成就项数据 */
    @IndexProp(id = 13)
	@Column(name = "achieveItems", nullable = false)
	private String achieveItems;
    
    
    @IndexProp(id = 14)
	@Column(name = "dayTime", nullable = false)
	private long dayTime;
    
    /** 商品信息 */
    @IndexProp(id = 15)
	@Column(name = "shopInfo", nullable = false)
	private String shopInfo;
	
    
	@IndexProp(id = 16)
	@Column(name = "createTime", nullable = false)
	private long createTime;

	@IndexProp(id = 17)
	@Column(name = "updateTime", nullable = false)
	private long updateTime;

	@IndexProp(id = 18)
	@Column(name = "invalid", nullable = false)
	private boolean invalid;
	
	/** 参与过的房间  */
    @IndexProp(id = 19)
	@Column(name = "hisJoinRooms", nullable = false)
	private String hisJoinRooms;
    
    @IndexProp(id = 20)
	@Column(name = "firstRoomEndTime", nullable = false)
	private long firstRoomEndTime;
	
    

	@Transient
	private Map<Integer, RoundRewardObject> partyRewardMap = new HashMap<>();
	
	@Transient
	private Set<String> applyJoinRoomSet = new ConcurrentHashSet<>();
	
	@Transient
	private Set<String> inviteMeRoomSet = new ConcurrentHashSet<>();
	
	@Transient
	private List<AchieveItem> itemList = new CopyOnWriteArrayList<AchieveItem>();
	
	@Transient
	private Map<Integer, Integer> shopInfoMap = new HashMap<>();
	
	@Transient
	private Map<String, Long> hisJoinRoomMap = new ConcurrentHashMap<>();
	
	
	public Ann7Party384Entity() {
	}

	public Ann7Party384Entity(String playerId, int termId) {
		this.playerId = playerId;
		this.termId = termId;
	}

	@Override
	public void beforeWrite() {
		this.partyReward = SerializeHelper.collectionToString(partyRewardMap.values(), "|", ";");
		this.applyJoinRooms = SerializeHelper.collectionToString(applyJoinRoomSet, ",");
		this.inviteMeRooms = SerializeHelper.collectionToString(inviteMeRoomSet, ",");
		this.achieveItems = SerializeHelper.collectionToString(this.itemList, SerializeHelper.ELEMENT_DELIMITER);
		this.shopInfo = SerializeHelper.mapToString(shopInfoMap);
		this.hisJoinRooms = SerializeHelper.mapToString(hisJoinRoomMap, "_", ",");
		super.beforeWrite();
	}

	@Override
	public void afterRead() {
		List<RoundRewardObject> list = SerializeHelper.stringToList(RoundRewardObject.class, partyReward, "\\|", ";", null);
		for (RoundRewardObject obj : list) {
			this.partyRewardMap.put(obj.getRound(), obj);
		}
		
		this.applyJoinRoomSet.clear();
		Set<String> set1 = SerializeHelper.stringToSet(String.class, this.applyJoinRooms, ",");
		this.applyJoinRoomSet.addAll(set1);
		
		this.inviteMeRoomSet.clear();
		Set<String> set2 = SerializeHelper.stringToSet(String.class, this.inviteMeRooms, ",");
		this.inviteMeRoomSet.addAll(set2);
		
		this.itemList = SerializeHelper.stringToList(AchieveItem.class, this.achieveItems);
		this.shopInfoMap = SerializeHelper.stringToMap(shopInfo);
		
		this.hisJoinRoomMap.clear();
		Map<String, Long> map = SerializeHelper.stringToMap(hisJoinRooms, String.class, Long.class, "_", ",");
		hisJoinRoomMap.putAll(map);
		
		super.afterRead();
	}
	
	public Map<Integer, Integer> getShopInfoMap() {
		return shopInfoMap;
	}

	public int getShopBuyCount(int shopId) {
		return this.shopInfoMap.getOrDefault(shopId, 0);
	}
	
	public void addShopBuyCount(int shopId, int addCount) {
		int oldCount = getShopBuyCount(shopId);
		this.shopInfoMap.put(shopId, oldCount + addCount);
		notifyUpdate();
	}
	
	public void resetShopInfo() {
		Map<Integer, Integer> tmpMap = new HashMap<>();
		for (Entry<Integer, Integer> entry : shopInfoMap.entrySet()) {
			Ann7Party384ShopCfg cfg = HawkConfigManager.getInstance().getConfigByKey(Ann7Party384ShopCfg.class, entry.getKey());
			if (cfg != null && cfg.getRefreshType() == 0) {
				tmpMap.put(entry.getKey(), entry.getValue());
			}
		}
		shopInfoMap.clear();
		if (!tmpMap.isEmpty()) {
			shopInfoMap.putAll(tmpMap);
		}
		notifyUpdate();
	}

	public long getDayTime() {
		return dayTime;
	}

	public void setDayTime(long dayTime) {
		this.dayTime = dayTime;
	}
	
	public List<AchieveItem> getItemList() {
		return itemList;
	}

	public void setItemList(List<AchieveItem> itemList) {
		this.itemList.clear();
		this.itemList.addAll(itemList);
		notifyUpdate();
	}

	public Map<Integer, RoundRewardObject> getPartyRewardMap() {
		return partyRewardMap;
	}
	
	public void addRoundReward(RoundRewardObject obj) {
		partyRewardMap.put(obj.getRound(), obj);
		notifyUpdate();
	}
	
	public void clearPartyReward() {
		partyRewardMap.clear(); //TODO
		notifyUpdate();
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
	
	public int getCreateRoomCount() {
		return createRoomCount;
	}

	public void setCreateRoomCount(int createRoomCount) {
		this.createRoomCount = createRoomCount;
	}
	
	public void incCreateRoomCount() {
		setCreateRoomCount(createRoomCount + 1);
	}
	
	public void decCreateRoomCount() {
		if (createRoomCount > 0) {
			setCreateRoomCount(createRoomCount - 1);
		}
	}
	
	public Set<String> getApplyJoinRoomSet() {
		return applyJoinRoomSet;
	}
	
	public void addApplyJoinRoom(String roomId) {
		applyJoinRoomSet.add(roomId);
		this.notifyUpdate();
	}
	
	public void removeApplyJoinRoom(String roomId) {
		applyJoinRoomSet.remove(roomId);
		this.notifyUpdate();
	}
	
	public void removeAllApplyJoinRoom() {
		applyJoinRoomSet.clear();
		this.notifyUpdate();
	}

	public Set<String> getInviteMeRoomSet() {
		return inviteMeRoomSet;
	}
	
	public void addInviteMeRoom(String roomId) {
		inviteMeRoomSet.add(roomId);
		this.notifyUpdate();
	}
	
	public void removeInviteMeRoom(String roomId) {
		inviteMeRoomSet.remove(roomId);
		this.notifyUpdate();
	}
	
	public void removeAllInviteMeRoom() {
		inviteMeRoomSet.clear();
		this.notifyUpdate();
	}

	@Override
	public String getPrimaryKey() {
		return this.id;
	}

	@Override
	public void setPrimaryKey(String primaryKey) {
		this.id = primaryKey;
	}

	public long getCreateTime() {
		return createTime;
	}

	public void setCreateTime(long createTime) {
		this.createTime = createTime;
	}

	public long getUpdateTime() {
		return updateTime;
	}

	public void setUpdateTime(long updateTime) {
		this.updateTime = updateTime;
	}

	public boolean isInvalid() {
		return invalid;
	}

	public void setInvalid(boolean invalid) {
		this.invalid = invalid;
	}

	public int getJoinRoomCount() {
		return joinRoomCount;
	}

	public void setJoinRoomCount(int joinRoomCount) {
		this.joinRoomCount = joinRoomCount;
	}
	
	public void incJoinRoomCount() {
		this.joinRoomCount++; //TODO
		notifyUpdate();
		clearPartyReward();
	}
	
	public void decJoinRoomCount() {
		if (joinRoomCount > 0) {
			setJoinRoomCount(joinRoomCount - 1);
		}
	}

	public int getRecAwardTimes() {
		return recAwardTimes;
	}

	public void setRecAwardTimes(int recAwardTimes) {
		this.recAwardTimes = recAwardTimes;
	}
	
	public void incRecAwardTimes() {
		this.recAwardTimes++;
		notifyUpdate();
	}

	public int getInviteAwardCount() {
		return inviteAwardCount;
	}

	public void setInviteAwardCount(int inviteAwardCount) {
		this.inviteAwardCount = inviteAwardCount;
	}
	
	public void incInviteAwardCount(int inviteAwardCount) {
		this.inviteAwardCount += inviteAwardCount;
		notifyUpdate();
	}

	public int getMasterAwardCount() {
		return masterAwardCount;
	}

	public void setMasterAwardCount(int masterAwardCount) {
		this.masterAwardCount = masterAwardCount;
	}
	
	public void incMasterAwardCount(int masterAwardCount) {
		this.masterAwardCount += masterAwardCount;
		notifyUpdate();
	}

	public int getMemberAwardCount() {
		return memberAwardCount;
	}

	public void setMemberAwardCount(int memberAwardCount) {
		this.memberAwardCount = memberAwardCount;
	}
	
	public void incMemberAwardCount(int memberAwardCount) {
		this.memberAwardCount += memberAwardCount;
		notifyUpdate();
	}
	
	public Map<String, Long> getHisJoinRoomMap() {
		return hisJoinRoomMap;
	}
	
	public void addHisJoinRoom(String roomId) {
		long now = HawkTime.getMillisecond();
		if (hisJoinRoomMap.isEmpty()) {
			setFirstRoomEndTime(now);
		}
		hisJoinRoomMap.put(roomId, now);
		notifyUpdate();
	}
	
	public long getFirstRoomEndTime() {
		return firstRoomEndTime;
	}

	public void setFirstRoomEndTime(long firstRoomEndTime) {
		this.firstRoomEndTime = firstRoomEndTime;
	}
	
	public void startParty(boolean master) {
		this.removeAllApplyJoinRoom();
		this.removeAllInviteMeRoom();
		if (!master) {
			this.incJoinRoomCount();
		}
		notifyUpdate();
	}
	
	public void partyEnd(List<PartyRoundRewardPB> rewardList) {
		for (PartyRoundRewardPB rewardInfo : rewardList) {
			RoundRewardObject obj = new RoundRewardObject(rewardInfo.getRound(), rewardInfo.getReward(), rewardInfo.getRewardIndex());
			this.addRoundReward(obj);
		}
		incRecAwardTimes();
		incMemberAwardCount(getPartyRewardMap().size());
	}

	public void crossDayReset() {
		this.setDayTime(HawkTime.getMillisecond());
		this.setCreateRoomCount(0);
		this.setJoinRoomCount(0);
		this.setInviteAwardCount(0);
		this.setRecAwardTimes(0);
		this.setMasterAwardCount(0);
		this.setMemberAwardCount(0);
		this.resetShopInfo();
		
		try {
			List<AchieveItem> items = new ArrayList<>();
			List<AchieveItem> newItems = new ArrayList<>();
			for (AchieveItem item : this.getItemList()) {
				Ann7Party384AchieveCfg cfg = HawkConfigManager.getInstance().getConfigByKey(Ann7Party384AchieveCfg.class, item.getAchieveId());
				if (cfg.getRefreshType() != 1) {
					items.add(item);
					continue;
				}
				AchieveItem newItem = AchieveItem.valueOf(cfg.getAchieveId());
				items.add(newItem);
				newItems.add(newItem);
			}
			
			if (!newItems.isEmpty()) {
				this.setItemList(items);
				AchievePushHelper.pushAchieveUpdate(playerId, newItems);
			}
		} catch (Exception e) {
			HawkException.catchException(e);
		}
	}
	
	public void buildEntityInfo(PlayerPartyInfo.Builder builder) {
		builder.setCreateRoomCount(this.getCreateRoomCount());
		builder.setJoinRoomTimes(this.getJoinRoomCount());
		builder.setRecRewardTimes(this.getRecAwardTimes());
		builder.setInviteAwardCount(this.getInviteAwardCount());
		builder.setMasterAwardCount(this.getMasterAwardCount());
		builder.setMemberAwardCount(this.getMemberAwardCount());
		for(Entry<Integer, Integer> entry : this.getShopInfoMap().entrySet()) {
			PartyShopInfoPB.Builder shopBuilder = PartyShopInfoPB.newBuilder();
			shopBuilder.setShopId(entry.getKey());
			shopBuilder.setBuyCount(entry.getValue());
			builder.addShopInfo(shopBuilder);
		}
	}
	
}
