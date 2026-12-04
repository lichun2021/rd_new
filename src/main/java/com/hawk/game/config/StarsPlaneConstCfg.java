package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/** Recovered ab19 star-plane configuration; business rules are implemented separately. */
@HawkConfigManager.KVResource(file = "xml/stars_plane_const.xml")
public class StarsPlaneConstCfg extends HawkConfigBase {
    private final int planNum;
    private final int unlockBaseLevel;
    private final int unlockSlot1;
    private final int unlockSlot2;
    private final int unlockSlot3;
    public StarsPlaneConstCfg() {
        planNum = 0;
        unlockBaseLevel = 0;
        unlockSlot1 = 0;
        unlockSlot2 = 0;
        unlockSlot3 = 0;
    }
    public int getPlanNum() { return planNum; }
    public int getUnlockBaseLevel() { return unlockBaseLevel; }
    public int getUnlockSlot1() { return unlockSlot1; }
    public int getUnlockSlot2() { return unlockSlot2; }
    public int getUnlockSlot3() { return unlockSlot3; }
    @Override protected boolean checkValid() { return planNum > 0 && unlockBaseLevel > 0 && unlockSlot1 > 0 && unlockSlot2 >= unlockSlot1 && unlockSlot3 >= unlockSlot2; }
}
