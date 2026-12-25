package com.dmzscaling.compat;

import com.dmzscaling.DmzScalingMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-dependency cached reflection bridge for DMZ Ultra's optional Beyond Hard tiers
 * (com.dmzultra.diffplus.Difficulty.current(Player) -> Difficulty$Tier).
 */
public final class UltraDifficultyBridge {

    public record UltraTierReading(boolean above, String id, double health, double damage) {
        public static final UltraTierReading NONE = new UltraTierReading(false, "standard", 1.0, 1.0);
    }

    private static final AtomicBoolean WARNED_INIT_ERROR = new AtomicBoolean(false);
    private static final AtomicBoolean WARNED_READ_ERROR = new AtomicBoolean(false);

    private static volatile boolean initialized = false;
    private static volatile boolean available = false;
    private static Method currentMethod;
    private static Method aboveMethod;
    private static Field idField;
    private static Field healthField;
    private static Field damageField;

    private UltraDifficultyBridge() {
    }

    private static void ensureInit() {
        if (initialized) {
            return;
        }
        synchronized (UltraDifficultyBridge.class) {
            if (initialized) {
                return;
            }
            try {
                ModList mods = ModList.get();
                if (mods != null && mods.isLoaded("dmzultra")) {
                    Class<?> diffClass = Class.forName("com.dmzultra.diffplus.Difficulty");
                    Class<?> tierClass = Class.forName("com.dmzultra.diffplus.Difficulty$Tier");
                    currentMethod = diffClass.getMethod("current", Player.class);
                    aboveMethod = tierClass.getMethod("above");
                    idField = tierClass.getField("id");
                    healthField = tierClass.getField("health");
                    damageField = tierClass.getField("damage");
                    available = true;
                }
            } catch (Throwable t) {
                available = false;
                if (WARNED_INIT_ERROR.compareAndSet(false, true)) {
                    DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to initialize DMZ Ultra difficulty bridge: {}", t.toString());
                }
            }
            initialized = true;
        }
    }

    public static UltraTierReading readCurrentTier(ServerPlayer player) {
        if (player == null) {
            return UltraTierReading.NONE;
        }
        ensureInit();
        if (!available) {
            return UltraTierReading.NONE;
        }
        try {
            Object tier = currentMethod.invoke(null, player);
            if (tier == null) {
                return UltraTierReading.NONE;
            }
            boolean above = Boolean.TRUE.equals(aboveMethod.invoke(tier));
            if (!above) {
                return UltraTierReading.NONE;
            }
            String id = String.valueOf(idField.get(tier));
            double hp = healthField.getDouble(tier);
            double dmg = damageField.getDouble(tier);
            return new UltraTierReading(true, id, hp, dmg);
        } catch (Throwable t) {
            if (WARNED_READ_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to read DMZ Ultra difficulty tier: {}", t.toString());
            }
            return UltraTierReading.NONE;
        }
    }
}
