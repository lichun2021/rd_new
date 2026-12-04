package com.hawk.activity.type.impl.armourImmort.cfg;

import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;

import com.google.common.collect.ImmutableMap;
import com.hawk.serialize.string.SerializeHelper;

/**
 * @author richard
 */
@HawkConfigManager.XmlResource(file = "activity/armourImmortAct388/armourImmortAct388_awardPool.xml", autoLoad=false, loadParams="378")
public class ArmourImmortAwardPoolCfg extends HawkConfigBase {
    @Id
    private final int id;

    private final int awardId;
    
    
    private final String upCondition;
    //"1001_1,1002_1"
    private final String openCondition;
    
    private Map<Integer,Integer> upConditonMap;
    private Map<Integer,Integer> openConditonMap;

    public ArmourImmortAwardPoolCfg() {
        id = 0;
        awardId = 0;
        upCondition = "";
        openCondition = "";
    }

    @Override
    protected boolean assemble() {
    	Map<Integer,Integer> openConditonMapTemp = SerializeHelper.stringToMap(this.openCondition, 
    			Integer.class, Integer.class, SerializeHelper.ATTRIBUTE_SPLIT, SerializeHelper.BETWEEN_ITEMS);
    	this.openConditonMap =ImmutableMap.copyOf(openConditonMapTemp);
    	
    	
    	Map<Integer,Integer> upConditonMapTemp = SerializeHelper.stringToMap(this.upCondition, 
    			Integer.class, Integer.class, SerializeHelper.ATTRIBUTE_SPLIT, SerializeHelper.BETWEEN_ITEMS);
    	this.upConditonMap =ImmutableMap.copyOf(upConditonMapTemp);
    	return true;
    }
    
    
    @Override
    protected final boolean checkValid() {
        return super.checkValid();
    }
    
    
    public int getId() {
        return id;
    }


    
    public int getAwardId() {
		return awardId;
	}
    
    public Map<Integer, Integer> getUpConditonMap() {
		return upConditonMap;
	}
    
    public Map<Integer, Integer> getOpenConditonMap() {
		return openConditonMap;
	}
   

}
