package com.hawk.activity.type.impl.alliancerush.cfg;

import com.hawk.activity.config.IActivityTimeCfg;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.os.HawkTime;

/**
 * 联盟 Rush 时间配置
 *
 * @author XmlToJavaConverter Tool
 * @since 2025-09-09
 */
@HawkConfigManager.XmlResource(file = "activity/alliance_rush/alliance_rush_time.xml")
public class AllianceRushTimeCfg extends HawkConfigBase implements IActivityTimeCfg {
     // auto generated fields define begin
    /** 活动期数*/
    @Id
    private final int termId;

    /** 预览时间*/
    private final String showTime;

    /** 开启时间*/
    private final String startTime;

    /** 结束时间*/
    private final String endTime;

    /** 消失时间*/
    private final String hiddenTime;
    // auto generated fields define end

   // assemble fields define start
    private long showTimeValue;
    private long startTimeValue;
    private long endTimeValue;
    private long hiddenTimeValue;
   // assemble fields define end

    public AllianceRushTimeCfg() {
        // auto generated fields init begin
        this.termId = 0;
            
        this.showTime = "";    
        this.startTime = "";    
        this.endTime = "";    
        this.hiddenTime = "";    
        // auto generated fields init end

        // assemble fields init start

        // assemble fields init end
    }
    
    public int getTermId() {
        return termId;
    }
    
    public String getShowTime() {
        return showTime;
    }
    
    public String getStartTime() {
        return startTime;
    }
    
    public String getEndTime() {
        return endTime;
    }
    
    public String getHiddenTime() {
        return hiddenTime;
    }

    @Override
    public long getShowTimeValue() {
        return showTimeValue;
    }

    @Override
    public long getStartTimeValue() {
        return startTimeValue;
    }

    @Override
    public long getEndTimeValue() {
        return endTimeValue;
    }

    @Override
    public long getHiddenTimeValue() {
        return hiddenTimeValue;
    }

    @Override
    protected boolean assemble() {
        showTimeValue = HawkTime.parseTime(showTime);
        startTimeValue = HawkTime.parseTime(startTime);
        endTimeValue = HawkTime.parseTime(endTime);
        hiddenTimeValue = HawkTime.parseTime(hiddenTime);
        return true;
    }

    @Override
    protected boolean checkValid() {
        return checkTimeCfgValid(this.getClass());
    }

}