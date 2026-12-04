package com.hawk.activity.type.impl.soldierExchange389;

import com.google.common.eventbus.Subscribe;
import com.google.protobuf.InvalidProtocolBufferException;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.AchieveItemCreateEvent;
import com.hawk.activity.event.impl.BuildingLevelUpEvent;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.event.impl.VipLevelupEvent;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.redis.ActivityGlobalRedis;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.soldierExchange389.cfg.SoldierExchange389AchieveCfg;
import com.hawk.activity.type.impl.soldierExchange389.cfg.SoldierExchange389KVCfg;
import com.hawk.activity.type.impl.soldierExchange389.entity.SoldierExchange389ActivityEntity;
import com.hawk.game.protocol.Const;
import com.hawk.game.protocol.Const.SoldierType;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.SoldierExchange.PBSEActivitySync;
import com.hawk.game.protocol.SoldierExchange.PBSEResp;
import com.hawk.game.protocol.SoldierExchange.PBSEShopBuyCnt;
import com.hawk.gamelib.GameConst;
import com.hawk.log.Action;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;

public class SoldierExchange389Activity extends ActivityBase implements AchieveProvider {


    public SoldierExchange389Activity(int activityId, ActivityEntity activityEntity) {
        super(activityId, activityEntity);
    }

    @Override
    public ActivityType getActivityType() {
        return ActivityType.SOLDIER_EXCHANGE_389;
    }

    @Override
    public int providerActivityId() {
        return this.getActivityType().intValue();
    }

    @Subscribe
    public void onEvent(BuildingLevelUpEvent event) {
        // 非主堡不处理
        if (event.getBuildType() != Const.BuildingType.CONSTRUCTION_FACTORY_VALUE) {
            return;
        }
        String playerId = event.getPlayerId();
        // 活动开启,记录开启初始化的大本等级, 如果首次,则同步活动消息
        if (!isOpening(playerId)) {
            return;
        }
        this.syncActivityStateInfo(playerId);
        this.syncActivityDataInfo(playerId);
    }

    @Subscribe
    public void onEvent(VipLevelupEvent event) {
        String playerId = event.getPlayerId();
        // 活动开启,记录开启初始化的大本等级, 如果首次,则同步活动消息
        if (!isOpening(playerId)) {
            return;
        }
        this.syncActivityStateInfo(playerId);
        this.syncActivityDataInfo(playerId);
    }

