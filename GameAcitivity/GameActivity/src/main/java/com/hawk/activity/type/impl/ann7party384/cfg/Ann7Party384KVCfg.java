package com.hawk.activity.type.impl.ann7party384.cfg;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;
import org.hawk.os.HawkTime;
import com.hawk.serialize.string.SerializeHelper;

/**
 * 7周年聚会活动
 * 
 * @author lating
 */
@HawkConfigManager.KVResource(file = "activity/act_ann7party384/act_ann7party384_const.xml")
public class Ann7Party384KVCfg extends HawkConfigBase {
	
	/** 服务器开服延时开启活动时间；单位：秒 */
	private final int serverDelay;

	/** 开房道具三段式 */
	private final String openPartyRoomItem;
	
	/** 参与道具三段式 */
	private final String inPartyRoomItem;

	/** 每个玩家每天可开启聚会次数 */
	private final int openPartyRoomValueLimit;

	/** 每个玩家每日可参与次数 */
	private final int inPartyRoomValueLimit;

	/** 每个玩家作为房客放弃奖励次数 */
	private final int partyRoomGiveupLimit;

	/** 房间内其他成员数量 */
	private final int partyRoomMaxValue;
	/** 成功聚会后每邀请一个玩家给房主奖励 */
	private final String homeownerGetAward;

	/** 房间开启x分钟后提示 邀请弹窗 */
	private final int roomTips1Times;
	
	/** 房间开启x分钟后 解散房间 */
	private final int roomTips2Times;
	/** 分享cd：秒（按房间走） */
	private final int shareCD;
	
	/** 开始x秒后自动开始聚会 （玩家自动开启，或是机器人房间，10后自动进入轮次） */
	private final int autoPartyTime;

	/** 公开聚会房间后x秒接收玩家 */
	private final int receivePlayerTime;
	
	/** 每轮act_anniversary7party384_reward表 mustShow出现数量 */
	/** 1,2,3,2 */
	private final String goodRewardShowValue;
	
	/** 每轮开奖时间 秒 （选取奖励的时间） */
	private final int openRewardTimes;
	/** 每轮开奖的等待时间 秒 （不可选，只展示的时间） */
	private final int openRewardWaitTimes;
	
	/** 每轮奖励箱子数量 */
	private final int rewardBoxLimit;
	/** 奖励轮数 */
	private final int rewardRoundLimit;
	/** 作为房主可获得奖励数量 */
	private final int homeownerGetBoxLimit;
	/** 作为房客可获得奖励数量 */
	private final int lodgerGetBoxLimit;
	
	/** 检测房主机器人生成时间 单位s */
	private final int createRobotTime;
	
	/** 生成房客机器人检测时间 单位s  */
	private final int createRobotGuestTime;
	
	/** 邀请好友cd：秒 （被拒绝60s后可重发）  */ 
	private final int friendCD;
	
	/** 房主单日可获得好友邀请礼物上限 */
	private final int friendGiftLimit;
	
	/** 房主单日获得箱子奖励上限 */
	private final int homeownerDaliyGetLimit;
	
	/** 房客单日获得箱子奖励上限 */
	private final int lodgerDaliyGetLimit;
	/**
	 * 活动开启时间（时间段范围内才可以开房间）
	 */
	private final String actOpenTimeperiod;
	
	/** 活动结束前x分钟 不可开启房间，购买道具 */
	private final int buyItemLimit;
	
	/** 随机分组的服务器组数 */
	private final int serverGroup;
	
	/** 单个房间房主发出邀请的数量上限 */
	private final int roomInviteLimit;
	/** 单个玩家发出加入房间申请的房间数上限 */
	private final int joinApplyLimit;
	/** 一组服务器同时可开启的房间数上限 */
	private final int serverGroupRoomLimit;
	/** 排队人数上限 */
	private final int queuePlayerLimit;
	/**
	 * 一个房间申请加入的人员上限
	 */
	private final int roomJoinApplyLimitCount;
	/**
	 * 未加入房间的玩家打开参加聚会的界面，最多可以看到多少个可加入的房间信息
	 */
	private final int showRoomValueLimit;
	
	/**
	 * 解锁基地等级
	 */
	private final int baseOpenLevelLimit;
	
	/** 机器人使用的头像 */
	private final String portraitImg;
	
	/** 机器人使用的头像 */
	private final String portraitFrame;
	
	/** 最少需要x个房客才能开启房间 */
	private final int needLodgerValueLimit;

	/** 每个玩家作为房客可领取奖励次数 */
	private final int partyRoomGetLodgerAwardLimit;
	
