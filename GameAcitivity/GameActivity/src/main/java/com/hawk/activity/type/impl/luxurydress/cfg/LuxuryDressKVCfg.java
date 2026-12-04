package com.hawk.activity.type.impl.luxurydress.cfg;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Reward.RewardItem;

@HawkConfigManager.KVResource(file = "activity/act391/highend_dress_act391_cfg.xml")
public class LuxuryDressKVCfg extends HawkConfigBase {
	/**
	 * 服务器开服延时开启活动时间；单位：秒
	 */
	private final long serverDelay;
	/**
	 * 本期活动抽奖次数上限
	 */
	private final int drawlimit;
	/**
	 * 抽奖消耗
	 */
	private final String drawitem;
	
	/** 集齐道具获得的奖励  */
	private final String collectionreward;
	/**
	 * 集齐道具获得奖励-需要集齐的道具（内圈）
	 */
	private final String collectionneed1;
	/**
	 * 集齐道具获得奖励-需要集齐的道具（外圈）
	 */
	private final String collectionneed2;
	/**
	 * 永久天奢装扮
	 */
	private final String bestreward;
	/**
	 * 单次请求最多可抽奖次数
	 */
	private final int drawoncelimit;
	

	private Set<Integer> collectNeedItems = new HashSet<>();
	
	private static LuxuryDressKVCfg instance;
	
	public LuxuryDressKVCfg(){
		this.serverDelay = 0;
		this.drawlimit = 0;
		this.drawitem = "";
		this.collectionreward = "";
		this.collectionneed1 = "";
		this.collectionneed2 = "";
		this.bestreward = "";
		this.drawoncelimit = 100;
	}
	
	public boolean assemble() {
		List<RewardItem.Builder> list1 = RewardHelper.toRewardItemImmutableList(collectionneed1);
		list1.forEach(e -> collectNeedItems.add(e.getItemId()));
		List<RewardItem.Builder> list2 = RewardHelper.toRewardItemImmutableList(collectionneed2);
		list2.forEach(e -> collectNeedItems.add(e.getItemId()));
		instance = this;
		return true;
	}
	
	public static LuxuryDressKVCfg getInstance() {
		return instance;
	}

	public long getServerDelay() {
		return serverDelay * 1000L;
	}

	public int getDrawLimit() {
		return drawlimit;
	}

	public String getDrawItem() {
		return drawitem;
	}

	public String getCollectionReward() {
		return collectionreward;
	}

	public String getCollectionNeed1() {
		return collectionneed1;
	}

	public String getCollectionNeed2() {
		return collectionneed2;
	}

	public Set<Integer> getCollectNeedItems() {
		return collectNeedItems;
	}

	public String getBestreward() {
		return bestreward.trim();
	}
	
	public int getDrawoncelimit() {
		return drawoncelimit;
	}
}
