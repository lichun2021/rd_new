package com.hawk.activity.type.impl.newYearStore.cfg;

import com.hawk.serialize.string.SerializeHelper;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkOSOperator;

import java.util.ArrayList;
import java.util.List;

/**
 * 新春扫货商店推荐折扣组合配置
 * @author zhy
 *
 */
@HawkConfigManager.XmlResource(file = "activity/newYearStore390/newYearStore390_plans.xml")
public class NewYearStorePlansCfg extends HawkConfigBase {
	@Id
	private final int id;
	/**
	 * 推荐商品组合
	 */
	private final String shopId;
	private final List<Integer> shopList = new ArrayList<>();

	public NewYearStorePlansCfg() {
		id = 0;
		shopId = "";
	}

	@Override
	protected boolean assemble() {
		if(!HawkOSOperator.isEmptyString(shopId)){
			for (String shopId : shopId.split(SerializeHelper.BETWEEN_ITEMS)) {
				shopList.add(Integer.parseInt(shopId));
			}
		}
		return super.assemble();
	}

	public List<Integer> getShopList() {
		return shopList;
	}

	public int getId() {
		return id;
	}

	public String getShopId() {
		return shopId;
	}
}