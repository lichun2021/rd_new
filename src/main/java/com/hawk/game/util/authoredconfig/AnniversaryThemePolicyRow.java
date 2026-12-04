package com.hawk.game.util.authoredconfig;
import org.hawk.config.HawkConfigManager;
import com.hawk.game.config.AnniversaryThemeCfg;
/** Independent optional storage, excluded from normal configPackages discovery. */
@HawkConfigManager.XmlResource(file = "xml/anniversary8_theme.xml")
public final class AnniversaryThemePolicyRow extends AnniversaryThemeCfg { }
