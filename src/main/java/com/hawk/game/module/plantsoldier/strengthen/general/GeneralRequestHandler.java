package com.hawk.game.module.plantsoldier.strengthen.general;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import com.google.protobuf.ProtocolMessageEnum;
import com.hawk.game.item.AwardItems;
import com.hawk.game.item.ConsumeItems;
import com.hawk.game.item.ItemInfo;
import com.hawk.game.log.BehaviorLogger;
import com.hawk.game.log.BehaviorLogger.Params;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.HP;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantMilitaryReq;
import com.hawk.game.protocol.PlantSoldierSchool.PBPlantMilitaryType;
import com.hawk.game.protocol.Status;
import com.hawk.game.util.LogUtil;
import com.hawk.log.Action;
import com.hawk.log.Source;
import org.hawk.log.HawkLog;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.os.HawkException;

/** Authored request adapter. Conflicts/invalid requests sync authoritative state without spend. */
public final class GeneralRequestHandler {
    private static final AtomicLong AUTO_REQUEST_SEQ = new AtomicLong(System.currentTimeMillis() & 0xFFFFFL);

    private GeneralRequestHandler() {}

    public static void handle(Player player, HawkProtocol protocol, PBPlantMilitaryReq req, boolean unlocking) {
        GeneralServiceCfg.gate().dispatch(() -> handleEnabled(player, protocol, req, unlocking), () -> {
            player.sendError(protocol.getType(), Status.SysError.PLANT_GENERAL_NOT_ENABLED, 0);
            sync(player);
        });
    }

