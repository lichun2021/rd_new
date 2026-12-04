package com.hawk.activity.type.impl.ann7party384;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.os.HawkOSOperator;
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
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.ann7party384.cfg.Ann7Party384AchieveCfg;
import com.hawk.activity.type.impl.ann7party384.cfg.Ann7Party384KVCfg;
import com.hawk.activity.type.impl.ann7party384.entity.Ann7Party384Entity;
import com.hawk.game.protocol.Const;
import com.hawk.gamelib.GameConst.MsgId;
import com.hawk.log.Action;

/**
 * 7周年聚会384活动
 * 
 * @author lating
 *
 */
public class Ann7Party384Activity extends ActivityBase implements AchieveProvider {

	public Ann7Party384Activity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	@Override
	public ActivityType getActivityType() {
		return ActivityType.ANN7_PARTY_384;
	}
	
	@Override
	public int providerActivityId() {
		return this.getActivityType().intValue();
	}

	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		Ann7Party384Activity activity = new Ann7Party384Activity(config.getActivityId(), activityEntity);
		AchieveContext.registeProvider(activity);
		return activity;
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		List<Ann7Party384Entity> queryList = HawkDBManager.getInstance().query("from Ann7Party384Entity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
		if (queryList != null && queryList.size() > 0) {
			Ann7Party384Entity entity = queryList.get(0);
			return entity;
		}
		return null;
	}

	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		Ann7Party384Entity entity = new Ann7Party384Entity(playerId, termId);
		return entity;
	}
	
	@Override
	public boolean isOpening(String playerId) {
		int condCityLevel = Ann7Party384KVCfg.getInstance().getBaseOpenLevelLimit();
		if (!HawkOSOperator.isEmptyString(playerId)) {
			int cityLevel = this.getDataGeter().getConstructionFactoryLevel(playerId);
			if (cityLevel < condCityLevel) {
				return false;
			}
		}
		return super.isOpening(playerId);
	}
	
	@Override
	public void onOpen() {
		Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
		for (String playerId : onlinePlayerIds) {
			if (!isOpening(playerId)) {
				continue;
			}
			callBack(playerId, MsgId.ANN7_PARTY_384_INIT, ()-> {
				initAchieveInfo(playerId);
				ActivityManager.getInstance().getDataGeter().syncAnn7PartyInfo(playerId);
			});
		}
	}
	
	@Override
	public void onEnd() {
		ActivityManager.getInstance().getDataGeter().ann7PartyActivityEnd();
	}

	@Subscribe
	public void onEvent(ContinueLoginEvent event) {
		String playerId = event.getPlayerId();
		if (!isOpening(playerId)) {
			return;
		}
		Optional<Ann7Party384Entity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		
		Ann7Party384Entity entity = opEntity.get();
		boolean firstTime = entity.getDayTime() == 0;
		if (firstTime) {
			entity.setDayTime(HawkTime.getMillisecond());
		}
		if (entity.getItemList().isEmpty()) {
			initAchieveInfo(playerId);
		} else if (!HawkTime.isToday(entity.getDayTime())) {
			entity.crossDayReset();
			ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, 1, this.providerActivityId()));
		} else if (firstTime) {
			ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, 1, this.providerActivityId()));
		}
		ActivityManager.getInstance().getDataGeter().syncAnn7PartyInfo(playerId);
	}
	
	@Subscribe
	public void onEvent(BuildingLevelUpEvent event) {
		if(event.getBuildType() != Const.BuildingType.CONSTRUCTION_FACTORY_VALUE){
			return;
		}
		int condCityLevel = Ann7Party384KVCfg.getInstance().getBaseOpenLevelLimit();
		if (event.getLevel() != condCityLevel) {
			return;
		}

		String playerId = event.getPlayerId();
		if (!isOpening(playerId)) {
			return;
		}
		Optional<Ann7Party384Entity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		Ann7Party384Entity entity = opEntity.get();
		if (entity.getDayTime() > 0) {
			return;
		}
		entity.setDayTime(HawkTime.getMillisecond());
		ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, 1, this.providerActivityId()));
	}

	@Override
	public boolean isProviderActive(String playerId) {
		return isOpening(playerId);
	}
	
	@Override
	public boolean isProviderNeedSync(String playerId) {
		return !isHidden(playerId);
	}
	
	@Override
	public Optional<AchieveItems> getAchieveItems(String playerId) {
		Optional<Ann7Party384Entity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Optional.empty();
		}
		Ann7Party384Entity entity = opEntity.get();
		if(entity.getItemList().isEmpty()){
			initAchieveInfo(playerId);
		}
		AchieveItems achieveItems = new AchieveItems(entity.getItemList(), entity);
		return Optional.of(achieveItems);
	}

	@Override
	public Ann7Party384AchieveCfg getAchieveCfg(int achieveId) {
		return HawkConfigManager.getInstance().getConfigByKey(Ann7Party384AchieveCfg.class, achieveId);
	}

	public Action takeRewardAction() {
		return Action.ANNY_PARTY_ACHIEVE_REWARD;
	}
	
	/**
	 * 初始化成就信息
	 * @param playerId
	 */
	private void initAchieveInfo(String playerId) {
		Optional<Ann7Party384Entity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		Ann7Party384Entity entity = opEntity.get();
		if (!entity.getItemList().isEmpty()) {
			return;
		}
		List<AchieveItem> itemList = new ArrayList<>();
 		ConfigIterator<Ann7Party384AchieveCfg> configIterator = HawkConfigManager.getInstance().getConfigIterator(Ann7Party384AchieveCfg.class);
		while (configIterator.hasNext()) {
			Ann7Party384AchieveCfg next = configIterator.next();
			AchieveItem item = AchieveItem.valueOf(next.getAchieveId());
			itemList.add(item);
		}

		entity.setItemList(itemList);
		ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(playerId, entity.getItemList()), true);
		ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, 1, this.providerActivityId()));
	}
	
}
