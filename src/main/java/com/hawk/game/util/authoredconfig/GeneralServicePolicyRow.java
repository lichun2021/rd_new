package com.hawk.game.util.authoredconfig;

import org.hawk.config.HawkConfigManager;
import com.hawk.game.module.plantsoldier.strengthen.general.GeneralServiceCfg;

/** Outside app.cfg configPackages; owned only by the independent optional storage. */
@HawkConfigManager.XmlResource(file = "xml/plant_soldier_general_service.xml")
public final class GeneralServicePolicyRow extends GeneralServiceCfg {}
