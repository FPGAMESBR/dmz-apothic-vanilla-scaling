package com.dmzscaling.compat;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.DmzScalingMod;
import com.dragonminez.common.stats.StatsData;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-dependency cached reflection bridge for DMZ: OVERHAUL's optional Prestige difficulty multiplier
 * (com.dmzrevamp.revamp.prestige.PrestigeSystem.storyDifficultyMultiplier(StatsData)).
 */
public final class OverhaulPrestigeBridge {

    private static final AtomicBoolean WARNED_INIT_ERROR = new AtomicBoolean(false);
    private static final AtomicBoolean WARNED_READ_ERROR = new AtomicBoolean(false);

    private static volatile boolean initialized = false;
    private static volatile boolean available = false;
    private static Method storyDiffMultMethod;

    private OverhaulPrestigeBridge() {
    }

    private static void ensureInit() {
        if (initialized) {
            return;
        }
        synchronized (OverhaulPrestigeBridge.class) {
            if (initialized) {
                return;
            }
            try {
                if (DmzScalingHelpers.isDmzRevampLoaded()) {
                    Class<?> prestigeClass = Class.forName("com.dmzrevamp.revamp.prestige.PrestigeSystem");
                    storyDiffMultMethod = prestigeClass.getMethod("storyDifficultyMultiplier", StatsData.class);
                    available = true;
                }
            } catch (Throwable t) {
                available = false;
                if (WARNED_INIT_ERROR.compareAndSet(false, true)) {
                    DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to initialize DMZ Overhaul Prestige bridge: {}", t.toString());
                }
            }
            initialized = true;
        }
    }

    public static double readMultiplier(StatsData data) {
        if (data == null) {
            return 1.0;
        }
        ensureInit();
        if (!available) {
            return 1.0;
        }
        try {
            Object res = storyDiffMultMethod.invoke(null, data);
            if (res instanceof Number num) {
                double val = num.doubleValue();
                return (Double.isFinite(val) && val > 1.0) ? val : 1.0;
            }
            return 1.0;
        } catch (Throwable t) {
            if (WARNED_READ_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to read DMZ Overhaul Prestige multiplier: {}", t.toString());
            }
            return 1.0;
        }
    }
}
