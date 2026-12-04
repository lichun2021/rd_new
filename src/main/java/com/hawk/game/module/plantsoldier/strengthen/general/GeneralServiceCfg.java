package com.hawk.game.module.plantsoldier.strengthen.general;

import org.hawk.config.HawkConfigBase;
import com.hawk.game.util.authoredconfig.OptionalAuthoredPolicy;
import com.hawk.game.util.authoredconfig.GeneralServicePolicyRow;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantGeneralServiceStatus;

/** Fail-closed service availability, separate from ownership/progression. */
public class GeneralServiceCfg extends HawkConfigBase {
    private static final OptionalAuthoredPolicy<GeneralServiceCfg> POLICY =
        new OptionalAuthoredPolicy<>(GeneralServicePolicyRow.class, GeneralServiceCfg::valid, "xml/plant_soldier_general_service.xml");
    @Id private final int id;
    private final int writeEnabled;
    public GeneralServiceCfg(){id=-1;writeEnabled=-1;}
    public boolean valid(){return id==1 && (writeEnabled==0 || writeEnabled==1);}
    @Override protected boolean checkValid(){return valid();}
    public static GeneralServiceCfg get(){return POLICY.get();}
    public static GeneralServiceCfg reload(){return POLICY.reload();}
    public boolean isWriteEnabled(){return writeEnabled==1;}
    public static GeneralWriteGate gate(){
        GeneralServiceCfg cfg=get();
        // Use the same actor/inventory/School persistence path as Colonel upgrades.
        // The experimental standalone JDBC store is not a live backend.
        return new GeneralWriteGate(cfg!=null && cfg.isWriteEnabled(),cfg!=null);
    }
    public static PBPlantGeneralServiceStatus status(){
        if(get()==null)return PBPlantGeneralServiceStatus.PLANT_GENERAL_INFRASTRUCTURE_UNAVAILABLE;
        return gate().isAvailable()?PBPlantGeneralServiceStatus.PLANT_GENERAL_AVAILABLE:PBPlantGeneralServiceStatus.PLANT_GENERAL_DISABLED;
    }
}
