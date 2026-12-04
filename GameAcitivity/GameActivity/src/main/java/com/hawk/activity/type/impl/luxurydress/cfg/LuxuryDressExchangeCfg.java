package com.hawk.activity.type.impl.luxurydress.cfg;

import org.hawk.config.HawkConfigManager;
import com.hawk.activity.type.impl.exchangeTip.AExchangeTipConfig;
import com.hawk.gamelib.activity.ConfigChecker;
import java.security.InvalidParameterException;

@HawkConfigManager.XmlResource(file = "activity/act391/highend_dress_act391_exchange.xml")
public class LuxuryDressExchangeCfg extends AExchangeTipConfig {
	@Id
	private final int id;
	private final String needItem;
	private final String gainItem;
	private final int times;
	
	public LuxuryDressExchangeCfg(){
		this.id = 0;
		this.needItem = "";
		this.gainItem = "";
		this.times = 0;
	}
	
	public boolean assemble() {
		
		return true;
	}
	
	@Override
	protected final boolean checkValid() {
		boolean valid = ConfigChecker.getDefaultChecker().checkAwardsValid(gainItem);
		if (!valid) {
			throw new InvalidParameterException(String.format("LuxuryDressExchangeCfg reward error, id: %s , reward: %s", id, gainItem));
		}
		return super.checkValid();
	}

	public int getId() {
		return id;
	}

	public String getNeedItem() {
		return needItem;
	}

	public String getGainItem() {
		return gainItem.trim();
	}

	public int getTimes() {
		return times;
	}

}
