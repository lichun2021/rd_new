package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.config.iterator.ConfigIterator;
import org.hawk.os.HawkOSOperator;

import com.hawk.game.protocol.Recharge.GoodsItem;

/**
 * 红警币充值档位、开关与风控限额配置
 * 默认 coinMoneyDisplay=0、coinMoneyUse=0 安全关闭，待运营调整开启。
 */
@HawkConfigManager.XmlResource(file = "xml/pay_coin.xml")
public class PayCoinCfg extends HawkConfigBase {

	public static final int DEFAULT_RMB_FEN_PER_COIN = 100;
	public static final int DEFAULT_SINGLE_ORDER_MAX_COIN = 10000;
	public static final int DEFAULT_DAILY_RECHARGE_LIMIT_COIN = 50000;
	public static final int DEFAULT_DAILY_CONSUME_LIMIT_COIN = 50000;

	/** 商品ID */
	@Id
	protected final String id;
	/** 渠道计费产品ID */
	protected final String saleId;
	/** 是否上架显示（0否 1是） */
	protected final int payOrNot;
	/** 是否热卖（0否 1是） */
	protected final int hot;
	/** 人民币价格（分） */
	protected final int payRMB;
	/** 美元价格（分） */
	protected final int payDollar;
	/** 购买获得的红警币数量 */
	protected final int gainCoin;
	/** 额外赠送红警币数量 */
	protected final int present;
	/** 显示图标 */
	protected final String show;
	/** 商品分组 */
	protected final int group;
	/** 红警币充值页签显示开关（0关闭 1开启，默认0安全关闭） */
	protected final int coinMoneyDisplay;
	/** 红警币支付直购礼包开关（0关闭 1开启，默认0安全关闭） */
	protected final int coinMoneyUse;
	/** 1红警币对应人民币分（默认100分=1元） */
	protected final int rmbFenPerCoin;
	/** 风控：单笔最大红警币数量 */
	protected final int singleOrderMaxCoin;
	/** 风控：单日累计充值红警币上限 */
	protected final int dailyRechargeLimitCoin;
	/** 风控：单日累计消耗红警币上限 */
	protected final int dailyConsumeLimitCoin;

	public PayCoinCfg() {
		this.id = "";
		this.saleId = "";
		this.payOrNot = 0;
		this.hot = 0;
		this.payRMB = 0;
		this.payDollar = 0;
		this.gainCoin = 0;
		this.present = 0;
		this.show = "";
		this.group = 0;
		this.coinMoneyDisplay = 0;
		this.coinMoneyUse = 0;
		this.rmbFenPerCoin = DEFAULT_RMB_FEN_PER_COIN;
		this.singleOrderMaxCoin = DEFAULT_SINGLE_ORDER_MAX_COIN;
		this.dailyRechargeLimitCoin = DEFAULT_DAILY_RECHARGE_LIMIT_COIN;
		this.dailyConsumeLimitCoin = DEFAULT_DAILY_CONSUME_LIMIT_COIN;
	}

	public String getId() {
		return id;
	}

	public String getSaleId() {
		return saleId;
	}

	public int getPayOrNot() {
		return payOrNot;
	}

	public int getHot() {
		return hot;
	}

	public int getPayRMB() {
		return payRMB;
	}

	public int getPayDollar() {
		return payDollar;
	}

	public int getGainCoin() {
		return gainCoin;
	}

	public int getPresent() {
		return present;
	}

	public String getShow() {
		return show;
	}

	public int getGroup() {
		return group;
	}

	public int getCoinMoneyDisplay() {
		return coinMoneyDisplay;
	}

	public int getCoinMoneyUse() {
		return coinMoneyUse;
	}

	public int getRmbFenPerCoin() {
		return rmbFenPerCoin > 0 ? rmbFenPerCoin : DEFAULT_RMB_FEN_PER_COIN;
	}

	public int getSingleOrderMaxCoin() {
		return singleOrderMaxCoin > 0 ? singleOrderMaxCoin : DEFAULT_SINGLE_ORDER_MAX_COIN;
	}

	public int getDailyRechargeLimitCoin() {
		return dailyRechargeLimitCoin > 0 ? dailyRechargeLimitCoin : DEFAULT_DAILY_RECHARGE_LIMIT_COIN;
	}

	public int getDailyConsumeLimitCoin() {
		return dailyConsumeLimitCoin > 0 ? dailyConsumeLimitCoin : DEFAULT_DAILY_CONSUME_LIMIT_COIN;
	}

	public GoodsItem.Builder toGoodsItem() {
		GoodsItem.Builder builder = GoodsItem.newBuilder();
		builder.setGoodsId(id);
		builder.setSaleId(saleId == null ? "" : saleId);
		builder.setPayOrNot(payOrNot);
		builder.setPayDollar(payDollar);
		builder.setPayRMB(payRMB);
		builder.setGainDia(gainCoin);
		builder.setHot(hot);
		builder.setShowIcon(show == null ? "" : show);
		builder.setGroup(group);
		builder.setPresent(present);
		return builder;
	}

	@Override
	protected boolean checkValid() {
		if (HawkOSOperator.isEmptyString(id)) {
			return false;
		}
		return payRMB >= 0 && gainCoin > 0;
	}

	public static int getCoinDisplayFlag() {
		ConfigIterator<PayCoinCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(PayCoinCfg.class);
		if (iterator == null) {
			return 0;
		}
		while (iterator.hasNext()) {
			PayCoinCfg cfg = iterator.next();
			if (cfg.getCoinMoneyDisplay() > 0) {
				return 1;
			}
		}
		return 0;
	}

	public static boolean isCoinDisplayEnabled() {
		return getCoinDisplayFlag() > 0;
	}

	public static int getCoinUseFlag() {
		ConfigIterator<PayCoinCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(PayCoinCfg.class);
		if (iterator == null) {
			return 0;
		}
		while (iterator.hasNext()) {
			PayCoinCfg cfg = iterator.next();
			if (cfg.getCoinMoneyUse() > 0) {
				return 1;
			}
		}
		return 0;
	}

	public static boolean isCoinUseEnabled() {
		return getCoinUseFlag() > 0;
	}

	public static int getConfiguredRmbFenPerCoin() {
		ConfigIterator<PayCoinCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(PayCoinCfg.class);
		if (iterator != null && iterator.hasNext()) {
			return iterator.next().getRmbFenPerCoin();
		}
		return DEFAULT_RMB_FEN_PER_COIN;
	}

	public static int getConfiguredSingleOrderMaxCoin() {
		ConfigIterator<PayCoinCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(PayCoinCfg.class);
		if (iterator != null && iterator.hasNext()) {
			return iterator.next().getSingleOrderMaxCoin();
		}
		return DEFAULT_SINGLE_ORDER_MAX_COIN;
	}

	public static int getConfiguredDailyRechargeLimitCoin() {
		ConfigIterator<PayCoinCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(PayCoinCfg.class);
		if (iterator != null && iterator.hasNext()) {
			return iterator.next().getDailyRechargeLimitCoin();
		}
		return DEFAULT_DAILY_RECHARGE_LIMIT_COIN;
	}

	public static int getConfiguredDailyConsumeLimitCoin() {
		ConfigIterator<PayCoinCfg> iterator = HawkConfigManager.getInstance().getConfigIterator(PayCoinCfg.class);
		if (iterator != null && iterator.hasNext()) {
			return iterator.next().getDailyConsumeLimitCoin();
		}
		return DEFAULT_DAILY_CONSUME_LIMIT_COIN;
	}
}
