package com.dmzscaling.network;

import com.dmzscaling.client.DmzScalingClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Syncs whether the player has OP permission to edit server Gameplay toggles inside
 * DMZ / DMZ: Sparking's Config Menu, along with current server toggle values.
 */
public record GameplayConfigSyncS2C(
        boolean canEditGameplay,
        String progressionMode,
        boolean flightSealEnabled,
        boolean combatOverhaulEnabled,
        boolean tpRewardsEnabled
) {
    public static void encode(GameplayConfigSyncS2C msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.canEditGameplay);
        buf.m_130070_(msg.progressionMode != null ? msg.progressionMode : "SAGA_FIXED");
        buf.writeBoolean(msg.flightSealEnabled);
        buf.writeBoolean(msg.combatOverhaulEnabled);
        buf.writeBoolean(msg.tpRewardsEnabled);
    }

    public static GameplayConfigSyncS2C decode(FriendlyByteBuf buf) {
        return new GameplayConfigSyncS2C(
                buf.readBoolean(),
                buf.m_130136_(48),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    public static void handle(GameplayConfigSyncS2C msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DmzScalingClientState.updateGameplaySync(msg)));
        ctx.setPacketHandled(true);
    }
}
