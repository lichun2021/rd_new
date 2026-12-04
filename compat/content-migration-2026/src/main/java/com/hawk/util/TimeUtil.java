/*
 * Decompiled with CFR 0.152.
 */
package com.hawk.util;

import java.util.Calendar;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.hawk.os.HawkTime;

public class TimeUtil {
    /** Authored hour boundary in HawkTime's server timezone, retaining DST overlap offset. */
    public static long getHourTime(long milliseconds) {
        return Instant.ofEpochMilli(milliseconds)
            .atZone(HawkTime.getCalendar(false).getTimeZone().toZoneId())
            .truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli();
    }

    public static boolean isNeedReset(int resetHour, long now, long lastResetTime) {
        Calendar calendar = HawkTime.getCalendar(true);
        calendar.set(11, resetHour);
        calendar.set(12, 0);
        calendar.set(13, 0);
        calendar.set(14, 0);
        long todayResetTime = calendar.getTimeInMillis();
        if (now < todayResetTime) {
            calendar.add(6, -1);
            long yesterdayResetTime = calendar.getTimeInMillis();
            return lastResetTime < yesterdayResetTime;
        }
        return lastResetTime < todayResetTime;
    }
}

