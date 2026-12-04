package com.hawk.activity.type.impl.armourImmort;

import org.hawk.annotation.ProtocolHandler;
import org.hawk.net.protocol.HawkProtocol;

import com.hawk.activity.ActivityProtocolHandler;
import com.hawk.activity.type.ActivityType;
import com.hawk.game.protocol.Activity.PBArmourImmortGameOpenCellReq;
import com.hawk.game.protocol.Activity.PBArmourImmortGameStartReq;
import com.hawk.game.protocol.Activity.PBArmourImmortShopItemBuyReq;
import com.hawk.game.protocol.HP;

/**
 * 
 * @author che
 *
 */
public class ArmourImmortHandler extends ActivityProtocolHandler {
	
	@ProtocolHandler(code = HP.code2.ARMOUR_IMMORT_INFO_REQ_VALUE)
	public void activityInfo(HawkProtocol hawkProtocol, String playerId){
		ArmourImmortActivity activity = this.getActivity(ActivityType.ARMOUR_IMMORT_388);
		if(activity == null){
			return;
		}
		activity.syncActivityDataInfo(playerId);
	}
	
	@ProtocolHandler(code = HP.code2.ARMOUR_IMMORT_GAME_START_REQ_VALUE)
	public void gameStart(HawkProtocol hawkProtocol, String playerId){
		ArmourImmortActivity activity = this.getActivity(ActivityType.ARMOUR_IMMORT_388);
		if(activity == null){
			return;
		}
		PBArmourImmortGameStartReq req = hawkProtocol.parseProtocol(PBArmourImmortGameStartReq.getDefaultInstance());
		activity.gameStart(playerId, req.getMulti());
	}

	
	
	@ProtocolHandler(code = HP.code2.ARMOUR_IMMORT_GAME_OPEN_CELL_REQ_VALUE)
	public void gameRandom(HawkProtocol hawkProtocol, String playerId){
		ArmourImmortActivity activity = this.getActivity(ActivityType.ARMOUR_IMMORT_388);
		if(activity == null){
			return;
		}
		PBArmourImmortGameOpenCellReq req = hawkProtocol.parseProtocol(PBArmourImmortGameOpenCellReq.getDefaultInstance());
		activity.gameOpenRandom(playerId, req.getCellId());
	}
	
	
	@ProtocolHandler(code = HP.code2.ARMOUR_IMMORT_SHOP_BUY_REQ_VALUE)
	public void gameBuy(HawkProtocol hawkProtocol, String playerId){
		ArmourImmortActivity activity = this.getActivity(ActivityType.ARMOUR_IMMORT_388);
		if(activity == null){
			return;
		}
		PBArmourImmortShopItemBuyReq req = hawkProtocol.parseProtocol(PBArmourImmortShopItemBuyReq.getDefaultInstance());
		activity.itemBuy(playerId, req.getCfgId(), req.getCount());
	}


	
	
}