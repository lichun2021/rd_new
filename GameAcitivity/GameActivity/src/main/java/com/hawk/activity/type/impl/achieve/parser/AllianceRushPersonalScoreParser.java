package com.hawk.activity.type.impl.achieve.parser;

import com.hawk.activity.event.impl.AllianceRushPersonalScoreEvent;
import com.hawk.activity.type.impl.achieve.AchieveParser;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;

/**
 * 联盟冲刺活动-385个人积分成就解析器
 *
 * @author Frank
 * @date 2025/9/5
 */
public class AllianceRushPersonalScoreParser extends AchieveParser<AllianceRushPersonalScoreEvent> {

	@Override
	public AchieveType geAchieveType() {
		return AchieveType.ALLIANCE_RUSH_PERSONAL_SCORE;
	}
	
	@Override
	public boolean initDataOnOpen(String playerId, AchieveItem achieveItem, AchieveConfig achieveConfig) {
		return false;
	}

	@Override
	protected boolean updateAchieve(AchieveItem achieveItem, AchieveConfig achieveConfig, AllianceRushPersonalScoreEvent event) {
		achieveItem.setValue(0, event.getTotalScore());
		return true;
	}
}