    @Override
    public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
        SoldierExchange389Activity activity = new SoldierExchange389Activity(config.getActivityId(), activityEntity);
        AchieveContext.registeProvider(activity);
        return activity;
    }

    @Override
    public void syncActivityDataInfo(String playerId) {
        Optional<SoldierExchange389ActivityEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        SoldierExchange389ActivityEntity entity = opEntity.get();

        PBSEActivitySync.Builder builder = PBSEActivitySync.newBuilder();
        builder.setExchangeTimes(entity.getHistorList().size());
        builder.addAllHistroyId(entity.getHistorList());
        if (entity.getExchangeType() != 0) {
            builder.setLastExchangeType(SoldierType.valueOf(entity.getExchangeType()));
        }
        for (Entry<Integer, Integer> ent : entity.getShopItems().entrySet()) {
            builder.addShopBuycnt(PBSEShopBuyCnt.newBuilder().setShopId(ent.getKey()).setBuyCnt(ent.getValue()));
        }

        for (String hisId : entity.getHistorList()) {
            byte[] bytes = ActivityGlobalRedis.getInstance().getRedisSession().getBytes(hisId.getBytes());
            PBSEResp.Builder his = PBSEResp.newBuilder();
            try {
                his.mergeFrom(bytes);
                builder.addHistroyDetail(his);
            } catch (InvalidProtocolBufferException e) {
                HawkException.catchException(e);
            }
        }
        builder.setCd(entity.getCoolTime());
        PlayerPushHelper.getInstance().pushToPlayer(playerId,
                HawkProtocol.valueOf(HP.code2.SOLDIER_EXCHANGE_389_INFO_SYNC, builder));
    }

    @Override
    public boolean isActivityClose(String playerId) {
        SoldierExchange389KVCfg cfg = HawkConfigManager.getInstance().getKVInstance(SoldierExchange389KVCfg.class);
        if (cfg.getBuildMinLevel() > this.getDataGeter().getConstructionFactoryLevel(playerId) || cfg.getVipMinLevel() > this.getDataGeter().getVipLevel(playerId)) {
            return true;
        }
        return super.isActivityClose(playerId);
    }

    @Override
    public Optional<AchieveItems> getAchieveItems(String playerId) {
        Optional<SoldierExchange389ActivityEntity> opEntity = this.getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return Optional.empty();
        }
        SoldierExchange389ActivityEntity entity = opEntity.get();
        if (entity.getItemList().isEmpty()) {
            initAchieveInfo(playerId);
        }
        AchieveItems achieveItems = new AchieveItems(entity.getItemList(), entity);
        return Optional.of(achieveItems);
    }

    @Override
    public void onOpen() {
        Set<String> onlinePlayers = this.getDataGeter().getOnlinePlayers();
        for (String playerId : onlinePlayers) {
            this.callBack(playerId, GameConst.MsgId.SPACE_MACHA_ACTIVITY_OPEN, () -> {
                initAchieveInfo(playerId);
                syncActivityDataInfo(playerId);
            });
        }
    }

    @Override
    public void onPlayerLogin(String playerId) {
//		syncActivityDataInfo(playerId);
    }


    @Subscribe
    public void onEvent(ContinueLoginEvent event) {
        if (!isOpening(event.getPlayerId())) {
            return;
        }

        syncActivityDataInfo(event.getPlayerId());
    }

    public void initAchieveInfo(String playerId) {
        Optional<SoldierExchange389ActivityEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        SoldierExchange389ActivityEntity entity = opEntity.get();
        // 成就已初始化
        if (!entity.getItemList().isEmpty()) {
            return;
        }

        List<AchieveItem> itemList = new ArrayList<AchieveItem>();
        // 初始添加成就项
        ConfigIterator<SoldierExchange389AchieveCfg> configIterator = HawkConfigManager.getInstance().getConfigIterator(SoldierExchange389AchieveCfg.class);
        while (configIterator.hasNext()) {
            SoldierExchange389AchieveCfg next = configIterator.next();
            AchieveItem item = AchieveItem.valueOf(next.getAchieveId());
            itemList.add(item);
        }
        entity.resetItemList(itemList);
        // 初始化成就数据
        ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), entity.getItemList()), true);
    }

    @Override
    protected HawkDBEntity loadFromDB(String playerId, int termId) {
        List<SoldierExchange389ActivityEntity> queryList = HawkDBManager.getInstance().query("from SoldierExchange389ActivityEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
        if (queryList != null && !queryList.isEmpty()) {
            SoldierExchange389ActivityEntity entity = queryList.get(0);
            return entity;
        }
        return null;
    }

    @Override
    protected HawkDBEntity createDataEntity(String playerId, int termId) {
        SoldierExchange389ActivityEntity entity = new SoldierExchange389ActivityEntity(playerId, termId);
        return entity;
    }

    @Override
    public void onPlayerMigrate(String playerId) {
        // TODO Auto-generated method stub

    }

    @Override
    public void onImmigrateInPlayer(String playerId) {
        // TODO Auto-generated method stub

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
    public AchieveConfig getAchieveCfg(int achieveId) {
        AchieveConfig cfg = HawkConfigManager.getInstance().getConfigByKey(SoldierExchange389AchieveCfg.class, achieveId);
        return cfg;
    }

    @Override
    public Action takeRewardAction() {
        return Action.SOLDIER_EXCHANGE_389_ACHIEVE;
    }
}
