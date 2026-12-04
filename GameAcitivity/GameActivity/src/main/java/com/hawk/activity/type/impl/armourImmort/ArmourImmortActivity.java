package com.hawk.activity.type.impl.armourImmort;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkTime;
import org.hawk.uuid.HawkUUIDGenerator;

import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.AchieveItemCreateEvent;
import com.hawk.activity.event.impl.ArmourImmortGameCountEvent;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.event.impl.LoginDaysActivityEvent;
import com.hawk.activity.event.impl.PayGiftBuyEvent;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.redis.ActivityLocalRedis;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortAchieveCfg;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortKVCfg;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortShopCfg;
import com.hawk.activity.type.impl.armourImmort.entity.ArmourImmortEntity;
import com.hawk.activity.type.impl.armourImmort.entity.ArmourImmortGameData;
import com.hawk.game.protocol.Activity.PBArmourImmortGameOpenCellResp;
import com.hawk.game.protocol.Activity.PBArmourImmortInfoResp;
import com.hawk.game.protocol.Activity.PBArmourImmortShopItem;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.MailConst.MailId;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.game.protocol.Status;
import com.hawk.gamelib.GameConst.MsgId;
import com.hawk.log.Action;
import com.hawk.log.LogConst.LogInfoType;
import com.hawk.serialize.string.SerializeHelper;
/**
 * 不朽神迹
 * @author che
 *
 */
public class ArmourImmortActivity extends ActivityBase  implements AchieveProvider {


	public static String GAME_REDIS_KEY = "ArmourImmortActivity:Game:%d";
	
	
	public ArmourImmortActivity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	@Override
	public ActivityType getActivityType() {
		return ActivityType.ARMOUR_IMMORT_388;
	}

	@Override
	public int providerActivityId() {
		return this.getActivityType().intValue();
	}
	
	@Override
	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		ArmourImmortActivity activity = new ArmourImmortActivity(
				config.getActivityId(), activityEntity);
		AchieveContext.registeProvider(activity);
		return activity;
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		List<ArmourImmortEntity> queryList = HawkDBManager.getInstance()
				.query("from ArmourImmortEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
		if (queryList != null && queryList.size() > 0) {
			ArmourImmortEntity entity = queryList.get(0);
			return entity;
		}
		return null;
	}

	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		ArmourImmortEntity entity = new ArmourImmortEntity(playerId, termId);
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
	public Optional<AchieveItems> getAchieveItems(String playerId) {
		Optional<ArmourImmortEntity> optional = getPlayerDataEntity(playerId);
		if (!optional.isPresent()) {
			return Optional.empty();
		}
		ArmourImmortEntity entity = optional.get();
		if (entity.getItemList().isEmpty()) {
			return Optional.empty();
		}
		AchieveItems items = new AchieveItems(entity.getItemList(), entity, true, getActivityId(), entity.getTermId());
		return Optional.of(items);
	}
	
	
	@Override
	public AchieveConfig getAchieveCfg(int achieveId) {
		ArmourImmortAchieveCfg cfg =  HawkConfigManager.getInstance().
				getConfigByKey(ArmourImmortAchieveCfg.class, achieveId);
		return cfg;
	}
	
	
	@Override
	public Action takeRewardAction() {
		return Action.ARMOUR_IMMORT_ACHIEVE_REWARD;
	}

	
	@Override
	public void onOpen() {
		Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
		for (String playerId : onlinePlayerIds) {
			callBack(playerId, MsgId.ARMOUR_IMMORT_INIT, () -> {
				Optional<ArmourImmortEntity>  optional = this.getPlayerDataEntity(playerId);
				if (!optional.isPresent()) {
					return;
				}
				this.initAcivityData(playerId);
				syncActivityDataInfo(playerId);
			});
		}
	}
	
