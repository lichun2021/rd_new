package com.hawk.activity.type.impl.armourImmort.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;
import org.hawk.os.HawkRand;
import org.hawk.os.HawkTime;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.helper.RewardHelper;
import com.hawk.activity.item.ActivityReward;
import com.hawk.activity.type.impl.armourImmort.ArmourImmortActivity;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortAwardPoolCfg;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortDrawCfg;
import com.hawk.activity.type.impl.armourImmort.cfg.ArmourImmortKVCfg;
import com.hawk.game.protocol.Activity.ActivityType;
import com.hawk.game.protocol.Activity.PBArmourImmortGame;
import com.hawk.game.protocol.Activity.PBArmourImmortGameCell;
import com.hawk.game.protocol.Reward.RewardItem;
import com.hawk.game.protocol.Reward.RewardOrginType;
import com.hawk.log.Action;

/**
 * @author LENOVO
 *
 */
public class ArmourImmortGameData{
	//游戏ID
	private String gameId;
	//玩家ID
	private String playerId;
	//开始时间
	private long startTime;
	//结束时间
	private long overTime;
	//倍数
	private int multiple;
	//初始宝箱ID
	private int initBox;
	//宝箱ID
	private int curBox;
	//随机转盘信息
	Map<Integer,Integer> randomMap = new HashMap<>();
	//状态0未开始  1已经开局  2结束
	private int state;
	
	
	public ArmourImmortGameData() {
		
	}
	
	
	
	public String getGameId() {
		return gameId;
	}
	public void setGameId(String gameId) {
		this.gameId = gameId;
	}
	
	public String getPlayerId() {
		return playerId;
	}
	public void setPlayerId(String playerId) {
		this.playerId = playerId;
	}
	
	
	
	public long getStartTime() {
		return startTime;
	}
	
	public void setStartTime(long startTime) {
		this.startTime = startTime;
	}
	
	public long getOverTime() {
		return overTime;
	}
	
	public void setOverTime(long overTime) {
		this.overTime = overTime;
	}
	
	public int getMultiple() {
		return multiple;
	}
	
	public void setMultiple(int multiple) {
		this.multiple = multiple;
	}
	
	public int getInitBox() {
		return initBox;
	}
	
	public void setInitBox(int initBox) {
		this.initBox = initBox;
	}
	
	public int getCurBox() {
		return curBox;
	}
	
	public void setCurBox(int curBox) {
		this.curBox = curBox;
	}
	
	public Map<Integer, Integer> getRandomMap() {
		return randomMap;
	}
	
	public int getRandomByPos(int pos){
		return this.randomMap.getOrDefault(pos, 0);
	}

	
	public int getState() {
		return state;
	}
	public void setState(int state) {
		this.state = state;
	}

	
	public boolean gameOver(){
		return this.state == 2;
	}
	
	public boolean gamePlaying(){
		return this.state ==1;
	}
	
	
	public Set<Integer> getRandomIds(){
		Set<Integer> randomIds = new HashSet<>();
		randomIds.addAll(this.randomMap.values());
		return randomIds;
	}
	
	public Map<Integer,Integer> getRandomTypeCount(){
		Map<Integer,Integer> randomMap = new HashMap<>();
		for(int rid : this.randomMap.values()){
			ArmourImmortDrawCfg drawCfg = HawkConfigManager.getInstance().getConfigByKey(ArmourImmortDrawCfg.class, rid);
			if(Objects.nonNull(drawCfg)){
				int cnt = randomMap.getOrDefault(drawCfg.getType(), 0) + 1;
				randomMap.put(drawCfg.getType(), cnt);
			}
		}
		return randomMap;
	}
	
	
	
	public int randomOpen(int pos){
		//位置随机
		int randomRlt = this.posRandom(pos);
		//检查结束
		this.checkGameOver();
		//检查升级
		this.chechLevelUp();
		//返回
		return randomRlt;
	}
	
