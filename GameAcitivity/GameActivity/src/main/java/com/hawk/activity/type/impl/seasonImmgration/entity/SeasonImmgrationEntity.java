package com.hawk.activity.type.impl.seasonImmgration.entity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
import com.hawk.serialize.string.SerializeHelper;

/**
 * 活动410（赛季移民）玩家数据实体
 */
@Entity
@Table(name = "activity_season_immgration")
public class SeasonImmgrationEntity extends HawkDBEntity implements IActivityDataEntity {

	/** 申请状态：0 = 审批中（对齐客户端 RAActivity410ServersPage approval） */
	public static final int APPLY_STATE_PENDING = 0;

	/** 申请状态：1 = 已通过/可移民（对齐客户端 RAActivity410ServersPage canImmigrate） */
	public static final int APPLY_STATE_APPROVED = 1;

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
	private int termId;

	@IndexProp(id = 4)
	@Column(name = "immgrated", nullable = false)
	private boolean immgrated;

	@IndexProp(id = 5)
	@Column(name = "targetServerId", nullable = false)
	private String targetServerId = "";

	@IndexProp(id = 6)
	@Column(name = "immgrationTime", nullable = false)
	private long immgrationTime;

	@IndexProp(id = 7)
	@Column(name = "applyInfo", nullable = false)
	private String applyInfo = "";

	@IndexProp(id = 8)
	@Column(name = "lastCostItemCount", nullable = false)
	private int lastCostItemCount;

	@IndexProp(id = 9)
	@Column(name = "txId", nullable = false)
	private String txId = "";

	@IndexProp(id = 10)
	@Column(name = "txState", nullable = false)
	private String txState = "";

	@IndexProp(id = 11)
	@Column(name = "createTime", nullable = false)
	private long createTime;

	@IndexProp(id = 12)
	@Column(name = "updateTime", nullable = false)
	private long updateTime;

	@IndexProp(id = 13)
	@Column(name = "invalid", nullable = false)
	private boolean invalid;

	/** targetServerId -> state (0=审批中, 1=已通过) */
	@Transient
	private Map<String, Integer> applyStateMap = new ConcurrentHashMap<>();

	public SeasonImmgrationEntity() {
	}

	public SeasonImmgrationEntity(String playerId, int termId) {
		this.playerId = playerId;
		this.termId = termId;
	}

	@Override
	public void beforeWrite() {
		this.applyInfo = SerializeHelper.mapToString(this.applyStateMap);
	}

	@Override
	public void afterRead() {
		this.applyStateMap = new ConcurrentHashMap<>();
		if (!HawkOSOperator.isEmptyString(this.applyInfo)) {
			Map<String, Integer> parsed = SerializeHelper.stringToMap(this.applyInfo, String.class, Integer.class);
			if (parsed != null) {
				this.applyStateMap.putAll(parsed);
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

	@Override
	public int getTermId() {
		return termId;
	}

	public void setTermId(int termId) {
		this.termId = termId;
	}

	public boolean isImmgrated() {
		return immgrated;
	}

	public void setImmgrated(boolean immgrated) {
		this.immgrated = immgrated;
	}

	public String getTargetServerId() {
		return targetServerId;
	}

	public void setTargetServerId(String targetServerId) {
		this.targetServerId = targetServerId == null ? "" : targetServerId;
	}

	public long getImmgrationTime() {
		return immgrationTime;
	}

	public void setImmgrationTime(long immgrationTime) {
		this.immgrationTime = immgrationTime;
	}

	public String getApplyInfo() {
		return applyInfo;
	}

	public void setApplyInfo(String applyInfo) {
		this.applyInfo = applyInfo == null ? "" : applyInfo;
	}

	public int getLastCostItemCount() {
		return lastCostItemCount;
	}

	public void setLastCostItemCount(int lastCostItemCount) {
		this.lastCostItemCount = lastCostItemCount;
	}

	public String getTxId() {
		return txId;
	}

	public void setTxId(String txId) {
		this.txId = txId == null ? "" : txId;
	}

	public String getTxState() {
		return txState;
	}

	public void setTxState(String txState) {
		this.txState = txState == null ? "" : txState;
	}

	public Map<String, Integer> getApplyStateMap() {
		return applyStateMap;
	}

	public int getActiveApplyCount() {
		int cnt = 0;
		for (Integer st : applyStateMap.values()) {
			if (st != null && (st == APPLY_STATE_PENDING || st == APPLY_STATE_APPROVED)) {
				cnt++;
			}
		}
		return cnt;
	}

	public Integer getApplyState(String serverId) {
		return applyStateMap.get(serverId);
	}

	public void putApplyState(String serverId, int state) {
		if (HawkOSOperator.isEmptyString(serverId)) {
			return;
		}
		applyStateMap.put(serverId, state);
		notifyUpdate();
	}

	public boolean removeApplyState(String serverId) {
		if (HawkOSOperator.isEmptyString(serverId)) {
			return false;
		}
		boolean removed = applyStateMap.remove(serverId) != null;
		if (removed) {
			notifyUpdate();
		}
		return removed;
	}

	public void clearApplyStates() {
		if (!applyStateMap.isEmpty()) {
			applyStateMap.clear();
			notifyUpdate();
		}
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
