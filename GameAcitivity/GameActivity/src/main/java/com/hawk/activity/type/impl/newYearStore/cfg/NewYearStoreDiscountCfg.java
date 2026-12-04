package com.hawk.activity.type.impl.newYearStore.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

import java.util.ArrayList;
import java.util.List;

/**
 * 新春扫货商店满减折扣配置
 * @author zhy
 *
 */
@HawkConfigManager.XmlResource(file = "activity/newYearStore390/newYearStore390_discount.xml")
public class NewYearStoreDiscountCfg extends HawkConfigBase {
    @Id
    private final int id;
    /**
     * 触发满减的金条金额
     */
    private final String discountTriggerValue;
    /**
     * 减少的金额
     */
    private final String discountReduceValue;
    /**
     * 最大挡位的标识
     */
    private final int maxGear;

    private long discountTrigger;
    private long discountReduce;

    public NewYearStoreDiscountCfg() {
        id = 0;
        discountTriggerValue = "";
        discountReduceValue = "";
        maxGear = 0;
    }

    @Override
    protected boolean assemble() {
        if (!HawkOSOperator.isEmptyString(discountTriggerValue)) {
            String[] triggerValue = discountTriggerValue.split("_");
            discountTrigger = Integer.parseInt(triggerValue[2]);
        }
        if (!HawkOSOperator.isEmptyString(discountReduceValue)) {
            String[] triggerValue = discountReduceValue.split("_");
            discountReduce = Integer.parseInt(triggerValue[2]);
        }
        return super.assemble();
    }

    public int getId() {
        return id;
    }

    public long getDiscountTriggerValue() {
        return discountTrigger;
    }

    public long getDiscountReduceValue() {
        return discountReduce;
    }

    public int getMaxGear() {
        return maxGear;
    }
}