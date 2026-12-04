package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/** Recovered ab19 star-plane configuration; business rules are implemented separately. */
@HawkConfigManager.XmlResource(file = "xml/stars_plane_fighter_star_plan.xml")
public class StarsPlaneFighterStarCfg extends HawkConfigBase {
    private final double baseAttrsRate;
    private final int costNumber;
    @Id
    private final int id;
    private final int planId;
    private final int power;
    private final int stage;
    private final String starAttr;
    private final int stars;
    public StarsPlaneFighterStarCfg() {
        baseAttrsRate = 0;
        costNumber = 0;
        id = 0;
        planId = 0;
        power = 0;
        stage = 0;
        starAttr = "";
        stars = 0;
    }
    public double getBaseAttrsRate() { return baseAttrsRate; }
    public int getCostNumber() { return costNumber; }
    public int getId() { return id; }
    public int getPlanId() { return planId; }
    public int getPower() { return power; }
    public int getStage() { return stage; }
    public String getStarAttr() { return starAttr; }
    public int getStars() { return stars; }
    @Override protected boolean checkValid() { return id > 0; }
}
