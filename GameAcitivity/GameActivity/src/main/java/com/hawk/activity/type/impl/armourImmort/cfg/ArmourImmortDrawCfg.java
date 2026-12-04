package com.hawk.activity.type.impl.armourImmort.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

/**
 * @author richard
 */
@HawkConfigManager.XmlResource(file = "activity/armourImmortAct388/armourImmortAct388_draw.xml", autoLoad=false, loadParams="378")
public class ArmourImmortDrawCfg extends HawkConfigBase {
    @Id
    private final int id;

    /**
     * 1钥匙  2升级 3奖励+1
     */
    private final int type;
    
    /**
     * 消耗
     */
    private final int weight;
    
   

    public ArmourImmortDrawCfg() {
        id = 0;
        type = 0;
        weight = 0;
    }

    @Override
    protected boolean assemble() {
    	return true;
    }
    
    
    @Override
    protected final boolean checkValid() {
        return super.checkValid();
    }
    
    
    public int getId() {
        return id;
    }


    
    public int getType() {
		return type;
	}
    
    public int getWeight() {
		return weight;
	}
    
   

}
