package com.hawk.activity.type.impl.findStoreHouse;

import com.google.common.eventbus.Subscribe;
import com.google.protobuf.InvalidProtocolBufferException;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.*;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.redis.ActivityGlobalRedis;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.cfg.AchieveConfig;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.findStoreHouse.cfg.FindStoreHouseAchieveCfg;
import com.hawk.activity.type.impl.findStoreHouse.cfg.FindStoreHouseActivityKVCfg;
import com.hawk.activity.type.impl.findStoreHouse.entity.ExchangeCallInfo;
import com.hawk.activity.type.impl.findStoreHouse.entity.FindStoreHouseEntity;
import com.hawk.activity.type.impl.findStoreHouse.entity.OccupyTreasureInfo;
import com.hawk.game.protocol.*;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeCallInfoPB;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeCallInfoRsp;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeSendRsp;
import com.hawk.game.protocol.ActityFindStoreHouse.FindStoreHousePageInfo;
import com.hawk.gamelib.GameConst;
import com.hawk.log.Action;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;
import org.hawk.os.HawkTime;
import org.hawk.redis.HawkRedisSession;
import org.hawk.result.Result;
import org.hawk.task.HawkTaskManager;
import org.hawk.thread.HawkTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.Pipeline;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;

public class FindStoreHouseActivity extends ActivityBase implements AchieveProvider {
    public final Logger logger = LoggerFactory.getLogger("Server");
    /**
     * 求助信息
     */
    public static final String REDIS_KEY_CALL_HELP = "activity386_call_help:";
    /**
     *
     */
    public static final String REDIS_KEY_HELP_LOCK = "activity386_help_lock:";
    public static final int HELP_SIZE = 100;

    @Override
    public ActivityType getActivityType() {
        return ActivityType.FIND_STORE_HOUSE;
    }

