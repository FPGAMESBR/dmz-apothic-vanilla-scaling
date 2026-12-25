package com.dmzscaling.client;

import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Client-only registration helper invoked solely via DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...).
 */
public final class DmzScalingClientEvents {

    private DmzScalingClientEvents() {
    }

    public static void registerClient(IEventBus modBus) {
        modBus.addListener(DmzScalingClientEvents::onRegisterGuiOverlays);
        MinecraftForge.EVENT_BUS.addListener(DmzScalingClientEvents::onClientLogout);
    }

    private static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("dmzscaling_boss_contribution", BossContributionOverlay.INSTANCE);
        event.registerAboveAll("dmzscaling_notification_cards", DmzScalingCardOverlay.INSTANCE);
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        DmzScalingClientState.clearAll();
        DmzHudAdapter.clearPinned();
    }
}
