package com.hawk.activity.type.impl.luxurydress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import org.hawk.config.HawkConfigManager;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkTime;

import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.event.impl.PayGiftBuyEvent;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.exchangeTip.IExchangeTip;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressChangeCfg;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressExchangeCfg;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressKVCfg;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressRewardCfg;
import com.hawk.activity.type.impl.luxurydress.cfg.LuxuryDressShopCfg;
import com.hawk.activity.type.impl.luxurydress.entity.LuxuryDressEntity;
import com.hawk.game.protocol.Activity.LuxuryDressActivityInfo;
import com.hawk.game.protocol.Activity.LuxuryDressDrawResp;
import com.hawk.game.protocol.Activity.LuxuryExchangeInfo;
import com.hawk.game.protocol.Activity.LuxuryShopInfo;
import com.hawk.game.protocol.Const.NoticeCfgId;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.game.protocol.Reward.RewardOrginType;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.MailConst.MailId;
import com.hawk.game.protocol.Status;
import com.hawk.gamelib.GameConst;
import com.hawk.log.Action;
import com.hawk.log.LogConst.LogInfoType;

/***
 * 天奢装扮投放活动
 * 
 * @author lating
 */
public class LuxuryDressActivity extends ActivityBase implements IExchangeTip<LuxuryDressExchangeCfg> {
	
	public LuxuryDressActivity(int activityId, ActivityEntity activityEntity) {
		super(activityId, activityEntity);
	}

	@Override
	public ActivityType getActivityType() {
		return ActivityType.LUXURY_DRESS;
	}
	
