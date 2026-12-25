package com.dmzscaling.network;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Forge SimpleChannel network layer for DMZ Apothic & Vanilla Scaling v2.0.
 * Dedicated-server safe: never loads client classes on Dist.DEDICATED_SERVER.
 */
public final class DmzScalingNetwork {

    private static final String PROTOCOL_VERSION = "2";
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    private static volatile SimpleChannel channel;

    private DmzScalingNetwork() {
    }

    public static void register() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        SimpleChannel ch = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(DmzScalingMod.MOD_ID, "main"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );
        int id = 0;
        ch.registerMessage(id++, BossNotifyS2C.class, BossNotifyS2C::encode, BossNotifyS2C::decode,
                BossNotifyS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        ch.registerMessage(id++, FlightSealStateS2C.class, FlightSealStateS2C::encode, FlightSealStateS2C::decode,
                FlightSealStateS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        ch.registerMessage(id++, BossContributionS2C.class, BossContributionS2C::encode, BossContributionS2C::decode,
                BossContributionS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        ch.registerMessage(id++, GameplayConfigSyncS2C.class, GameplayConfigSyncS2C::encode, GameplayConfigSyncS2C::decode,
                GameplayConfigSyncS2C::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        ch.registerMessage(id++, UpdateGameplayConfigC2S.class, UpdateGameplayConfigC2S::encode, UpdateGameplayConfigC2S::decode,
                UpdateGameplayConfigC2S::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel = ch;
    }

    public static void sendBossNotify(ServerPlayer player, BossNotifyS2C msg) {
        SimpleChannel ch = channel;
        if (ch != null && player != null && msg != null) {
            ch.send(PacketDistributor.PLAYER.with(() -> player), msg);
        }
    }

    public static void sendFlightSealState(ServerPlayer player, FlightSealStateS2C msg) {
        SimpleChannel ch = channel;
        if (ch != null && player != null && msg != null) {
            ch.send(PacketDistributor.PLAYER.with(() -> player), msg);
        }
    }

    public static void sendBossContribution(ServerPlayer player, BossContributionS2C msg) {
        SimpleChannel ch = channel;
        if (ch != null && player != null && msg != null) {
            ch.send(PacketDistributor.PLAYER.with(() -> player), msg);
        }
    }

    public static void sendGameplayConfigSync(ServerPlayer player) {
        SimpleChannel ch = channel;
        if (ch == null || player == null) {
            return;
        }
        boolean canEdit = player.m_20310_(2);
        GameplayConfigSyncS2C msg = new GameplayConfigSyncS2C(
                canEdit,
                DmzScalingConfig.getBossProgressionMode(),
                DmzScalingConfig.isFlightSealEnabled(),
                DmzScalingConfig.isBossCombatOverhaulEnabled(),
                DmzScalingConfig.isTpRewardsEnabled()
        );
        ch.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void broadcastGameplayConfigSync(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer sp : server.m_6846_().m_11314_()) {
            sendGameplayConfigSync(sp);
        }
    }

    public static void sendUpdateGameplayConfig(String key, String value) {
        SimpleChannel ch = channel;
        if (ch != null && UpdateGameplayConfigC2S.isAllowedKey(key)) {
            ch.sendToServer(new UpdateGameplayConfigC2S(key, value != null ? value : ""));
        }
    }
}