	/**
	 * 退出排队队列后，要重新加入排队的冷却时间（单位s）
	 */
	private final int queueCd;
	
	
	private Map<Integer, Integer> roundGoodRewardCountMap = new HashMap<>();
	
	private List<long[]> actOpenTimeperiodList = new ArrayList<>();
	
	private List<Integer> portraitImgList = new ArrayList<>();
	private List<Integer> portraitFrameList = new ArrayList<>();
	
	/**
	 * 单例
	 */
	private static Ann7Party384KVCfg instance;

	/**
	 * 获取单例
	 * @return
	 */
	public static Ann7Party384KVCfg getInstance() {
		return instance;
	}

	public Ann7Party384KVCfg() {
		serverDelay = 0;
		openPartyRoomItem = "";
		inPartyRoomItem = "";
		openPartyRoomValueLimit = 0;
		inPartyRoomValueLimit = 0;
		partyRoomGiveupLimit = 0;
		partyRoomMaxValue = 0;
		homeownerGetAward = "";
		roomTips1Times = 0;
		roomTips2Times = 0;
		shareCD = 0;
		autoPartyTime = 0;
		receivePlayerTime = 0;
		goodRewardShowValue = "";
		openRewardTimes = 0;
		openRewardWaitTimes = 0;
		rewardBoxLimit = 0;
		rewardRoundLimit = 0;
		homeownerGetBoxLimit = 0;
		lodgerGetBoxLimit = 0;
		createRobotTime = 0;
		createRobotGuestTime = 0;
		friendCD = 0;
		friendGiftLimit = 0;
		homeownerDaliyGetLimit = 0;
		lodgerDaliyGetLimit = 0;
		actOpenTimeperiod = "";
		buyItemLimit = 0;
		serverGroup = 0;
		roomInviteLimit = 10;
		joinApplyLimit = 10;
		serverGroupRoomLimit = 10;
		queuePlayerLimit = 10;
		roomJoinApplyLimitCount = 15;
		showRoomValueLimit = 0;
		baseOpenLevelLimit = 5;
		portraitImg = "";
		portraitFrame = "";
		needLodgerValueLimit = 3;
		partyRoomGetLodgerAwardLimit = 110;
		queueCd = 0;
	}
	
	public boolean assemble() {
		if (homeownerDaliyGetLimit % (homeownerGetBoxLimit * rewardRoundLimit) != 0 || homeownerDaliyGetLimit / (homeownerGetBoxLimit * rewardRoundLimit) != openPartyRoomValueLimit) {
			HawkLog.logPrintln("config error, homeownerDaliyGetLimit: {}, homeownerGetBoxLimit: {}, rewardRoundLimit: {}", homeownerDaliyGetLimit, homeownerGetBoxLimit, rewardRoundLimit);
			return false;
		}
		
		if (lodgerDaliyGetLimit % (lodgerGetBoxLimit * rewardRoundLimit) != 0 || lodgerDaliyGetLimit / (lodgerGetBoxLimit * rewardRoundLimit) != partyRoomGetLodgerAwardLimit) {
			HawkLog.logPrintln("config error, lodgerDaliyGetLimit: {}, lodgerGetBoxLimit: {}, rewardRoundLimit: {}", lodgerDaliyGetLimit, lodgerGetBoxLimit, rewardRoundLimit);
			return false;
		}
		
		String[] goodRewardArray = goodRewardShowValue.split(",");
		for (int round = 1; round <= goodRewardArray.length; round++) {
			roundGoodRewardCountMap.put(round, Integer.parseInt(goodRewardArray[round - 1]));
		}
		
		String timeBase = HawkTime.formatNowTime("yyyy-MM-dd");
		long am0Time = HawkTime.getAM0Date().getTime();
		String[] timeArr = actOpenTimeperiod.split(";");
		for (String str : timeArr) {
			String[] arr = str.split("-");
			String[] arr1 = arr[0].split(":");
			String[] arr2 = arr[1].split(":");
			String time1 = timeBase + " " + (arr1.length > 2 ? arr[0] : (arr[0] + ":00"));
			String time2 = timeBase + " " + (arr2.length > 2 ? arr[1] : (arr[1] + ":00"));
			long time1Long = HawkTime.parseTime(time1);
			long time2Long = HawkTime.parseTime(time2);
			if (time1Long >= time2Long) {
				return false;
			}
			long[] msArr = new long[2];
			msArr[0] = time1Long - am0Time;
			msArr[1] = time2Long - am0Time;
			actOpenTimeperiodList.add(msArr);
		}
		
		portraitImgList = SerializeHelper.stringToList(Integer.class, portraitImg, ",");
		portraitFrameList = SerializeHelper.stringToList(Integer.class, portraitFrame, ",");
		
		instance = this;
		return true;
	}
	
