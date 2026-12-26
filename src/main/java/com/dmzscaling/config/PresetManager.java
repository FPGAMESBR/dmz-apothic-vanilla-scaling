package com.dmzscaling.config;

import java.util.Locale;
import java.util.Optional;

/**
 * Curated balance presets for /dmzscaling preset <casual|balanced|hardcore|anime>.
 */
public final class PresetManager {

    public enum Preset {
        CASUAL,
        BALANCED,
        HARDCORE,
        ANIME
    }

    public record PresetValues(
            String progressionMode,
            double sagaMultiplier,
            boolean flightSealEnabled,
            boolean combatOverhaulEnabled,
            double transformationWeight,
            double tpScaleMultiplier,
            String summary
    ) {
    }

    private PresetManager() {
    }

    public static Optional<Preset> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "casual" -> Optional.of(Preset.CASUAL);
            case "balanced", "default" -> Optional.of(Preset.BALANCED);
            case "hardcore" -> Optional.of(Preset.HARDCORE);
            case "anime" -> Optional.of(Preset.ANIME);
            default -> Optional.empty();
        };
    }

    public static PresetValues valuesFor(Preset preset) {
        if (preset == null) {
            return valuesFor(Preset.BALANCED);
        }
        return switch (preset) {
            case CASUAL -> new PresetValues(
                    "SAGA_FIXED",
                    0.65,
                    false,
                    true,
                    0.20,
                    1.20,
                    "Lighter Saga HP (0.65x), Flight Seal OFF, boosted TP (1.2x)"
            );
            case BALANCED -> new PresetValues(
                    "SAGA_FIXED",
                    1.00,
                    true,
                    true,
                    0.35,
                    1.00,
                    "Exact live Saga benchmarks (1.0x), First-Kill Flight Seal ON, full combat overhaul"
            );
            case HARDCORE -> new PresetValues(
                    "SAGA_THEN_DYNAMIC",
                    1.35,
                    true,
                    true,
                    0.40,
                    1.15,
                    "Tougher Saga HP (1.35x), Rematch scaling ON, Flight Seal ON, full combat overhaul"
            );
            case ANIME -> new PresetValues(
                    "SAGA_THEN_DYNAMIC",
                    1.15,
                    true,
                    true,
                    0.45,
                    1.50,
                    "Saga + Rematch scaling, stronger transformation balance (0.45), boosted TP (1.5x)"
            );
        };
    }

    public static boolean applyToConfig(Preset preset) {
        if (preset == null) {
            return false;
        }
        PresetValues v = valuesFor(preset);
        try {
            DmzScalingConfig.BOSS_PROGRESSION_MODE.set(v.progressionMode());
            DmzScalingConfig.SAGA_BENCHMARK_MULTIPLIER.set(v.sagaMultiplier());
            DmzScalingConfig.ENABLE_FLIGHT_SEAL.set(v.flightSealEnabled());
            DmzScalingConfig.ENABLE_BOSS_COMBAT_OVERHAUL.set(v.combatOverhaulEnabled());
            DmzScalingConfig.TRANSFORMATION_BALANCE_WEIGHT.set(v.transformationWeight());
            DmzScalingConfig.TP_REWARD_SCALE_MULTIPLIER.set(v.tpScaleMultiplier());
            DmzScalingConfig.SPEC.save();
            DmzScalingConfig.bakeCaches();
            return true;
        } catch (IllegalStateException ignored) {
            return false;
        }
    }
}
