package com.dmzscaling.compat;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-dependency cached reflection bridge for Dragon Block Noea (modId: noeabosses).
 * Protects Noea companions (WaifuCompanionEntity), respects CloseRangeCombatService locks,
 * and recognizes Noea/dmzsuper arena & space dimensions.
 */
public final class NoeaCompatBridge {

    public static final String MOD_ID = "noeabosses";

    private static final Set<String> NOEA_DIMENSIONS = Set.of(
            "noeabosses:tournament_of_power",
            "noeabosses:sparring_arena",
            "noeabosses:legendary_arena",
            "noeabosses:treasure_vault",
            "dmzsuper:space",
            "dmzsuper:beerus_planet",
            "dmzsuper:planet_surface"
    );

    private static final AtomicBoolean WARNED_INIT_ERROR = new AtomicBoolean(false);
    private static final AtomicBoolean WARNED_RUNTIME_ERROR = new AtomicBoolean(false);

    private static volatile boolean initialized = false;
    private static volatile boolean available = false;
    private static Class<?> waifuCompanionClass;
    private static String waifuOwnerPrefix = "noea_owner:";
    private static Method closeRangeIsCommitted;
    private static Method closeRangeIsFlowActive;

    private NoeaCompatBridge() {
    }

    public static boolean isNoeaLoaded() {
        try {
            ModList mods = ModList.get();
            return mods != null && mods.isLoaded(MOD_ID);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isNoeaCompatActive() {
        return isNoeaLoaded() && DmzScalingConfig.isAutoDetectDmzNoea();
    }

    public static boolean isNoeaDimension(String dimensionId) {
        if (dimensionId == null || dimensionId.isEmpty()) {
            return false;
        }
        String lower = dimensionId.toLowerCase(Locale.ROOT);
        return NOEA_DIMENSIONS.contains(lower) || lower.startsWith("noeabosses:") || lower.startsWith("dmzsuper:");
    }

    private static void ensureInit() {
        if (initialized) {
            return;
        }
        synchronized (NoeaCompatBridge.class) {
            if (initialized) {
                return;
            }
            try {
                if (isNoeaLoaded()) {
                    try {
                        waifuCompanionClass = Class.forName("com.butterjaffa.noeabosses.entity.WaifuCompanionEntity");
                        Field prefixField = waifuCompanionClass.getField("OWNER_PREFIX");
                        Object prefixVal = prefixField.get(null);
                        if (prefixVal instanceof String s && !s.isEmpty()) {
                            waifuOwnerPrefix = s;
                        }
                    } catch (Throwable ignored) {
                    }
                    try {
                        Class<?> crcClass = Class.forName("com.butterjaffa.noeabosses.CloseRangeCombatService");
                        closeRangeIsCommitted = crcClass.getMethod("isCommitted", Entity.class);
                        closeRangeIsFlowActive = crcClass.getMethod("isFlowStateActive", Entity.class);
                    } catch (Throwable ignored) {
                    }
                    available = true;
                }
            } catch (Throwable t) {
                available = false;
                if (WARNED_INIT_ERROR.compareAndSet(false, true)) {
                    DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to initialize Dragon Block Noea bridge: {}", t.toString());
                }
            }
            initialized = true;
        }
    }

    public static boolean isNoeaCompanion(Entity entity) {
        if (entity == null || !isNoeaCompatActive()) {
            return false;
        }
        ensureInit();
        if (!available) {
            return false;
        }
        try {
            if (waifuCompanionClass != null && waifuCompanionClass.isInstance(entity)) {
                return true;
            }
            Set<String> tags = entity.m_19880_();
            if (tags != null && !tags.isEmpty()) {
                for (String tag : tags) {
                    if (tag != null && tag.startsWith(waifuOwnerPrefix)) {
                        return true;
                    }
                }
            }
        } catch (Throwable t) {
            warnRuntimeOnce("isNoeaCompanion", t);
        }
        return false;
    }

    public static UUID extractNoeaCompanionOwner(Entity entity) {
        if (!isNoeaCompanion(entity)) {
            return null;
        }
        try {
            Set<String> tags = entity.m_19880_();
            if (tags != null) {
                for (String tag : tags) {
                    if (tag != null && tag.startsWith(waifuOwnerPrefix)) {
                        String rawUuid = tag.substring(waifuOwnerPrefix.length()).trim();
                        return UUID.fromString(rawUuid);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Returns true when an entity is currently locked inside Noea's CloseRangeCombatService exchange or Flow State
     * so boss teleports, gravity pulls, or forced knockback never interrupt cinematic clashes.
     */
    public static boolean isInLockedCombat(LivingEntity entity) {
        if (entity == null || !isNoeaCompatActive()) {
            return false;
        }
        ensureInit();
        if (!available) {
            return false;
        }
        try {
            if (closeRangeIsCommitted != null && Boolean.TRUE.equals(closeRangeIsCommitted.invoke(null, entity))) {
                return true;
            }
            if (closeRangeIsFlowActive != null && Boolean.TRUE.equals(closeRangeIsFlowActive.invoke(null, entity))) {
                return true;
            }
        } catch (Throwable t) {
            warnRuntimeOnce("isInLockedCombat", t);
        }
        return false;
    }

    private static void warnRuntimeOnce(String ctx, Throwable t) {
        if (WARNED_RUNTIME_ERROR.compareAndSet(false, true)) {
            DmzScalingMod.LOGGER.warn("[DMZ Scaling] Noea bridge error in {}: {}", ctx, t.toString());
        }
    }
}
