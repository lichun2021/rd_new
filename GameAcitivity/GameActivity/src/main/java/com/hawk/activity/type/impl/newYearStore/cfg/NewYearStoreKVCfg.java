package com.hawk.activity.type.impl.newYearStore.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkTime;

import java.util.ArrayList;
import java.util.List;

/**
 * 新春扫货活动常量配置
 * @author zhy
 *
 */
@HawkConfigManager.KVResource(file = "activity/newYearStore390/newYearStore390_const.xml")
public class NewYearStoreKVCfg extends HawkConfigBase {

	/**
	 * 不刷新商品的数量
	 */
	private final int fixedItemsValue;

	/**
	 * 刷新的商品的数量
	 */
	private final int randomItemsValue;

	/**
	 * 可以购买商品的时间段
	 */
	private final String bugTime;

	/**
	 * 刷新/补货的时间
	 */
	private final String addItemsTime;
	/**
	 * 刷新/补货的时间
	 */
	private final int serverDelay;

	private final int multipleDrawLimitValue;

	private final List<long[]> buyTimeArrList = new ArrayList<>();

	/**
	 * 单例
	 */
	private static NewYearStoreKVCfg instance;

	/**
	 * 获取单例
	 * 
	 * @return
	 */
	public static NewYearStoreKVCfg getInstance() {
		return instance;
	}

	/**
	 * 构造
	 */
	public NewYearStoreKVCfg() {
		fixedItemsValue = 0;
		randomItemsValue = 0;
		bugTime = "";
		addItemsTime = "";
		serverDelay = 0;
		multipleDrawLimitValue = 0;
	}

	public int getFixedItemsValue() {
		return fixedItemsValue;
	}

	public int getRandomItemsValue() {
		return randomItemsValue;
	}

	public String getBugTime() {
		return bugTime;
	}

	public String getAddItemsTime() {
		return addItemsTime;
	}

	public List<long[]> getBuyTimeArrList() {
		return buyTimeArrList;
	}

	@Override
	protected boolean assemble() {
		String timeBase = HawkTime.formatNowTime("yyyy-MM-dd");
		long am0Time = HawkTime.getAM0Date().getTime();
		String[] ranges = bugTime.split(",");
		for (String range : ranges) {
			String[] timeArr = range.split("-");
			String[] arr1 = timeArr[0].split(":");
			String[] arr2 = timeArr[1].split(":");
			String time1 = timeBase + " " + (arr1.length > 2 ? timeArr[0] : (timeArr[0] + ":00"));
			String time2 = timeBase + " " + (arr2.length > 2 ? timeArr[1] : (timeArr[1] + ":00"));
			long time1Long = HawkTime.parseTime(time1);
			long time2Long = HawkTime.parseTime(time2);
			if (time1Long >= time2Long) {
				return false;
			}
			long[] msArr = new long[2];
			msArr[0] = time1Long - am0Time;
			msArr[1] = time2Long - am0Time;
			buyTimeArrList.add(msArr);
		}
		instance = this;
		return true;
	}

	public boolean checkBuyTimeRange(long time) {
		long am0Time = HawkTime.getAM0Date().getTime();
		for (long[] msArr : buyTimeArrList) {
			if (time >= am0Time + msArr[0] && time <= am0Time + msArr[1]) {
				return true;
			}
		}
		return false;
	}

	public int getServerDelay() {
		return serverDelay;
	}

	public int getMultipleDrawLimitValue() {
		return multipleDrawLimitValue;
	}
}