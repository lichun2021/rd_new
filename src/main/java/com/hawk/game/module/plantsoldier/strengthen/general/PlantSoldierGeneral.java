package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.*;
import com.hawk.game.module.plantsoldier.strengthen.PlantSoldierSchool;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.PlantSoldierMilitary;
import com.hawk.game.protocol.Const.EffType;
import com.hawk.game.protocol.Const.SoldierType;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantGeneral;
import com.hawk.game.service.BuildingService;

/** Independent General, backed by the behavior-tested production core. */
public final class PlantSoldierGeneral {
    private final PlantSoldierSchool parent;
    private final GeneralState state;
    public PlantSoldierGeneral(PlantSoldierSchool school,int soldier,String serialized) {parent=school;state=GeneralState.parse(soldier,serialized);}
    public GeneralState getState(){return state;}
    public SoldierType getSoldierType(){return SoldierType.valueOf(state.getSoldierType());}
    public boolean isUnlock(){return state.isUnlock();}
    public int getLevel(int group){return state.getLevel(group);}
    public int getRank(){return state.getRank();}
    public long getRevision(){return state.getRevision();}
    public String serializ(){return state.serialize();}
    public Map<Integer,Integer> getEffects(){return state.effects(PlantSoldierGeneralCfg.CATALOG);}
    public int getEffVal(EffType eff){return getEffects().getOrDefault(eff.getNumber(),0);}
    public int getPower(){return state.power(PlantSoldierGeneralCfg.CATALOG);}
    public int getBaseAtk(){return state.baseAtk(PlantSoldierGeneralCfg.CATALOG);}
    public int getBaseHp(){return state.baseHp(PlantSoldierGeneralCfg.CATALOG);}
    public boolean canUnlock() {
        PlantSoldierMilitary colonel=parent.getSoldierMilitary3ByType(getSoldierType());
        PlantSoldierGeneralCfg zero=PlantSoldierGeneralCfg.get(state.getSoldierType(),1,0);
        return colonel!=null && colonel.isUnlock() && zero!=null && colonel.getMilitaryLevel()>=zero.getFrontRank()
            && BuildingService.getInstance().checkFrontCondition(parent.getParent(),new int[]{zero.getFrontBuild()},null,0);
    }
    public PBPlantGeneral toPBobj() {
        PBPlantGeneral.Builder b=PBPlantGeneral.newBuilder().setSoldierType(getSoldierType()).setUnlock(isUnlock()).setRevision(getRevision()).setRank(getRank());
        for(int level:state.getLevels())b.addLevels(level);return b.build();
    }
    public void notifyChange() {
        parent.setChanged(true);
        // Include every General key, including keys removed by a soldier exchange.
        Set<EffType> keys=new HashSet<>();
        for(int g=1;g<=5;g++) for(Integer key:PlantSoldierGeneralCfg.get(state.getSoldierType(),g,100).getRow().effects.keySet()) keys.add(EffType.valueOf(key));
        if(!keys.isEmpty())parent.getParent().getEffect().syncEffect(parent.getParent(),keys.toArray(new EffType[0]));
    }
    public void exchangeProgress(PlantSoldierGeneral other) {state.exchangeProgress(other.state);notifyChange();other.notifyChange();}
}
