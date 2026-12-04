package com.hawk.activity.type.impl.alliancerush;

import com.google.common.eventbus.Subscribe;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.config.ActivityCfg;
import com.hawk.activity.entity.ActivityEntity;
import com.hawk.activity.event.impl.AchieveItemCreateEvent;
import com.hawk.activity.event.impl.AllianceRushPersonalScoreEvent;
import com.hawk.activity.event.impl.ContinueLoginEvent;
import com.hawk.activity.event.impl.GuildQuiteEvent;
import com.hawk.activity.event.impl.IDIPGmRechargeEvent;
import com.hawk.activity.event.impl.JoinGuildEvent;
import com.hawk.activity.event.impl.LoginDaysActivityEvent;
import com.hawk.activity.event.impl.PayGiftBuyEvent;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.redis.ActivityGlobalRedis;
import com.hawk.activity.type.ActivityType;
import com.hawk.activity.type.impl.achieve.AchieveContext;
import com.hawk.activity.type.impl.achieve.AchieveType;
import com.hawk.activity.type.impl.achieve.entity.AchieveItem;
import com.hawk.activity.type.impl.achieve.helper.AchievePushHelper;
import com.hawk.activity.type.impl.achieve.parser.RechargeGfitPayCountParse;
import com.hawk.activity.type.impl.achieve.provider.AchieveItems;
import com.hawk.activity.type.impl.achieve.provider.AchieveProvider;
import com.hawk.activity.type.impl.alliancerush.cfg.AllianceRushAchieveCfg;
import com.hawk.activity.type.impl.alliancerush.cfg.AllianceRushGachaCfg;
import com.hawk.activity.type.impl.alliancerush.cfg.AllianceRushKVCfg;
import com.hawk.activity.type.impl.alliancerush.cfg.AllianceRushLevelCfg;
import com.hawk.activity.type.impl.alliancerush.entity.AllianceRushActivityData;
import com.hawk.activity.type.impl.alliancerush.entity.AllianceRushEntity;
import com.hawk.game.protocol.ActivityAllianceRush;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.Reward;
import com.hawk.game.protocol.Status;
import com.hawk.game.protocol.SysProtocol.ActivityBtns;
import com.hawk.gamelib.GameConst.MsgId;
import com.hawk.log.Action;
import org.apache.commons.lang.StringUtils;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.db.HawkDBEntity;
import org.hawk.db.HawkDBManager;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkRand;
import org.hawk.os.HawkTime;
import org.hawk.result.Result;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 联盟冲刺活动-385
 *
 * @author Frank
 * @date 2025/9/5
 */
public class AllianceRushActivity extends ActivityBase implements AchieveProvider {

    /** 联盟冲刺活动信息 */
    private Map<String, AllianceRushActivityData> allianceRushInfos = new ConcurrentHashMap<>();

    public AllianceRushActivity(int activityId, ActivityEntity activityEntity) {
        super(activityId, activityEntity);
    }

    /**
     * 抽奖幸运值权重类型
     */
    enum LuckWeightType {
        WEIGHT1,
        WEIGHT2,
        WEIGHT3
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
    public void onOpen() {
        Collection<String> onlinePlayerIds = getDataGeter().getOnlinePlayers();
        for (String playerId : onlinePlayerIds) {
            callBack(playerId, MsgId.ALLIANCE_RUSH_INIT, () -> {
                recoverItem(playerId);
                initAchieveInfo(playerId);
            });
        }
    }

    @Subscribe
    public void onContinueLogin(ContinueLoginEvent event) {
        if (!event.isCrossDay()) {
            return;
        }

        checkPlayerActivityDataOnLogin(event.getPlayerId());
    }

    private void checkPlayerActivityDataOnLogin(String playerId) {
        int termId = this.getActivityTermId();
        if (termId <= 0 || !isOpening(playerId)) {
            //活动未开启，回收道具
            this.recoverItem(playerId);
            return;
        }

        Optional<AllianceRushEntity> opDataEntity = getPlayerDataEntity(playerId);
        if (!opDataEntity.isPresent()) {
            this.recoverItem(playerId);
            return;
        }

        AllianceRushEntity dataEntity = opDataEntity.get();
        if (dataEntity.getInitTime() <= 0) {
            this.recoverItem(playerId);
            //初始化数据
            this.initAchieveInfo(playerId);
        }
        //玩家数据里记录当前天的的日期，说明已经处理过每日登陆成就，不继续处理
        if (dataEntity.getLoginDaysList().contains(HawkTime.getYyyyMMddIntVal())) {
            return;
        }
        //记录当天日期
        dataEntity.recordLoginDay();
        this.refreshDailyAchieveInfo(dataEntity);
        //处理一下每日直购的任务
        this.progressDailyAchieve(dataEntity);
    }