    @Override
    public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
        FindStoreHouseActivity activity = new FindStoreHouseActivity(config.getActivityId(), activityEntity);
        AchieveContext.registeProvider(activity);
        return activity;
    }

    @Override
    public void onPlayerLogin(String playerId) {
        super.onPlayerLogin(playerId);
        if (this.isOpening(playerId)) {
            this.initAcivityData(playerId);
        }
    }

    private void initAcivityData(String playerId) {
        int termId = this.getActivityTermId();
        if (termId <= 0) {
            return;
        }
        if (!this.isOpening(playerId)) {
            return;
        }
        Optional<FindStoreHouseEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        FindStoreHouseEntity entity = opEntity.get();
        if (!entity.getItemList().isEmpty()) {
            return;
        }
        entity.recordLoginDay();
        initAchieveData(entity);
    }

    @Subscribe
    public void onContinueLogin(ContinueLoginEvent event) {
        String playerId = event.getPlayerId();
        if (!isOpening(playerId)) {
            clearMapChipConsumeItems(playerId);
            return;
        }
        if (!event.isCrossDay()) {
            return;
        }
        Optional<FindStoreHouseEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        long time = HawkTime.getMillisecond();
        FindStoreHouseEntity entity = opEntity.get();
        entity.setHelpTime(0);
        entity.setSendItemTimes(0);
        entity.setCallHelpTime(0);
        List<ExchangeCallInfo> expiredCallHelpList = new ArrayList<>();
        for (ExchangeCallInfo info : entity.getExchangeCallInfoMap().values()) {
            if (!HawkTime.isSameDay(time, info.getTime())) {
                expiredCallHelpList.add(info);
            }
        }
        if (!expiredCallHelpList.isEmpty()) {
            entity.getExchangeCallInfoMap().values().removeAll(expiredCallHelpList);
            entity.notifyUpdate();
        }

        entity.recordLoginDay();
        //初始化任务
        updateAchieveData(entity);
        //抛每天登录事件
        entity.notifyUpdate();
        this.syncActivityInfo(playerId, entity);
    }

    /**
     * 同步界面信息
     *
     * @param playerId
     * @param entity
     */
    protected void syncActivityInfo(String playerId, FindStoreHouseEntity entity) {
        if (!isOpening(playerId)) {
            return;
        }
        FindStoreHousePageInfo.Builder builder = FindStoreHousePageInfo.newBuilder();
        builder.setSearchTimes(entity.getSearchTimes());
        builder.setAttackTreasureTimes(entity.getTakeTreasureTimes());
        builder.setSendItemTimes(entity.getSendItemTimes());
        builder.setCallHelpTimes(entity.getCallHelpTime());
        builder.setAcceptHelpTimes(entity.getHelpTime());
        List<ExchangeCallInfo> result = new ArrayList<>(entity.getExchangeCallInfoMap().values().stream()
                .collect(Collectors.toMap(ExchangeCallInfo::getItemId, Function.identity(), BinaryOperator.maxBy(Comparator.comparingLong(ExchangeCallInfo::getTime))))
                .values());
        result.forEach(v -> builder.addCallInfo(v.toBuilder()));
        PlayerPushHelper.getInstance().pushToPlayer(playerId, HawkProtocol.valueOf(HP.code2.FIND_STORE_HOUSE_ACT_INFO_S, builder));
    }

    @Override
    public void syncActivityDataInfo(String playerId) {
        if (!this.isOpening(playerId)) {
            return;
        }
        Optional<FindStoreHouseEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        FindStoreHouseEntity entity = opEntity.get();
        syncActivityInfo(playerId, entity);
    }

    public FindStoreHouseActivity(int activityId, ActivityEntity activityEntity) {
        super(activityId, activityEntity);
    }

    @Override
    public void onOpen() {
        Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
        for (String playerId : onlinePlayerIds) {
            callBack(playerId, GameConst.MsgId.FIND_STORE_HOUSE_INIT, () -> {
                Optional<FindStoreHouseEntity> optional = this.getPlayerDataEntity(playerId);
                if (!optional.isPresent()) {
                    return;
                }
                this.initAcivityData(playerId);
                syncActivityDataInfo(playerId);
            });
        }
    }

    @Override
    public Result<?> onTakeReward(String playerId, int achieveId) {
        //产出碎片
        FindStoreHouseAchieveCfg achieveCfg = HawkConfigManager.getInstance().getConfigByKey(FindStoreHouseAchieveCfg.class, achieveId);
        if (achieveCfg == null) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        this.getDataGeter().sendAwardFromAwardCfg(achieveCfg.getAwardId(), 1, playerId, true,
                Action.FIND_STORE_HOUSE_ACHIEVE_REWARD, Reward.RewardOrginType.ACTIVITY_REWARD);
        ActivityManager.getInstance().getDataGeter().recordActivityRewardClick(playerId, SysProtocol.ActivityBtns.ActivityChildCellBtn, getActivityType(), achieveId);
        syncActivityDataInfo(playerId);
        return Result.success();
    }

    /**
     * 成就数据
     *
     * @param entity
     */
    public void initAchieveData(FindStoreHouseEntity entity) {
        List<AchieveItem> itemList = new CopyOnWriteArrayList<>();
        ConfigIterator<FindStoreHouseAchieveCfg> itr = HawkConfigManager.getInstance().getConfigIterator(FindStoreHouseAchieveCfg.class);
        for (FindStoreHouseAchieveCfg cfg : itr) {
            AchieveItem item = AchieveItem.valueOf(cfg.getAchieveId());
            itemList.add(item);
        }
        entity.setItemList(itemList);
        ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), itemList), true);
        //抛每天登录事件
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(entity.getPlayerId(), entity.getLoginDaysCount(), this.providerActivityId()), true);

    }

    /**
     * 成就数据
     *
     * @param entity
     */
    public void updateAchieveData(FindStoreHouseEntity entity) {
        Map<Integer, AchieveItem> amap = new HashMap<>();
        List<AchieveItem> list = entity.getItemList();
        for (AchieveItem item : list) {
            FindStoreHouseAchieveCfg cfg = HawkConfigManager.getInstance().getConfigByKey(FindStoreHouseAchieveCfg.class, item.getAchieveId());
            //配置不在
            if (Objects.isNull(cfg)) {
                continue;
            }
            if (cfg.getRefreshType() != 1) {
                amap.put(item.getAchieveId(), item);
            }
        }
        //补齐
        ConfigIterator<FindStoreHouseAchieveCfg> itr = HawkConfigManager.getInstance().getConfigIterator(FindStoreHouseAchieveCfg.class);
        for (FindStoreHouseAchieveCfg cfg : itr) {
            if (amap.containsKey(cfg.getAchieveId())) {
                continue;
            }
            AchieveItem item = AchieveItem.valueOf(cfg.getAchieveId());
            amap.put(item.getAchieveId(), item);
        }
        List<AchieveItem> itemList = new CopyOnWriteArrayList<>(amap.values());
        entity.setItemList(itemList);
        ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), itemList), true);
        //抛每天登录事件
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(entity.getPlayerId(), entity.getLoginDaysCount(), this.providerActivityId()), true);

    }

    @Override
    protected HawkDBEntity loadFromDB(String playerId, int termId) {
        List<FindStoreHouseEntity> queryList = HawkDBManager.getInstance()
                .query("from FindStoreHouseEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
        if (queryList != null && !queryList.isEmpty()) {
            return queryList.get(0);
        }
        return null;
    }

    @Override
    protected HawkDBEntity createDataEntity(String playerId, int termId) {
        return new FindStoreHouseEntity(playerId, termId);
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
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return Optional.empty();
        }
        FindStoreHouseEntity entity = optional.get();
        if (entity.getItemList().isEmpty()) {
            return Optional.empty();
        }
        AchieveItems items = new AchieveItems(entity.getItemList(), entity, true, getActivityId(), entity.getTermId());
        return Optional.of(items);
    }

    @Override
    public AchieveConfig getAchieveCfg(int achieveId) {
        return HawkConfigManager.getInstance().getConfigByKey(FindStoreHouseAchieveCfg.class, achieveId);
    }

    @Override
    public Action takeRewardAction() {
        return Action.FIND_STORE_HOUSE_ACHIEVE_REWARD;
    }

    @Override
    public int providerActivityId() {
        return this.getActivityType().intValue();
    }

    /**
     * 获取碎片列表
     *
     * @param playerId
     * @return
     */
    public Result<?> onExchangeList(String playerId, int page) {
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        if (!this.isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        String helpKey = getCallHelpKey(this.getDataGeter().getServerId());
        if (page <= 0) {
            page = 1;
        }
        long start = (page - 1) * 100L, end = page * 100L;
        Set<String> uuidSet = getRedis().zRange(helpKey, start, end, 0);
        List<Object> returnObjs = Collections.emptyList();
        try (Jedis jedis = getRedis().getJedis(); Pipeline pip = jedis.pipelined()) {
            for (String uuid : uuidSet) {
                String key = getCallHelpInfoKey(uuid);
                pip.get(key.getBytes());
            }
            returnObjs = pip.syncAndReturnAll();
        } catch (Exception e) {
            HawkException.catchException(e);
        }
        ExchangeCallInfoRsp.Builder respBuilder = ExchangeCallInfoRsp.newBuilder();
        for (Object obj : returnObjs) {
            if (obj == null) {
                continue;
            }
            byte[] val = (byte[]) obj;
            ExchangeCallInfoPB.Builder builder = ExchangeCallInfoPB.newBuilder();
            try {
                builder.mergeFrom(val);
                //排除自己
                if (builder.getPlayerId().equals(playerId)) {
                    continue;
                }
                if (this.getDataGeter().isPlayerCrossIngorePlayerObj(builder.getPlayerId())) {
                    continue;
                }
                respBuilder.addCallInfo(builder);
            } catch (Exception e) {
                HawkException.catchException(e);
            }
        }
        PlayerPushHelper.getInstance().pushToPlayer(playerId, HawkProtocol.valueOf(HP.code2.FIND_STORE_HOUSE_EXCHANGE_LIST_S, respBuilder));
        return Result.success();
    }

    public HawkRedisSession getRedis() {
        return ActivityGlobalRedis.getInstance().getRedisSession();
    }

    public String getCallHelpInfoKey(String uuid) {
        return REDIS_KEY_CALL_HELP + getActivityTermId() + ":" + uuid;
    }

    public String getCallHelpKey(String serverId) {
        String dayTime = HawkTime.formatNowTime("yyyyMMdd");
        return REDIS_KEY_CALL_HELP + getActivityTermId() + ":" + dayTime + ":" + serverId;
    }

    public Result<?> onExchangeCall(String playerId, int itemId) {
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        if (!this.isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        FindStoreHouseEntity entity = optional.get();
        long time = HawkTime.getMillisecond();

        FindStoreHouseActivityKVCfg constCfg = HawkConfigManager.getInstance().getKVInstance(FindStoreHouseActivityKVCfg.class);
        if (constCfg == null) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        Optional<Reward.RewardItem.Builder> mapChipItemId = constCfg.getMapchipItemList().stream().filter(v -> v.getItemId() == itemId).findAny();
        if (!mapChipItemId.isPresent()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_ITEM_INVALID_VALUE);
        }
        int itemCount = this.getDataGeter().getItemNum(playerId, itemId);
        if (itemCount > 0) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_ALREADY_HAVE_VALUE);
        }
        if (entity.getCallHelpTime() >= constCfg.getGetAwardTimesLimit()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_CALL_HELP_LIMIT_VALUE);
        }
        Optional<ExchangeCallInfo> infoOptional = entity.getExchangeCallInfoMap().values().stream().sorted(Comparator.comparingLong(ExchangeCallInfo::getTime).reversed()).filter(e -> e.getItemId() == itemId).findFirst();
        if (infoOptional.isPresent() && time - infoOptional.get().getTime() <= constCfg.getHelpCD()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_LIMIT_VALUE);
        }
        String playerName = this.getDataGeter().getPlayerName(playerId);
        int icon = this.getDataGeter().getIcon(playerId);
        String pfIcon = this.getDataGeter().getPfIcon(playerId);
        if (pfIcon == null) {
            pfIcon = "";
        }
        ExchangeCallInfo callInfo = new ExchangeCallInfo(time, itemId,
                playerName,
                icon, pfIcon, playerId);
        entity.getExchangeCallInfoMap().put(callInfo.getUuid(), callInfo);
        entity.setCallHelpTime(entity.getCallHelpTime() + 1);
        entity.notifyUpdate();

        String key = getCallHelpInfoKey(callInfo.getUuid());
        int second = (int) ((HawkTime.getNextAM0Date() - time) / 1000);
        getRedis().setBytes(key, callInfo.toBuilder().build().toByteArray(), second);
        String helpKey = getCallHelpKey(this.getDataGeter().getServerId());
        getRedis().zAdd(helpKey, HawkTime.getMillisecond(), callInfo.getUuid(), second);
        syncActivityInfo(playerId, entity);
        HawkLog.logPrintln("activity386 call item, playerId: {},ItemId:{},callHelpTimes:{}", playerId, itemId, entity.getCallHelpTime());
        return Result.success();
    }

    public Result<?> onExchangeSend(String playerId, String uuid) {
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!this.isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        if (!optional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE);
        }
        FindStoreHouseEntity entity = optional.get();
        FindStoreHouseActivityKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(FindStoreHouseActivityKVCfg.class);
        if (cfg == null) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        if (entity.getSendItemTimes() >= cfg.getHelpTimesLimit()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_DAILY_HELP_LIMIT_VALUE);
        }
        String key = getCallHelpInfoKey(uuid);
        byte[] val = getRedis().getBytes(key.getBytes());
        if (val == null) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        ExchangeCallInfoPB.Builder builder = ExchangeCallInfoPB.newBuilder();
        try {
            builder.mergeFrom(val);
        } catch (InvalidProtocolBufferException e) {
            HawkException.catchException(e);
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        if (!HawkTime.isToday(builder.getTime())) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_CALLHELP_EXPIRED_VALUE);
        }
        if (playerId.equals(builder.getPlayerId())) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_HELP_ERROR_VALUE);
        }
        if (this.getDataGeter().isPlayerCrossIngorePlayerObj(builder.getPlayerId())) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_CROSS_SEND_LIMIT_VALUE);
        }
        final int itemId = builder.getItemId();
        Optional<Reward.RewardItem.Builder> configOp = cfg.getMapchipItemList().stream().filter(e -> e.getItemId() == itemId).findAny();
        if (!configOp.isPresent()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_ITEM_INVALID_VALUE);
        }
        int itemCount = this.getDataGeter().getItemNum(playerId, itemId);
        if (itemCount <= 0) {
            return Result.fail(Status.Error.ITEM_NOT_ENOUGH_VALUE);
        }
        String lockKey = getHelpLockKey(uuid);
        boolean succ = getRedis().setNx(lockKey, playerId);
        if (!succ) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_HELP_ONCE_VALUE);
        }
        getRedis().expire(lockKey, 86400);
        Reward.RewardItem.Builder consume = RewardHelper.toRewardItem(30000, itemId, 1);
        boolean flag = this.getDataGeter().cost(playerId, Collections.singletonList(consume), 1, Action.FIND_STORE_HOUSE_SEND_ITEM, false);
        if (!flag) {
            getRedis().del(lockKey);
            return Result.fail(Status.Error.ITEM_NOT_ENOUGH_VALUE);
        }
        String helpKey = getCallHelpKey(this.getDataGeter().getServerId());
        getRedis().zRem(helpKey, 0, builder.getUuid());
        entity.setSendItemTimes(entity.getSendItemTimes() + 1);
        //给赠送对象玩家发邮件、发消息
        ActivityManager.getInstance().postEvent(new FindStoreHouseSendItemEvent(builder.getPlayerId(), uuid, itemId), true);
        Object[] mailContent = new Object[3];
        mailContent[0] = this.getDataGeter().getPlayerName(playerId);
        mailContent[1] = itemId;
        mailContent[2] = playerId;
        sendMailToPlayer(builder.getPlayerId(), MailConst.MailId.FSH_SEND_ITEM, null, null, mailContent, null);
        if (entity.getSendItemTimes() < cfg.getHelpAwardTimesLimit()) {
            this.getDataGeter().takeReward(playerId, cfg.getHelpAwardList(), 1, Action.FIND_STORE_SEND_AWARD, true, Reward.RewardOrginType.ACTIVITY_REWARD);
        }
        ExchangeSendRsp.Builder respBuilder = ExchangeSendRsp.newBuilder();
        respBuilder.setUuid(builder.getUuid());
        PlayerPushHelper.getInstance().pushToPlayer(playerId, HawkProtocol.valueOf(HP.code2.FIND_STORE_HOUSE_EXCHANGE_SEND_S, respBuilder));
        syncActivityDataInfo(playerId);
        HawkLog.logPrintln("activity386 send item, playerId: {}, uuid: {},itemId:{},sendTimes:{}", playerId, uuid, itemId, entity.getSendItemTimes());
        return Result.success();
    }

    public String getHelpLockKey(String uuid) {
        return REDIS_KEY_HELP_LOCK + uuid;
    }

    /**
     * 寻宝记录
     *
     * @param playerId
     * @return
     */
    public Result<?> onOccupyRecord(String playerId) {
        if (!this.isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        FindStoreHouseEntity entity = optional.get();
        TreeMap<Long, OccupyTreasureInfo> occupyMap = entity.getOccupyMap();
        ActityFindStoreHouse.OccupyTreasureInfoRsp.Builder builder = ActityFindStoreHouse.OccupyTreasureInfoRsp.newBuilder();
        occupyMap.values().forEach(v -> builder.addTreasureInfo(v.toBuilder()));
        return Result.success(builder);
    }

    /**
     * 寻宝
     *
     * @param playerId
     * @return
     */
    public Result<?> onSearch(String playerId) {
        if (this.getDataGeter().isPlayerCrossIngorePlayerObj(playerId)) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_CROSS_MARCH_ERROR_VALUE);
        }
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        if (!this.isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        FindStoreHouseActivityKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(FindStoreHouseActivityKVCfg.class);
        if (cfg == null) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        FindStoreHouseEntity entity = optional.get();
        if (entity.getSearchTimes() >= cfg.getFindTimesLimit()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_SEARCH_LIMIT_VALUE);
        }
        boolean flag = this.getDataGeter().cost(playerId, cfg.getMapchipItemList(), 1,
                Action.FIND_STORE_HOUSE_SEARCH_COST, false);
        if (!flag) {
            return Result.fail(Status.Error.ITEM_NOT_ENOUGH_VALUE);
        }
        entity.setSearchTimes(entity.getSearchTimes() + 1);
        return Result.success();
    }

    /**
     * 攻击
     *
     * @param playerId
     * @return
     */
    public Result<?> onAttackMarch(String playerId) {
        if (this.getDataGeter().isPlayerCrossIngorePlayerObj(playerId)) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_CROSS_MARCH_ERROR_VALUE);
        }
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_DATA_NOT_FOUND_VALUE);
        }
        if (!this.isOpening(playerId)) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }
        FindStoreHouseActivityKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(FindStoreHouseActivityKVCfg.class);
        if (cfg == null) {
            return Result.fail(Status.Error.ACTIVITY_CONFIG_NOT_FOUND_VALUE);
        }
        FindStoreHouseEntity entity = optional.get();
        long count = this.getDataGeter().getOccupyTreasureCount(playerId);
        if (entity.getTakeTreasureTimes() + count >= cfg.getArmoryTreasuryAwardTimesLimit()) {
            return Result.fail(Status.FindStoreHouseError.FIND_STORE_HOUSE_ATTACK_LIMIT_VALUE);
        }
        return Result.success();
    }

    @Subscribe
    public void onOccupyRecordEvent(FindStoreHouseOccupyEvent event) {
        String playerId = event.getPlayerId();
        if (!isOpening(playerId)) {
            return;
        }
        int pointId = event.getPointId();
        int resourceId = event.getResourceId();
        Optional<FindStoreHouseEntity> optional = getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return;
        }
        FindStoreHouseEntity entity = optional.get();
        long startTime = event.getStartTime();
        entity.getOccupyMap().put(startTime, OccupyTreasureInfo.valueOf(playerId, startTime, pointId, resourceId));
        entity.setTakeTreasureTimes(entity.getTakeTreasureTimes() + 1);
        entity.notifyUpdate();
        HawkLog.logPrintln("activity386 Occupy Record, playerId: {},startTime:{},pointId:{},resourceId:{},takeTreasureTimes:{}", playerId, startTime, pointId, resourceId, entity.getTakeTreasureTimes());
    }

    @Subscribe
    public void onEvent(FindStoreHouseSendItemEvent event) {
        String playerId = event.getPlayerId();
        if (!isOpening(playerId)) {
            return;
        }

        Optional<FindStoreHouseEntity> optional = this.getPlayerDataEntity(playerId);
        if (!optional.isPresent()) {
            return;
        }
        String uuid = event.getCallHelpId();
        int itemId = event.getItemId();
        FindStoreHouseEntity entity = optional.get();
        if (!entity.getExchangeCallInfoMap().containsKey(uuid)) {
            return;
        }
        ExchangeCallInfo info = entity.getExchangeCallInfoMap().get(uuid);
        if (info.getComplete() > 0) {
            HawkLog.logPrintln("activity386 get help repeated, playerId: {}, uuid: {}", playerId, uuid);
            return;
        }
        info.setComplete(1);
        entity.setHelpTime(entity.getHelpTime() + 1);
        entity.notifyUpdate();
        Reward.RewardItem.Builder reward = RewardHelper.toRewardItem(30000, itemId, 1);
        this.getDataGeter().takeReward(playerId, Collections.singletonList(reward), 1, Action.FIND_STORE_HOUSE_REC_ITEM, false, Reward.RewardOrginType.ACTIVITY_REWARD);
        syncActivityInfo(playerId, entity);
        HawkLog.logPrintln("activity386 get help finish, playerId: {}, uuid: {},itemId:{},acceptTime:{}", playerId, uuid, itemId, entity.getHelpTime());
    }

    @Override
    public void onEnd() {
        HawkTaskManager.getInstance().postExtraTask(new HawkTask() {
            @Override
            public Object run() {
                Set<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
                for (String playerId : onlinePlayerIds) {
                    clearMapChipConsumeItems(playerId);
                }
                return null;
            }
        });
    }

    /**
     * 活动结束清空道具
     *
     * @param playerId
     */
    private void clearMapChipConsumeItems(String playerId) {
        if (this.getDataGeter().isPlayerCrossIngorePlayerObj(playerId)) {
            return;
        }
        FindStoreHouseActivityKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(FindStoreHouseActivityKVCfg.class);
        List<Reward.RewardItem.Builder> consumeItems = new ArrayList<>();
        for (Reward.RewardItem.Builder rewardItem : cfg.getMapchipItemList()) {
            int itemCount = getDataGeter().getItemNum(playerId, rewardItem.getItemId());
            if (itemCount <= 0) {
                continue;
            }
            consumeItems.add(RewardHelper.toRewardItem(30000, rewardItem.getItemId(), itemCount));
        }
        this.getDataGeter().consumeItems(playerId, consumeItems, 0, Action.FIND_STORE_HOUSE_CLEAR);
    }
}
