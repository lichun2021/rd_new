package com.hawk.activity.event.impl;

import com.hawk.activity.event.ActivityEvent;

/**
 * 联盟冲刺活动-个人积分变化事件
 *
 * @author Frank
 * @date 2025年09月12日
 */
public class AllianceRushPersonalScoreEvent extends ActivityEvent {

    private int totalScore;

    public AllianceRushPersonalScoreEvent() {
        super(null);
    }

    public AllianceRushPersonalScoreEvent(String playerId, int totalScore) {
        super(playerId);
        this.totalScore = totalScore;
    }

    public int getTotalScore() {
        return totalScore;
    }

}
