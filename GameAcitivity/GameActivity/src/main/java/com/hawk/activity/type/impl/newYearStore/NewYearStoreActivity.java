package com.hawk.activity.type.impl.newYearStore;

import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.newYearStore.cfg.NewYearStoreDiscountCfg;
import com.hawk.activity.type.impl.newYearStore.cfg.NewYearStoreKVCfg;
import com.hawk.activity.type.impl.newYearStore.cfg.NewYearStoreShopCfg;
import com.hawk.activity.type.impl.newYearStore.entity.NewYearStoreEntity;
import com.hawk.game.protocol.ActityFindStoreHouse.NewYearStoreCartInfo;
import com.hawk.game.protocol.ActityFindStoreHouse.NewYearStorePageInfo;
import com.hawk.game.protocol.*;
import com.hawk.gamelib.GameConst;
import com.hawk.log.Action;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkRand;
import org.hawk.os.HawkTime;
import org.hawk.result.Result;

import java.util.*;

/**
 * 新春扫货活动
 * @author zhy
 */
public class NewYearStoreActivity extends ActivityBase {

    public NewYearStoreActivity(int activityId, ActivityEntity activityEntity) {
        super(activityId, activityEntity);
    }

    @Override
    public ActivityType getActivityType() {
        return ActivityType.NEW_YEAR_STORE;
    }

