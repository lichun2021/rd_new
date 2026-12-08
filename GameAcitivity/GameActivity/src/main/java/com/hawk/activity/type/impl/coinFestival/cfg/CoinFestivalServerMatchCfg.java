package com.hawk.activity.type.impl.coinFestival.cfg;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;

/**
 * 活动409（币享周年）跨服排行榜分组配置
 */
@HawkConfigManager.XmlResource(file = "activity/coin_festival/coin_festival_server_match.xml")
public class CoinFestivalServerMatchCfg extends HawkConfigBase {

	@Id
	private final int groupId;
	private final String serverList;

	private Set<String> serverSet = Collections.emptySet();

	public CoinFestivalServerMatchCfg() {
		this.groupId = 0;
		this.serverList = "";
	}

	@Override
	protected boolean assemble() {
		if (!HawkOSOperator.isEmptyString(serverList)) {
			Set<String> set = new LinkedHashSet<>();
			for (String s : serverList.trim().split("_")) {
				if (!HawkOSOperator.isEmptyString(s)) {
					set.add(s.trim());
				}
			}
			this.serverSet = Collections.unmodifiableSet(set);
		}
		return true;
	}

	public int getGroupId() {
		return groupId;
	}

	public String getServerList() {
		return serverList;
	}

	public Set<String> getServerSet() {
		return serverSet;
	}

	public boolean containsServer(String serverId) {
		return !HawkOSOperator.isEmptyString(serverId) && serverSet.contains(serverId.trim());
	}

	public static CoinFestivalServerMatchCfg findByServerId(String serverId, String mainServerId) {
		ConfigIterator<CoinFestivalServerMatchCfg> iterator = HawkConfigManager.getInstance()
				.getConfigIterator(CoinFestivalServerMatchCfg.class);
		if (iterator == null) {
			return null;
		}
		while (iterator.hasNext()) {
			CoinFestivalServerMatchCfg cfg = iterator.next();
			if (cfg.containsServer(serverId) || cfg.containsServer(mainServerId)) {
				return cfg;
			}
		}
		return null;
	}

	public static String resolveGroupKey(String serverId, String mainServerId) {
		CoinFestivalServerMatchCfg cfg = findByServerId(serverId, mainServerId);
		if (cfg != null) {
			return "g" + cfg.getGroupId();
		}
		String fallback = !HawkOSOperator.isEmptyString(mainServerId) ? mainServerId : serverId;
		return "local_" + (HawkOSOperator.isEmptyString(fallback) ? "0" : fallback);
	}

	public static String resolveServerList(String serverId, String mainServerId) {
		CoinFestivalServerMatchCfg cfg = findByServerId(serverId, mainServerId);
		if (cfg != null) {
			return cfg.getServerList();
		}
		if (!HawkOSOperator.isEmptyString(mainServerId)) {
			return mainServerId;
		}
		return HawkOSOperator.isEmptyString(serverId) ? "" : serverId;
	}
}
