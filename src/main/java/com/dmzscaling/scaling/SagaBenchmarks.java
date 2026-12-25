package com.dmzscaling.scaling;

/**
 * Immutable snapshot of live or fallback DragonMine Z Saga benchmarks across progression bands.
 */
public record SagaBenchmarks(
        String finalSagaId,
        String penultimateSagaId,
        double earlyHp,
        double earlyDmg,
        double midHp,
        double midDmg,
        double penultimateStartHp,
        double penultimateStartDmg,
        double penultimateMidHp,
        double penultimateMidDmg,
        double finalStartHp,
        double finalStartDmg,
        double finalEndHp,
        boolean resolvedFromLiveRegistry
) {
    public record BandStats(double hp, double damage) {
    }

    public BandStats statsFor(SagaBand band) {
        if (band == null) {
            return new BandStats(penultimateStartHp, penultimateStartDmg);
        }
        return switch (band) {
            case EARLY_SAGA -> new BandStats(earlyHp, earlyDmg);
            case MID_SAGA -> new BandStats(midHp, midDmg);
            case PENULTIMATE_SAGA_START -> new BandStats(penultimateStartHp, penultimateStartDmg);
            case PENULTIMATE_SAGA_MID -> new BandStats(penultimateMidHp, penultimateMidDmg);
            case FINAL_SAGA_START -> new BandStats(finalStartHp, finalStartDmg);
        };
    }

    public static SagaBenchmarks defaultFallback(boolean revampLoaded) {
        if (revampLoaded) {
            double penHp = 137_000.0;
            double penDmg = 27_400.0;
            double finHp = 425_000.0;
            double finDmg = 86_600.0;
            double finEndHp = 1_800_000.0;
            return new SagaBenchmarks(
                    "buu_saga",
                    "android_saga",
                    11_000.0, 2_200.0,
                    34_000.0, 6_800.0,
                    penHp, penDmg,
                    Math.sqrt(penHp * finHp), Math.sqrt(penDmg * finDmg),
                    finHp, finDmg,
                    finEndHp,
                    false
            );
        }
        double penHp = 59_500.0;
        double penDmg = 2_400.0;
        double finHp = 180_000.0;
        double finDmg = 7_500.0;
        double finEndHp = 770_000.0;
        return new SagaBenchmarks(
                "buu_saga",
                "android_saga",
                4_800.0, 210.0,
                15_000.0, 720.0,
                penHp, penDmg,
                Math.sqrt(penHp * finHp), Math.sqrt(penDmg * finDmg),
                finHp, finDmg,
                finEndHp,
                false
        );
    }
}