	@Override
	public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
		LuxuryDressActivity activity = new LuxuryDressActivity(config.getActivityId(), activityEntity);
		return activity;
	}

	@Override
	protected HawkDBEntity loadFromDB(String playerId, int termId) {
		List<LuxuryDressEntity> queryList = HawkDBManager.getInstance().query("from LuxuryDressEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
		if (queryList != null && queryList.size() > 0) {
			LuxuryDressEntity entity = queryList.get(0);
			return entity;
		}
		return null;
	}

	@Override
	protected HawkDBEntity createDataEntity(String playerId, int termId) {
		LuxuryDressEntity entity = new LuxuryDressEntity(playerId, termId);
		return entity;
	}

	@Override
	public void onOpen() {
		Set<String> onlinePlayers = getDataGeter().getOnlinePlayers();
		for(String playerId : onlinePlayers){
			if (!isOpening(playerId)) {
				continue;
			}
			callBack(playerId, GameConst.MsgId.LUXURY_DRESS_INIT, ()->{
				syncActivityDataInfo(playerId);
			});
		}
	}
	
	/**
	 * 登录事件
	 * @param event
	 * 
	 *  1.商店购买抽奖券 
		2.兑换商店兑换道具
		
		3.购买道具礼包时触发系统消息邮件
		4.收集齐所有普通装扮（永久）会赠送称号装扮（永久）  
		
		5.已拥有永久装扮（无需使用）后再次抽取到重复装扮（包含限时与永久装扮）时自动兑换为兑换券
		
		6.拥有永久天奢装扮使用天奢装扮后可兑换的道具调整为本活动抽奖券  (DressItemUseEffect中已有相关逻辑，只要策划在world_dress.xml表中配上exchangeItem字段就行)
		7.兑换永久天奢装扮（特定装扮配置控制）时会有全服跑马灯公告 
	 *	
	 */
	@Subscribe
	public void onEvent(ContinueLoginEvent event){
		String playerId = event.getPlayerId();
		if (!isOpening(playerId)) {
			return;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		LuxuryDressEntity entity = opEntity.get();
		long now = HawkTime.getMillisecond();
		if (!HawkTime.isSameDay(entity.getDayTime(), now)) {
			entity.setDayTime(now);
			crossDayReset(entity);
		}
		syncActivityInfo(playerId, entity);
	}
	
	/**
	 * 跨天重置
	 * @param entity
	 */
	private void crossDayReset(LuxuryDressEntity entity) {
		List<Integer> removeItems = new ArrayList<>();
		for (Entry<Integer, Integer> entry : entity.getShopItemMap().entrySet()) {
			LuxuryDressShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(LuxuryDressShopCfg.class, entry.getKey());
			if (shopCfg != null && shopCfg.getRefreshType() > 0) {
				removeItems.add(entry.getKey());
			}
		}
		
		if (!removeItems.isEmpty()) {
			removeItems.forEach(e -> entity.getShopItemMap().remove(e));
			entity.notifyUpdate();
		}
	}
	
	/**
	 * 检测获得的奖励中是否有要收集的装扮道具
	 * @param entity
	 * @param rewardItems
	 */
	private void checkCollectItem(LuxuryDressEntity entity, List<RewardItem.Builder> rewardItems){
		Set<Integer> collectNeedItems = LuxuryDressKVCfg.getInstance().getCollectNeedItems();
		for (RewardItem.Builder rewardItem : rewardItems) {
			int rewardItemId = rewardItem.getItemId(); //可能是限时装扮
			int dressItemId = LuxuryDressChangeCfg.getSpecialDressItem(rewardItemId); //rewardItemId对应的永久装扮
			if (!collectNeedItems.contains(dressItemId)) {
				continue;
			}
			int flag = entity.getCollectDressItemFlag(dressItemId);
			//已经收集到此类永久装扮道具了，或此次收集的仍然是限时装扮道具
			if (flag > 0 || (flag == 0 && dressItemId != rewardItemId)) {
				continue;
			}
			entity.addCollectDressItem(dressItemId, dressItemId==rewardItemId ? 1:0); //1表示永久装扮道具，0表示限时装扮道具
			HawkLog.logPrintln("LuxuryDressActivity add collect dress item, playerId: {}, itemId: {}, dressItemId: {}, flag: {}", entity.getPlayerId(), rewardItemId, dressItemId, flag);
			//集齐所有普通装扮赠送称号装扮 （flag<0表示首次）
			if (entity.getCollectDressItemMap().size() == collectNeedItems.size() && flag < 0) {
				HawkLog.logPrintln("LuxuryDressActivity collect all dress item, playerId: {}", entity.getPlayerId());
				List<RewardItem.Builder> extraRewardItems = RewardHelper.toRewardItemImmutableList(LuxuryDressKVCfg.getInstance().getCollectionReward());
				this.getDataGeter().takeReward(entity.getPlayerId(), extraRewardItems, 1, Action.LUXURY_DRESS_COLLECT_ALL, true, RewardOrginType.ACTIVITY_REWARD);
			} 
		}
	}
	
	/**
	 * 检测要获得的奖励中是否存在需要自动兑换的道具
	 * @param entity
	 * @param rewardItems
	 * @param source 来源：0抽奖，1兑换
	 */
	private boolean checkReward(LuxuryDressEntity entity, List<RewardItem.Builder> rewardItems, int source) {
		List<String> exchangeItems = new ArrayList<>();
		List<Integer> firstCollectList = new ArrayList<>();
		Iterator<RewardItem.Builder> iterator = rewardItems.iterator();
		Set<Integer> collectNeedItems = LuxuryDressKVCfg.getInstance().getCollectNeedItems();
		while (iterator.hasNext()) {
			RewardItem.Builder rewardItem = iterator.next();
			int rewardItemId = rewardItem.getItemId(); //可能是限时装扮
			int dressItemId = LuxuryDressChangeCfg.getSpecialDressItem(rewardItemId);
			if (!collectNeedItems.contains(dressItemId)) {
				continue;
			}
			int flag = entity.getCollectDressItemFlag(dressItemId);
			//已经拥有了，再抽到就要转换
			if (flag > 0) {
				changeReward(entity.getPlayerId(), iterator, rewardItem, dressItemId, exchangeItems, source);
				continue;
			}
			//本次批量抽奖的过程中某次已经抽中了，那后续就要转换
			if (firstCollectList.contains(dressItemId)) {
				changeReward(entity.getPlayerId(), iterator, rewardItem, dressItemId, exchangeItems, source);
				continue;
			}
			//抽中了永久装扮道具，先记下来
			if (dressItemId == rewardItemId) {
				HawkLog.logPrintln("LuxuryDressActivity checkReward break, playerId: {}, dressItemId: {}, rewardItemId: {}", entity.getPlayerId(), dressItemId, rewardItemId);
				firstCollectList.add(dressItemId);
			}
		}
		
		if (!exchangeItems.isEmpty()) {
			exchangeItems.forEach(e -> rewardItems.addAll(RewardHelper.toRewardItemImmutableList(e)));
			return true;
		}
		return false;
	}
	
	/**
	 * 转换奖励
	 * @param playerId
	 * @param iterator
	 * @param rewardItem
	 * @param dressItemId
	 * @param exchangeItems
	 * @param source
	 */
	private void changeReward(String playerId, Iterator<RewardItem.Builder> iterator, RewardItem.Builder rewardItem, int dressItemId, List<String> exchangeItems, int source) {
		LuxuryDressChangeCfg changeCfg = HawkConfigManager.getInstance().getConfigByKey(LuxuryDressChangeCfg.class, dressItemId);
		if (changeCfg == null) {
			HawkLog.logPrintln("checkReward change break, playerId: {}, rewardItemId: {}, dressItemId: {}", playerId, rewardItem.getItemId(), dressItemId);
			return;
		}
		int changeId = changeCfg.getDressCfgId(rewardItem.getItemId());
		String exchangeItem = this.getDataGeter().getDressChangeItem(changeId, changeCfg.getType());
		if (HawkOSOperator.isEmptyString(exchangeItem)) {
			HawkLog.logPrintln("checkReward change break exchangeItem null, playerId: {}, rewardItemId: {}, changeId: {}", playerId, rewardItem.getItemId(), changeId);
			return;
		}
		
		iterator.remove();
		for (int i=0; i<rewardItem.getItemCount(); i++) {
			exchangeItems.add(exchangeItem);
		}
		
		String fromItem = rewardItem.getItemType() + "_" + rewardItem.getItemId() + "_" + rewardItem.getItemCount();
		Map<String, Object> param = new HashMap<>();
		param.put("fromItem", fromItem);    //自动兑换前的物品信息
		param.put("toItem", exchangeItem);  //兑换成的物品信息
		param.put("source", source);        //来源：0抽奖，1兑换
		getDataGeter().logActivityCommon(playerId, LogInfoType.luxury_dress_change_reward, param);
		
		HawkLog.logPrintln("LuxuryDressActivity checkReward, playerId: {}, rewardItemId: {}, changeItem: {}", playerId, rewardItem.getItemId(), exchangeItem);
	}
	
	/**
	 * 抽奖
	 * @param playerId
	 * @param times
	 * @return
	 */
	public int onDraw(String playerId, int times) {
		if (!isOpening(playerId)) {
			return Status.Error.ACTIVITY_NOT_OPEN_VALUE;
		}
		if (times <= 0 || times > LuxuryDressKVCfg.getInstance().getDrawoncelimit()) {
			HawkLog.errPrintln("LuxuryDressActivity draw param error, playerId: {}, times: {}", playerId, times);
			return Status.SysError.PARAMS_INVALID_VALUE;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		LuxuryDressEntity entity = opEntity.get();
		if (entity.getDrawTimes() + times > LuxuryDressKVCfg.getInstance().getDrawLimit()) {
			HawkLog.errPrintln("LuxuryDressActivity draw limit error, playerId: {}, times: {}, already drawTimes: {}", playerId, times, entity.getDrawTimes());
			return Status.Error.LUXURY_DRESS_DRAW_LIMIT_VALUE; //超出上限了
		}
		
		List<RewardItem.Builder> consumeItems = RewardHelper.toRewardItemImmutableList(LuxuryDressKVCfg.getInstance().getDrawItem());
		boolean flag = this.getDataGeter().cost(playerId, consumeItems, times, Action.LUXURY_DRESS_DRAW, false);
		if (!flag) {
			return Status.Error.ITEM_NOT_ENOUGH_VALUE;
		}
		
		List<RewardItem.Builder> rewardItems = new ArrayList<>();
		for (int i= 1; i<=times; i++) {
			String rewardStr = LuxuryDressRewardCfg.getRewardStr();
			HawkLog.debugPrintln("luxury dress activity391 draw, playerId: {}, times: {}, random reward: {}", playerId, i, rewardStr);
			rewardItems.addAll(RewardHelper.toRewardItemImmutableList(rewardStr));
		}
		
		LuxuryDressDrawResp.Builder resp = LuxuryDressDrawResp.newBuilder();
		rewardItems.forEach(e -> resp.addBeforeChangeAwards(e));
		
		boolean changed = checkReward(entity, rewardItems, 0);
		entity.setDrawTimes(entity.getDrawTimes() + times);
		this.getDataGeter().takeReward(playerId, rewardItems, 1, Action.LUXURY_DRESS_DRAW, false);
		checkCollectItem(entity, rewardItems);
		
		resp.setChange(changed ? 1 : 0);
		rewardItems.forEach(e -> resp.addAwards(e));
		pushToPlayer(playerId, HP.code2.LUXURY_DRESS_DRAW_S_VALUE, resp);
		
		syncActivityInfo(playerId, entity);
		HawkLog.logPrintln("LuxuryDressActivity draw succ, playerId: {}, times: {}, totalTimes: {}", playerId, times, entity.getDrawTimes());
		return 0;
	}
	
	/**
	 *  商店兑换
	 * @param playerId
	 * @param shopId
	 * @param count
	 * @return
	 */
	public int onShopExchange(String playerId, int shopId, int count) {
		if (!isOpening(playerId)) {
			return Status.Error.ACTIVITY_NOT_OPEN_VALUE;
		}
		if (count <= 0) {
			HawkLog.errPrintln("LuxuryDressActivity shop exchange param error, playerId: {}, count: {}", playerId, count);
			return Status.SysError.PARAMS_INVALID_VALUE;
		}
		LuxuryDressExchangeCfg exchangeCfg = HawkConfigManager.getInstance().getConfigByKey(LuxuryDressExchangeCfg.class, shopId);
		if (exchangeCfg == null) {
			HawkLog.errPrintln("LuxuryDressActivity shop exchange config error, playerId: {}, config id: {}", playerId, shopId);
			return Status.SysError.CONFIG_ERROR_VALUE;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		LuxuryDressEntity entity = opEntity.get();
		
		int boughtCount = entity.getExchangeCount(shopId);
		int newCount = boughtCount + count;
		if (newCount > exchangeCfg.getTimes()) {
			HawkLog.errPrintln("LuxuryDressActivity shop exchange limit error, playerId: {}, shopId: {}, oldCount: {}, newCount: {}, limit: {}", 
					playerId, shopId, boughtCount, newCount, exchangeCfg.getTimes());
			return Status.Error.LUXURY_DRESS_EXCHANGE_LIMIT_VALUE;
		}
		
		List<RewardItem.Builder> consumeItems = RewardHelper.toRewardItemImmutableList(exchangeCfg.getNeedItem());
		boolean flag = this.getDataGeter().cost(playerId, consumeItems, count, Action.LUXURY_DRESS_EXCHANGE, false);
		if (!flag) {
			return Status.Error.ITEM_NOT_ENOUGH_VALUE;
		}
		
		List<RewardItem.Builder> rewardItems = new ArrayList<>();
		rewardItems.addAll(RewardHelper.toRewardItemImmutableList(exchangeCfg.getGainItem()));
		checkReward(entity, rewardItems, 1);
		this.getDataGeter().takeReward(playerId, rewardItems, count, Action.LUXURY_DRESS_EXCHANGE, true, RewardOrginType.ACTIVITY_REWARD);
		entity.exchangeAdd(shopId, count);
		checkCollectItem(entity, rewardItems);
		
		//兑换永久天奢装扮（特定装扮配置控制）时会有全服跑马灯公告
		if (exchangeCfg.getGainItem().indexOf(LuxuryDressKVCfg.getInstance().getBestreward()) >= 0) {
			String playerName = getDataGeter().getPlayerName(playerId);
			sendBroadcast(NoticeCfgId.LUXURY_DRESS_BEST_REWARD, null, playerName, LuxuryDressKVCfg.getInstance().getBestreward());
		}
		
		syncActivityInfo(playerId, entity);
		
		Map<String, Object> param = new HashMap<>();
        param.put("shopId", shopId);   //商品id
        param.put("count", count);     //兑换数量
        getDataGeter().logActivityCommon(playerId, LogInfoType.luxury_dress_exchange, param);
        
		HawkLog.logPrintln("LuxuryDressActivity shop exchange succ, playerId: {}, shopId: {}, count: {}, totalCount: {}", playerId, shopId, count, entity.getExchangeCount(shopId));
		return Status.SysError.SUCCESS_OK_VALUE;
	}
	
	/**
	 * 直购判断
	 * @param playerId
	 * @param goodsId
	 * @return
	 */
	public int buyItemCheck(String playerId, String goodsId) {
		LuxuryDressShopCfg shopCfg = LuxuryDressShopCfg.getConfig(goodsId);
		if (shopCfg == null) {
			return Status.Error.LUXURY_DRESS_PAYGIFT_EMPTY_VALUE;
		}
		if (!isOpening(playerId)) {
			return Status.Error.ACTIVITY_NOT_OPEN_VALUE;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		
		LuxuryDressEntity entity = opEntity.get();
		int boughtCount = entity.getShopBuyCount(shopCfg.getId());
		if (boughtCount + 1 > shopCfg.getTimes()) {
			return Status.Error.LUXURY_DRESS_BUY_LIMIT_VALUE;
		}

		return 0;
	}
	
	/***
	 * 购买事件
	 * 
	 * @param event
	 */
	@Subscribe
	public void onEvent(PayGiftBuyEvent event) {
		String playerId = event.getPlayerId();
		String goodsId = event.getGiftId();
		LuxuryDressShopCfg shopCfg = LuxuryDressShopCfg.getConfig(goodsId);
		if (shopCfg == null) {
			HawkLog.errPrintln("LuxuryDressActivity purchase callback config error, playerId: {}, goodsId: {}", playerId, goodsId);
			return;
		}
		if (!isOpening(playerId)) {
			HawkLog.errPrintln("LuxuryDressActivity purchase callback close error, playerId: {}, goodsId: {}", playerId, goodsId);
			return;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			HawkLog.errPrintln("LuxuryDressActivity purchase callback data error, playerId: {}, goodsId: {}", playerId, goodsId);
			return;
		}
		LuxuryDressEntity entity = opEntity.get();
		shopBuyItem(playerId, entity, shopCfg, 1);
		syncActivityInfo(playerId, entity);
	}
	
	/**
	 * 商店购买
	 * @param playerId
	 */
	public int onShopBuy(String playerId, int shopId, int count) {
		if (count <= 0) {
			HawkLog.errPrintln("LuxuryDressActivity shop buy param error, playerId: {}, count: {}", playerId, count);
			return Status.SysError.PARAMS_INVALID_VALUE;
		}
		if (!isOpening(playerId)) {
			return Status.Error.ACTIVITY_NOT_OPEN_VALUE;
		}
		
		LuxuryDressShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(LuxuryDressShopCfg.class, shopId);
		if (shopCfg == null) {
			HawkLog.errPrintln("LuxuryDressActivity shop buy config error, playerId: {}, shopId: {}", playerId, shopId);
			return Status.SysError.CONFIG_ERROR_VALUE;
		}
		if (shopCfg.getShopItemType() == 0) {
			return recieveDailyReward(playerId);
		}
		
		//需要通过直购付费的形式购买
		if (shopCfg.getShopItemType() == 1) {
			HawkLog.errPrintln("LuxuryDressActivity shop buy type error, playerId: {}, shopId: {}, shopItemType: {}", playerId, shopId, shopCfg.getShopItemType());
			return Status.Error.LUXURY_DRESS_SHOP_BUY_ERROR_VALUE;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		LuxuryDressEntity entity = opEntity.get();
		int boughtCount = entity.getShopBuyCount(shopId);
		int newCount = boughtCount + count;
		if (newCount > shopCfg.getTimes()) {
			HawkLog.errPrintln("LuxuryDressActivity shop buy limit error, playerId: {}, shopId: {}, oldCount: {}, newCount: {}", playerId, shopId, boughtCount, newCount);
			return Status.Error.LUXURY_DRESS_BUY_LIMIT_VALUE;
		}
		
		List<RewardItem.Builder> consumeItems = RewardHelper.toRewardItemImmutableList(shopCfg.getPayItem());
		boolean flag = this.getDataGeter().cost(playerId, consumeItems, count, Action.LUXURY_DRESS_SHOP_BUY, false);
		if (!flag) {
			HawkLog.errPrintln("LuxuryDressActivity shop buy consume error, playerId: {}, shopId: {}", playerId, shopId);
			return Status.Error.ITEM_NOT_ENOUGH_VALUE;
		}
		
		shopBuyItem(playerId, entity, shopCfg, count);
		syncActivityInfo(playerId, entity);
		return Status.SysError.SUCCESS_OK_VALUE;
	}
	
	/**
	 * 商店够买
	 * @param playerId
	 * @param entity
	 * @param cfg
	 * @param count
	 */
	private void shopBuyItem(String playerId, LuxuryDressEntity entity, LuxuryDressShopCfg shopCfg, int count) {
		int shopId = shopCfg.getId();
		List<RewardItem.Builder> rewardItems = RewardHelper.toRewardItemImmutableList(shopCfg.getGetItem());
		this.getDataGeter().takeReward(playerId, rewardItems, count, Action.LUXURY_DRESS_SHOP_BUY, true, RewardOrginType.ACTIVITY_REWARD);
		entity.shopBuyAdd(shopId, count);
		
		//收据邮件 TODO
		sendMailToPlayer(playerId, MailId.LUXURY_DRESS_PURCHASE, null, null, null, rewardItems, true);
		
		Map<String, Object> param = new HashMap<>();
        param.put("shopId", shopId);   //商品id
        param.put("buyCount", count);  //购买数量
        getDataGeter().logActivityCommon(playerId, LogInfoType.luxury_dress_shop_buy, param);
         
		HawkLog.logPrintln("LuxuryDressActivity shop buy success, playerId: {}, shopId: {}, count: {}, total count: {}", playerId, shopId, count, entity.getShopBuyCount(shopId));
	}


	/**
	 * 领取免费奖励 
	 * @return
	 */
	public int recieveDailyReward(String playerId) {
		if (!isOpening(playerId)) {
			return Status.Error.ACTIVITY_NOT_OPEN_VALUE;
		}
		
		String freeAward = LuxuryDressShopCfg.getFreeAward();
		if (HawkOSOperator.isEmptyString(freeAward)) {
			HawkLog.errPrintln("LuxuryDressActivity recieveDailyReward error, freeAward empty, playerId: {}", playerId);
			return Status.SysError.CONFIG_ERROR_VALUE;
		}
		
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE;
		}
		LuxuryDressEntity entity = opEntity.get();
		long now = HawkTime.getMillisecond();
		if (HawkTime.isSameDay(entity.getDailyRecieveTime(), now)) {
			HawkLog.errPrintln("LuxuryDressActivity recieveDailyReward error, recieved finish today, playerId: {}", playerId);
			return Status.Error.LUXURY_DRESS_FREE_RECIEVED_VALUE;
		}
		
		entity.setDailyRecieveTime(now);
		List<RewardItem.Builder> freeAwardItem = RewardHelper.toRewardItemImmutableList(freeAward);
        this.getDataGeter().takeReward(playerId, freeAwardItem, 1, Action.LUXURY_DRESS_FREE_AWARD, true, RewardOrginType.ACTIVITY_REWARD);
        HawkLog.logPrintln("LuxuryDressActivity recieve free award, playerId: {}", playerId);
        
        syncActivityInfo(playerId, entity); 
		return 0;
	}
	
	/**
	 * 同步活动数据
	 * @param playerId
	 */
	public void syncActivityDataInfo(String playerId){
		if (!isOpening(playerId)) {
			return;
		}
		Optional<LuxuryDressEntity> opEntity = getPlayerDataEntity(playerId);
		if (!opEntity.isPresent()) {
			return;
		}
		
		syncActivityInfo(playerId, opEntity.get());
	}

	/**
	 * 同步活动信息
	 * @param playerId
	 */
	private void syncActivityInfo(String playerId, LuxuryDressEntity entity){
		LuxuryDressActivityInfo.Builder activityInfo = LuxuryDressActivityInfo.newBuilder();
		activityInfo.setDrawTimes(entity.getDrawTimes());
		for (Entry<Integer, Integer> entry : entity.getCollectDressItemMap().entrySet()) {
			if (entry.getValue() > 0) {
				activityInfo.addCollectedDressItem(entry.getKey());
			} else {
				activityInfo.addCollectedTimeLimitItem(entry.getKey());
			}
		}
		for (Entry<Integer, Integer> entry : entity.getShopItemMap().entrySet()) {
			LuxuryShopInfo.Builder builder = LuxuryShopInfo.newBuilder();
			builder.setShopId(entry.getKey());
			builder.setCount(entry.getValue());
			activityInfo.addShopInfo(builder);
		}
		for (Entry<Integer, Integer> entry : entity.getExchangeItemMap().entrySet()) {
			LuxuryExchangeInfo.Builder builder = LuxuryExchangeInfo.newBuilder();
			builder.setExchangeId(entry.getKey());
			builder.setCount(entry.getValue());
			activityInfo.addExchangeInfo(builder);
		}
		activityInfo.addAllTips(getTips(LuxuryDressExchangeCfg.class, entity.getTipSet()));
		activityInfo.setRecieveToday(HawkTime.isSameDay(entity.getDailyRecieveTime(), HawkTime.getMillisecond()) ? 1 : 0);
		pushToPlayer(playerId, HP.code2.LUXURY_DRESS_INFO_S_VALUE, activityInfo);
	}
	
	@Override
	public void onPlayerMigrate(String playerId) {
	}

	@Override
	public void onImmigrateInPlayer(String playerId) {
	}

}
