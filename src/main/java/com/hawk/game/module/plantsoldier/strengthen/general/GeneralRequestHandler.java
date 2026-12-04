package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.*;
import com.hawk.game.item.ConsumeItems;
import com.hawk.game.item.ItemInfo;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantMilitaryReq;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantMilitaryType;
import com.hawk.game.protocol.Status;
import com.hawk.game.util.LogUtil;
import com.hawk.log.Action;
import org.hawk.net.protocol.HawkProtocol;

/** Authored request adapter. Conflicts/invalid requests sync authoritative state without spend. */
public final class GeneralRequestHandler {
    private GeneralRequestHandler() {}
    public static void handle(Player player,HawkProtocol protocol,PBPlantMilitaryReq req,boolean unlocking) {
        GeneralServiceCfg.gate().dispatch(() -> handleEnabled(player,protocol,req,unlocking),() -> {
            player.sendError(protocol.getType(),com.hawk.game.protocol.Status.SysError.PLANT_GENERAL_NOT_ENABLED,0);
            sync(player);
        });
    }
    /** Uses the existing Colonel inventory and School persistence lifecycle. */
    private static void handleEnabled(Player player,HawkProtocol protocol,PBPlantMilitaryReq req,boolean unlocking) {
        if(!validRequest(req,unlocking)) {
            player.sendError(protocol.getType(),Status.SysError.PARAMS_INVALID,0);sync(player);return;
        }
        PlantSoldierGeneral general=player.getPlantSoldierSchool().getSoldierGeneralByType(req.getSoldierType());
        if(general==null) {player.sendError(protocol.getType(),Status.SysError.PARAMS_INVALID,0);sync(player);return;}
        int beforeRank=general.getRank();
        GeneralState.Result result=execute(general.getState(),req,unlocking,general.canUnlock(),PlantSoldierGeneralCfg.CATALOG,costs->{
            List<ItemInfo> items=new ArrayList<>();
            for(Map.Entry<Integer,Long> cost:costs.entrySet()) items.add(new ItemInfo(30000,cost.getKey(),cost.getValue()));
            ConsumeItems consume=ConsumeItems.valueOf();consume.addConsumeInfo(items);
            if(!consume.checkConsume(player,protocol.getType()))return false;
            // Framework decrements item entities and queues their persistence separately from School.
            // This guarantees actor/in-memory batch validation, not crash-atomic SQL persistence.
            consume.consumeAndPush(player,Action.PLANTSOLDIER_MILITARY_UPGRADE);return true;
        });
        if(result==GeneralState.Result.OK) {
            GeneralRankService.defaultAppearance(player.getPlantSoldierSchool().getSwitchMap(),req.getSoldierType(),general.getRank());
            general.notifyChange();player.getPlantSoldierSchool().notifyChange(req.getSoldierType());
            GeneralRankService.onRankChanged(player,req.getSoldierType(),beforeRank,general.getRank());
            player.responseSuccess(protocol.getType());
            if(!unlocking)LogUtil.logPlantSoldierMilitaryUpgrade(player,req.getChipCfgId()+req.getCount(),
                (req.getChipCfgId()%1000)+req.getCount());
        } else {
            // An error response releases the client's pending request; a sync alone does not.
            // ConsumeItems has already emitted the material error for BALANCE.
            if(result!=GeneralState.Result.DUPLICATE && result!=GeneralState.Result.BALANCE)
                player.sendError(protocol.getType(),Status.SysError.PARAMS_INVALID,0);
            sync(player);
            if(result==GeneralState.Result.DUPLICATE)player.responseSuccess(protocol.getType());
        }
    }
    public static boolean validRequest(PBPlantMilitaryReq req,boolean unlocking) {
        return req!=null && req.hasType() && req.getType()==PBPlantMilitaryType.PLANT_SOLDIER_MILITARY_4
            && req.hasSoldierType() && req.getSoldierType().getNumber()>=1 && req.getSoldierType().getNumber()<=8
            && req.hasExpectedRevision() && req.hasRequestId() && req.getCount()>=1 && req.getCount()<=100
            && (unlocking?req.getCount()==1:req.hasChipCfgId());
    }
    /** Same request planning core used by the network adapter; no transport or DB dependencies. */
    public static GeneralState.Result execute(GeneralState state,PBPlantMilitaryReq req,boolean unlocking,
            boolean prerequisites,GeneralState.Catalog catalog,GeneralState.Spend spend) {
        if(!validRequest(req,unlocking) || state==null || state.getSoldierType()!=req.getSoldierType().getNumber())
            return GeneralState.Result.INVALID;
        return unlocking?state.unlock(req.getExpectedRevision(),req.getRequestId(),prerequisites)
            :state.upgrade(req.getExpectedRevision(),req.getRequestId(),req.getChipCfgId(),req.getCount(),prerequisites,catalog,spend);
    }
    private static void sync(Player player) {player.sendProtocol(HawkProtocol.valueOf(HP.code2.PLANT_SOLDIER_SYNC,player.getPlantSoldierSchool().toPBobj().toBuilder()));}
}
