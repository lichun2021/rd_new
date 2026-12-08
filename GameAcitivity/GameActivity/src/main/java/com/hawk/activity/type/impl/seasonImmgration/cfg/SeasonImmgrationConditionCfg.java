package com.hawk.activity.type.impl.seasonImmgration.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/**
 * 活动410（赛季移民）前置条件配置（对齐 activity_410.txt back_immgration_condition 11条）
 */
@HawkConfigManager.XmlResource(file = "activity/season_immgration/season_immgration_condition.xml")
public class SeasonImmgrationConditionCfg extends HawkConfigBase {

	@Id
	private final int id;

	private final int type;

	private final int order;

	private final int isHide;

	public SeasonImmgrationConditionCfg() {
		this.id = 0;
		this.type = 0;
		this.order = 0;
		this.isHide = 0;
	}

	@Override
	protected boolean assemble() {
		return true;
	}

	@Override
	protected boolean checkValid() {
		return id > 0 && type > 0;
	}

	public int getId() {
		return id;
	}

	public int getType() {
		return type;
	}

	public int getOrder() {
		return order;
	}

	public int getIsHide() {
		return isHide;
	}
}
