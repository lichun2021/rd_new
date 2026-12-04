package com.hawk.game.util.authoredconfig;

import org.hawk.config.HawkConfigManager;
import com.hawk.game.config.HeroMorningBattleCfg;

/** Outside app.cfg configPackages; owned only by the independent optional storage. */
@HawkConfigManager.XmlResource(file = "xml/hero_morning_battle.xml")
public final class HeroMorningPolicyRow extends HeroMorningBattleCfg {}
