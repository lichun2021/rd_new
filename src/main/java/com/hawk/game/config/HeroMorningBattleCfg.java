package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import com.hawk.game.util.authoredconfig.OptionalAuthoredPolicy;
import com.hawk.game.util.authoredconfig.HeroMorningPolicyRow;

/** AI-authored local Morning balance v1; independent of global ConstProperty. */
public class HeroMorningBattleCfg extends HawkConfigBase {
    private static final OptionalAuthoredPolicy<HeroMorningBattleCfg> POLICY =
        new OptionalAuthoredPolicy<>(HeroMorningPolicyRow.class, HeroMorningBattleCfg::valid, "xml/hero_morning_battle.xml");
    @Id private final int id;
    private final int planFirstRound;
    private final int planPeriod;
    private final int probabilityCap;
    private final int impactBonusCap;
    private final int planReductionCap;
    private final int tankDuelBonusCap;
    private final int activeReductionCap;
    private final int activeBonusCap;
    private final int soulReductionCap;
    private final int soulBonusCap;
    private final int prismReductionCap;
    public HeroMorningBattleCfg() {
        id = -1;
        planFirstRound = -1;
        planPeriod = -1;
        probabilityCap = -1;
        impactBonusCap = -1;
        planReductionCap = -1;
        tankDuelBonusCap = -1;
        activeReductionCap = -1;
        activeBonusCap = -1;
        soulReductionCap = -1;
        soulBonusCap = -1;
        prismReductionCap = -1;
    }
    public boolean valid() {
        return id == 1 && planFirstRound > 0 && planPeriod > 0
            && probabilityCap >= 0 && probabilityCap <= 10000
            && impactBonusCap >= 0 && tankDuelBonusCap >= 0
            && activeBonusCap >= 0 && soulBonusCap >= 0
            && validReduction(planReductionCap) && validReduction(activeReductionCap)
            && validReduction(soulReductionCap) && validReduction(prismReductionCap);
    }
    @Override protected boolean checkValid() { return valid(); }
    private static boolean validReduction(int value) { return value >= 0 && value <= 10000; }
    /** Null disables this optional authored policy; callers preserve their original input. */
    public static HeroMorningBattleCfg get() { return POLICY.get(); }
    public static HeroMorningBattleCfg reload() { return POLICY.reload(); }
    public int getPlanFirstRound() { return planFirstRound; }
    public int getPlanPeriod() { return planPeriod; }
    public int getProbabilityCap() { return probabilityCap; }
    public int getImpactBonusCap() { return impactBonusCap; }
    public int getPlanReductionCap() { return planReductionCap; }
    public int getTankDuelBonusCap() { return tankDuelBonusCap; }
    public int getActiveReductionCap() { return activeReductionCap; }
    public int getActiveBonusCap() { return activeBonusCap; }
    public int getSoulReductionCap() { return soulReductionCap; }
    public int getSoulBonusCap() { return soulBonusCap; }
    public int getPrismReductionCap() { return prismReductionCap; }
}