    @Override
    public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
        return new NewYearStoreActivity(config.getActivityId(), activityEntity);
    }

    @Override
    protected HawkDBEntity loadFromDB(String playerId, int termId) {
        List<NewYearStoreEntity> queryList = HawkDBManager.getInstance()
                .query("from NewYearStoreEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
        if (queryList != null && !queryList.isEmpty()) {
            return queryList.get(0);
        }
        return null;
    }

    @Override
    protected HawkDBEntity createDataEntity(String playerId, int termId) {
        return new NewYearStoreEntity(playerId, termId);
    }

    @Override
    public void onOpen() {
        Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
        for (String playerId : onlinePlayerIds) {
            callBack(playerId, GameConst.MsgId.NEW_YEAR_STORE_INIT, () -> {
                Optional<NewYearStoreEntity> optional = this.getPlayerDataEntity(playerId);
                if (!optional.isPresent()) {
                    return;
                }
                NewYearStoreEntity entity = optional.get();
                initShopItems(entity);
            });
        }
    }

    @Override
    public void onPlayerLogin(String playerId) {

    }

    @Subscribe
    public void onContinueLogin(ContinueLoginEvent event) {
        if (!isOpening(event.getPlayerId())) {
            return;
        }
        if (!event.isCrossDay()) {
            return;
        }
        String playerId = event.getPlayerId();
        Optional<NewYearStoreEntity> entityOptional = getPlayerDataEntity(playerId);
        if (!entityOptional.isPresent()) {
            return;
        }
        NewYearStoreEntity entity = entityOptional.get();
        entity.getShoppingCartMap().clear();
        initShopItems(entity);
    }

    @Override
    public void syncActivityDataInfo(String playerId) {
        if (!isOpening(playerId)) {
            return;
        }
        Optional<NewYearStoreEntity> entityOptional = getPlayerDataEntity(playerId);
        if (!entityOptional.isPresent()) {
            return;
        }
        NewYearStoreEntity entity = entityOptional.get();
        NewYearStorePageInfo.Builder builder = NewYearStorePageInfo.newBuilder();

        // Add shop items
        ConfigIterator<NewYearStoreShopCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(NewYearStoreShopCfg.class);
        while (iterator.hasNext()) {
            NewYearStoreShopCfg shopCfg = iterator.next();
            if (shopCfg.getRefreshType() == 0 || entity.getPurchaseHistoryMap().containsKey(shopCfg.getId())) {
                NewYearStoreCartInfo.Builder itemInfoBuilder = NewYearStoreCartInfo.newBuilder();
                itemInfoBuilder.setShopId(shopCfg.getId());
                itemInfoBuilder.setItemCount(entity.getPurchaseHistoryMap().getOrDefault(shopCfg.getId(), 0));
                builder.addShopItem(itemInfoBuilder);
            }
        }

        // Add cart items
        entity.getShoppingCartMap().forEach((shopId, count) -> {
            builder.addCartItem(NewYearStoreCartInfo.newBuilder().setShopId(shopId).setItemCount(count));
        });
        PlayerPushHelper.getInstance().pushToPlayer(playerId, HawkProtocol.valueOf(HP.code2.NEW_YEAR_STORE_INFO_S, builder));
    }

    private void initShopItems(NewYearStoreEntity entity) {
        NewYearStoreKVCfg kvCfg = NewYearStoreKVCfg.getInstance();
        int randomItemsValue = kvCfg.getRandomItemsValue();

        List<NewYearStoreShopCfg> weightedItems = new ArrayList<>();
        ConfigIterator<NewYearStoreShopCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(NewYearStoreShopCfg.class);
        while (iterator.hasNext()) {
            NewYearStoreShopCfg cfg = iterator.next();
            if (cfg.getRefreshType() == 1 && cfg.getWeight() > 0) {
                weightedItems.add(cfg);
            }
        }

        // Clear previous daily items
//        entity.getPurchaseHistoryMap().entrySet().removeIf(entry -> {
//            NewYearStoreShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(NewYearStoreShopCfg.class, entry.getKey());
//            return shopCfg != null && shopCfg.getRefreshType() == 1;
//        });
        entity.getPurchaseHistoryMap().clear();
        for (int i = 0; i < randomItemsValue && !weightedItems.isEmpty(); i++) {
            NewYearStoreShopCfg selected = HawkRand.randomWeightObject(weightedItems);
            if (selected != null) {
                entity.getPurchaseHistoryMap().put(selected.getId(), 0);
                weightedItems.remove(selected);
            }
        }
        entity.notifyUpdate();
        syncActivityDataInfo(entity.getPlayerId());
    }

    public Result<?> handleAddToCart(String playerId, List<NewYearStoreCartInfo> cartInfos) {
        if (cartInfos == null || cartInfos.isEmpty()) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        if (!isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        Optional<NewYearStoreEntity> entityOptional = getPlayerDataEntity(playerId);
        if (!entityOptional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        NewYearStoreEntity entity = entityOptional.get();
        for (NewYearStoreCartInfo cartInfo : cartInfos) {
            int shopId = cartInfo.getShopId();
            int itemCount = cartInfo.getItemCount();
            NewYearStoreShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(NewYearStoreShopCfg.class, shopId);
            if (shopCfg == null) {
                continue;
            }
            if (shopCfg.getRefreshType() == 1) {
                if (!entity.getPurchaseHistoryMap().containsKey(shopId)) {
                    return Result.fail(Status.SysError.PARAMS_INVALID_VALUE);
                }
            }
            int currentCount = entity.getShoppingCartMap().getOrDefault(shopId, 0);
            int purchaseCount = entity.getPurchaseHistoryMap().getOrDefault(shopId, 0);
            if (currentCount + itemCount + purchaseCount <= shopCfg.getTimes()) {
                entity.getShoppingCartMap().put(shopId, currentCount + itemCount);
            }
        }
        entity.notifyUpdate();
        syncActivityDataInfo(playerId);
        return Result.success();
    }

    public Result<?> handleRemoveFromCart(String playerId, List<NewYearStoreCartInfo> cartInfos) {
        if (cartInfos == null || cartInfos.isEmpty()) {
            return Result.fail(Status.SysError.PARAMS_INVALID_VALUE);
        }
        if (!isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        Optional<NewYearStoreEntity> entityOptional = getPlayerDataEntity(playerId);
        if (!entityOptional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        NewYearStoreEntity entity = entityOptional.get();
        for (NewYearStoreCartInfo cartInfo : cartInfos) {
            NewYearStoreShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(NewYearStoreShopCfg.class, cartInfo.getShopId());
            if (shopCfg == null) {
                continue;
            }
            int currentCount = entity.getShoppingCartMap().getOrDefault(cartInfo.getShopId(), 0);
            if (currentCount >= cartInfo.getItemCount()) {
                entity.getShoppingCartMap().put(cartInfo.getShopId(), currentCount - cartInfo.getItemCount());
            }
        }
        entity.notifyUpdate();
        syncActivityDataInfo(playerId);
        return Result.success();
    }

    public Result<?> handleCheckout(String playerId) {
        if (!isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        Optional<NewYearStoreEntity> entityOptional = getPlayerDataEntity(playerId);
        if (!entityOptional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        NewYearStoreKVCfg storeKVCfg = HawkConfigManager.getInstance().getKVInstance(NewYearStoreKVCfg.class);
        if (!storeKVCfg.checkBuyTimeRange(HawkTime.getMillisecond())) {
            return Result.fail(Status.NewYearStoreError.NEW_YEAR_NOT_BUY_TIME_VALUE);
        }
        NewYearStoreEntity entity = entityOptional.get();
        Map<Integer, Integer> cart = entity.getShoppingCartMap();

        if (cart.isEmpty()) {
            return Result.fail(Status.NewYearStoreError.NEW_YEAR_CART_EMPTY_VALUE);
        }
        long totalCost = 0;
        List<Reward.RewardItem.Builder> itemsToGive = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : cart.entrySet()) {
            NewYearStoreShopCfg shopCfg = HawkConfigManager.getInstance().getConfigByKey(NewYearStoreShopCfg.class, entry.getKey());
            if (shopCfg != null) {
                totalCost += shopCfg.getPayItemList().getItemCount() * entry.getValue();
                for (Reward.RewardItem.Builder builder : shopCfg.getGetItemList()) {
                    Reward.RewardItem.Builder rewardItem = Reward.RewardItem.newBuilder();
                    rewardItem.setItemId(builder.getItemId());
                    rewardItem.setItemCount(builder.getItemCount() * entry.getValue());
                    rewardItem.setItemType(builder.getItemType());
                    itemsToGive.add(rewardItem);
                }
            }
        }
        long discount = calculateDiscount(totalCost);
        long finalCost = totalCost - discount;
        List<Reward.RewardItem.Builder> finalCostItem = new ArrayList<>();
        Reward.RewardItem.Builder reward = RewardHelper.toRewardItem(Const.ItemType.PLAYER_ATTR_VALUE * GameConst.ITEM_TYPE_BASE, Const.PlayerAttr.DIAMOND_VALUE, finalCost);
        finalCostItem.add(reward);
        boolean flag = this.getDataGeter().cost(playerId, finalCostItem, Action.NEW_YEAR_STORE_BUY);
        if (!flag) {
            return Result.fail(Status.Error.ITEM_NOT_ENOUGH_VALUE);
        }
        this.getDataGeter().takeReward(playerId, itemsToGive, Action.NEW_YEAR_STORE_BUY, true);
        for (Map.Entry<Integer, Integer> entry : cart.entrySet()) {
            entity.getPurchaseHistoryMap().put(entry.getKey(), entity.getPurchaseHistoryMap().getOrDefault(entry.getKey(), 0) + entry.getValue());
        }
        cart.clear();
        entity.notifyUpdate();
        syncActivityDataInfo(playerId);
        Object[] mailContent = new Object[2];
        mailContent[0] = finalCost;
        mailContent[1] = discount;
        sendMailToPlayer(playerId, MailConst.MailId.NEW_YEAR_STORE_PURCHASE, null, null, mailContent, itemsToGive, true);
        HawkLog.logPrintln("NewYearStoreActivity checkout playerId:{},totalCost:{},discount:{},finalCost:{}", playerId, totalCost, discount, finalCost);
        return Result.success();
    }

    private long calculateDiscount(long totalCost) {
        long totalDiscount = 0;
        ConfigIterator<NewYearStoreDiscountCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(NewYearStoreDiscountCfg.class);
        NewYearStoreDiscountCfg maxGearCfg = null;
        List<NewYearStoreDiscountCfg> discountCfgs = new ArrayList<>();
        while (iterator.hasNext()) {
            NewYearStoreDiscountCfg cfg = iterator.next();
            discountCfgs.add(cfg);
            if (cfg.getMaxGear() > 0) {
                maxGearCfg = cfg;
            }
        }

        discountCfgs.sort(Comparator.comparingLong(NewYearStoreDiscountCfg::getDiscountTriggerValue).reversed());

        if (maxGearCfg != null) {
            long maxGearTrigger = maxGearCfg.getDiscountTriggerValue();
            long maxGearReduce = maxGearCfg.getDiscountReduceValue();
            long times = totalCost / maxGearTrigger;
            totalDiscount += times * maxGearReduce;
            totalCost %= maxGearTrigger;
        }

        for (NewYearStoreDiscountCfg cfg : discountCfgs) {
            long trigger = cfg.getDiscountTriggerValue();
            if (totalCost >= trigger) {
                totalDiscount += cfg.getDiscountReduceValue();
                break;
            }
        }
        return totalDiscount;
    }
}