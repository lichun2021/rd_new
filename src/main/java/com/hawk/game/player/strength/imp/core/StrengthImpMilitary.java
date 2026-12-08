package com.hawk.game.player.strength.imp.core;

import java.util.List;

import com.hawk.game.module.plantsoldier.strengthen.PlantSoldierSchool;
import com.hawk.game.module.plantsoldier.strengthen.general.PlantSoldierGeneral;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.PlantSoldierMilitary;
import com.hawk.game.module.plantsoldier.strengthen.plantMilitary.PlantSoldierMilitaryChip;
import com.hawk.game.player.PlayerData;
import com.hawk.game.player.strength.imp.PlayerStrengthCell;
import com.hawk.game.protocol.Const.SoldierType;

/**
 * 泰能战士五阶加成（含尉官、校官、将官基础攻血属性）
 * @author Administrator
 *
 */
public class StrengthImpMilitary implements StrengthBaseImp {

	@Override
	public void calc(PlayerData playerData, SoldierType soldierType, PlayerStrengthCell cell) {
		if (playerData == null || playerData.getPlantSoldierSchoolEntity() == null
				|| playerData.getPlantSoldierSchoolEntity().getPlantSchoolObj() == null) {
			return;
		}
		PlantSoldierSchool school = playerData.getPlantSoldierSchoolEntity().getPlantSchoolObj();
		int atkValue = 0;
		int hpValue = 0;

		PlantSoldierMilitary military = school.getSoldierMilitaryByType(soldierType);
		if (military != null && military.getChips() != null) {
			List<PlantSoldierMilitaryChip> chips = military.getChips();
			for (PlantSoldierMilitaryChip chip : chips) {
				if (chip != null && chip.getCfg() != null) {
					atkValue += chip.getCfg().getBaseAtkAttr(soldierType.getNumber());
					hpValue += chip.getCfg().getBaseHpAttr(soldierType.getNumber());
				}
			}
		}

		PlantSoldierMilitary military3 = school.getSoldierMilitary3ByType(soldierType);
		if (military3 != null && military3.getChips() != null) {
			List<PlantSoldierMilitaryChip> chips3 = military3.getChips();
			for (PlantSoldierMilitaryChip chip : chips3) {
				if (chip != null && chip.getCfg() != null) {
					atkValue += chip.getCfg().getBaseAtkAttr(soldierType.getNumber());
					hpValue += chip.getCfg().getBaseHpAttr(soldierType.getNumber());
				}
			}
		}

		PlantSoldierGeneral general = school.getSoldierGeneralByType(soldierType);
		if (general != null && general.isUnlock()) {
			atkValue += general.getBaseAtk();
			hpValue += general.getBaseHp();
		}
		cell.setAtk(atkValue);
		cell.setHp(hpValue);
	}
	
	@Override
	public String getStrengthType() {
		return "tain5";
	}
}