    /** Uses the existing Colonel inventory and School persistence lifecycle. */
    private static void handleEnabled(Player player, HawkProtocol protocol, PBPlantMilitaryReq req, boolean unlocking) {
        if (!validRequest(req, unlocking)) {
            player.sendError(protocol.getType(), Status.SysError.PARAMS_INVALID, 0);
            sync(player);
            return;
        }
        PlantSoldierGeneral general = player.getPlantSoldierSchool().getSoldierGeneralByType(req.getSoldierType());
        if (general == null) {
            player.sendError(protocol.getType(), Status.SysError.PARAMS_INVALID, 0);
            sync(player);
            return;
        }

        int soldierTypeNum = req.getSoldierType().getNumber();
        int count = req.hasCount() ? req.getCount() : 1;
        int group = unlocking ? 0 : resolveGroupFromCfgId(soldierTypeNum, req.getChipCfgId());
        int beforeLevel = (!unlocking && group >= 1 && group <= 5) ? general.getLevel(group) : 0;
        int beforeRank = general.getRank();
        String effectiveRequestId = (req.hasRequestId() && !req.getRequestId().isEmpty())
                ? req.getRequestId()
                : "";
        String beforeGeneralSnapshot = general.serializ();
        Map<Integer, Integer> beforeSwitchSnapshot = new HashMap<>(player.getPlantSoldierSchool().getSwitchMap());
        List<ItemInfo> debitedItems = new ArrayList<>();
        boolean[] debited = new boolean[] { false };

        GeneralState.Result result;
        try {
            result = execute(general.getState(), req, unlocking, general.canUnlock(), PlantSoldierGeneralCfg.CATALOG, costs -> {
                List<ItemInfo> items = new ArrayList<>();
                for (Map.Entry<Integer, Long> cost : costs.entrySet()) {
                    if (cost.getValue() > 0) {
                        items.add(new ItemInfo(30000, cost.getKey(), cost.getValue()));
                    }
                }
                ConsumeItems consume = ConsumeItems.valueOf();
                consume.addConsumeInfo(items);
                if (!consume.checkConsume(player, protocol.getType())) {
                    return false;
                }
                // Framework decrements item entities and queues their persistence separately from School.
                // This guarantees actor/in-memory batch validation; post-debit failure is compensated below.
                consume.consumeAndPush(player, Action.PLANTSOLDIER_MILITARY_UPGRADE);
                debitedItems.addAll(items);
                debited[0] = true;
                return true;
            });

            if (result == GeneralState.Result.OK) {
                int afterRank = general.getRank();
                if (beforeRank < 5 && afterRank >= 5) {
                    GeneralRankService.defaultAppearance(player.getPlantSoldierSchool(), req.getSoldierType(), afterRank);
                }
                general.notifyChange();
                player.getPlantSoldierSchool().notifyChange(req.getSoldierType());
                GeneralRankService.onRankChanged(player, req.getSoldierType(), beforeRank, afterRank);
            }
        } catch (Exception e) {
            // 扣费后状态提交失败时的补偿回滚保护，防止吞道具或状态错乱
            try {
                general.resetState(beforeGeneralSnapshot);
                general.loadEffVal();
                Map<Integer, Integer> switchMap = player.getPlantSoldierSchool().getSwitchMap();
                switchMap.clear();
                switchMap.putAll(beforeSwitchSnapshot);
            } catch (Exception restoreEx) {
                HawkException.catchException(restoreEx, "General rollback state restore failed, playerId=" + player.getId());
            }
            if (debited[0] && !debitedItems.isEmpty()) {
                try {
                    AwardItems refund = AwardItems.valueOf();
                    refund.addItemInfos(debitedItems);
                    refund.rewardTakeAffectAndPush(player, Action.PLANTSOLDIER_MILITARY_UPGRADE);
                } catch (Exception refundEx) {
                    HawkException.catchException(refundEx,
                            "General rollback refund FAILED! playerId=" + player.getId() + ", items=" + formatCostItems(debitedItems));
                }
            }
            HawkLog.errPrintln(
                    "GeneralRequestHandler apply failed and rolled back, playerId:{}, unlocking:{}, soldierType:{}, group:{}, count:{}, requestId:{}, refundedItems:{}",
                    player.getId(), unlocking, soldierTypeNum, group, count, effectiveRequestId, formatCostItems(debitedItems));
            HawkException.catchException(e);
            player.sendError(protocol.getType(), Status.SysError.EXCEPTION, 0);
            sync(player);
            return;
        }

        if (result == GeneralState.Result.OK) {
            player.responseSuccess(protocol.getType());
            int afterLevel = (!unlocking && group >= 1 && group <= 5) ? general.getLevel(group) : 0;
            long revision = general.getRevision();
            String costItemsStr = formatCostItems(debitedItems);
            recordAuditLog(player, unlocking, soldierTypeNum, group, beforeLevel, afterLevel, count, revision, effectiveRequestId, costItemsStr);
        } else {
            // An error response releases the client's pending request; a sync alone does not.
            // ConsumeItems has already emitted the material error for BALANCE.
            if (result != GeneralState.Result.DUPLICATE && result != GeneralState.Result.BALANCE) {
                player.sendError(protocol.getType(), resolveErrorCode(result), 0);
            }
            sync(player);
            if (result == GeneralState.Result.DUPLICATE) {
                player.responseSuccess(protocol.getType());
            }
        }
    }

    /**
     * 兼容不带 expectedRevision / requestId 的真实客户端请求；
     * 当客户端传入 expectedRevision / requestId 时，维持严格乐观锁与 64 条幂等去重。
     */
    public static boolean validRequest(PBPlantMilitaryReq req, boolean unlocking) {
        if (req == null || !req.hasType() || req.getType() != PBPlantMilitaryType.PLANT_SOLDIER_MILITARY_4) {
            return false;
        }
        if (!req.hasSoldierType() || req.getSoldierType().getNumber() < 1 || req.getSoldierType().getNumber() > 8) {
            return false;
        }
        if (req.hasExpectedRevision() && req.getExpectedRevision() < 0) {
            return false;
        }
        int count = req.hasCount() ? req.getCount() : 1;
        if (count < 1 || count > 100) {
            return false;
        }
        return unlocking ? count == 1 : req.hasChipCfgId();
    }

    /** Same request planning core used by the network adapter; no transport or DB dependencies. */
    public static GeneralState.Result execute(GeneralState state, PBPlantMilitaryReq req, boolean unlocking,
            boolean prerequisites, GeneralState.Catalog catalog, GeneralState.Spend spend) {
        if (!validRequest(req, unlocking) || state == null || state.getSoldierType() != req.getSoldierType().getNumber()) {
            return GeneralState.Result.INVALID;
        }
        long expectedRevision = req.hasExpectedRevision() ? req.getExpectedRevision() : state.getRevision();
        String requestId = (req.hasRequestId() && !req.getRequestId().isEmpty())
                ? req.getRequestId()
                : nextAutoRequestId(expectedRevision);
        int count = req.hasCount() ? req.getCount() : 1;
        return unlocking
                ? state.unlock(expectedRevision, requestId, prerequisites)
                : state.upgrade(expectedRevision, requestId, req.getChipCfgId(), count, prerequisites, catalog, spend);
    }

