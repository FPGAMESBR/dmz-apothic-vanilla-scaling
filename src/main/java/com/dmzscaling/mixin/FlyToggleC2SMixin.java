package com.dmzscaling.mixin;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.seal.FlightSealManager;
import com.dragonminez.common.network.C2S.FlyToggleC2S;
import com.dragonminez.common.stats.StatsData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Intercepts DragonMine Z's FlyToggleC2S activation cleanly at HEAD when a player is under a
 * First-Kill DMZ Ki Flight Seal. Never blocks turning flight OFF, never affects Elytra/Nimbus/modded flight,
 * and composes cleanly alongside Dragon Block Noea's HellFlightToggleMixin.
 */
@Mixin(value = FlyToggleC2S.class, remap = false)
public abstract class FlyToggleC2SMixin {

    @Unique
    private static volatile Field dmzscaling$enableField;
    @Unique
    private static volatile boolean dmzscaling$fieldLookupDone = false;
    @Unique
    private static final AtomicBoolean dmzscaling$warned = new AtomicBoolean(false);

    @Inject(
            method = "lambda$handle$0(Lcom/dragonminez/common/network/C2S/FlyToggleC2S;Lnet/minecraft/server/level/ServerPlayer;Lcom/dragonminez/common/stats/StatsData;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void dmzscaling$blockSealedKiFlightActivation(
            FlyToggleC2S packet,
            ServerPlayer player,
            StatsData statsData,
            CallbackInfo ci
    ) {
        if (packet == null || player == null || !dmzscaling$isEnabling(packet)) {
            return;
        }
        FlightSealManager.SealEvaluation eval = FlightSealManager.evaluateForPlayer(player);
        if (eval.isSealed()) {
            FlightSealManager.sendThrottledDenyHint(player, eval);
            ci.cancel();
        }
    }

    @Unique
    private static boolean dmzscaling$isEnabling(FlyToggleC2S packet) {
        if (!dmzscaling$fieldLookupDone) {
            synchronized (FlyToggleC2SMixin.class) {
                if (!dmzscaling$fieldLookupDone) {
                    try {
                        Field f = FlyToggleC2S.class.getDeclaredField("enable");
                        f.setAccessible(true);
                        dmzscaling$enableField = f;
                    } catch (Throwable t) {
                        if (dmzscaling$warned.compareAndSet(false, true)) {
                            DmzScalingMod.LOGGER.warn("[DMZ Scaling] Could not access FlyToggleC2S.enable: {}", t.toString());
                        }
                    }
                    dmzscaling$fieldLookupDone = true;
                }
            }
        }
        Field f = dmzscaling$enableField;
        if (f == null) {
            return false;
        }
        try {
            return f.getBoolean(packet);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
