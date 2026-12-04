package com.hawk.activity.type.impl.achieve.parser;

import com.hawk.activity.event.impl.ArmourImmortGameCountEvent;
import com.hawk.activity.type.impl.achieve.AchieveParser;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;

/**
 * 
 *  不朽神迹-游戏完成消耗次数
 * @author golden
 *
 */
public class ArmourImmortGameCountParser extends AchieveParser<ArmourImmortGameCountEvent> {

	@Override
	public AchieveType geAchieveType() {
		return AchieveType.ARMOUR_IMMORT_GAME_COST;
	}
	
	@Override
	public boolean initDataOnOpen(String playerId, AchieveItem achieveItem, AchieveConfig achieveConfig) {
		return false;
	}

	@Override
	protected boolean updateAchieve(AchieveItem achieveItem, AchieveConfig achieveConfig, ArmourImmortGameCountEvent event) {
		int value = achieveItem.getValue(0);
		if(event.getGameCount() <= value ){
			return false;
		}
		int configValue = achieveConfig.getConditionValue(0);
		value = event.getGameCount();
		if (value > configValue) {
			value = configValue;
		}
		achieveItem.setValue(0, value);
		return true;
	}
}
