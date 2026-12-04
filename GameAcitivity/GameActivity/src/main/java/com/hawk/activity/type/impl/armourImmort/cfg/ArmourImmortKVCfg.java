package com.hawk.activity.type.impl.armourImmort.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/**
 * 
 * @author che
 */
@HawkConfigManager.KVResource(file = "activity/armourImmortAct388/armourImmortAct388_const.xml", autoLoad=false, loadParams="378")
public class  ArmourImmortKVCfg extends HawkConfigBase {
	
    /**
     * 服务器开服延时开启活动时间；单位:秒
     */
    private final int serverDelay;
	
	/** 多倍抽奖最多可抽x次*/
	private final int multipleDrawLimitValue;
	
	/** 单次抽奖需要消耗x个奖券*/
	private final String drawNeedItem;
	
	/** 可以点击的格子数量*/
	private final int gridValue;
	
	/** 游戏开启宝箱ID*/
	private final int gameStartBox;
	
	/** # 道具【钥匙】数量*/
	private final int keyValue;
	/** # 道具【钥匙】配置类型*/
	private final int keyType;
	
	/** # 道具【升级】数量*/
	private final int levelupValue;
	private final int levelupType;
	
	/** # 道具【+1】数量*/
	private final int addAwardValue;
	private final int addAwardType;
	
	private final int maxDrawLimitValue;

	public ArmourImmortKVCfg(){
		serverDelay = 0;
		multipleDrawLimitValue = 0;
		drawNeedItem = "";
		gridValue = 0;
		keyValue = 0;
		levelupValue = 0;
		addAwardValue = 0;
		gameStartBox = 0;
		maxDrawLimitValue = 0;
		
		keyType = 0;
		levelupType = 0;
		addAwardType = 0;
	}
	
	@Override
	protected boolean assemble() {
		return super.assemble();
	}
	
	
	
	@Override
	protected boolean checkValid() {
		return super.checkValid();
	}
	
	

	
	public int getServerDelay() {
		return serverDelay *  1000;
	}
	
	public int getMultipleDrawLimitValue() {
		return multipleDrawLimitValue;
	}
	
	
	public String getDrawNeedItem() {
		return drawNeedItem;
	}
	
	public int getGameStartBox() {
		return gameStartBox;
	}
	
	
	public int getGridValue() {
		return gridValue;
	}
	

	public int getKeyValue() {
		return keyValue;
	}
	
	public int getAddAwardValue() {
		return addAwardValue;
	}
	
	public int getLevelupValue() {
		return levelupValue;
	}
	
	public int getMaxDrawLimitValue() {
		return maxDrawLimitValue;
	}
	
	public int getAddAwardType() {
		return addAwardType;
	}
	
	public int getKeyType() {
		return keyType;
	}
	
	public int getLevelupType() {
		return levelupType;
	}
	
	
		
}