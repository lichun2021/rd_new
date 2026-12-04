package com.hawk.game.battle.effect.impl.homeland.authored;

import org.hawk.config.HawkConfigManager;
import com.hawk.game.module.homeland.cfg.HomeLandAuthoredBattleCfg;

/** Kept outside app.cfg's global configPackages; only the dedicated optional loader owns it. */
@HawkConfigManager.XmlResource(file = "xml/homeland_authored_battle.xml")
public final class HomelandAuthoredPolicyRow extends HomeLandAuthoredBattleCfg {}
