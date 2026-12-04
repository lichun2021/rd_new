package com.hawk.activity.type.impl.achieve.parser;

import com.hawk.activity.event.impl.HomeLandBuildingShareEvent;
import com.hawk.activity.type.impl.achieve.AchieveParser;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;

public class HomeLandBuildShareParser extends AchieveParser<HomeLandBuildingShareEvent> {

	
	
	@Override
	public AchieveType geAchieveType() {
		return AchieveType.HOME_LAND_BUILD_SHARE;
	}
	
	
	@Override
	public boolean initDataOnOpen(String playerId, AchieveItem achieveItem, AchieveConfig achieveConfig) {
		return false;
	}

	@Override
	protected boolean updateAchieve(AchieveItem achieveData, AchieveConfig achieveConfig, HomeLandBuildingShareEvent event) {
		achieveData.setValue(0, achieveData.getValue(0) + 1);
		return true;
	}


}
