package com.dmzscaling.scaling;

import com.dmzscaling.DmzScalingHelpers;

/**
 * Optional per-entity profile override loaded from datapack JSONs (data/<ns>/dmzscaling_profiles/*.json).
 */
public record EntityProfile(
        String entityId,
        DmzScalingHelpers.ScalingTier tier,
        SagaBand sagaBand,
        double hpMultiplier,
        double damageMultiplier,
        Boolean flightSealOverride,
        Boolean kiSuppressionOverride,
        double tpMultiplier
) {
    public static final EntityProfile NONE = new EntityProfile("", null, null, 1.0, 1.0, null, null, 1.0);
}
