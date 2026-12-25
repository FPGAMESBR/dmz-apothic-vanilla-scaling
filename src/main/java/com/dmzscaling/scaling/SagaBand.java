package com.dmzscaling.scaling;

import java.util.Locale;
import java.util.Optional;

/**
 * Progression bands anchored to the live DragonMine Z Saga chain.
 */
public enum SagaBand {
    EARLY_SAGA("Early Saga"),
    MID_SAGA("Mid Saga"),
    PENULTIMATE_SAGA_START("Penultimate Saga"),
    PENULTIMATE_SAGA_MID("Late Saga"),
    FINAL_SAGA_START("Final Saga");

    private final String displayName;

    SagaBand(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static Optional<SagaBand> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        for (SagaBand b : values()) {
            if (b.name().equals(norm)) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }
}
