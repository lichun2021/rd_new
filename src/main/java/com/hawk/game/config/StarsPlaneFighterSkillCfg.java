package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/** Recovered ab19 star-plane configuration; business rules are implemented separately. */
@HawkConfigManager.XmlResource(file = "xml/stars_plane_fighter_skill.xml")
public class StarsPlaneFighterSkillCfg extends HawkConfigBase {
    private final String effect;
    @Id
    private final int id;
    private final int level;
    private final int planId;
    private final String skillDesc;
    private final String skillIcon;
    private final String skillName;
    private final int stage;
    private final int star;
    public StarsPlaneFighterSkillCfg() {
        effect = "";
        id = 0;
        level = 0;
        planId = 0;
        skillDesc = "";
        skillIcon = "";
        skillName = "";
        stage = 0;
        star = 0;
    }
    public String getEffect() { return effect; }
    public int getId() { return id; }
    public int getLevel() { return level; }
    public int getPlanId() { return planId; }
    public String getSkillDesc() { return skillDesc; }
    public String getSkillIcon() { return skillIcon; }
    public String getSkillName() { return skillName; }
    public int getStage() { return stage; }
    public int getStar() { return star; }
    @Override protected boolean checkValid() { return id > 0; }
}
