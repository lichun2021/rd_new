package com.hawk.game.util.authoredconfig;

import org.hawk.config.HawkConfigManager;
import com.hawk.game.config.ManhattanAuthoredBattleCfg;

/** Outside app.cfg configPackages; owned only by the independent optional storage. */
@HawkConfigManager.XmlResource(file = "xml/manhattan_authored_battle.xml")
public final class ManhattanAuthoredPolicyRow extends ManhattanAuthoredBattleCfg {}