    @Subscribe
    public void onIDIPRecharge(IDIPGmRechargeEvent event) {
        if (!isOpening(event.getPlayerId())) {
            return;
        }
        int val = event.getDiamondNum() / 10;
        if (val <= 0) {
            return;
        }
        String playerId = event.getPlayerId();
        List<AchieveItem> itemList = new ArrayList<>();
        Optional<AchieveItems> opAchieveItems = this.getAchieveItems(playerId);
        if (!opAchieveItems.isPresent()) {
            return;
        }
        AchieveItems achieveItems = opAchieveItems.get();
        itemList.addAll(achieveItems.getItems());
        if (itemList.isEmpty()) {
            return;
        }
        //处理直购充值
        RechargeGfitPayCountParse parse = (RechargeGfitPayCountParse) AchieveContext.getParser(AchieveType.RECHARGE_GIFT_PAY_COUNT);
        List<AchieveItem> updates = new ArrayList<>();
        PayGiftBuyEvent buyEvent = new PayGiftBuyEvent(playerId, "0", val, event.getDiamondNum());
        for (AchieveItem item : itemList) {
            AllianceRushAchieveCfg acfg = this.getAchieveCfg(item.getAchieveId());
            if (acfg.getAchieveType() != AchieveType.RECHARGE_GIFT_PAY_COUNT) {
                continue;
            }
            parse.updateAchieveData(item, acfg, buyEvent, updates);
        }
        if (updates.size() > 0) {
            achieveItems.getEntity().notifyUpdate();
            AchievePushHelper.pushAchieveUpdate(playerId, updates);
        }
    }

    public void progressDailyAchieve(AllianceRushEntity entity) {
        String redisKey = this.getDataGeter().getGmRechargeRedisKey();
        Map<String, String> rechargeDataMap = ActivityGlobalRedis.getInstance().hgetAll(redisKey + ":" + entity.getPlayerId());
        String todayTime = String.valueOf(HawkTime.getYyyyMMddIntVal());
        int redisDiamonds = Integer.parseInt(rechargeDataMap.getOrDefault(todayTime, "0"));
        int rechargeRmb = redisDiamonds / 10;
        if (redisDiamonds % 10 > 0) {
            rechargeRmb += 1;
        }
        if (rechargeRmb <= 0) {
            return;
        }
        //处理直购充值
        RechargeGfitPayCountParse parse = (RechargeGfitPayCountParse) AchieveContext.getParser(AchieveType.RECHARGE_GIFT_PAY_COUNT);
        List<AchieveItem> updates = new ArrayList<>();
        PayGiftBuyEvent buyEvent = new PayGiftBuyEvent(entity.getPlayerId(), "0", rechargeRmb, redisDiamonds);
        for (AchieveItem item : entity.getDailyAchieveItemList()) {
            AllianceRushAchieveCfg acfg = this.getAchieveCfg(item.getAchieveId());
            if (acfg.getAchieveType() != AchieveType.RECHARGE_GIFT_PAY_COUNT) {
                continue;
            }
            parse.updateAchieveData(item, acfg, buyEvent, updates);
        }
        if (updates.size() > 0) {
            entity.notifyUpdate();
            AchievePushHelper.pushAchieveUpdate(entity.getPlayerId(), updates);
        }

    }

    /**
     * 初始化成就信息
     *
     * @param playerId
     */
    private void initAchieveInfo(String playerId) {
        Optional<AllianceRushEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }
        AllianceRushEntity entity = opEntity.get();
        // 成就已初始化
        if (entity.getInitTime() > 0) {
            return;
        }
        long curTime = HawkTime.getMillisecond();
        // 初始添加成就项
        List<AchieveItem> achieveItemList = new CopyOnWriteArrayList<AchieveItem>();
        List<AchieveItem> dailyAchieveItemList = new CopyOnWriteArrayList<AchieveItem>();

