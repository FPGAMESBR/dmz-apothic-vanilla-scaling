package com.dmzscaling.scaling;

import com.dmzscaling.DmzScalingHelpers;

/**
 * Light sublinear transformation balance so Sparking / Ultra / Overhaul / Noea
 * high-multiplier forms remain impactful without 1-shotting scaled bosses.
 */
public final class TransformationBalance {

    private TransformationBalance() {
    }

    /**
     * Sublinear transformation factor for dynamic / rematch bosses:
     * formScale = min(maxFactor, 1.0 + max(0, formMult - 1.0)^exponent * weight).
     */
    public static double computeSublinearFormFactor(
            double totalFormMult,
            double exponent,
            double weight,
            double maxFactor
    ) {
        if (!Double.isFinite(totalFormMult) || totalFormMult <= 1.0 || weight <= 0.0) {
            return 1.0;
        }
        double exp = DmzScalingHelpers.clamp(exponent, 0.1, 1.0);
        double cap = Math.max(1.0, maxFactor);
        double factor = 1.0 + Math.pow(totalFormMult - 1.0, exp) * weight;
        return DmzScalingHelpers.clamp(factor, 1.0, cap);
    }

    /**
     * Threshold-gated sublinear factor for SAGA_FIXED bosses:
     * leaves forms at or below threshold (default 3.0x -> SSJ1/SSJ2) completely untouched (1.0x),
     * gently cushioning extreme 10x-40x addon forms.
     */
    public static double computeFixedModeFormFactor(
            double totalFormMult,
            double threshold,
            double exponent,
            double weight,
            double maxFactor
    ) {
        if (!Double.isFinite(totalFormMult) || totalFormMult <= Math.max(1.0, threshold) || weight <= 0.0) {
            return 1.0;
        }
        double excess = totalFormMult - Math.max(1.0, threshold);
        double exp = DmzScalingHelpers.clamp(exponent, 0.1, 1.0);
        double cap = Math.max(1.0, maxFactor);
        double factor = 1.0 + Math.pow(excess, exp) * weight;
        return DmzScalingHelpers.clamp(factor, 1.0, cap);
    }

    /**
     * Computes a smooth incoming-damage dampener (0 < dampener <= 1.0) when a player activates
     * a stronger form mid-fight than what was snapshotted at combat lock — preventing boss Max HP
     * from jumping visually while still stopping untransformed-pull cheese.
     */
    public static float computeMidFightExcessDampener(double lockedFormFactor, double currentFormFactor) {
        if (!Double.isFinite(lockedFormFactor) || !Double.isFinite(currentFormFactor)) {
            return 1.0f;
        }
        double locked = Math.max(1.0, lockedFormFactor);
        double current = Math.max(1.0, currentFormFactor);
        if (current <= locked + 1.0e-4) {
            return 1.0f;
        }
        return (float) DmzScalingHelpers.clamp(locked / current, 0.10, 1.0);
    }
}
