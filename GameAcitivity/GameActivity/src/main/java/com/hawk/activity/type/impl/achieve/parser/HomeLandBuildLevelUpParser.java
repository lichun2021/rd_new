package com.hawk.activity.type.impl.achieve.parser;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.hawk.activity.event.impl.HomeLandBuildingLevelUpEvent;
import com.hawk.activity.extend.ActivityDataProxy;
import com.hawk.activity.helper.PlayerDataHelper;
import com.hawk.activity.type.impl.achieve.AchieveParser;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.datatype.ListValueData;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;

public class HomeLandBuildLevelUpParser extends AchieveParser<HomeLandBuildingLevelUpEvent> {

	private ListValueData listValueData = new ListValueData();
	
	
	@Override
	public AchieveType geAchieveType() {
		return AchieveType.HOME_LAND_BUILD_LEVEL;
	}
	
	
	@Override
	public boolean initDataOnOpen(String playerId, AchieveItem achieveItem, AchieveConfig achieveConfig) {
		ActivityDataProxy dataGeter = PlayerDataHelper.getInstance().getDataGeter();
		Map<Integer,Integer> map = dataGeter.getHomeLandBuildLevel(playerId);
		if(Objects.isNull(map)){
			return true;
		}
		HomeLandBuildingLevelUpEvent event = new HomeLandBuildingLevelUpEvent(playerId,map);
		this.updateAchieve(achieveItem, achieveConfig, event);
		return true;
	}

	@Override
	protected boolean updateAchieve(AchieveItem achieveItem, AchieveConfig achieveConfig, HomeLandBuildingLevelUpEvent event) {
		List<Integer> conditionValues = achieveConfig.getConditionValues();
		Map<Integer, Integer> map = event.getLevelMap();
		int levelMax = 0;
		for(Map.Entry<Integer, Integer> entry : map.entrySet()){
			int type = entry.getKey();
			int level = entry.getValue();
			if(levelMax >= level){
				continue;
			}
			if (conditionValues.size() > 1 && !listValueData.isInList(conditionValues, type)) {
				continue;
			}
			levelMax = level;
		}
		int oldLevel = achieveItem.getValue(0);
		if (oldLevel >= levelMax) {
			return false;
		}
		achieveItem.setValue(0, levelMax);
		return true;
	}

}
