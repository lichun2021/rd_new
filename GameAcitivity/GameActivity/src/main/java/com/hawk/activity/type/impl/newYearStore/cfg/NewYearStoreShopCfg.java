package com.hawk.activity.type.impl.newYearStore.cfg;

import com.google.common.collect.ImmutableList;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.game.protocol.Item;
import com.hawk.game.protocol.Reward;
import com.hawk.gamelib.activity.ConfigChecker;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkRandObj;

import java.security.InvalidParameterException;
import java.util.List;

/**
 * 新春扫货商店配置
 * @author zhy
 *
 */
@HawkConfigManager.XmlResource(file = "activity/newYearStore390/newYearStore390_shop.xml")
public class NewYearStoreShopCfg extends HawkConfigBase implements HawkRandObj {
    @Id
    private final int id;
    /**
     * 0.免费 1.人民币直购 2.金条直购
     */
    private final int shopItemType;
    /**
     * 不配置.活动期间不刷新 1.每日刷新
     */
    private final int refreshType;
    /**
     * 购买消耗
     */
    private final String payItem;
    /**
     * 购买获得道具
     */
    private final String getItem;
    /**
     * 商品出现权重
     */
    private final int weight;
    /**
     * 限购次数
     */
    private final int times;

    ImmutableList<Reward.RewardItem.Builder> getItemList;
    Reward.RewardItem.Builder payItemList;

    public NewYearStoreShopCfg() {
        id = 0;
        shopItemType = 0;
        refreshType = 0;
        payItem = "";
        getItem = "";
        weight = 0;
        times = 0;
    }

    public int getId() {
        return id;
    }

    public int getShopItemType() {
        return shopItemType;
    }

    public int getRefreshType() {
        return refreshType;
    }

    public String getPayItem() {
        return payItem;
    }

    public String getGetItem() {
        return getItem;
    }

    public int getWeight() {
        return weight;
    }

    public int getTimes() {
        return times;
    }

    @Override
    protected boolean assemble() {
        getItemList = RewardHelper.toRewardItemImmutableList(getItem);
        payItemList = RewardHelper.toRewardItem(payItem);
        return super.assemble();
    }

    @Override
    protected final boolean checkValid() {
        boolean valid = ConfigChecker.getDefaultChecker().checkAwardsValid(getItem);
        if (!valid) {
            throw new InvalidParameterException(String.format("NewYearStoreShopCfg reward error, id: %s , reward: %s", id, getItem));
        }
        return super.checkValid();
    }

    public ImmutableList<Reward.RewardItem.Builder> getGetItemList() {
        return getItemList;
    }

    public Reward.RewardItem.Builder getPayItemList() {
        return payItemList;
    }
}