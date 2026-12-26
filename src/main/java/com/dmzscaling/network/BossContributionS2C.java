package com.dmzscaling.network;

import com.dmzscaling.client.DmzScalingClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Throttled per-player Boss Contribution & Ender Dragon Void Barrier telemetry packet
 * rendered right below the Minecraft Boss Health Bar by BossContributionOverlay.
 */
public record BossContributionS2C(
        UUID bossUuid,
        String bossName,
        double bossHp,
        double bossMaxHp,
        double playerDamage,
        double playerPercent,
        double requiredPercent,
        boolean qualified,
        int rank,
        int contributorCount,
        double barrierHp,
        double barrierMaxHp,
        int barrierSecondsLeft
) {
    public static void encode(BossContributionS2C msg, FriendlyByteBuf buf) {
        buf.m_130077_(msg.bossUuid != null ? msg.bossUuid : new UUID(0L, 0L));
        buf.m_130070_(msg.bossName != null ? msg.bossName : "");
        buf.writeDouble(msg.bossHp);
        buf.writeDouble(msg.bossMaxHp);
        buf.writeDouble(msg.playerDamage);
        buf.writeDouble(msg.playerPercent);
        buf.writeDouble(msg.requiredPercent);
        buf.writeBoolean(msg.qualified);
        buf.writeInt(msg.rank);
        buf.writeInt(msg.contributorCount);
        buf.writeDouble(msg.barrierHp);
        buf.writeDouble(msg.barrierMaxHp);
        buf.writeInt(msg.barrierSecondsLeft);
    }

    public static BossContributionS2C decode(FriendlyByteBuf buf) {
        return new BossContributionS2C(
                buf.m_130259_(),
                buf.m_130136_(96),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readBoolean(),
                buf.readInt(),
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readInt()
        );
    }

    public static void handle(BossContributionS2C msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DmzScalingClientState.updateContribution(msg)));
        ctx.setPacketHandled(true);
    }
}