        ConfigIterator<AllianceRushAchieveCfg> configIterator = HawkConfigManager.getInstance().getConfigIterator(AllianceRushAchieveCfg.class);
        while (configIterator.hasNext()) {
            AllianceRushAchieveCfg next = configIterator.next();
            AchieveItem item = AchieveItem.valueOf(next.getAchieveId());
            if (next.getReset() > 0) {
                //每日任务
                dailyAchieveItemList.add(item);
            } else {
                achieveItemList.add(item);
            }
        }
        entity.setInitTime(curTime);
        entity.recordLoginDay();
        entity.setAchieveItemList(achieveItemList);
        entity.setDailyAchieveItemList(dailyAchieveItemList);
        // 初始化成就数据
        ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(playerId, entity.getAllAchieveList()), true);
        //每天登录
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(playerId, entity.getLoginDaysCount(), this.providerActivityId()), true);
    }

    /**
     * 刷新每日重置任务
     *
     * @param entity
     */
    private void refreshDailyAchieveInfo(AllianceRushEntity entity) {
        // 初始添加成就项
        List<AchieveItem> dailyAchieveItems = new CopyOnWriteArrayList<AchieveItem>();
        ConfigIterator<AllianceRushAchieveCfg> configIterator = HawkConfigManager.getInstance().getConfigIterator(AllianceRushAchieveCfg.class);
        while (configIterator.hasNext()) {
            AllianceRushAchieveCfg next = configIterator.next();
            AchieveItem item = AchieveItem.valueOf(next.getAchieveId());
            if (next.getReset() > 0) {
                //每日任务
                dailyAchieveItems.add(item);
            }
        }
        entity.setDailyAchieveItemList(dailyAchieveItems);
        // 初始化成就数据
        ActivityManager.getInstance().postEvent(new AchieveItemCreateEvent(entity.getPlayerId(), dailyAchieveItems), true);
        ActivityManager.getInstance().postEvent(new LoginDaysActivityEvent(entity.getPlayerId(), entity.getLoginDaysCount(), this.providerActivityId()), true);

    }

    @Override
    public Optional<AchieveItems> getAchieveItems(String playerId) {
        Optional<AllianceRushEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return Optional.empty();
        }
        AllianceRushEntity entity = opEntity.get();
        if (entity.getInitTime() <= 0) {
            recoverItem(playerId);
            initAchieveInfo(playerId);
        }
        AchieveItems achieveItems = new AchieveItems(entity.getAllAchieveList(), entity);
        return Optional.of(achieveItems);
    }

    @Override
    public AllianceRushAchieveCfg getAchieveCfg(int achieveId) {
        return HawkConfigManager.getInstance().getConfigByKey(AllianceRushAchieveCfg.class, achieveId);
    }

    @Override
    public ActivityType getActivityType() {
        return ActivityType.ALLIANCE_RUSH;
    }

    public Action takeRewardAction() {
        return Action.ALLIANCE_RUSH_ACHIEVE_REWARD;
    }

    @Override
    public ActivityBase newInstance(ActivityCfg config, ActivityEntity activityEntity) {
        AllianceRushActivity activity = new AllianceRushActivity(config.getActivityId(), activityEntity);
        AchieveContext.registeProvider(activity);
        return activity;
    }

    @Override
    protected HawkDBEntity loadFromDB(String playerId, int termId) {
        List<AllianceRushEntity> queryList = HawkDBManager.getInstance().query("from AllianceRushEntity where playerId = ? and termId = ? and invalid = 0", playerId, termId);
        if (queryList != null && queryList.size() > 0) {
            AllianceRushEntity entity = queryList.get(0);
            return entity;
        }
        return null;
    }

    @Override
    protected HawkDBEntity createDataEntity(String playerId, int termId) {
        AllianceRushEntity entity = new AllianceRushEntity(playerId, termId);
        return entity;
    }

    /**
     * 更新活动信息
     *
     * @param playerId
     */
    @Override
    public void syncActivityDataInfo(String playerId) {
        Optional<AllianceRushEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return;
        }

        AllianceRushEntity playerRushEntity = opEntity.get();
        ActivityAllianceRush.AllianceRushInfoResp.Builder builder = ActivityAllianceRush.AllianceRushInfoResp.newBuilder();
        AllianceRushActivityData allianceRushActivityData = this.getPlayerAllianceRushActivityData(playerId, playerRushEntity.getTermId());
        if (allianceRushActivityData != null) {
            // 联盟信息
            builder.setAllianceParticipateCount(allianceRushActivityData.getParticateMemberIds().size());
            builder.setAlliancePoints(allianceRushActivityData.getAlliancePoints());
        } else {
            builder.setAllianceParticipateCount(0);
            // 方便客户端显示
            builder.setAlliancePoints(-1);
        }

        AllianceRushKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(AllianceRushKVCfg.class);
        int leftPersonalPoints = this.getDataGeter().getItemNum(playerId, cfg.getPointItemId());
        builder.setLeftPersonalPoints(leftPersonalPoints);
        builder.setPersonalPoints(playerRushEntity.getPersonalPoints());
        builder.setCurLuckyValue(playerRushEntity.getLuckyValue());
        builder.setRewardedPersonalLvl(playerRushEntity.getRewardedPersonalLvl());
        builder.setRewardedAllianceLvl(playerRushEntity.getRewardedAllianceLvl());
        builder.setRewardedUpgradeLvl(playerRushEntity.getRewardedUpgradeLvl());

        ConfigIterator<AllianceRushGachaCfg> gachaCfgList = HawkConfigManager.getInstance().getConfigIterator(AllianceRushGachaCfg.class);
        for (AllianceRushGachaCfg gachaCfg : gachaCfgList) {
            if (gachaCfg.getMaxNum() > 0) {
                int gachaCount = playerRushEntity.getDrawGachaIdCount(gachaCfg.getId());
                if(gachaCount > 0) {
                    ActivityAllianceRush.AllianceRushDrawInfo.Builder drawInfo = ActivityAllianceRush.AllianceRushDrawInfo.newBuilder();
                    drawInfo.setGachaId(gachaCfg.getId());
                    drawInfo.setRewardedCount(gachaCount);
                    builder.addDrawInfo(drawInfo);
                }
            }
        }

        PlayerPushHelper.getInstance().pushToPlayer(playerId, HawkProtocol.valueOf(HP.code2.ALLIANCE_RUSH_INFO_RESP_VALUE, builder));
    }

    /**
     * 联盟退出
     * @param event
     */
    @Subscribe
    public void onGuildQuite(GuildQuiteEvent event){
        String playerId = event.getPlayerId();
        syncActivityDataInfo(playerId);
    }

    /**
     * 联盟加入
     * @param event
     */
    @Subscribe
    public void onGuildQuite(JoinGuildEvent event){
        String playerId = event.getPlayerId();
        syncActivityDataInfo(playerId);
    }

    /**
     * 领取任务奖励
     *
     * @param playerId
     * @param achieveId
     * @return
     */
    @Override
    public Result<?> onTakeReward(String playerId, int achieveId) {
        this.getDataGeter().recordActivityRewardClick(playerId, ActivityBtns.ActivityChildCellBtn, getActivityType(), achieveId);
        return Result.success();
    }

    /**
     * 成功领取后加分
     *
     * @param playerId
     * @param reweardList
     * @param achieveId
     */
    @Override
    public void onTakeRewardSuccessAfter(String playerId, List<Reward.RewardItem.Builder> reweardList, int achieveId) {
        //获得玩家活动数据
        Optional<AllianceRushEntity> opEntity = getPlayerDataEntity(playerId);
        //如果数据为空直接返回
        if (!opEntity.isPresent()) {
            return;
        }
        //获得玩家活动数据实体
        AllianceRushEntity playerRushEntity = opEntity.get();
        AllianceRushKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(AllianceRushKVCfg.class);
        //计算个数
        int addedPointItemCount = 0;
        //遍历奖励
        for (Reward.RewardItem.Builder item : reweardList) {
            if (item.getItemId() == cfg.getPointItemId()) {
                addedPointItemCount += (int) item.getItemCount();
            }
        }
        //添加分数
        playerRushEntity.setPersonalPoints(playerRushEntity.getPersonalPoints() + addedPointItemCount);
        String guildId = this.getDataGeter().getGuildId(playerId);
        if (!StringUtils.isEmpty(guildId)) {
            // 更新联盟活动数据
            AllianceRushActivityData allianceRushActivityData = this.getPlayerAllianceRushActivityData(playerId, playerRushEntity.getTermId());
            if (allianceRushActivityData != null) {
                allianceRushActivityData.incAlliancePoints(addedPointItemCount);
                Set<String> participateMemberIds = allianceRushActivityData.getParticateMemberIds();
                participateMemberIds.add(playerId);
                this.getDataGeter().saveGuildRushActivityInfo(allianceRushActivityData.getTermId(), guildId, allianceRushActivityData);
            }
        }
        ActivityManager.getInstance().postEvent(new AllianceRushPersonalScoreEvent(playerId, playerRushEntity.getPersonalPoints()));

        AllianceRushAchieveCfg achieveCfg = HawkConfigManager.getInstance().getConfigByKey(AllianceRushAchieveCfg.class, achieveId);
        this.getDataGeter().logAllianceRushAchieveRewards(playerId, playerRushEntity.getTermId(), achieveId, achieveCfg == null ? "" : achieveCfg.getReward());
    }

    /**
     * 获取玩家联盟活动数据
     *
     * @param playerId
     * @param termId
     * @return
     */
    private AllianceRushActivityData getPlayerAllianceRushActivityData(String playerId, int termId) {
        String guildId = this.getDataGeter().getGuildId(playerId);
        if (StringUtils.isEmpty(guildId)) {
            return null;
        }

        AllianceRushActivityData allianceRushActivityData = this.allianceRushInfos.get(guildId);
        if (allianceRushActivityData == null) {
            // 内存不存在,从redis加载
            allianceRushActivityData = this.getDataGeter().getGuildRushData(termId, playerId);
            if (allianceRushActivityData == null) {
                // redis也没有,创建新对象
                allianceRushActivityData = new AllianceRushActivityData();
                allianceRushActivityData.setTermId(termId);
            }
            this.allianceRushInfos.put(guildId, allianceRushActivityData);
        }

        // 内存存在,判断是否需要刷新
        if (allianceRushActivityData.getTermId() != termId) {
            allianceRushActivityData.setTermId(termId);
            allianceRushActivityData.getParticateMemberIds().clear();
            allianceRushActivityData.setAlliancePoints(0);
            this.getDataGeter().saveGuildRushActivityInfo(termId, guildId, allianceRushActivityData);
        }

        return allianceRushActivityData;
    }

    @Override
    public void onPlayerLogin(String playerId) {
        checkPlayerActivityDataOnLogin(playerId);
    }

    @Override
    public void onPlayerMigrate(String playerId) {

    }

    @Override
    public void onImmigrateInPlayer(String playerId) {

    }

    @Override
    public int providerActivityId() {
        return this.getActivityType().intValue();
    }

    /**
     * 领取联盟冲刺奖励
     *
     * @param playerId
     * @return
     */
    public Result<?> reqRushReward(String playerId) {
        Optional<AllianceRushEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }

        AllianceRushEntity playerRushEntity = opEntity.get();
        int personalPoints = playerRushEntity.getPersonalPoints();
        int personalPointLevel = getPointLevel(personalPoints, true);
        int alliancePoints = 0;
        AllianceRushActivityData allianceRushData = this.getPlayerAllianceRushActivityData(playerId, playerRushEntity.getTermId());
        if (allianceRushData != null) {
            alliancePoints = allianceRushData.getAlliancePoints();
        }
        int alliancePointLevel = getPointLevel(alliancePoints, false);
        int upgradePointLevel = Math.min(personalPointLevel, alliancePointLevel);
        // 当前没有可领取的奖励
        if (personalPointLevel <= playerRushEntity.getRewardedPersonalLvl() && alliancePointLevel <= playerRushEntity.getRewardedAllianceLvl()
                && upgradePointLevel <= playerRushEntity.getRewardedUpgradeLvl()) {
            return Result.fail(Status.Error.ACTIVITY_CAN_NOT_TAKE_REWARD_VALUE);
        }

        List<Reward.RewardItem.Builder> allRecordRewards = new ArrayList<>();
        this.mergePointLvlRewards(playerId, playerRushEntity, personalPointLevel, playerRushEntity.getRewardedPersonalLvl(), Action.ALLIANCE_RUSH_PERSONAL_POINT_REWARD, allRecordRewards);

        // 有联盟才能领联盟奖励
        if(allianceRushData != null) {
            this.mergePointLvlRewards(playerId, playerRushEntity, alliancePointLevel, playerRushEntity.getRewardedAllianceLvl(), Action.ALLIANCE_RUSH_ALLIANCE_POINT_REWARD, allRecordRewards);
            this.mergePointLvlRewards(playerId, playerRushEntity, upgradePointLevel, playerRushEntity.getRewardedUpgradeLvl(), Action.ALLIANCE_RUSH_UPGRADE_POINT_REWARD, allRecordRewards);
        }

        //发奖励
        this.getDataGeter().takeReward(playerId, allRecordRewards, Action.ALLIANCE_RUSH_POINT_REWARD, true);
        //同步
        this.syncActivityDataInfo(playerId);
        //日志记录
        int termId = playerRushEntity.getTermId();
        HawkLog.logPrintln("AllianceRushActivity,reqRushReward,playerId: {},termId: {}, personalPointLvl:{}, alliancePointLvl:{}, upgradePointLvl:{}",
                playerId, termId, personalPointLevel, alliancePointLevel, upgradePointLevel);

        return Result.success();
    }

    /**
     * 合并积分奖励
     *
     * @param playerId
     * @param playerRushEntity
     * @param currentPointLvl
     * @param rewardedLvl
     * @param rewardAction
     * @param recordRewards
     */
    private void mergePointLvlRewards(String playerId, AllianceRushEntity playerRushEntity, int currentPointLvl, int rewardedLvl, Action rewardAction, List<Reward.RewardItem.Builder> recordRewards) {
        if (currentPointLvl <= rewardedLvl) {
            return;
        }

        for (int pointLvl = rewardedLvl + 1; pointLvl <= currentPointLvl; pointLvl++) {
            AllianceRushLevelCfg config = HawkConfigManager.getInstance().getConfigByKey(AllianceRushLevelCfg.class, pointLvl);
            if (config == null) {
                continue;
            }
            
            List<Reward.RewardItem.Builder> rewardList = null;
            switch (rewardAction) {
                case ALLIANCE_RUSH_PERSONAL_POINT_REWARD:
                    rewardList = config.getNormalRewardList();
                    playerRushEntity.setRewardedPersonalLvl(pointLvl);
                    break;
                case ALLIANCE_RUSH_ALLIANCE_POINT_REWARD:
                    rewardList = config.getAllianceRewardList();
                    playerRushEntity.setRewardedAllianceLvl(pointLvl);
                    break;
                case ALLIANCE_RUSH_UPGRADE_POINT_REWARD:
                    rewardList = config.getAdvRewardList();
                    playerRushEntity.setRewardedUpgradeLvl(pointLvl);
                    break;
            }
            if (rewardList == null || rewardList.isEmpty()) {
                // 可能某个等级的奖励没有配置， 继续下一个等级奖励
                continue;
            }

            recordRewards.addAll(rewardList);
        }

    }

    /**
     * 积分轮盘抽奖
     *
     * @param playerId
     * @param drawCount 抽奖次数
     * @return
     */
    public Result<?> reqWheelDraw(String playerId, int drawCount) {
        if (drawCount != 1 && drawCount != 10) {
            return Result.fail(Status.Error.ROULETTE_ACTIVITY_PARAM_VALUE);
        }
        Optional<AllianceRushEntity> opEntity = getPlayerDataEntity(playerId);
        if (!opEntity.isPresent()) {
            return Result.fail(Status.Error.ACTIVITY_NOT_OPEN_VALUE);
        }

        AllianceRushKVCfg rushKVCfg = HawkConfigManager.getInstance().getKVInstance(AllianceRushKVCfg.class);
        int prePoints = this.getDataGeter().getItemNum(playerId, rushKVCfg.getPointItemId());
        List<Reward.RewardItem.Builder> costItems = rushKVCfg.getLotteryCostItemList();
        boolean costResult = this.getDataGeter().cost(playerId, costItems, drawCount, Action.ALLIANCE_RUSH_WHEEL_DRAW_COST, false);
        if (!costResult) {
            return Result.fail(Status.Error.ITEM_NOT_ENOUGH_VALUE);
        }

        AllianceRushEntity playerRushEntity = opEntity.get();
        int preLuckVal = playerRushEntity.getLuckyValue();
        List<Reward.RewardItem.Builder> allRewardItems = new ArrayList<>();
        List<Integer> gachaIds = new ArrayList<>();
        for (int i = 0; i < drawCount; i++) {
            AllianceRushGachaCfg gachaCfg = null;
            int curLuckVal = playerRushEntity.getLuckyValue();
            int drawedCount = playerRushEntity.getDrawCount();
            Integer specialGachaId = rushKVCfg.getSpecialGachaResultMap().get(drawedCount + 1);
            if (specialGachaId != null) {
                gachaCfg = HawkConfigManager.getInstance().getConfigByKey(AllianceRushGachaCfg.class, specialGachaId);
                if (gachaCfg != null && gachaCfg.getMaxNum() > 0) {
                    int gachaCount = playerRushEntity.getDrawGachaIdCount(gachaCfg.getId());
                    if (gachaCount >= gachaCfg.getMaxNum()) {
                        // 次数用完，随机一个
                        gachaCfg = this.randomGachaCfg(playerRushEntity.getDrawGachaIdsMap(), curLuckVal);
                    }
                }
            } else {
                gachaCfg = this.randomGachaCfg(playerRushEntity.getDrawGachaIdsMap(), curLuckVal);
            }

            if (gachaCfg == null) {
                return Result.fail(Status.Error.ROULETTE_ACTIVITY_RANDOM_ERR_VALUE);
            }

            // 更新玩家活动数据
            playerRushEntity.setDrawCount(drawedCount + 1);
            if (specialGachaId != null || gachaCfg.getRareItem() > 0) {
                playerRushEntity.setLuckyValue(0);
            } else {
                if (curLuckVal < rushKVCfg.getLuckMax()) {
                    playerRushEntity.setLuckyValue(curLuckVal + 1);
                }
            }
            if(gachaCfg.getMaxNum() > 0) {
                playerRushEntity.incDrawGachaIdCount(gachaCfg.getId());
            }

            //发奖励
            List<Reward.RewardItem.Builder> rewardList = gachaCfg.getRewardList();
            this.getDataGeter().takeReward(playerId, rewardList, Action.ALLIANCE_RUSH_WHEEL_DRAW_AWARD, false);

            gachaIds.add(gachaCfg.getId());
            allRewardItems.addAll(rewardList);
        }

        ActivityAllianceRush.AllianceRushPointWheelDrawResp.Builder drawResp = ActivityAllianceRush.AllianceRushPointWheelDrawResp.newBuilder();
        drawResp.addAllGachaId(gachaIds);
        drawResp.setCurLuckyValue(playerRushEntity.getLuckyValue());
        drawResp.setLeftPersonalPoints(this.getDataGeter().getItemNum(playerId, rushKVCfg.getPointItemId()));
        ConfigIterator<AllianceRushGachaCfg> gachaCfgList = HawkConfigManager.getInstance().getConfigIterator(AllianceRushGachaCfg.class);
        for (AllianceRushGachaCfg gachaCfg : gachaCfgList) {
            if (gachaCfg.getMaxNum() > 0) {
                int gachaCount = playerRushEntity.getDrawGachaIdCount(gachaCfg.getId());
                if(gachaCount > 0) {
                    ActivityAllianceRush.AllianceRushDrawInfo.Builder drawInfo = ActivityAllianceRush.AllianceRushDrawInfo.newBuilder();
                    drawInfo.setGachaId(gachaCfg.getId());
                    drawInfo.setRewardedCount(gachaCount);
                    drawResp.addDrawInfo(drawInfo);
                }
            }
        }

        PlayerPushHelper.getInstance().pushToPlayer(playerId, HawkProtocol.valueOf(HP.code2.ALLIANCE_RUSH_POINT_WHEEL_DRAW_RESP, drawResp));
        //日志记录
        int termId = this.getActivityTermId();
        int curPoints = this.getDataGeter().getItemNum(playerId, rushKVCfg.getPointItemId());
        this.getDataGeter().logAllianceRushDrawRewards(playerId, termId, preLuckVal, playerRushEntity.getLuckyValue(), prePoints - curPoints, gachaIds.toString());
        HawkLog.logPrintln("AllianceRushActivity,reqWheelDraw,playerId: {},termId: {}, drawCount:{}", playerId, termId, drawCount);

        return Result.success();
    }

    /**
     * 根据幸运值获取权重
     *
     * @param luckVal
     * @param rushKVCfg
     * @param gachaCfg
     * @return
     */
    private int getGachaWeightByLuckVal(int luckVal, AllianceRushKVCfg rushKVCfg, AllianceRushGachaCfg gachaCfg) {
        if (luckVal < rushKVCfg.getLuckX()) {
            return gachaCfg.getWeight1();
        }

        if (luckVal >= rushKVCfg.getLuckMax()) {
            return gachaCfg.getWeight3();
        }

        return gachaCfg.getWeight2();
    }

    /**
     * 随机抽奖配置
     *
     * @param luckVal   幸运值
     * @return
     */
    private AllianceRushGachaCfg randomGachaCfg(Map<Integer, Integer> drawGachaIdsMap, int luckVal) {
        AllianceRushKVCfg rushKVCfg = HawkConfigManager.getInstance().getKVInstance(AllianceRushKVCfg.class);
        ConfigIterator<AllianceRushGachaCfg> gachaCfgIteraotr = HawkConfigManager.getInstance().getConfigIterator(AllianceRushGachaCfg.class);
        List<AllianceRushGachaCfg> gachaCfgList = gachaCfgIteraotr.toList();
        List<Integer> gachaWeightList = new ArrayList<>(gachaCfgList.size());
        for (AllianceRushGachaCfg gachaCfg : gachaCfgList) {
            int gachaCount = drawGachaIdsMap.getOrDefault(gachaCfg.getId(), 0);
            if (gachaCfg.getMaxNum() > 0 && gachaCount >= gachaCfg.getMaxNum()) {
                // 次数用完， 权重为0
                gachaWeightList.add(0);
                continue;
            }

            int weight = getGachaWeightByLuckVal(luckVal, rushKVCfg, gachaCfg);
            gachaWeightList.add(weight);
        }

        boolean allWeightZero = gachaWeightList.stream().allMatch(weight -> weight <= 0);
        if (allWeightZero) {
            // 所以权重都小于等于0，只有一种情况， 满幸运值但是稀有道具都已经抽满
            // 重新生成权重列表， 普通道具取weight1
            gachaWeightList.clear();
            for (AllianceRushGachaCfg gachaCfg : gachaCfgList) {
                int gachaCount = drawGachaIdsMap.getOrDefault(gachaCfg.getId(), 0);
                if (gachaCfg.getMaxNum() > 0 && gachaCount >= gachaCfg.getMaxNum()) {
                    // 次数用完， 权重为0
                    gachaWeightList.add(0);
                    continue;
                }

                gachaWeightList.add(gachaCfg.getWeight1());
            }
        }

        int index = HawkRand.randomWeightObject(gachaWeightList);
        return HawkConfigManager.getInstance().getConfigByIndex(AllianceRushGachaCfg.class, index);
    }

    /**
     * 获取个人积分或联盟积分对应等级
     *
     * @param point      个人积分或联盟积分
     * @param isPersonal 是否个人积分
     * @return 等级
     */
    private int getPointLevel(int point, boolean isPersonal) {
        int currentLevel = 0;
        ConfigIterator<AllianceRushLevelCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(AllianceRushLevelCfg.class);
        while (iterator.hasNext()) {
            AllianceRushLevelCfg config = iterator.next();
            int configLvlPoint = config.getLevelUpExp();
            if (!isPersonal) {
                configLvlPoint = config.getAllianceLevelUpExp();
            }
            if (point >= configLvlPoint) {
                currentLevel = config.getLevel();
            } else {
                break;
            }
        }

        return currentLevel;
    }

    /**
     * 回收道具
     * @param playerId
     */
    private void recoverItem(String playerId) {
        AllianceRushKVCfg cfg = HawkConfigManager.getInstance().getKVInstance(AllianceRushKVCfg.class);
        List<Reward.RewardItem.Builder> recoverItemList = cfg.getRecoverItemList();
        if (Objects.isNull(recoverItemList) || recoverItemList.isEmpty()) {
            return;
        }

        int leftPointItemCount = this.getDataGeter().getItemNum(playerId, cfg.getPointItemId());
        if(leftPointItemCount <= 0) {
            return;
        }

        //注意这里先扣除源道具，如果失败，不给兑换后的道具
        boolean costResult = this.getDataGeter().cost(playerId, recoverItemList, leftPointItemCount, Action.ALLIANCE_RUSH_RECOVER_COST, true);
        //扣除失败不继续处理
        HawkLog.logPrintln("AllianceRushActivity,recoverItem playerId{}, costResult:{}", playerId, costResult);
    }
}
