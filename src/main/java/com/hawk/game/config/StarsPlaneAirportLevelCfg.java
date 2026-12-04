package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/** Recovered ab19 star-plane configuration; business rules are implemented separately. */
@HawkConfigManager.XmlResource(file = "xml/stars_plane_airport_level.xml")
public class StarsPlaneAirportLevelCfg extends HawkConfigBase {
    private final String attrs;
    private final String costItems;
    @Id
    private final int id;
    private final int power;
    public StarsPlaneAirportLevelCfg() {
        attrs = "";
        costItems = "";
        id = 0;
        power = 0;
    }
    public String getAttrs() { return attrs; }
    public String getCostItems() { return costItems; }
    public int getId() { return id; }
    public int getPower() { return power; }
    @Override protected boolean checkValid() { return id > 0; }
}