	public List<Integer> getPortraitImgList() {
		return portraitImgList;
	}

	public List<Integer> getPortraitFrameList() {
		return portraitFrameList;
	}

	public List<long[]> getActOpenTimeperiodList() {
		return actOpenTimeperiodList;
	}
	
	public boolean checkTimeRange() {
		long time = HawkTime.getMillisecond();
		long am0Time = HawkTime.getAM0Date().getTime();
		for (long[] msArr : actOpenTimeperiodList) {
			if (time >= am0Time + msArr[0] && time <= am0Time + msArr[1]) {
				return true;
			}
		}
		return false;
	}
	
	public int getGoodRewardCount(int round) {
		return roundGoodRewardCountMap.getOrDefault(round, 0);
	}
	
	public long getServerDelay() {
		return serverDelay * 1000L;
	}

	public String getOpenPartyRoomItem() {
		return openPartyRoomItem;
	}

	public String getInPartyRoomItem() {
		return inPartyRoomItem;
	}

	public int getOpenPartyRoomValueLimit() {
		return openPartyRoomValueLimit;
	}

	public int getInPartyRoomValueLimit() {
		return inPartyRoomValueLimit;
	}

	public int getPartyRoomGiveupLimit() {
		return partyRoomGiveupLimit;
	}

	public int getPartyRoomMaxValue() {
		return partyRoomMaxValue;
	}

	public String getHomeownerGetAward() {
		return homeownerGetAward;
	}

	public int getRoomTips1Times() {
		return roomTips1Times;
	}

	public long getRoomTips2Times() {
		return roomTips2Times * HawkTime.MINUTE_MILLI_SECONDS;
	}

	public long getShareCD() {
		return shareCD * 1000L;
	}

	public long getAutoPartyTime() {
		return autoPartyTime * 1000L;
	}

	public long getReceivePlayerTime() {
		return receivePlayerTime * 1000L;
	}

	public String getGoodRewardShowValue() {
		return goodRewardShowValue;
	}

	public long getOpenRewardTime() {
		return openRewardTimes * 1000L;
	}

	public int getOpenRewardWaitTimes() {
		return openRewardWaitTimes;
	}
	
	public long getRoundTime() {
		return (openRewardTimes + openRewardWaitTimes) * 1000L;
	}

	public int getRewardBoxLimit() {
		return rewardBoxLimit;
	}

	public int getRewardRoundLimit() {
		return rewardRoundLimit;
	}

	public int getHomeownerGetBoxLimit() {
		return homeownerGetBoxLimit;
	}

	public int getLodgerGetBoxLimit() {
		return lodgerGetBoxLimit;
	}

	public long getCreateRobotTime() {
		return createRobotTime * 1000L;
	}
	
	public long getCreateRobotGuestTime() {
		return createRobotGuestTime * 1000L;
	}

	public int getFriendCD() {
		return friendCD;
	}

	public int getFriendGiftLimit() {
		return friendGiftLimit;
	}

	public int getHomeownerDaliyGetLimit() {
		return homeownerDaliyGetLimit;
	}

	public int getLodgerDaliyGetLimit() {
		return lodgerDaliyGetLimit;
	}

	public String getActOpenTimeperiod() {
		return actOpenTimeperiod;
	}

	public long getBuyItemLimit() {
		return buyItemLimit * HawkTime.MINUTE_MILLI_SECONDS;
	}

	public int getServerGroup() {
		return serverGroup;
	}

	public int getRoomInviteLimit() {
		return roomInviteLimit;
	}

	public int getJoinApplyLimit() {
		return joinApplyLimit;
	}

	public int getGroupRoomLimit() {
		return serverGroupRoomLimit;
	}

	public int getQueuePlayerLimit() {
		return queuePlayerLimit;
	}
	
	public int getRoomJoinApplyLimitCount() {
		return roomJoinApplyLimitCount;
	}

	public int getShowRoomValueLimit() {
		return showRoomValueLimit;
	}
	
	public int getBaseOpenLevelLimit() {
		return baseOpenLevelLimit;
	}
	
	public int getNeedLodgerValueLimit() {
		return needLodgerValueLimit;
	}

	public int getPartyRoomGetLodgerAwardLimit() {
		return partyRoomGetLodgerAwardLimit;
	}
	
	public long getQueueCd() {
		return queueCd * 1000L;
	}
}