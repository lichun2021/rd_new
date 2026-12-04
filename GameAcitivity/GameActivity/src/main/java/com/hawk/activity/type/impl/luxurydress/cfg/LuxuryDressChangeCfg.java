package com.hawk.activity.type.impl.luxurydress.cfg;

import java.util.HashMap;
import java.util.Map;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigManager;
import org.hawk.log.HawkLog;

@HawkConfigManager.XmlResource(file = "activity/act391/highend_dress_act391_change.xml")
public class LuxuryDressChangeCfg extends HawkConfigBase {
	@Id
	private final int id;
	
	private final String itemchange;
	
	private final int type;
	
	private Map<Integer, Integer> change2DressMap = new HashMap<>();
	
	private static Map<Integer, Integer> itemDressMap = new HashMap<>();
	
	public LuxuryDressChangeCfg(){
		this.id = 0;
		this.itemchange = "";
		this.type = 0;
	}
	
	public boolean assemble() {
		String[] array = itemchange.split(",");
		for (String str : array) {
			String[] changeItem = str.split("_");
			int dressItemId = Integer.parseInt(changeItem[0]);
			if (change2DressMap.containsKey(dressItemId)) {
				HawkLog.errPrintln("LuxuryDressChangeCfg contains repeated dressItemId: {}", dressItemId);
				return false;
			}
			change2DressMap.put(dressItemId, Integer.parseInt(changeItem[1]));
			itemDressMap.put(dressItemId, id);
		}
		return true;
	}
	
	public int getId() {
		return id;
	}
	
	public int getDressCfgId(int itemId) {
		return change2DressMap.getOrDefault(itemId, 0);
	}
	
	public static int getSpecialDressItem(int itemId) {
		return itemDressMap.getOrDefault(itemId, 0);
	}

	public int getType() {
		return type;
	}

}
