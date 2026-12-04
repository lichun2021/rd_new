package com.hawk.game.battle.effect.impl.hero2002;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import com.hawk.game.battle.BattleUnity;
import com.hawk.game.battle.effect.BattleConst.WarEff;
import com.hawk.game.battle.effect.CheckerParames;
import com.hawk.game.protocol.Const.EffType;
final class Hero2002Support {
    private Hero2002Support() {}
    static boolean deployedHero(CheckerParames p) {
        return Hero2002Runtime.realTroop(p.solider) && p.heroId.contains(2002);
    }
    /** Attack-only passive eligibility. Active12911 deliberately uses deployedHero without a side gate. */
    static boolean deployed(CheckerParames p) {
        return deployedHero(p) && WarEff.ATK.check(p.troopEffType);
    }
    static int distinctTypes(CheckerParames p, String player) {
        Set<Integer> types = new HashSet<>();
        for (BattleUnity u : p.unityList)
            if (player.equals(u.getPlayerId()) && Hero2002Runtime.realTroop(u.getSolider())) types.add(u.getSolider().getType().getNumber());
        return types.size();
    }
    static long effect(BattleUnity u, EffType e) {
        return (long) u.getEffectParams().getEffVal(u.getPlayer(), e) + u.getSolider().getHonor10EffVal(e) + u.getUnitStatic().getEffValSOType4(e);
    }
    static BigDecimal playerBattlePower(CheckerParames p, String player) {
        BigDecimal value = BigDecimal.ZERO, cap = BigDecimal.valueOf(200_000_000L);
        for (BattleUnity u : p.unityList) {
            if (!player.equals(u.getPlayerId()) || !Hero2002Runtime.realTroop(u.getSolider())) continue;
            float power = u.getSolider().getSoldierCfg().getPower();
            if (!Float.isFinite(power) || power <= 0) continue;
            // Widening a finite float to double is exact; the constructor preserves all binary bits.
            BigDecimal contribution = new BigDecimal((double) power)
                .multiply(BigDecimal.valueOf(Hero2002Runtime.initialCount(u.getSolider())));
            value = value.add(contribution);
            if (value.compareTo(cap) >= 0) return cap;
        }
        return value;
    }
}
