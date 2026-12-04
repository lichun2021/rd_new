package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/** Recovered ab19 star-plane configuration; business rules are implemented separately. */
@HawkConfigManager.XmlResource(file = "xml/stars_plane_fighter_level_plan.xml")
public class StarsPlaneFighterLevelCfg extends HawkConfigBase {
    private final String baseAttrs;
    private final String costItems;
    private final String fixedAttr;
    @Id
    private final int id;
    private final int level;
    private final int planId;
    private final int power;
    public StarsPlaneFighterLevelCfg() {
        baseAttrs = "";
        costItems = "";
        fixedAttr = "";
        id = 0;
        level = 0;
        planId = 0;
        power = 0;
    }
    public String getBaseAttrs() { return baseAttrs; }
    public String getCostItems() { return costItems; }
    public String getFixedAttr() { return fixedAttr; }
    public int getId() { return id; }
    public int getLevel() { return level; }
    public int getPlanId() { return planId; }
    public int getPower() { return power; }
    @Override protected boolean checkValid() { return id > 0; }
}
