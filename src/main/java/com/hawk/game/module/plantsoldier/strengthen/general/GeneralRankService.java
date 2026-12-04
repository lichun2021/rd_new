package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.Map;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Const.SoldierType;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantSwitchType;
import com.hawk.game.world.WorldPoint;
import com.hawk.game.world.service.WorldPlayerService;
import com.hawk.game.world.service.WorldPointService;
import org.hawk.os.HawkException;

/** General uses the same city switches and world projection as Colonel promotion. */
public final class GeneralRankService {
    private GeneralRankService() {}
    public static void defaultAppearance(Map<Integer,Integer> switches,SoldierType soldier,int rank) {
        if(rank<5)return;
        // Preserve explicit player choices, including a disabled appearance switch.
        switches.putIfAbsent(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_OUT_SHOW_VALUE,1);
        switches.putIfAbsent(PBPlantSwitchType.PLANT_SOLDIER_MILITARY_IN_SHOW_VALUE,soldier.getNumber());
    }
    public static void onRankChanged(Player player,SoldierType soldier,int before,int after) {
        if(after<=before)return;
        // Progress has already been queued and synchronized by the caller. A missing world
        // projection must not turn a committed actor operation into an apparent failure.
        try {
        WorldPoint point=WorldPlayerService.getInstance().getPlayerWorldPoint(player.getId());
        // Some battle/cross maps have no home-world point. School still saves and synchronizes.
        if(point==null)return;
        int rank=player.getMaxSoldierPlantMilitaryLevel();
        if(point.getPlantMilitaryLevel()!=rank) {
            point.setPlantMilitaryLevel(rank);
            point.setPlantMilitaryShow(player.getPlantSoldierSchool().getOutShowSwitchState());
            WorldPointService.getInstance().notifyPointUpdate(point.getX(),point.getY());
            point.notifyUpdate();
        }
        } catch(Exception e) {
            HawkException.catchException(e,"General world rank refresh failed, playerId="+player.getId());
        }
    }
}
