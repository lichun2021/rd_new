package com.hawk.game.config;

import org.hawk.config.HawkConfigBase;
import com.hawk.game.util.authoredconfig.OptionalAuthoredPolicy;
import com.hawk.game.util.authoredconfig.ManhattanAuthoredPolicyRow;

/** Versioned local SW1011/2010 battle policy. Missing/invalid data disables only these new effects. */
public class ManhattanAuthoredBattleCfg extends HawkConfigBase {
    private static final OptionalAuthoredPolicy<ManhattanAuthoredBattleCfg> POLICY =
        new OptionalAuthoredPolicy<>(ManhattanAuthoredPolicyRow.class, ManhattanAuthoredBattleCfg::valid, "xml/manhattan_authored_battle.xml");
    @Id private final int id;
    private final int firstRound;
    private final int period;
    private final int debuffDuration;
    private final int damageRateCap;
    private final int debuffReductionCap;
    private final int selfReductionCap;
    private final int attackerReductionCap;
    public ManhattanAuthoredBattleCfg() {
        id = -1; firstRound = -1; period = -1; debuffDuration = -1;
        damageRateCap = -1; debuffReductionCap = -1; selfReductionCap = -1; attackerReductionCap = -1;
    }
    public boolean valid() {
        return id == 1 && firstRound > 0 && period > 0 && debuffDuration > 0
            && damageRateCap > 0 && damageRateCap <= 20000
            && reduction(debuffReductionCap) && reduction(selfReductionCap) && reduction(attackerReductionCap);
    }
    private static boolean reduction(int n) { return n >= 0 && n <= 9000; }
    @Override protected boolean checkValid() { return valid(); }
    public static ManhattanAuthoredBattleCfg get() { return POLICY.get(); }
    public static ManhattanAuthoredBattleCfg reload() { return POLICY.reload(); }
    public int getFirstRound() { return firstRound; }
    public int getPeriod() { return period; }
    public int getDebuffDuration() { return debuffDuration; }
    public int getDamageRateCap() { return damageRateCap; }
    public int getDebuffReductionCap() { return debuffReductionCap; }
    public int getSelfReductionCap() { return selfReductionCap; }
    public int getAttackerReductionCap() { return attackerReductionCap; }
}
