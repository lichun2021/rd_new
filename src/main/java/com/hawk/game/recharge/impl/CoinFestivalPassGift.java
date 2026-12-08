package com.hawk.game.recharge.impl;

import java.util.Optional;

import com.hawk.activity.ActivityBase;
import com.hawk.activity.ActivityManager;
import com.hawk.activity.type.impl.coinFestival.CoinFestivalActivity;
import com.hawk.activity.type.impl.coinFestival.cfg.CoinFestivalWarPassAuthorityCfg;
import com.hawk.game.config.PayGiftCfg;
import com.hawk.game.entity.RechargeEntity;
import com.hawk.game.player.Player;
import com.hawk.game.protocol.Activity;
import com.hawk.game.protocol.Recharge.RechargeBuyItemRequest;
import com.hawk.game.protocol.Status;
import com.hawk.game.recharge.AbstractGiftRecharge;
import com.hawk.game.recharge.RechargeType;

/**
 * 活动409（币享周年）军火战令付费解锁直购礼包实现
 * 兼容保护：若历史 payGift.xml 中存在非409战令商品复用 giftType=72（如 392 新服跃迁礼包），自动放行不误拦截。
 */
public class CoinFestivalPassGift extends AbstractGiftRecharge {

	@Override
	public boolean detailGiftBuyCheck(Player player, PayGiftCfg giftCfg, RechargeBuyItemRequest req, int protocol) {
		// 仅拦截属于活动409付费战令权限表中的商品，兼容既有 payGift.xml 中 giftType=72 的历史商品
		if (!CoinFestivalWarPassAuthorityCfg.isAuthorityPayGift(giftCfg.getId())) {
			return true;
		}
		Optional<ActivityBase> opActivity = ActivityManager.getInstance()
				.getActivity(Activity.ActivityType.COIN_FESTIVAL_409_VALUE);
		if (!opActivity.isPresent() || !(opActivity.get() instanceof CoinFestivalActivity)) {
			player.sendError(protocol, Status.CoinFestivalError.COIN_FESTIVAL_NOT_OPEN_VALUE, 0);
			return false;
		}
		CoinFestivalActivity activity = (CoinFestivalActivity) opActivity.get();
		int result = activity.buyPassCheck(player.getId(), giftCfg.getId());
		if (result != 0) {
			player.sendError(protocol, result, 0);
			return false;
		}
		return true;
	}

	@Override
	public boolean deliverGoodsDetail(Player player, PayGiftCfg giftCfg, RechargeEntity rechargeEntity) {
		// 实际解锁与收据邮件由 CoinFestivalActivity 订阅 PayGiftBuyEvent 幂等完成（对齐 OrderAuthNewRecharge / LuxuryDressGiftRecharge）
		return true;
	}

	@Override
	public int getGiftType() {
		return RechargeType.COIN_FESTIVAL_PASS;
	}
}
