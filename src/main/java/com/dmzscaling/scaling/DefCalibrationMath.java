package com.dmzscaling.scaling;

import java.util.function.DoubleUnaryOperator;

/**
 * DMZ Defense-aware Stage 1 pre-mitigation damage solver and Stage 2 post-DEF soft cap
 * with per-player under-leveled danger awareness for SAGA_FIXED bosses.
 */
public final class DefCalibrationMath {

    private DefCalibrationMath() {
    }

    /**
     * Solves for the pre-mitigation raw attack damage required to produce targetPostDefDamage
     * after passing through DragonMine Z's real mitigation function (calculatePostMitigationDamage).
     * Monotonic 22-step binary search with zero runtime tick overhead (computed once at boss scaling).
     */
    public static double solvePreMitigationRawDamage(
            double targetPostDefDamage,
            double minRaw,
            double maxRaw,
            DoubleUnaryOperator postMitigationFn
    ) {
        double lo = Math.max(1.0, minRaw);
        double hi = Math.max(lo, maxRaw);
        if (postMitigationFn == null || !Double.isFinite(targetPostDefDamage) || targetPostDefDamage <= 0.0) {
            return lo;
        }
        double atLo = postMitigationFn.applyAsDouble(lo);
        if (atLo >= targetPostDefDamage) {
            return lo;
        }
        double atHi = postMitigationFn.applyAsDouble(hi);
        if (atHi <= targetPostDefDamage) {
            return hi;
        }
        for (int i = 0; i < 22; i++) {
            double mid = 0.5 * (lo + hi);
            double post = postMitigationFn.applyAsDouble(mid);
            if (post < targetPostDefDamage) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return 0.5 * (lo + hi);
    }

    /**
     * Stage 2 Post-DEF soft cap.
     * When allowUnderleveledBypass is true and postDefDamage exceeds victimMaxHp * underleveledBypassRatio
     * (e.g., a Level 1 20 HP player walking into a Buu-Saga Ender Dragon), the soft cap is bypassed so
     * vastly under-leveled players experience true Saga danger while appropriately trained players remain
     * protected from unfair 1-shots.
     */
    public static float applyStage2SoftCap(
            float postDefDamage,
            float unscaledFloor,
            float victimMaxHp,
            double maxHitPercentOfVictimHp,
            boolean allowUnderleveledBypass,
            double underleveledBypassRatio
    ) {
        if (postDefDamage <= 0.0f || maxHitPercentOfVictimHp <= 0.0 || victimMaxHp <= 0.0f) {
            return postDefDamage;
        }
        if (allowUnderleveledBypass && underleveledBypassRatio > 0.0
                && postDefDamage > victimMaxHp * underleveledBypassRatio) {
            return postDefDamage;
        }
        double softCap = victimMaxHp * maxHitPercentOfVictimHp;
        if (postDefDamage > softCap) {
            return (float) Math.max(Math.min(postDefDamage, unscaledFloor), softCap);
        }
        return postDefDamage;
    }
}
