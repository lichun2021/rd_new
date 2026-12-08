package com.hawk.activity.type.impl.seasonImmgration.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

/**
 * 活动410（赛季移民）参与区服实力上限与转入名额配置
 */
@HawkConfigManager.XmlResource(file = "activity/season_immgration/season_immgration_server.xml")
public class SeasonImmgrationServerCfg extends HawkConfigBase {

	@Id
	private final String serverId;

	/** 区服实力强度上限 */
	private final long serverPowerCap;

	/** 当期转入人数上限 */
	private final int immigrationJoinCnt;

	public SeasonImmgrationServerCfg() {
		this.serverId = "";
		this.serverPowerCap = 0L;
		this.immigrationJoinCnt = 0;
	}

	@Override
	protected boolean assemble() {
		return true;
	}

	@Override
	protected boolean checkValid() {
		return !HawkOSOperator.isEmptyString(serverId) && serverPowerCap > 0 && immigrationJoinCnt > 0;
	}

	public String getServerId() {
		return serverId;
	}

	public long getServerPowerCap() {
		return serverPowerCap;
	}

	public int getImmigrationJoinCnt() {
		return immigrationJoinCnt;
	}
}
