package com.dmzscaling.network;

import com.dmzscaling.client.DmzHudAdapter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Compact structured notification packet sent from server to individual players,
 * rendered on the client via DMZ's native NotificationHUD (or minimal actionbar / muted).
 */
public record BossNotifyS2C(
        NotifyType type,
        String title,
        String subtitle,
        String detail,
        String extra
) {
    public enum NotifyType {
        BOSS_ENCOUNTER,
        PHASE_TRANSITION,
        TP_REWARD,
        SEAL_BROKEN,
        INSUFFICIENT_CONTRIBUTION
    }

    public static void encode(BossNotifyS2C msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.type.ordinal());
        buf.m_130070_(safe(msg.title));
        buf.m_130070_(safe(msg.subtitle));
        buf.m_130070_(safe(msg.detail));
        buf.m_130070_(safe(msg.extra));
    }

    public static BossNotifyS2C decode(FriendlyByteBuf buf) {
        int ord = buf.readInt();
        NotifyType[] vals = NotifyType.values();
        NotifyType t = (ord >= 0 && ord < vals.length) ? vals[ord] : NotifyType.BOSS_ENCOUNTER;
        return new BossNotifyS2C(t, buf.m_130136_(128), buf.m_130136_(128), buf.m_130136_(160), buf.m_130136_(96));
    }

    public static void handle(BossNotifyS2C msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DmzHudAdapter.handleBossNotify(msg)));
        ctx.setPacketHandled(true);
    }

    private static String safe(String s) {
        return (s != null) ? s : "";
    }
}
