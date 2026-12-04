package com.hawk.activity.type.impl.dreamBuild;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkTime;

import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.AchieveItemCreateEvent;
import com.hawk.activity.event.impl.BuildingLevelUpEvent;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.event.impl.LoginDaysActivityEvent;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.dreamBuild.cfg.DreamyConstructionAchieveCfg;
import com.hawk.activity.type.impl.dreamBuild.cfg.DreamyConstructionActivityKVCfg;
import com.hawk.activity.type.impl.dreamBuild.entity.DreamyConstructionEntity;
import com.hawk.game.protocol.Const.BuildingType;
import com.hawk.gamelib.GameConst.MsgId;
import com.hawk.log.Action;



/**
 * 梦幻建设
 * @author che
 *
 */
public class DreamyConstructionActivity extends ActivityBase  implements AchieveProvider {

	public DreamyConstructionActivity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	@Override
	public ActivityType getActivityType() {
		return ActivityType.DREAMY_CONSTRUCTION_387;
	}

	@Override
	public int providerActivityId() {
		return this.getActivityType().intValue();
	}
	
	@Override
	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		DreamyConstructionActivity activity = new DreamyConstructionActivity(
				config.getActivityId(), activityEntity);
		AchieveContext.registeProvider(activity);
		return activity;
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		List<DreamyConstructionEntity> queryList = HawkDBManager.getInstance()
				.query("from DreamyConstructionEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
		if (queryList != null && queryList.size() > 0) {
			DreamyConstructionEntity entity = queryList.get(0);
			return entity;
		}
		return null;
	}

	
	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		DreamyConstructionEntity entity = new DreamyConstructionEntity(playerId, termId);
		return entity;
	}
	
	
	@Override
	public boolean isProviderActive(String playerId) {
		return isOpening(playerId);
	}

	@Override
	public boolean isProviderNeedSync(String playerId) {
		return isShow(playerId);
	}
	
	
	@Override
	public boolean isActivityClose(String playerId) {
		DreamyConstructionActivityKVCfg kvCfg = HawkConfigManager.getInstance().getKVInstance(DreamyConstructionActivityKVCfg.class);
		//检查主城等级
		int cityLevel = this.getDataGeter().getBuildMaxLevel(playerId, BuildingType.CONSTRUCTION_FACTORY_VALUE);
		if(cityLevel < kvCfg.getUnlockLevelLimit()){
			return true; 
		}
		return super.isActivityClose(playerId);
	}
	

	@Override
	public Optional<AchieveItems> getAchieveItems(String playerId) {
		Optional<DreamyConstructionEntity> optional = getPlayerDataEntity(playerId);
		if (!optional.isPresent()) {
			return Optional.empty();
		}
		DreamyConstructionEntity entity = optional.get();
		if (entity.getItemList().isEmpty()) {
			return Optional.empty();
		}
		AchieveItems items = new AchieveItems(entity.getItemList(), entity, true, getActivityId(), entity.getTermId());
		return Optional.of(items);
	}
	
	@Override
	public AchieveConfig getAchieveCfg(int achieveId) {
		DreamyConstructionAchieveCfg cfg =  HawkConfigManager.getInstance().
				getConfigByKey(DreamyConstructionAchieveCfg.class, achieveId);
		return cfg;
	}
	
	
	@Override
	public Action takeRewardAction() {
		return Action.DREAMY_CONSTRUCTION_ACHIEVE_REWARD;
	}

	
	@Override
	public void onOpen() {
		Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
		for (String playerId : onlinePlayerIds) {
			callBack(playerId, MsgId.DREAMY_CONSTRUCTION_INIT, () -> {
				Optional<DreamyConstructionEntity>  optional = this.getPlayerDataEntity(playerId);
				if (!optional.isPresent()) {
					return;
				}
				this.initAcivityData(playerId);
			});
		}
	}
	

	@Override
	public void onPlayerLogin(String playerId) {
		this.initAcivityData(playerId);
	}
	
	
    @Subscribe
    public void onContinueLogin(ContinueLoginEvent event) {
        String playerId = event.getPlayerId();
        //活动是否开启，没开不继续处理
        if (!isOpening(playerId)) {
            return;
        }
        //去当前期数
        int termId = getActivityTermId(playerId);
        //取当前期数结束时间
        long endTime = getTimeControl().getEndTimeByTermId(termId, playerId);
        //取当前时间
        long now = HawkTime.getMillisecond();
        //如果当前时间大于当前期数结束时间，不继续处理
        if (now >= endTime) {
            return;
        }
        Optional<DreamyConstructionEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }

        DreamyConstructionEntity entity = opEntity.get();
        if(entity.getInitTime() <= 0){
        	return;
        }
        //玩家数据里记录当前天的的日期，说明已经处理过每日登陆成就，不继续处理
        if (entity.getLoginDaysList().contains(HawkTime.getYyyyMMddIntVal())) {
            return;
        }
        //记录当天日期
        entity.recordLoginDay();
        //更新成就任务
        this.updateAchieveData(entity);
        //每天登录事件
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, entity.getLoginDaysCount(), this.providerActivityId()), true);
        HawkLog.logPrintln("DreamyConstructionActivity-onContinueLogin-playerId-{},size1:{}",playerId,entity.getItemList().size());
    }
    
    
    
    @Subscribe
	public void onBuildingLevelUpEvent(BuildingLevelUpEvent event) {
		if(!isOpening(event.getPlayerId())){
			return;
	    }
		this.initAcivityData(event.getPlayerId());
		this.syncActivityStateInfo(event.getPlayerId());
	}
	
	//初始化成就
	private void initAcivityData(String playerId){
		int termId = this.getActivityTermId();
		if(termId <= 0){
			return;
		}
		if(!this.isOpening(playerId)){
			return;
		}
		Optional<DreamyConstructionEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		DreamyConstructionEntity entity = opEntity.get();
		if(entity.getInitTime() > 0){
			return;
		}
		long curTime = HawkTime.getMillisecond();
		//记录初始化时间
		entity.setInitTime(curTime);
		//记录当天日期
        entity.recordLoginDay();
        //更新成就任务
        this.updateAchieveData(entity);
        //抛下时间
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, entity.getLoginDaysCount(), this.providerActivityId()), false);
        HawkLog.logPrintln("DreamyConstructionActivity-initActivityInfo-playerId-{}", playerId);
	}
    
	
	
	/**
	 * 成就数据
	 * @param entity
	 */
	public void updateAchieveData(DreamyConstructionEntity entity){
		Map<Integer,AchieveItem> itemMap = new HashMap<>();
		List<AchieveItem> ilist =  entity.getItemList();
		List<AchieveItem> newList = new ArrayList<>();
		for(AchieveItem achieve : ilist){
			DreamyConstructionAchieveCfg acfg = HawkConfigManager.getInstance().getConfigByKey(DreamyConstructionAchieveCfg.class, achieve.getAchieveId());
			if(Objects.isNull(acfg)){
				continue;
			}
			//不刷新
			if(acfg.getRefreshType() == 2){
				itemMap.put(achieve.getAchieveId(), achieve);
				continue;
			}
			//每日刷新
			if(acfg.getRefreshType() == 1){
				AchieveItem newItem = AchieveItem.valueOf(acfg.getAchieveId());
				itemMap.put(newItem.getAchieveId(), newItem);
				newList.add(newItem);
			}
		}
		//补齐
		ConfigIterator<DreamyConstructionAchieveCfg> itr = HawkConfigManager.getInstance().getConfigIterator(DreamyConstructionAchieveCfg.class);
		for(DreamyConstructionAchieveCfg cfg :itr){
			if(itemMap.containsKey(cfg.getAchieveId())){
				continue;
			}
			AchieveItem item = AchieveItem.valueOf(cfg.getAchieveId());
			itemMap.put(item.getAchieveId(), item);
			newList.add(item);
		}
		
		List<AchieveItem> itemList = new ArrayList<>();
		itemList.addAll(itemMap.values());
		entity.setItemList(itemList);
		//初始化成就
		ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), newList), true);
		 //回收道具
        HawkLog.logPrintln("DreamyConstructionActivity-updateAchieveData-playerId-{}", entity.getPlayerId());
	}
}
