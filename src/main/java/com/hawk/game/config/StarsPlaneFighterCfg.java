package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/** Recovered ab19 star-plane configuration; business rules are implemented separately. */
@HawkConfigManager.XmlResource(file = "xml/stars_plane_fighter.xml")
public class StarsPlaneFighterCfg extends HawkConfigBase {
    private final String appearance;
    private final String citySpine;
    private final String fragmentItemId;
    private final String icon;
    @Id
    private final int id;
    private final int levelPlanId;
    private final String maxIcon;
    private final String name;
    private final int quality;
    private final String shareIcon;
    private final String shareMaxIcon;
    private final int skillPlanId;
    private final int starPlanId;
    private final int unlockFragmentCount;
    public StarsPlaneFighterCfg() {
        appearance = "";
        citySpine = "";
        fragmentItemId = "";
        icon = "";
        id = 0;
        levelPlanId = 0;
        maxIcon = "";
        name = "";
        quality = 0;
        shareIcon = "";
        shareMaxIcon = "";
        skillPlanId = 0;
        starPlanId = 0;
        unlockFragmentCount = 0;
    }
    public String getAppearance() { return appearance; }
    public String getCitySpine() { return citySpine; }
    public String getFragmentItemId() { return fragmentItemId; }
    public String getIcon() { return icon; }
    public int getId() { return id; }
    public int getLevelPlanId() { return levelPlanId; }
    public String getMaxIcon() { return maxIcon; }
    public String getName() { return name; }
    public int getQuality() { return quality; }
    public String getShareIcon() { return shareIcon; }
    public String getShareMaxIcon() { return shareMaxIcon; }
    public int getSkillPlanId() { return skillPlanId; }
    public int getStarPlanId() { return starPlanId; }
    public int getUnlockFragmentCount() { return unlockFragmentCount; }
    @Override protected boolean checkValid() { return id > 0; }
}
