package com.hawk.activity.type.impl.alliancerush.entity;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import org.hawk.collection.ConcurrentHashSet;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 联盟冲刺活动数据
 *
 * @author Frank
 * @date 2025/9/8
 */
public class AllianceRushActivityData {
    /** 活动期数 */
    private volatile int termId;

    /** 参加过冲刺活动的成员id */
    private Set<String> particateMemberIds = new ConcurrentHashSet<>();

    /** 联盟总积分 */
    private AtomicInteger alliancePoints;

    /** 以上数据对应的json key */
    private static final String KEY_TERM_ID = "a";
    private static final String KEY_PARTICATE_MEMBER_IDS = "b";
    private static final String KEY_ALLIANCE_POINTS = "c";

    public AllianceRushActivityData() {
        this.termId = 0;
        this.particateMemberIds = new HashSet<>();
        this.alliancePoints = new AtomicInteger(0);
    }

    public static AllianceRushActivityData valueOf(String jsonStr) {
        AllianceRushActivityData result = new AllianceRushActivityData();
        result.deserialize(jsonStr);
        return result;
    }

    public String serialize() {
        JSONObject obj = new JSONObject();
        obj.put(KEY_TERM_ID, termId);
        obj.put(KEY_PARTICATE_MEMBER_IDS, JSON.toJSON(particateMemberIds));
        obj.put(KEY_ALLIANCE_POINTS, alliancePoints.get());
        return obj.toJSONString();
    }

    public void deserialize(String serialiedStr) {
        JSONObject obj = JSONObject.parseObject(serialiedStr);
        this.termId = obj.getIntValue(KEY_TERM_ID);
        obj.getJSONArray(KEY_PARTICATE_MEMBER_IDS).stream().map(Object::toString).forEach(this.particateMemberIds::add);
        int points = obj.getIntValue(KEY_ALLIANCE_POINTS);
        this.alliancePoints.set(points);
    }

    public Set<String> getParticateMemberIds() {
        return particateMemberIds;
    }

    public int getAlliancePoints() {
        return alliancePoints.get();
    }

    public void incAlliancePoints(int addAlliancePoints) {
        this.alliancePoints.addAndGet(addAlliancePoints);
    }

    public void setAlliancePoints(int alliancePoints) {
        this.alliancePoints.set(alliancePoints);
    }

    public int getTermId() {
        return termId;
    }

    public void setTermId(int termId) {
        this.termId = termId;
    }

}
