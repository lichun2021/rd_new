package com.hawk.game.recharge.impl;

import java.util.Optional;

import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.type.impl.coinFestival.CoinFestivalActivity;
import com.hawk.game.config.PayGiftCfg;
import com.hawk.game.entity.RechargeEntity;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.Recharge.RechargeBuyItemRequest;
import com.hawk.game.protocol.Status;
import com.hawk.game.recharge.AbstractGiftRecharge;
import com.hawk.game.recharge.RechargeType;

/**
 * 活动409（币享周年）限时商城直购礼包实现
 */
public class CoinFestivalShopGift extends AbstractGiftRecharge {

	@Override
	public boolean detailGiftBuyCheck(Player player, PayGiftCfg giftCfg, RechargeBuyItemRequest req, int protocol) {
		Optional<ActivityBase> opActivity = ActivityManager.getInstance()
				.getActivity(Activity.ActivityType.COIN_FESTIVAL_409_VALUE);
		if (!opActivity.isPresent() || !(opActivity.get() instanceof CoinFestivalActivity)) {
			player.sendError(protocol, Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE, 0);
			return false;
		}
		CoinFestivalActivity activity = (CoinFestivalActivity) opActivity.get();
		int result = activity.buyShopPayGiftCheck(player.getId(), giftCfg.getId());
		if (result != 0) {
			player.sendError(protocol, result, 0);
			return false;
		}
		return true;
	}

	@Override
	public boolean deliverGoodsDetail(Player player, PayGiftCfg giftCfg, RechargeEntity rechargeEntity) {
		// 实际计数增量、安全发奖与收据邮件由 CoinFestivalActivity 订阅 PayGiftBuyEvent 完成（对齐 LuxuryDressGiftRecharge）
		return true;
	}

	@Override
	public int getGiftType() {
		return RechargeType.COIN_FESTIVAL_SHOP;
	}
}