	@Override
	public void onEnd() {
		ArmourImmortKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(ArmourImmortKVCfg.class);
		Map<String,String> records = this.getAllGameRecord();
		for(Entry<String,String> entry : records.entrySet()){
			String gameId = entry.getKey();
			String playerId = entry.getValue();
			
			boolean local = this.getDataGeter().isLocalPlayer(playerId);
			if(!local){
				continue;
			}
			Optional<ArmourImmortEntity> opEntity = getPlayerDataEntity(playerId);
	        if (!opEntity.isPresent()) {
	        	continue;
	        }
	        ArmourImmortEntity entity = opEntity.get();
	        ArmourImmortGameData game = entity.getGameData();
	        if(Objects.isNull(game)){
	        	continue;
	        }
	        if(!game.gamePlaying()){
	        	continue;
	        }
	        if(!gameId.equals(game.getGameId())){
	        	continue;
	        }
	        if(!playerId.equals(game.getPlayerId())){
	        	continue;
	        }
	        //删除
	        this.delGameRecord(playerId,game.getGameId());
	        //返道具
	        int count = game.getMultiple();
			RewardItem.Builder itemBack = RewardHelper.toRewardItem(cfg.getDrawNeedItem());
			long needCnt = itemBack.getItemCount() * count;
			itemBack.setItemCount(needCnt);
			List<RewardItem.Builder> backList = new ArrayList<>();
			backList.add(itemBack);
	        //组织邮件
			Object[] content =  new Object[]{needCnt};
			Object[] title =  new Object[]{};
			Object[] subtitle =  new Object[]{};
			this.getDataGeter().sendMail(playerId, MailId.ARMOUR_IMMORT_BACK_ITEM, title, subtitle, content,
					backList, false);
			HawkLog.logPrintln("ArmourImmortActivity-onEnd-backItem-playerId-{},size:{}",playerId,needCnt);
		}
	}
	
	
	@Override
	public void onPlayerLogin(String playerId) {
		this.initAcivityData(playerId);
		this.gameCheck(playerId);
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
        Optional<ArmourImmortEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        ArmourImmortEntity entity = opEntity.get();
        if(entity.getInitTime() <= 0){
        	return;
        }
        //玩家数据里记录当前天的的日期，说明已经处理过每日登陆成就，不继续处理
        if (entity.getLoginDaysList().contains(HawkTime.getYyyyMMddIntVal())) {
            return;
        }
        //记录当天日期
        entity.recordLoginDay();
        //更新商店
        this.updateShopData(entity);
        //更新成就任务
        this.updateAchieveData(entity);
        //每天登录事件
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, entity.getLoginDaysCount(), this.providerActivityId()), true);
        HawkLog.logPrintln("ArmourImmortActivity-onContinueLogin-playerId-{},size1:{},size2:{}",playerId,entity.getItemList().size(),entity.getBuyInfoMap().size());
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
		Optional<ArmourImmortEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		ArmourImmortEntity entity = opEntity.get();
		if(entity.getInitTime() > 0){
			return;
		}
		long curTime = HawkTime.getMillisecond();
		//记录初始化时间
		entity.setInitTime(curTime);
		//记录当天日期
        entity.recordLoginDay();
        //更新成就任务
        this.initAchieveData(entity);
        //回收道具
        HawkLog.logPrintln("ArmourImmortActivity-initActivityInfo,playerId-{}", playerId);
	}
	
	
	/**
	 * 成就数据
	 * @param entity
	 */
	public void initAchieveData(ArmourImmortEntity entity){
		List<AchieveItem> itemList = new ArrayList<>();
		ConfigIterator<ArmourImmortAchieveCfg> itr = HawkConfigManager.getInstance().getConfigIterator(ArmourImmortAchieveCfg.class);
		for(ArmourImmortAchieveCfg cfg :itr){
			AchieveItem item = AchieveItem.valueOf(cfg.getAchieveId());
			itemList.add(item);
		}
		entity.setItemList(itemList);
		//初始化成就
		ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), itemList), true);
		//回收道具
        HawkLog.logPrintln("ArmourImmortActivity-initAchieveData-playerId-{}", entity.getPlayerId());
	}
	

	
	/**
	 * 成就数据
	 * @param entity
	 */
	public void updateAchieveData(ArmourImmortEntity entity){
		Map<Integer,AchieveItem> itemMap = new HashMap<>();
		List<AchieveItem> ilist =  entity.getItemList();
		List<AchieveItem> newList = new ArrayList<>();
		for(AchieveItem achieve : ilist){
			ArmourImmortAchieveCfg acfg = HawkConfigManager.getInstance().getConfigByKey(ArmourImmortAchieveCfg.class, achieve.getAchieveId());
			if(Objects.isNull(acfg)){
				continue;
			}
			//每日刷新
			if(acfg.getRefreshType() == 1){
				continue;
			}
			//不刷新
			if(acfg.getRefreshType() == 2){
				itemMap.put(achieve.getAchieveId(), achieve);
			}
		}
		//补齐
		ConfigIterator<ArmourImmortAchieveCfg> itr = HawkConfigManager.getInstance().getConfigIterator(ArmourImmortAchieveCfg.class);
		for(ArmourImmortAchieveCfg cfg :itr){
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
        HawkLog.logPrintln("ArmourImmortActivity-updateAchieveData-playerId-{}", entity.getPlayerId());
	}
	
	
	
	/**
	 * 更新商店
	 * @param entity
	 */
	public void updateShopData(ArmourImmortEntity entity){
		
		Map<Integer,Integer> buyMapOld =  entity.getBuyInfoMap();
		Map<Integer,Integer> buyMapNew = new HashMap<>();
		List<ArmourImmortShopCfg> cfgList = HawkConfigManager.getInstance().getConfigIterator(ArmourImmortShopCfg.class).toList();
		for(ArmourImmortShopCfg cfg : cfgList){
			//每日刷新
			if(cfg.getRefreshType() == 1){
				continue;
			}
			//不刷新
			int buyCnt = buyMapOld.getOrDefault(cfg.getId(), 0);
			if(buyCnt <= 0){
				continue;
			}
			buyMapNew.put(cfg.getId(),buyCnt);
		}
		entity.setBuyInfoMap(buyMapNew);
        HawkLog.logPrintln("ArmourImmortActivity-updateShopData-playerId-{}", entity.getPlayerId());
	}
	
	

	
	@Override
	public void syncActivityDataInfo(String playerId) {
		Optional<ArmourImmortEntity> opDataEntity = getPlayerDataEntity(playerId);
		if (!opDataEntity.isPresent()) {
			return;
		}
		ArmourImmortEntity entity = opDataEntity.get();
		Map<Integer, Integer> buyMap = entity.getBuyInfoMap();
		PBArmourImmortInfoResp.Builder builder = PBArmourImmortInfoResp.newBuilder();
		builder.setGame(entity.getGameData().toBuilder());
		builder.setGameCount(entity.getGameCount());
		for(Entry<Integer, Integer> buy : buyMap.entrySet()){
			PBArmourImmortShopItem.Builder bb = PBArmourImmortShopItem.newBuilder();
			bb.setGoodsId(buy.getKey());
			bb.setExhangeTimes(buy.getValue());
			builder.addShopItems(bb);
		}
		PlayerPushHelper.getInstance().pushToPlayer(playerId,
				HawkProtocol.valueOf(HP.code2.ARMOUR_IMMORT_INFO_RESP_VALUE,builder));
	}
	
	
	
	public void gameCheck(String playerId){
		if (!isOpening(playerId)) {
			return;
		}
		Optional<ArmourImmortEntity> opDataEntity = getPlayerDataEntity(playerId);
		if (!opDataEntity.isPresent()) {
			return;
		}
		ArmourImmortEntity entity = opDataEntity.get();
		ArmourImmortGameData game = entity.getGameData();
		game.checkGameOver();
	}
	
	
	/**
	 * 游戏开始
	 * @param playerId
	 * @param cnt
	 */
	public void gameStart(String playerId,int cnt){
		if (!isOpening(playerId)) {
			return;
		}
		Optional<ArmourImmortEntity> opDataEntity = getPlayerDataEntity(playerId);
		if (!opDataEntity.isPresent()) {
			return;
		}
		ArmourImmortEntity entity = opDataEntity.get();
		ArmourImmortKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(ArmourImmortKVCfg.class);
		if(entity.getGameCount() + cnt > cfg.getMaxDrawLimitValue()){
			PlayerPushHelper.getInstance().sendErrorAndBreak(playerId,
					HP.code2.ARMOUR_IMMORT_GAME_START_REQ_VALUE, Status.Error.ARMOUR_IMMORT_388_GAME_COUNT_LESS_VALUE);
			return;
		}
		if(cnt > cfg.getMultipleDrawLimitValue()){
			PlayerPushHelper.getInstance().sendErrorAndBreak(playerId,
					HP.code2.ARMOUR_IMMORT_GAME_START_REQ_VALUE, Status.SysError.PARAMS_INVALID_VALUE);
			return;
		}
		ArmourImmortGameData game = entity.getGameData();
		if(game.gamePlaying()){
			return;
		}
		long curTime = HawkTime.getMillisecond();
		//扣除消耗
		RewardItem.Builder itemCost = RewardHelper.toRewardItem(cfg.getDrawNeedItem());
		long needCnt = itemCost.getItemCount() * cnt;
		itemCost.setItemCount(needCnt);
		List<RewardItem.Builder> costList = new ArrayList<>();
		costList.add(itemCost);
		boolean cost = this.getDataGeter().cost(playerId, costList, Action.ARMOUR_IMMORT_GAME_COST);
		if(!cost){
        	 PlayerPushHelper.getInstance().sendErrorAndBreak(playerId,
                     HP.code2.ARMOUR_IMMORT_GAME_START_REQ_VALUE, Status.Error.ITEM_NOT_ENOUGH_VALUE);
        	 return;
		}
		ArmourImmortGameData gameNew = this.createNewGame(playerId, cnt, cfg.getGameStartBox());
		gameNew.setStartTime(curTime);
		gameNew.setState(1);
		entity.setGameData(gameNew);
		//添加记录
		this.addGameRecord(gameNew.getGameId(), playerId);
		//同步
		this.syncActivityDataInfo(playerId);
		//通用成功
		this.responseSuccess(playerId, HP.code2.ARMOUR_IMMORT_GAME_START_REQ_VALUE);
		HawkLog.logPrintln("ArmourImmortActivity-gameStart-playerId-{},game:{},mulit:{}", entity.getPlayerId(),gameNew.getGameId(),gameNew.getMultiple());
	}
	
	/**
	 * 随机开区
	 * @param playerId
	 * @param pos
	 */
	public void gameOpenRandom(String playerId,int pos){
		if (!isOpening(playerId)) {
			return;
		}
		Optional<ArmourImmortEntity> opDataEntity = getPlayerDataEntity(playerId);
		if (!opDataEntity.isPresent()) {
			return;
		}
		
		ArmourImmortEntity entity = opDataEntity.get();
		ArmourImmortGameData game = entity.getGameData();
		if(!game.gamePlaying()){
			return;
		}
		//已经开启过
		int random = game.getRandomByPos(pos);
		if(random > 0){
			return;
		}
		//开启
		int randomid = game.randomOpen(pos);
		entity.notifyUpdate();
		//游戏结束
		if(game.gameOver()){
			//增加次数
			int gameCount = entity.getGameCount();
			entity.setGameCount(gameCount + game.getMultiple());
			//删除Redis记录
			this.delGameRecord(playerId,game.getGameId());
			//Tlog
			this.logArmourImmortGameEnd(playerId, entity.getTermId(), game.getGameId(), game.getMultiple(), 
					game.getInitBox(), game.getCurBox(), SerializeHelper.mapToString(game.getRandomMap()));
			//抛出事件
			ActivityManager.getInstance().postEvent(new ArmourImmortGameCountEvent(playerId, entity.getGameCount()));
		}
		//返回
		PBArmourImmortGameOpenCellResp.Builder builder = PBArmourImmortGameOpenCellResp.newBuilder();
		builder.setCellId(pos);
		builder.setInfoId(randomid);
		PlayerPushHelper.getInstance().pushToPlayer(playerId,
				HawkProtocol.valueOf(HP.code2.ARMOUR_IMMORT_GAME_OPEN_CELL_RESP_VALUE,builder));
		//同步
		this.syncActivityDataInfo(playerId);
		HawkLog.logPrintln("ArmourImmortActivity-gameOpenRandom-playerId-{},pos:{},rlt:{},game:{}", entity.getPlayerId(),pos,randomid,game.serializeData());
	}
	
	
	
	
	
	
	/**
	 * 创建游戏
	 * @param playerId
	 * @param cnt
	 * @param initBox
	 * @return
	 */
	public ArmourImmortGameData createNewGame(String playerId,int cnt,int initBox){
		String gameId = HawkUUIDGenerator.genUUID()+"_"+playerId;
		ArmourImmortGameData game = new ArmourImmortGameData();
		game.setGameId(gameId);
		game.setPlayerId(playerId);
		game.setMultiple(cnt);
		game.setInitBox(initBox);
		game.setCurBox(initBox);
		return game;
	}


	
	
	
    
    /**
     * 物品兑换
     *
     * @param playerId
     * @param exchangeId
     * @param exchangeCount
     */
    public void itemBuy(String playerId, int buyId, int buyCount) {
    	if(!this.isOpening(playerId)){
    		return;
    	}
    	ArmourImmortShopCfg buyConfig = HawkConfigManager.getInstance().
                getConfigByKey(ArmourImmortShopCfg.class, buyId);

        if (Objects.isNull(buyConfig)) {
            return;
        }
        if(buyConfig.getShopItemType()!=0 && buyConfig.getShopItemType()!=2){
        	//只处理普通兑换   和  金条商品
        	return;
        }
        Optional<ArmourImmortEntity> opDataEntity = getPlayerDataEntity(playerId);
        if (!opDataEntity.isPresent()) {
            return;
        }     
        ArmourImmortEntity entity = opDataEntity.get();
        int bCount = entity.getBuyCount(buyId);
        if (bCount + buyCount > buyConfig.getTimes()) {
            //错误码
            HawkLog.logPrintln("ArmourImmortActivity,itemBuy,fail,countless,playerId: " + "{},exchangeType:{},ecount:{}",
                    playerId, buyId, buyCount);
            return;
        }
        List<RewardItem.Builder> makeCost = RewardHelper.toRewardItemImmutableList(buyConfig.getPayItem());
        if(!makeCost.isEmpty()){
        	boolean cost = this.getDataGeter().cost(playerId, makeCost, buyCount,
                    Action.ARMOUR_IMMORT_SHOP_BUY_COST, true);
            if (!cost) {
                PlayerPushHelper.getInstance().sendErrorAndBreak(playerId, HP.code2.ARMOUR_IMMORT_SHOP_BUY_REQ_VALUE,
                		Status.Error.ITEM_NOT_ENOUGH_VALUE);
                return;
            }
        }
        //增加兑换次数
        entity.addBuyCount(buyId, buyCount);
        //发奖励
        List<RewardItem.Builder> rewardItemList = RewardHelper.toRewardItemImmutableList(buyConfig.getGetItem());
        this.getDataGeter().takeReward(playerId, rewardItemList, buyCount, Action.ARMOUR_IMMORT_SHOP_BUY_GET, true);
        //同步
        this.syncActivityDataInfo(playerId);
        this.logArmourImmortShopBuy(playerId, entity.getTermId(), buyId, buyCount);
        HawkLog.logPrintln("ArmourImmortActivity-itemBuy-sucess,playerId:{},exchangeType:{},ecount:{},aft:{}", playerId, buyId, buyCount,SerializeHelper.mapToString(entity.getBuyInfoMap()));
    }
    
    
    
  /**
   * 直购礼包
   * @param event
   */
    @Subscribe
	public void onGiftBuyEvent(PayGiftBuyEvent event) {
	  	String giftId = event.getGiftId();
	  	int configId = ArmourImmortShopCfg.getGiftId(giftId);
	  	ArmourImmortShopCfg cfg = HawkConfigManager.getInstance().getConfigByKey(ArmourImmortShopCfg.class, configId);
	  	if(Objects.isNull(cfg)){
	  		return;
	  	}
	  	Optional<ArmourImmortEntity> opEntity = getPlayerDataEntity(event.getPlayerId());
	    if (!opEntity.isPresent()) {
	    	return;
	    }
	    ArmourImmortEntity entity = opEntity.get();
	    entity.addBuyCount(configId, 1);
		this.syncActivityDataInfo(event.getPlayerId());
		HawkLog.logPrintln("ArmourImmortActivity-onGiftBuyEvent-playerId-{},giftId:{},aft:{}", entity.getPlayerId(),configId,SerializeHelper.mapToString(entity.getBuyInfoMap()));
  }
    
    public boolean canBuyGift(String playerId,String giftId){
    	if(!this.isOpening(playerId)){
    		return false;
    	}
    	int cfgId = ArmourImmortShopCfg.getGiftId(giftId);
    	ArmourImmortShopCfg buyConfig = HawkConfigManager.getInstance().
                getConfigByKey(ArmourImmortShopCfg.class, cfgId);
        if (Objects.isNull(buyConfig)) {
            return false;
        }
        Optional<ArmourImmortEntity> opDataEntity = getPlayerDataEntity(playerId);
        if (!opDataEntity.isPresent()) {
            return false;
        }
        ArmourImmortEntity entity = opDataEntity.get();
        int bCount = entity.getBuyCount(cfgId);
        if (bCount + 1 > buyConfig.getTimes()) {
            return false;
        }
    	return true;
    }
    
    
    
    public void addGameRecord(String gameId,String playerId){
    	int termId = this.getActivityTermId();
    	if(termId <= 0){
    		return;
    	}
    	String key = String.format(GAME_REDIS_KEY, termId);
    	ActivityLocalRedis.getInstance().hset(key, gameId, playerId);
    }
    
    public void delGameRecord(String playerId,String gameId){
    	int termId = this.getActivityTermId();
    	if(termId <= 0){
    		return;
    	}
    	String key = String.format(GAME_REDIS_KEY, termId);
    	long rlt = ActivityLocalRedis.getInstance().hDel(key, gameId);
    	HawkLog.logPrintln("ArmourImmortActivity-delGameRecord-playerId-{},game:{},rlt:{}", playerId,gameId,rlt);
    }
    
    
    
    public Map<String,String> getAllGameRecord(){
    	int termId = this.getActivityTermId();
    	if(termId <= 0){
    		return null;
    	}
    	String key = String.format(GAME_REDIS_KEY, termId);
    	Map<String,String> records = ActivityLocalRedis.getInstance().hgetAll(key);
    	return records;
    }
    
    
    
    
    /**
     * 游戏结束
     * @param playerId
     * @param termId
     * @param actionType
     * @param armyData
     */
    private void logArmourImmortGameEnd(String playerId, int termId, String roomId, int multipleVal, int initBox, int curBox,String cellInfo){
    	Map<String, Object> param = new HashMap<>();
    	param.put("termId", termId);
        param.put("roomId", roomId);
        param.put("multipleVal", multipleVal);
        param.put("initBox", initBox);
        param.put("curBox", curBox);
        param.put("cellInfo", cellInfo);
        getDataGeter().logActivityCommon(playerId, LogInfoType.armour_immort_game_end, param);
    }
    
    /**
     * 商店购物
     * @param playerId
     * @param termId
     * @param actionType
     * @param armyData
     */
    private void logArmourImmortShopBuy(String playerId, int termId,int buyId,int buyCount){
    	Map<String, Object> param = new HashMap<>();
    	param.put("termId", termId);
        param.put("buyId", buyId);
        param.put("buyCount", buyCount);
        getDataGeter().logActivityCommon(playerId, LogInfoType.armour_immort_shop_buy, param);
    }
    
    
	

    
}
