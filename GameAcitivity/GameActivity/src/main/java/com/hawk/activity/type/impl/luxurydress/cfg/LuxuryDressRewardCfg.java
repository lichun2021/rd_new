package com.hawk.activity.type.impl.luxurydress.cfg;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.StringJoiner;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkRand;

@HawkConfigManager.XmlResource(file = "activity/act391/highend_dress_act391_draw.xml")
public class LuxuryDressRewardCfg extends HawkConfigBase {
	@Id
	private final int id;
	
	private final int pool;
	
	private final String item;
	
	private final int weight;
	
	private static Map<Integer, List<String>> poolRewardStrList = new HashMap<>();
	private static Map<Integer, List<Integer>> poolRewardWeightList = new HashMap<>();
	
	public LuxuryDressRewardCfg(){
		this.id = 0;
		this.pool = 0;
		this.item = "";
		this.weight = 0;
	}
	
	public boolean assemble() {
		List<String> rewardStrList = poolRewardStrList.get(pool);
		if (rewardStrList == null) {
			rewardStrList = new ArrayList<>();
			poolRewardStrList.put(pool, rewardStrList);
			poolRewardWeightList.put(pool, new ArrayList<>());
		}
		rewardStrList.add(item);
		poolRewardWeightList.get(pool).add(weight);
		return true;
	}
	
	public int getId() {
		return id;
	}

	public static String getRewardStr() {
		StringJoiner sj = new StringJoiner(",");
		for (Entry<Integer, List<String>> entry : poolRewardStrList.entrySet()) {
			int pool = entry.getKey();
			List<String> rewardStrList = entry.getValue();
			List<Integer> rewardWeightList = poolRewardWeightList.get(pool);
			String rewardStr = HawkRand.randomWeightObject(rewardStrList, rewardWeightList);
			sj.add(rewardStr);
		}
		
		return sj.toString();
	}
	
}