	public int posRandom(int pos){
		if(!this.gamePlaying()){
			return 0;
		}
		ArmourImmortKVCfg kvcfg = HawkConfigManager.getInstance().getKVInstance(ArmourImmortKVCfg.class);
		if(pos > kvcfg.getGridValue() || pos <= 0){
			return 0;
		}
		Map<ArmourImmortDrawCfg,Integer> ranMap = new HashMap<>();
		Set<Integer> rids = this.getRandomIds();
		ConfigIterator<ArmourImmortDrawCfg> ite = HawkConfigManager.getInstance().getConfigIterator(ArmourImmortDrawCfg.class);
		for(ArmourImmortDrawCfg cfg : ite){
			if(rids.contains(cfg.getId())){
				continue;
			}
			ranMap.put(cfg, cfg.getWeight());
		}
		if(ranMap.isEmpty()){
			return 0;
		}
		ArmourImmortDrawCfg randomCfg = HawkRand.randomWeightObject(ranMap);
		if(Objects.isNull(randomCfg)){
			return 0;
		}
		this.randomMap.put(pos, randomCfg.getId());
		return randomCfg.getId();
	}
	
	
	public void checkGameOver(){
		if(!this.gamePlaying()){
			return;
		}
		ArmourImmortAwardPoolCfg cfg = HawkConfigManager.getInstance().getConfigByKey(ArmourImmortAwardPoolCfg.class, this.curBox);
		if(Objects.isNull(cfg)){
			return;
		}
		ArmourImmortKVCfg kvcfg = HawkConfigManager.getInstance().getKVInstance(ArmourImmortKVCfg.class);
		long curTime = HawkTime.getMillisecond();
		Map<Integer,Integer> randomTypeCountMap = this.getRandomTypeCount();
		Map<Integer,Integer> conditions = cfg.getOpenConditonMap();
		for(Entry<Integer,Integer> entry : conditions.entrySet()){
			int type = entry.getKey();
			int cnt = entry.getValue();
			int hasCnt = randomTypeCountMap.getOrDefault(type, 0);
			if(hasCnt < cnt){
				return;
			}
		}
		//改状态
		this.setState(2);
		//记录时间
		this.setOverTime(curTime);
		//发奖
		List<RewardItem.Builder> awards = new ArrayList<>();
		int awardRandomCount = randomTypeCountMap.getOrDefault(kvcfg.getAddAwardType(), 0) + 1;
		for(int i=1;i<=awardRandomCount;i++){
			List<String> rewardList = ActivityManager.getInstance().getDataGeter().getAwardFromAwardCfg(cfg.getAwardId());
			for (String rewardStr : rewardList) {
	            List<RewardItem.Builder> rewardBuilders = RewardHelper.toRewardItemImmutableList(rewardStr);
	            awards.addAll(rewardBuilders);
	        }
		}
		for(RewardItem.Builder award: awards){
			award.setItemCount(award.getItemCount() * this.multiple);
		}
		if(!awards.isEmpty()){
			Optional<ActivityBase> optional = ActivityManager.getInstance().getActivity(ActivityType.ARMOUR_IMMORT_388_VALUE);
			if(!optional.isPresent()){
				return;
			}
			ArmourImmortActivity activity = (ArmourImmortActivity)optional.get();
			ActivityReward reward = new ActivityReward(awards, Action.ARMOUR_IMMORT_GAME_REWARD);
			reward.setOrginType(RewardOrginType.ARMOUR_IMMORT_GAME_REWARD, activity.getActivityId());
			reward.setAlert(true);
			activity.postReward(playerId, reward, false);
		}
		
	}
	
	
	public void chechLevelUp(){
		if(!this.gamePlaying()){
			return;
		}
		ArmourImmortAwardPoolCfg cfg = HawkConfigManager.getInstance().getConfigByKey(ArmourImmortAwardPoolCfg.class, this.curBox);
		if(Objects.isNull(cfg)){
			return;
		}
		ArmourImmortAwardPoolCfg nextCfg = HawkConfigManager.getInstance().getConfigByKey(ArmourImmortAwardPoolCfg.class, this.curBox + 1);
		if(Objects.isNull(nextCfg)){
			return;
		}
		//升级条件
		Map<Integer,Integer> conditions = cfg.getUpConditonMap();
		//已经有的
		Map<Integer,Integer> randomTypeCountMap = this.getRandomTypeCount();
		//检查是否满足
		for(Entry<Integer,Integer> entry : conditions.entrySet()){
			int type = entry.getKey();
			int cnt = entry.getValue();
			int hasCnt = randomTypeCountMap.getOrDefault(type, 0);
			if(hasCnt < cnt){
				return;
			}
		}
		this.curBox = nextCfg.getId();
	}
	
	
	
	

	public String serializeData() {
		JSONObject obj = new JSONObject();
		obj.put("gameId", this.gameId);
		obj.put("playerId", this.playerId);
		obj.put("startTime", this.startTime);
		obj.put("overTime", this.overTime);
		obj.put("multiple", this.multiple);
		obj.put("initBox", this.initBox);
		obj.put("curBox", this.curBox);
		obj.put("state", this.state);
		if(Objects.nonNull(this.randomMap) && (!this.randomMap.isEmpty())){
			JSONArray arrRandom = new JSONArray();
			for(Map.Entry<Integer, Integer> entry : this.randomMap.entrySet()){
				JSONObject entryObj = new JSONObject();
				entryObj.put("pos", entry.getKey());
				entryObj.put("id", entry.getValue());
				arrRandom.add(entryObj.toJSONString());
			}
			obj.put("randomMap", arrRandom.toJSONString());
		}
		return obj.toJSONString();
	}

	public void unSerializeData(String data) {
		if(HawkOSOperator.isEmptyString(data)){
			return;
		}
		JSONObject obj = JSONObject.parseObject(data);
		this.gameId = obj.getString("gameId");
		this.playerId = obj.getString("playerId");
		this.startTime = obj.getLongValue("startTime");
		this.overTime = obj.getLongValue("overTime");
		this.multiple = obj.getIntValue("multiple");
		this.initBox = obj.getIntValue("initBox");
		this.curBox = obj.getIntValue("curBox");
		this.state = obj.getIntValue("state");
		this.randomMap = new HashMap<>();
		if(obj.containsKey("randomMap")){
			String randomStr = obj.getString("randomMap");
			JSONArray arr = JSONArray.parseArray(randomStr);
			for(int i=0;i<arr.size();i++){
				String str = arr.getString(i);
				JSONObject randomObj = JSONObject.parseObject(str);
				int pos = randomObj.getIntValue("pos");
				int id = randomObj.getIntValue("id");
				this.randomMap.put(pos, id);
			}
		}
	}
	
	
	public PBArmourImmortGame.Builder toBuilder(){
		PBArmourImmortGame.Builder builder = PBArmourImmortGame.newBuilder();
		builder.setStat(this.state);
		if(this.state > 0){
			builder.setMulti(this.multiple);
			builder.setBoxId(this.curBox);
			for(Entry<Integer, Integer> cell : this.randomMap.entrySet()){
				PBArmourImmortGameCell.Builder cb = PBArmourImmortGameCell.newBuilder();
				cb.setCellId(cell.getKey());
				cb.setInfoId(cell.getValue());
				builder.addCells(cb);
			}
		}
		return builder;
	}
	
	
	
}