package com.hawk.activity.type.impl.starVoyage.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;

import org.hawk.annotation.IndexProp;
import org.hawk.os.HawkOSOperator;
import org.hibernate.annotations.GenericGenerator;

import com.hawk.activity.AchieveActivityEntity;
import com.hawk.activity.type.IActivityDataEntity;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.serialize.string.SerializeHelper;

/**
 * 活动 408（星轨溯源）玩家活动数据实体
 */
@Entity
@Table(name = "activity_star_voyage")
public class StarVoyageEntity extends AchieveActivityEntity implements IActivityDataEntity {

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

	/** 当前轮次已抽中的奖池ID列表（逗号分隔序列化） */
	@IndexProp(id = 4)
	@Column(name = "drawItems", nullable = false)
	private String drawItems;

	/** 已完成的溯源轮次数 */
	@IndexProp(id = 5)
	@Column(name = "finishCnt", nullable = false)
	private int finishCnt;

	/** 本期累计抽取总次数（审计与防刷统计） */
	@IndexProp(id = 6)
	@Column(name = "totalDrawCnt", nullable = false)
	private int totalDrawCnt;

	/** 上次抽取时间戳（毫秒） */
	@IndexProp(id = 7)
	@Column(name = "lastDrawTime", nullable = false)
	private long lastDrawTime;

	/** 上次跨天重置时间戳（毫秒） */
	@IndexProp(id = 8)
	@Column(name = "dayTime", nullable = false)
	private long dayTime;

	/** 活动成就项序列化串 */
	@IndexProp(id = 9)
	@Column(name = "achieveItems", nullable = false)
	private String achieveItems;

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
	private List<Integer> drawItemList = new ArrayList<>();

	@Transient
	private List<AchieveItem> itemList = new CopyOnWriteArrayList<>();

	public StarVoyageEntity() {
		this.drawItems = "";
		this.achieveItems = "";
	}

	public StarVoyageEntity(String playerId, int termId) {
		this.playerId = playerId;
		this.termId = termId;
		this.drawItems = "";
		this.achieveItems = "";
	}

	@Override
	public void beforeWrite() {
		this.drawItems = SerializeHelper.collectionToString(this.drawItemList, SerializeHelper.ELEMENT_DELIMITER);
		this.achieveItems = SerializeHelper.collectionToString(this.itemList, SerializeHelper.ELEMENT_DELIMITER);
	}

	@Override
	public void afterRead() {
		this.drawItemList.clear();
		if (!HawkOSOperator.isEmptyString(this.drawItems)) {
			SerializeHelper.stringToList(Integer.class, this.drawItems, this.drawItemList);
		}
		this.itemList.clear();
		if (!HawkOSOperator.isEmptyString(this.achieveItems)) {
			List<AchieveItem> parsed = new ArrayList<>();
			SerializeHelper.stringToList(AchieveItem.class, this.achieveItems, parsed);
			this.itemList.addAll(parsed);
		}
	}

	/**
	 * 事务回滚用状态快照
	 */
	public static class DrawSnapshot {
		private final List<Integer> drawItems;
		private final int finishCnt;
		private final int totalDrawCnt;
		private final long lastDrawTime;

		public DrawSnapshot(List<Integer> drawItems, int finishCnt, int totalDrawCnt, long lastDrawTime) {
			this.drawItems = new ArrayList<>(drawItems);
			this.finishCnt = finishCnt;
			this.totalDrawCnt = totalDrawCnt;
			this.lastDrawTime = lastDrawTime;
		}
	}

	public DrawSnapshot captureDrawSnapshot() {
		return new DrawSnapshot(this.drawItemList, this.finishCnt, this.totalDrawCnt, this.lastDrawTime);
	}

	public void restoreDrawSnapshot(DrawSnapshot snapshot) {
		if (snapshot == null) {
			return;
		}
		this.drawItemList.clear();
		this.drawItemList.addAll(snapshot.drawItems);
		this.finishCnt = snapshot.finishCnt;
		this.totalDrawCnt = snapshot.totalDrawCnt;
		this.lastDrawTime = snapshot.lastDrawTime;
	}

	public List<Integer> getDrawItemList() {
		return Collections.unmodifiableList(drawItemList);
	}

	public boolean hasDrawnItem(int poolId) {
		return drawItemList.contains(poolId);
	}

	public void addDrawItem(int poolId) {
		if (!drawItemList.contains(poolId)) {
			drawItemList.add(poolId);
		}
	}

	public void clearDrawItems() {
		drawItemList.clear();
	}

	public int getCurrentRoundDrawCount() {
		return drawItemList.size();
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

	public String getDrawItems() {
		return drawItems;
	}

	public void setDrawItems(String drawItems) {
		this.drawItems = drawItems;
	}

	public int getFinishCnt() {
		return finishCnt;
	}

	public void setFinishCnt(int finishCnt) {
		this.finishCnt = finishCnt;
	}

	public int getTotalDrawCnt() {
		return totalDrawCnt;
	}

	public void setTotalDrawCnt(int totalDrawCnt) {
		this.totalDrawCnt = totalDrawCnt;
	}

	public long getLastDrawTime() {
		return lastDrawTime;
	}

	public void setLastDrawTime(long lastDrawTime) {
		this.lastDrawTime = lastDrawTime;
	}

	public long getDayTime() {
		return dayTime;
	}

	public void setDayTime(long dayTime) {
		this.dayTime = dayTime;
	}

	public String getAchieveItems() {
		return achieveItems;
	}

	public void setAchieveItems(String achieveItems) {
		this.achieveItems = achieveItems;
	}

	@Override
	public List<AchieveItem> getItemList() {
		return itemList;
	}

	public void setItemList(List<AchieveItem> items) {
		this.itemList.clear();
		if (items != null) {
			this.itemList.addAll(items);
		}
	}

	public void addItem(AchieveItem item) {
		this.itemList.add(item);
		this.notifyUpdate();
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
	public String getOwnerKey() {
		return this.playerId;
	}
}
