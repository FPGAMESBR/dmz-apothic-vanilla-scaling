package com.dmzscaling.network;

import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Permission-checked C2S packet allowing singleplayer hosts or OP >= 2 server admins
 * to adjust essential v2.0 Gameplay toggles from DMZ / Sparking's Config Menu.
 */
public record UpdateGameplayConfigC2S(String key, String value) {

    private static final Set<String> ALLOWED_KEYS = Set.of(
            "progressionMode",
            "flightSeal",
            "combatOverhaul",
            "tpRewards"
    );

    public static boolean isAllowedKey(String key) {
        return key != null && ALLOWED_KEYS.contains(key);
    }

    public static void encode(UpdateGameplayConfigC2S msg, FriendlyByteBuf buf) {
        buf.m_130070_(msg.key != null ? msg.key : "");
        buf.m_130070_(msg.value != null ? msg.value : "");
    }

    public static UpdateGameplayConfigC2S decode(FriendlyByteBuf buf) {
        return new UpdateGameplayConfigC2S(buf.m_130136_(48), buf.m_130136_(48));
    }

    public static void handle(UpdateGameplayConfigC2S msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null || !sender.m_20310_(2) || !isAllowedKey(msg.key())) {
                return;
            }
            if (DmzScalingConfig.trySetGameplayOption(msg.key(), msg.value())) {
                DmzScalingNetwork.broadcastGameplayConfigSync(sender.m_20194_());
            }
        });
        ctx.setPacketHandled(true);
    }
}
