package com.dmzscaling.network;

import com.dmzscaling.client.DmzHudAdapter;
import com.dmzscaling.seal.FlightSealManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Syncs an individual player's DMZ Ki Flight Seal state to their client HUD badge on transitions,
 * login, dimension switch, and respawn.
 */
public record FlightSealStateS2C(
        FlightSealManager.SealType sealType,
        String bossName,
        String dimensionId
) {
    public static void encode(FlightSealStateS2C msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.sealType.ordinal());
        buf.m_130070_(msg.bossName != null ? msg.bossName : "");
        buf.m_130070_(msg.dimensionId != null ? msg.dimensionId : "");
    }

    public static FlightSealStateS2C decode(FriendlyByteBuf buf) {
        int ord = buf.readInt();
        FlightSealManager.SealType[] vals = FlightSealManager.SealType.values();
        FlightSealManager.SealType type = (ord >= 0 && ord < vals.length) ? vals[ord] : FlightSealManager.SealType.NONE;
        return new FlightSealStateS2C(type, buf.m_130136_(96), buf.m_130136_(96));
    }

    public static void handle(FlightSealStateS2C msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DmzHudAdapter.handleFlightSealState(msg)));
        ctx.setPacketHandled(true);
    }
}
