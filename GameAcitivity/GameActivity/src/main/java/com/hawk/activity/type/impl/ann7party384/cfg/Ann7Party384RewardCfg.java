
package com.hawk.activity.type.impl.ann7party384.cfg;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkRand;

@HawkConfigManager.XmlResource(file = "activity/act_ann7party384/act_ann7party384_reward.xml")
public class Ann7Party384RewardCfg extends HawkConfigBase {
	
	@Id
	private final int id;

	private final String rewards;

	private final int weight;
	
	private final int round;
	
	/** 选取几个道具一定会出现 */
	private final int mustShow;
	
	private static Map<Integer, List<String>> roundRewardCommMap = new HashMap<>();
	private static Map<Integer, List<Integer>> roundWeightCommMap = new HashMap<>();
	private static Map<Integer, List<String>> roundRewardMustMap = new HashMap<>();
	private static Map<Integer, List<Integer>> roundWeightMustMap = new HashMap<>();

	public Ann7Party384RewardCfg() {
		id = 0;
		rewards = "";
		weight = 0;
		round = 0;
		mustShow = 0;
	}
	
	public boolean assemble() {
		if (mustShow > 0) {
			List<String> list = roundRewardMustMap.get(round);
			if (list == null) {
				list = new ArrayList<>();
				roundRewardMustMap.put(round, list);
				roundWeightMustMap.put(round, new ArrayList<>());
			}
			list.add(rewards);
			roundWeightMustMap.get(round).add(weight);
			return true;
		}
		
		List<String> list = roundRewardCommMap.get(round);
		if (list == null) {
			list = new ArrayList<>();
			roundRewardCommMap.put(round, list);
			roundWeightCommMap.put(round, new ArrayList<>());
		}
		list.add(rewards);
		roundWeightCommMap.get(round).add(weight);
		return true;
	}

	public int getId() {
		return id;
	}

	public String getRewards() {
		return rewards;
	}

	public int getWeight() {
		return weight;
	}

	public int getRound() {
		return round;
	}

	public int getMustShow() {
		return mustShow;
	}

	public static List<String> randomRewards(int round, int mustCount, int totalCount) {
		List<String> commRewardList = roundRewardCommMap.get(round);
		List<Integer> commWeightList = roundWeightCommMap.get(round);
		List<String> list = HawkRand.randomWeightObject(commRewardList, commWeightList, totalCount - mustCount);
		
		if (mustCount > 0) {
			List<String> list1 = roundRewardMustMap.get(round);
			List<Integer> list2 = roundWeightMustMap.get(round);
			list.addAll(HawkRand.randomWeightObject(list1, list2, mustCount));
		}
		return list;
	}
	
}
