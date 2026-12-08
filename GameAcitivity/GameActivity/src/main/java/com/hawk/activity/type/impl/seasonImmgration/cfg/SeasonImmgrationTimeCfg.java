package com.hawk.activity.type.impl.seasonImmgration.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;

import com.hawk.activity.config.IActivityTimeCfg;

/**
 * 活动410（赛季移民）时间配置
 * 阶段：showTime <= startTime（预热） < leaderTime（执行官锁定） < immgrationTime（移民开启） < endTime <= hiddenTime
 */
@HawkConfigManager.XmlResource(file = "activity/season_immgration/season_immgration_time.xml")
public class SeasonImmgrationTimeCfg extends HawkConfigBase implements IActivityTimeCfg {

	/** 活动期数 */
	@Id
	private final int termId;

	/** 预览时间 */
	private final String showTime;

	/** 预热开始时间 */
	private final String startTime;

	/** 执行官锁定时间（默认移民开始前1小时） */
	private final String leaderTime;

	/** 移民阶段开始时间 */
	private final String immgrationTime;

	/** 移民阶段结束时间 */
	private final String endTime;

	/** 活动消失时间 */
	private final String hiddenTime;

	private long showTimeValue;
	private long startTimeValue;
	private long leaderTimeValue;
	private long immgrationTimeValue;
	private long endTimeValue;
	private long hiddenTimeValue;

	public SeasonImmgrationTimeCfg() {
		this.termId = 0;
		this.showTime = "";
		this.startTime = "";
		this.leaderTime = "";
		this.immgrationTime = "";
		this.endTime = "";
		this.hiddenTime = "";
	}

	@Override
	protected boolean assemble() {
		showTimeValue = HawkTime.parseTime(showTime);
		startTimeValue = HawkTime.parseTime(startTime);
		immgrationTimeValue = HawkTime.parseTime(immgrationTime);
		if (HawkOSOperator.isEmptyString(leaderTime)) {
			SeasonImmgrationKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(SeasonImmgrationKVCfg.class);
			long beforeMs = kvCfg != null ? kvCfg.getLeaderLockBeforeImmgrationMillis() : 3600_000L;
			leaderTimeValue = Math.max(startTimeValue, immgrationTimeValue - beforeMs);
		} else {
			leaderTimeValue = HawkTime.parseTime(leaderTime);
		}
		endTimeValue = HawkTime.parseTime(endTime);
		hiddenTimeValue = HawkTime.parseTime(hiddenTime);
		return true;
	}

	@Override
	protected boolean checkValid() {
		if (!checkTimeCfgValid(this.getClass())) {
			return false;
		}
		if (startTimeValue <= 0 || immgrationTimeValue <= 0 || endTimeValue <= 0) {
			HawkLog.errPrintln("SeasonImmgrationTimeCfg invalid timestamp, termId:{}", termId);
			return false;
		}
		if (leaderTimeValue < startTimeValue || leaderTimeValue > immgrationTimeValue || immgrationTimeValue >= endTimeValue) {
			HawkLog.errPrintln("SeasonImmgrationTimeCfg stage order error, termId:{}, start:{}, leader:{}, immgration:{}, end:{}",
					termId, startTime, leaderTime, immgrationTime, endTime);
			return false;
		}
		return true;
	}

	@Override
	public int getTermId() {
		return termId;
	}

	@Override
	public long getShowTimeValue() {
		return showTimeValue;
	}

	@Override
	public long getStartTimeValue() {
		return startTimeValue;
	}

	public long getLeaderTimeValue() {
		return leaderTimeValue;
	}

	public long getImmgrationTimeValue() {
		return immgrationTimeValue;
	}

	@Override
	public long getEndTimeValue() {
		return endTimeValue;
	}

	@Override
	public long getHiddenTimeValue() {
		return hiddenTimeValue;
	}

	public String getShowTime() {
		return showTime;
	}

	public String getStartTime() {
		return startTime;
	}

	public String getLeaderTime() {
		return leaderTime;
	}

	public String getImmgrationTime() {
		return immgrationTime;
	}

	public String getEndTime() {
		return endTime;
	}

	public String getHiddenTime() {
		return hiddenTime;
	}
}
