package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.*;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import com.hawk.game.config.BuildingCfg;
import com.hawk.game.protocol.Const.EffType;

/** Generated balance source: Dev_Tools/ContentMigration2026/general-rules-v1.json (AI authored). */
@HawkConfigManager.XmlResource(file="xml/plant_soldier_general.xml")
public class PlantSoldierGeneralCfg extends HawkConfigBase {
    @Id private final int id;
    private final int soldierType, group, level, frontStage, postStage, frontBuild, frontRank, power;
    private final String buildCost, effect, baseAtkAttr, baseHpAttr;
    private GeneralState.Row row;
    public PlantSoldierGeneralCfg() {
        id=0;soldierType=0;group=0;level=0;frontStage=0;postStage=0;frontBuild=0;frontRank=0;power=0;
        buildCost="";effect="";baseAtkAttr="";baseHpAttr="";
    }
    private static Map<Integer,Integer> values(String source,String separator) {
        Map<Integer,Integer> result=new TreeMap<>();
        if(source!=null && !source.isEmpty()) for(String part:source.split(separator)) {
            String[] pair=part.split("_");
            if(pair.length!=2) throw new IllegalArgumentException("General attribute pair");
            int key=Integer.parseInt(pair[0]), value=Integer.parseInt(pair[1]);
            if(value<0 || result.put(key,value)!=null) throw new IllegalArgumentException("General duplicate/negative attribute");
        }
        return result;
    }
    @Override protected boolean assemble() {
        Map<Integer,Long> costs=new TreeMap<>();
        if(buildCost!=null && !buildCost.isEmpty()) for(String part:buildCost.split(",")) {
            String[] fields=part.split("_");
            if(fields.length!=3 || !fields[0].equals("30000")) return false;
            int item=Integer.parseInt(fields[1]);long count=Long.parseLong(fields[2]);
            if((item!=21065001 && item!=21065002) || count<=0 || costs.put(item,count)!=null) return false;
        }
        Map<Integer,Integer> effects=values(effect,"\\|");
        for(Integer key:effects.keySet()) if(EffType.valueOf(key)==null) return false;
        Map<Integer,Integer> atk=values(baseAtkAttr,","),hp=values(baseHpAttr,",");
        row=new GeneralState.Row(id,soldierType,group,level,costs,effects,atk.getOrDefault(soldierType,0),hp.getOrDefault(soldierType,0),power);
        return true;
    }
    @Override protected boolean checkValid() {
        if(soldierType<1 || soldierType>8 || group<1 || group>5 || level<0 || level>100 || frontRank!=5 || power<0 || id!=GeneralState.cfgId(soldierType,group,level)) return false;
        if(frontStage!=(level==0?0:id-1) || postStage!=(level==100?0:id+1)) return false;
        if(level==0 && (!row.costs.isEmpty() || !row.effects.isEmpty() || row.baseAtk!=0 || row.baseHp!=0 || power!=0)) return false;
        if(level>0 && row.costs.isEmpty()) return false;
        if(level<=96 && (row.baseAtk!=0 || row.baseHp!=0)) return false;
        HawkConfigManager cm=HawkConfigManager.getInstance();
        if(frontStage!=0 && cm.getConfigByKey(PlantSoldierGeneralCfg.class,frontStage)==null) return false;
        if(postStage!=0 && cm.getConfigByKey(PlantSoldierGeneralCfg.class,postStage)==null) return false;
        BuildingCfg b=cm.getConfigByKey(BuildingCfg.class,frontBuild);
        return b!=null && b.getHonor()>=12;
    }
    public int getId(){return id;}
    public int getFrontBuild(){return frontBuild;}
    public int getFrontRank(){return frontRank;}
    public GeneralState.Row getRow(){return row;}
    public static PlantSoldierGeneralCfg get(int soldier,int group,int level) {
        return HawkConfigManager.getInstance().getConfigByKey(PlantSoldierGeneralCfg.class,GeneralState.cfgId(soldier,group,level));
    }
    public static final GeneralState.Catalog CATALOG=(s,g,l)-> {PlantSoldierGeneralCfg cfg=get(s,g,l);return cfg==null?null:cfg.getRow();};
}