    public static ProtocolMessageEnum resolveErrorCode(GeneralState.Result result) {
        if (result == null) {
            return Status.SysError.PARAMS_INVALID;
        }
        switch (result) {
            case PRECONDITION:
            case ORDER:
                return Status.Error.CODITION_NOT_MATCH;
            case LOCKED:
                return Status.Error.SOLDIER_NOT_UNLOCKED;
            case MAX:
                return Status.Error.OVER_MAX_LEVEL;
            case CONFLICT:
                return Status.SysError.DATA_ERROR;
            case INVALID:
            default:
                return Status.SysError.PARAMS_INVALID;
        }
    }

    private static String nextAutoRequestId(long expectedRevision) {
        return "srv-" + expectedRevision + "-" + AUTO_REQUEST_SEQ.incrementAndGet();
    }

    private static int resolveGroupFromCfgId(int soldierType, int chipCfgId) {
        int base = 8000000 + soldierType * 100000;
        int diff = chipCfgId - base;
        if (diff < 1000 || diff >= 6000) {
            return 0;
        }
        return diff / 1000;
    }

    private static String formatCostItems(List<ItemInfo> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(items.get(i).toString());
        }
        return sb.toString();
    }

    private static void recordAuditLog(Player player, boolean unlocking, int soldierType, int group,
            int beforeLevel, int afterLevel, int count, long revision, String requestId, String costItems) {
        try {
            if (unlocking) {
                int zeroCfgId = GeneralState.cfgId(soldierType, 1, 0);
                LogUtil.logPlantSoldierMilitaryUpgrade(player, zeroCfgId, 0);
                LogUtil.logPlantSchoolChange(player, Action.PLANTSOLDIER_MILITARY_UPGRADE, 0, zeroCfgId,
                        player.getPlantSoldierSchool());
            } else {
                int beforeCfgId = group >= 1 && group <= 5 ? GeneralState.cfgId(soldierType, group, beforeLevel) : 0;
                int afterCfgId = group >= 1 && group <= 5 ? GeneralState.cfgId(soldierType, group, afterLevel) : 0;
                LogUtil.logPlantSoldierMilitaryUpgrade(player, afterCfgId, afterLevel);
                LogUtil.logPlantSchoolChange(player, Action.PLANTSOLDIER_MILITARY_UPGRADE, beforeCfgId, afterCfgId,
                        player.getPlantSoldierSchool());
            }
            BehaviorLogger.log4Service(player, Source.USER_OPERATION, Action.PLANTSOLDIER_MILITARY_UPGRADE,
                    Params.valueOf("op", unlocking ? "unlock" : "upgrade"),
                    Params.valueOf("soldierType", soldierType),
                    Params.valueOf("group", group),
                    Params.valueOf("beforeLevel", beforeLevel),
                    Params.valueOf("afterLevel", afterLevel),
                    Params.valueOf("count", count),
                    Params.valueOf("revision", revision),
                    Params.valueOf("requestId", requestId),
                    Params.valueOf("costItems", costItems));
            HawkLog.logPrintln(
                    "PlantSoldierGeneral audit, playerId:{}, op:{}, soldierType:{}, group:{}, beforeLevel:{}, afterLevel:{}, count:{}, revision:{}, requestId:{}, costItems:{}",
                    player.getId(), unlocking ? "unlock" : "upgrade", soldierType, group, beforeLevel, afterLevel,
                    count, revision, requestId, costItems);
        } catch (Exception e) {
            HawkException.catchException(e);
        }
    }

    private static void sync(Player player) {
        player.sendProtocol(HawkProtocol.valueOf(HP.code2.PLANT_SOLDIER_SYNC, player.getPlantSoldierSchool().toPBobj().toBuilder()));
    }
}

