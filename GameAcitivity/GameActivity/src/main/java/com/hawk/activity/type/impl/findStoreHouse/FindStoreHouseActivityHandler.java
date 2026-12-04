package com.hawk.activity.type.impl.findStoreHouse;

import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.helper.PlayerPushHelper;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.*;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeCallReq;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeListReq;
import com.hawk.game.protocol.ActityFindStoreHouse.ExchangeSendReq;
import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.result.Result;

public class FindStoreHouseActivityHandler extends ActivityProtocolHandler {
    @ProtocolHandler(code = HP.code2.FIND_STORE_HOUSE_ACT_INFO_C_VALUE)
    public void onActivityInfoReq(HawkProtocol protocol, String playerId) {
        FindStoreHouseActivity activity = getActivity(ActivityType.FIND_STORE_HOUSE);
        if (activity != null && activity.isOpening(playerId)) {
            activity.syncActivityDataInfo(playerId);
        }
    }

    @ProtocolHandler(code = HP.code2.FIND_STORE_HOUSE_EXCHANGE_LIST_C_VALUE)
    public void onExchangeListReq(HawkProtocol protocol, String playerId) {
        FindStoreHouseActivity activity = getActivity(ActivityType.FIND_STORE_HOUSE);
        ExchangeListReq req = protocol.parseProtocol(ExchangeListReq.getDefaultInstance());
        Result<?> result = activity.onExchangeList(playerId, req.getPage());
        if (result.isFail()) {
            sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
        }
    }

    /**
     * 发起交换碎片请求
     *
     * @param protocol
     * @param playerId
     */
    @ProtocolHandler(code = HP.code2.FIND_STORE_HOUSE_EXCHANGE_CALL_C_VALUE)
    public void onExchangeCallReq(HawkProtocol protocol, String playerId) {
        FindStoreHouseActivity activity = getActivity(ActivityType.FIND_STORE_HOUSE);
        ExchangeCallReq req = protocol.parseProtocol(ExchangeCallReq.getDefaultInstance());
        Result<?> result = activity.onExchangeCall(playerId, req.getItemId());
        if (result.isFail()) {
            sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
        } else {
            SysProtocol.HPOperateSuccess.Builder builder = SysProtocol.HPOperateSuccess.newBuilder().setHpCode(protocol.getType());
            HawkProtocol resp = HawkProtocol.valueOf(HP.sys.OPERATE_SUCCESS, builder);
            PlayerPushHelper.getInstance().pushToPlayer(playerId, resp);
        }
    }

    /**
     * 赠送碎片
     *
     * @param protocol
     * @param playerId
     */
    @ProtocolHandler(code = HP.code2.FIND_STORE_HOUSE_EXCHANGE_SEND_C_VALUE)
    public void onExchangeSendReq(HawkProtocol protocol, String playerId) {
        FindStoreHouseActivity activity = getActivity(ActivityType.FIND_STORE_HOUSE);
        ExchangeSendReq req = protocol.parseProtocol(ExchangeSendReq.getDefaultInstance());
        Result<?> result = activity.onExchangeSend(playerId, req.getUuid());
        if (result.isFail()) {
            sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
        }
    }
}
