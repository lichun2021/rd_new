package com.hawk.game.module.homeland.cfg;

import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigStorage;
import com.hawk.game.battle.effect.impl.homeland.authored.HomelandAuthoredPolicyRow;

/**
 * Optional Homeland v1 policy, deliberately absent from global resource scanning.
 * First get loads once through Hawk; file changes require explicit reload(). No per-hit I/O.
 * A failed reload atomically disables only the new effects, never retains an invalid policy
 * or invents defaults. Hawk's normal configured-root/path resolution is preserved.
 */
public class HomeLandAuthoredBattleCfg extends HawkConfigBase {
    @Id private final int id;
    private final int damageCap;
    private final int reductionCap;
    private final int statCap;
    private static volatile boolean loaded;
    private static volatile HomeLandAuthoredBattleCfg policy;

    public HomeLandAuthoredBattleCfg() { id = 0; damageCap = 0; reductionCap = 0; statCap = 0; }
    public boolean valid() { return id == 1 && damageCap == 20000 && reductionCap == 9000 && statCap == 100000; }
    @Override protected boolean checkValid() { return valid(); }

    public static HomeLandAuthoredBattleCfg get() {
        if (!loaded) {
            synchronized (HomeLandAuthoredBattleCfg.class) {
                if (!loaded) reload();
            }
        }
        HomeLandAuthoredBattleCfg current = policy;
        return current != null && current.valid() ? current : null;
    }

    /** Dedicated optional storage only: never publish it to HawkConfigManager's global map. */
    public static synchronized HomeLandAuthoredBattleCfg reload() {
        HomeLandAuthoredBattleCfg next = null;
        String failure = null;
        try {
            HawkConfigStorage storage = new HawkConfigStorage(HomelandAuthoredPolicyRow.class);
            if (storage.getConfigSize() != 1 || !storage.checkValid()) {
                throw new IllegalArgumentException("expected one valid id1 row with caps20000/9000/100000");
            }
            next = storage.getConfigByKey(1);
            if (next == null || !next.valid()) {
                throw new IllegalArgumentException("missing valid policy id1");
            }
        } catch (Exception ex) {
            // Catch only this storage's parse/load/validation failures, not unrelated game work.
            next = null;
            failure = ex.getClass().getSimpleName() + ": " + String.valueOf(ex.getMessage());
        }
        policy = next;
        loaded = true;
        if (failure != null) {
            failure = failure.replace('\r', ' ').replace('\n', ' ');
            logger.warn("Homeland authored battle disabled; xml/homeland_authored_battle.xml: {}",
                failure.substring(0, Math.min(240, failure.length())));
        }
        return next;
    }

    public int getDamageCap() { return damageCap; }
    public int getReductionCap() { return reductionCap; }
    public int getStatCap() { return statCap; }
}
