package com.hawk.activity.type.impl.newYearStore;

import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.ActityFindStoreHouse.NewYearStoreCartInfo;
import com.hawk.game.protocol.ActityFindStoreHouse.NewYearStoreCartInfoReq;
import com.hawk.game.protocol.HP;
import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;
import org.hawk.result.Result;

public class NewYearStoreActivityHandler extends ActivityProtocolHandler {
    @ProtocolHandler(code = HP.code2.NEW_YEAR_STORE_ADD_TO_CART_C_VALUE)
    public void onAddToCartReq(HawkProtocol protocol, String playerId) {
        NewYearStoreCartInfoReq req = protocol.parseProtocol(NewYearStoreCartInfoReq.getDefaultInstance());
        NewYearStoreActivity activity = getActivity(ActivityType.NEW_YEAR_STORE);
        Result<?> result = activity.handleAddToCart(playerId, req.getCarInfoList());
        if (result.isFail()) {
            sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
        }
    }
    @ProtocolHandler(code = HP.code2.NEW_YEAR_STORE_REMOVE_FROM_CART_C_VALUE)
    public void onRemoveFromCartReq(HawkProtocol protocol, String playerId) {
        NewYearStoreCartInfoReq req = protocol.parseProtocol(NewYearStoreCartInfoReq.getDefaultInstance());
        NewYearStoreActivity activity = getActivity(ActivityType.NEW_YEAR_STORE);
        Result<?> result = activity.handleRemoveFromCart(playerId, req.getCarInfoList());
        if (result.isFail()) {
            sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
        }
    }

    @ProtocolHandler(code = HP.code2.NEW_YEAR_STORE_CHECKOUT_C_VALUE)
    public void onCheckOutReq(HawkProtocol protocol, String playerId) {
        NewYearStoreActivity activity = getActivity(ActivityType.NEW_YEAR_STORE);
        Result<?> result = activity.handleCheckout(playerId);
        if (result.isFail()) {
            sendErrorAndBreak(playerId, protocol.getType(), result.getStatus());
        }
    }
}
