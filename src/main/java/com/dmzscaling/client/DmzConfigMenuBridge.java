package com.dmzscaling.client;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.network.DmzScalingNetwork;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Shared client-side Config Menu registrar supporting BOTH:
 * - Standard DragonMine Z (com.dragonminez.client.gui.character.ConfigMenuScreen)
 * - DMZ: Sparking (com.yami.dmzsparking.client.menu.frame.DragonMineZPage, zero compile-time dependency!)
 * Exposes ONLY essential Visual toggles (always visible) and essential Gameplay toggles
 * (strictly hidden on multiplayer servers unless the player is OP >= 2 or singleplayer host).
 */
public final class DmzConfigMenuBridge {

    private static final AtomicBoolean WARNED_DMZ_MENU_ERROR = new AtomicBoolean(false);
    private static final AtomicBoolean WARNED_SPARKING_MENU_ERROR = new AtomicBoolean(false);

    private DmzConfigMenuBridge() {
    }

    /**
     * Pure-Java server visibility filter tested standalone.
     */
    public static boolean shouldShowGameplayOptions(boolean isLocalServer, boolean serverGrantedOpEdit) {
        return isLocalServer || serverGrantedOpEdit;
    }

    public static boolean canShowGameplayOptionsClient() {
        try {
            Minecraft mc = Minecraft.m_91087_();
            boolean isLocal = (mc != null && mc.m_91091_());
            return shouldShowGameplayOptions(isLocal, DmzScalingClientState.isServerCanEditGameplay());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Injects essential DMZ Scaling controls into standard DragonMine Z ConfigMenuScreen.
     */
    public static void populateDmzConfigMenu(Object screen) {
        if (screen == null) return;
        try {
            Class<?> screenClass = screen.getClass();
            Class<?> catClass = Class.forName("com.dragonminez.client.gui.character.ConfigMenuScreen$Category");
            Object catInterface = resolveEnum(catClass, "INTERFACE");
            Object catGameplay = resolveEnum(catClass, "GAMEPLAY");
            Method toggleM = screenClass.getDeclaredMethod("toggle", catClass, String.class, boolean.class, Consumer.class);
            Method actionM = screenClass.getDeclaredMethod("action", catClass, String.class, String.class, Runnable.class);
            toggleM.setAccessible(true);
            actionM.setAccessible(true);

            // Essential Visual (INTERFACE) toggles — always visible
            invokeToggle4(toggleM, screen, catInterface, "gui.dmzscaling.config.notifications",
                    DmzScalingClientConfig.isEnableAllNotifications(), v -> {
                        DmzScalingClientConfig.setEnableAllNotifications(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeAction(actionM, screen, catInterface, "gui.dmzscaling.config.hud_mode",
                    hudModeActionKey(DmzScalingClientConfig.getHudDisplayMode()), () -> {
                        String next = DmzScalingClientConfig.nextHudDisplayMode(DmzScalingClientConfig.getHudDisplayMode());
                        DmzScalingClientConfig.setHudDisplayMode(next);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeAction(actionM, screen, catInterface, "gui.dmzscaling.config.card_position",
                    cardPositionActionKey(DmzScalingClientConfig.getNotificationCardPosition()),
                    DmzConfigMenuBridge::cycleNotificationCardPosition);
            invokeToggle4(toggleM, screen, catInterface, "gui.dmzscaling.config.contribution_bar",
                    DmzScalingClientConfig.isShowBossContributionBar(),
                    DmzScalingClientConfig::setShowBossContributionBar);
            invokeToggle4(toggleM, screen, catInterface, "gui.dmzscaling.config.flight_seal_badge",
                    DmzScalingClientConfig.isShowFlightSealIndicator(), v -> {
                        DmzScalingClientConfig.setShowFlightSealIndicator(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeToggle4(toggleM, screen, catInterface, "gui.dmzscaling.config.phase_tp_alerts",
                    DmzScalingClientConfig.isShowBossPhaseAlerts(), v -> {
                        DmzScalingClientConfig.setShowBossPhaseAlerts(v);
                        DmzScalingClientConfig.setShowTpRewardNotifications(v);
                    });

            // Essential Gameplay toggles — ONLY shown in Singleplayer or for OP >= 2 on dedicated servers!
            if (canShowGameplayOptionsClient()) {
                invokeAction(actionM, screen, catGameplay, "gui.dmzscaling.config.progression_mode",
                        progressionModeActionKey(DmzScalingClientState.getSyncedProgressionMode()),
                        DmzConfigMenuBridge::cycleProgressionMode);
                invokeToggle4(toggleM, screen, catGameplay, "gui.dmzscaling.config.flight_seal",
                        DmzScalingClientState.isSyncedFlightSealEnabled(),
                        v -> sendGameplayToggle("flightSeal", String.valueOf(v)));
                invokeToggle4(toggleM, screen, catGameplay, "gui.dmzscaling.config.combat_overhaul",
                        DmzScalingClientState.isSyncedCombatOverhaulEnabled(),
                        v -> sendGameplayToggle("combatOverhaul", String.valueOf(v)));
                invokeToggle4(toggleM, screen, catGameplay, "gui.dmzscaling.config.tp_rewards",
                        DmzScalingClientState.isSyncedTpRewardsEnabled(),
                        v -> sendGameplayToggle("tpRewards", String.valueOf(v)));
            }
        } catch (Throwable t) {
            if (WARNED_DMZ_MENU_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to populate DMZ ConfigMenuScreen options: {}", t.toString());
            }
        }
    }

    /**
     * Injects the exact same essential controls + server visibility filter into DMZ: Sparking's DragonMineZPage.
     */
    public static void populateSparkingConfigPage(Object page) {
        if (page == null) return;
        try {
            Class<?> pageClass = page.getClass();
            Class<?> catClass = Class.forName("com.yami.dmzsparking.client.menu.frame.DragonMineZPage$Category");
            Object catInterface = resolveEnum(catClass, "INTERFACE");
            Object catGameplay = resolveEnum(catClass, "GAMEPLAY");
            Method toggleM = pageClass.getDeclaredMethod("toggle", catClass, String.class, boolean.class, boolean.class, Consumer.class);
            Method actionM = pageClass.getDeclaredMethod("action", catClass, String.class, String.class, Runnable.class);
            toggleM.setAccessible(true);
            actionM.setAccessible(true);

            // Essential Visual (INTERFACE) toggles — always visible
            invokeToggle5(toggleM, page, catInterface, "gui.dmzscaling.config.notifications",
                    DmzScalingClientConfig.isEnableAllNotifications(), v -> {
                        DmzScalingClientConfig.setEnableAllNotifications(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeAction(actionM, page, catInterface, "gui.dmzscaling.config.hud_mode",
                    hudModeActionKey(DmzScalingClientConfig.getHudDisplayMode()), () -> {
                        String next = DmzScalingClientConfig.nextHudDisplayMode(DmzScalingClientConfig.getHudDisplayMode());
                        DmzScalingClientConfig.setHudDisplayMode(next);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeAction(actionM, page, catInterface, "gui.dmzscaling.config.card_position",
                    cardPositionActionKey(DmzScalingClientConfig.getNotificationCardPosition()),
                    DmzConfigMenuBridge::cycleNotificationCardPosition);
            invokeToggle5(toggleM, page, catInterface, "gui.dmzscaling.config.contribution_bar",
                    DmzScalingClientConfig.isShowBossContributionBar(),
                    DmzScalingClientConfig::setShowBossContributionBar);
            invokeToggle5(toggleM, page, catInterface, "gui.dmzscaling.config.flight_seal_badge",
                    DmzScalingClientConfig.isShowFlightSealIndicator(), v -> {
                        DmzScalingClientConfig.setShowFlightSealIndicator(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeToggle5(toggleM, page, catInterface, "gui.dmzscaling.config.phase_tp_alerts",
                    DmzScalingClientConfig.isShowBossPhaseAlerts(), v -> {
                        DmzScalingClientConfig.setShowBossPhaseAlerts(v);
                        DmzScalingClientConfig.setShowTpRewardNotifications(v);
                    });

            // Essential Gameplay toggles — ONLY shown in Singleplayer or for OP >= 2 on servers!
            if (canShowGameplayOptionsClient()) {
                invokeAction(actionM, page, catGameplay, "gui.dmzscaling.config.progression_mode",
                        progressionModeActionKey(DmzScalingClientState.getSyncedProgressionMode()),
                        DmzConfigMenuBridge::cycleProgressionMode);
                invokeToggle5(toggleM, page, catGameplay, "gui.dmzscaling.config.flight_seal",
                        DmzScalingClientState.isSyncedFlightSealEnabled(),
                        v -> sendGameplayToggle("flightSeal", String.valueOf(v)));
                invokeToggle5(toggleM, page, catGameplay, "gui.dmzscaling.config.combat_overhaul",
                        DmzScalingClientState.isSyncedCombatOverhaulEnabled(),
                        v -> sendGameplayToggle("combatOverhaul", String.valueOf(v)));
                invokeToggle5(toggleM, page, catGameplay, "gui.dmzscaling.config.tp_rewards",
                        DmzScalingClientState.isSyncedTpRewardsEnabled(),
                        v -> sendGameplayToggle("tpRewards", String.valueOf(v)));
            }
        } catch (Throwable t) {
            if (WARNED_SPARKING_MENU_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to populate DMZ Sparking DragonMineZPage options: {}", t.toString());
            }
        }
    }

    private static void cycleNotificationCardPosition() {
        String next = DmzScalingClientConfig.nextNotificationCardPosition(
                DmzScalingClientConfig.getNotificationCardPosition());
        DmzScalingClientConfig.setNotificationCardPosition(next);
        DmzHudAdapter.refreshFlightSealPin();
        if (!"DMZ_DEFAULT".equals(next)) {
            DmzScalingCardOverlay.pushCard("DMZ Scaling Card", "Position: " + next.replace('_', ' '), "", 0x22D3EE);
        }
    }

    private static String cardPositionActionKey(String pos) {
        return switch (DmzScalingClientConfig.normalizeNotificationCardPosition(pos)) {
            case "TOP_LEFT" -> "gui.dmzscaling.value.pos_top_left";
            case "TOP_CENTER" -> "gui.dmzscaling.value.pos_top_center";
            case "BOTTOM_LEFT" -> "gui.dmzscaling.value.pos_bottom_left";
            case "BOTTOM_RIGHT" -> "gui.dmzscaling.value.pos_bottom_right";
            case "TOP_RIGHT" -> "gui.dmzscaling.value.pos_top_right";
            default -> "gui.dmzscaling.value.pos_dmz_default";
        };
    }

    private static void cycleProgressionMode() {
        String cur = DmzScalingClientState.getSyncedProgressionMode();
        String next = switch (cur) {
            case "SAGA_FIXED" -> "SAGA_THEN_DYNAMIC";
            case "SAGA_THEN_DYNAMIC" -> "LEGACY_DYNAMIC";
            default -> "SAGA_FIXED";
        };
        sendGameplayToggle("progressionMode", next);
    }

    private static void sendGameplayToggle(String key, String value) {
        DmzScalingClientState.setLocalSyncedGameplay(key, value);
        DmzScalingNetwork.sendUpdateGameplayConfig(key, value);
    }

    private static String hudModeActionKey(String mode) {
        return switch (mode) {
            case "MINIMAL_ACTIONBAR" -> "gui.dmzscaling.value.hud_minimal";
            case "OFF" -> "gui.dmzscaling.value.off";
            default -> "gui.dmzscaling.value.hud_dmz";
        };
    }

    private static String progressionModeActionKey(String mode) {
        return switch (mode) {
            case "SAGA_THEN_DYNAMIC" -> "gui.dmzscaling.value.mode_rematch";
            case "LEGACY_DYNAMIC" -> "gui.dmzscaling.value.mode_legacy";
            default -> "gui.dmzscaling.value.mode_saga";
        };
    }

    private static Object resolveEnum(Class<?> enumClass, String name) {
        Object[] constants = enumClass.getEnumConstants();
        if (constants != null) {
            for (Object c : constants) {
                if (c instanceof Enum<?> e && name.equals(e.name())) {
                    return c;
                }
            }
        }
        throw new IllegalStateException("Enum constant not found: " + enumClass.getName() + "." + name);
    }

    private static void invokeToggle4(Method m, Object target, Object cat, String key, boolean val, Consumer<Boolean> cb) throws Exception {
        m.invoke(target, cat, key, val, cb);
    }

    private static void invokeToggle5(Method m, Object target, Object cat, String key, boolean val, Consumer<Boolean> cb) throws Exception {
        m.invoke(target, cat, key, val, true, cb);
    }

    private static void invokeAction(Method m, Object target, Object cat, String key, String btnKey, Runnable action) throws Exception {
        m.invoke(target, cat, key, btnKey, action);
    }
}
