package com.hawk.game.config;

import com.alibaba.fastjson.JSONObject;
import org.hawk.config.HawkConfigBase;
import com.hawk.game.util.authoredconfig.OptionalAuthoredPolicy;
import com.hawk.game.util.authoredconfig.AnniversaryThemePolicyRow;

/** Local Cocos theme scheduling adapter. Epoch seconds; no inferred event dates. */
public class AnniversaryThemeCfg extends HawkConfigBase {
    private static final OptionalAuthoredPolicy<AnniversaryThemeCfg> POLICY =
        new OptionalAuthoredPolicy<>(AnniversaryThemePolicyRow.class, AnniversaryThemeCfg::valid, "xml/anniversary8_theme.xml");
    @Id private final int id;
    private final int enabled;
    private final long startTime;
    private final long endTime;
    private final int loginThemeEnabled;
    private final int cityThemeEnabled;
    private final int cacheSeconds;
    public AnniversaryThemeCfg() {
        id = -1; enabled = -1; startTime = -1; endTime = -1;
        loginThemeEnabled = -1; cityThemeEnabled = -1; cacheSeconds = -1;
    }
    private static boolean flag(int n) { return n == 0 || n == 1; }
    public boolean valid() {
        boolean scheduleValid = enabled == 0
            ? ((startTime == 0 && endTime == 0) || (startTime > 0 && endTime > startTime))
            : (startTime > 0 && endTime > startTime);
        return id == 1 && flag(enabled) && flag(loginThemeEnabled) && flag(cityThemeEnabled)
            && cacheSeconds >= 60 && cacheSeconds <= 86400
            && startTime >= 0 && endTime >= 0 && endTime <= 4102444800L
            && scheduleValid;
    }
    @Override protected boolean checkValid() { return valid(); }
    public static AnniversaryThemeCfg get() { return POLICY.get(); }
    public static AnniversaryThemeCfg reload() { return POLICY.reload(); }
    public boolean activeAt(long now) { return valid() && enabled == 1 && now >= startTime && now < endTime; }
    public static void appendClientConfig(JSONObject json, long serverSeconds) {
        appendClientConfig(json, get(), serverSeconds);
    }
    public static void appendClientConfig(JSONObject json, AnniversaryThemeCfg cfg, long serverSeconds) {
        boolean active = cfg != null && cfg.activeAt(serverSeconds);
        json.put("anniversary8_enabled", cfg == null ? 0 : cfg.enabled);
        json.put("anniversary8_start_time", cfg == null ? 0 : cfg.startTime);
        json.put("anniversary8_end_time", cfg == null ? 0 : cfg.endTime);
        json.put("anniversary8_login_theme_enabled", cfg == null ? 0 : cfg.loginThemeEnabled);
        json.put("anniversary8_city_theme_enabled", cfg == null ? 0 : cfg.cityThemeEnabled);
        json.put("anniversary8_cache_seconds", cfg == null ? 21600 : cfg.cacheSeconds);
        json.put("anniversary8_server_time", serverSeconds);
        json.put("anniversary8_active", active ? 1 : 0);
    }
}
