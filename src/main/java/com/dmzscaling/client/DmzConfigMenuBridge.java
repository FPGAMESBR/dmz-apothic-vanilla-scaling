package com.dmzscaling.client;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.network.DmzScalingNetwork;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Shared client-side Config Menu registrar supporting BOTH:
 * - Standard DragonMine Z (com.dragonminez.client.gui.character.ConfigMenuScreen)
 * - DMZ: Sparking (com.yami.dmzsparking.client.menu.frame.DragonMineZPage, zero compile-time dependency!)
 * Both screens automatically prepend "gui.dragonminez." to option keys, so keys omit the "gui." prefix
 * and lang entries define "gui.dragonminez.dmzscaling.config.*".
 * Exposes ONLY essential Visual toggles (always visible) and essential Gameplay toggles
 * (strictly hidden on multiplayer servers unless the player is OP >= 2 or singleplayer host),
 * with live in-place button label refresh on every click.
 */
public final class DmzConfigMenuBridge {

    public static final String KEY_NOTIFICATIONS = "dmzscaling.config.notifications";
    public static final String KEY_HUD_MODE = "dmzscaling.config.hud_mode";
    public static final String KEY_CARD_POSITION = "dmzscaling.config.card_position";
    public static final String KEY_CONTRIBUTION_BAR = "dmzscaling.config.contribution_bar";
    public static final String KEY_FLIGHT_SEAL_BADGE = "dmzscaling.config.flight_seal_badge";
    public static final String KEY_PHASE_TP_ALERTS = "dmzscaling.config.phase_tp_alerts";
    public static final String KEY_PROGRESSION_MODE = "dmzscaling.config.progression_mode";
    public static final String KEY_FLIGHT_SEAL = "dmzscaling.config.flight_seal";
    public static final String KEY_COMBAT_OVERHAUL = "dmzscaling.config.combat_overhaul";
    public static final String KEY_TP_REWARDS = "dmzscaling.config.tp_rewards";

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
            invokeToggle4(toggleM, screen, catInterface, KEY_NOTIFICATIONS,
                    DmzScalingClientConfig.isEnableAllNotifications(), v -> {
                        DmzScalingClientConfig.setEnableAllNotifications(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            registerLiveAction(screen, "configOptions", null, actionM, catInterface, KEY_HUD_MODE,
                    () -> hudModeActionKey(DmzScalingClientConfig.getHudDisplayMode()),
                    () -> {
                        String next = DmzScalingClientConfig.nextHudDisplayMode(DmzScalingClientConfig.getHudDisplayMode());
                        DmzScalingClientConfig.setHudDisplayMode(next);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            registerLiveAction(screen, "configOptions", null, actionM, catInterface, KEY_CARD_POSITION,
                    () -> cardPositionActionKey(DmzScalingClientConfig.getNotificationCardPosition()),
                    DmzConfigMenuBridge::cycleNotificationCardPosition);
            invokeToggle4(toggleM, screen, catInterface, KEY_CONTRIBUTION_BAR,
                    DmzScalingClientConfig.isShowBossContributionBar(),
                    DmzScalingClientConfig::setShowBossContributionBar);
            invokeToggle4(toggleM, screen, catInterface, KEY_FLIGHT_SEAL_BADGE,
                    DmzScalingClientConfig.isShowFlightSealIndicator(), v -> {
                        DmzScalingClientConfig.setShowFlightSealIndicator(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeToggle4(toggleM, screen, catInterface, KEY_PHASE_TP_ALERTS,
                    DmzScalingClientConfig.isShowBossPhaseAlerts(), v -> {
                        DmzScalingClientConfig.setShowBossPhaseAlerts(v);
                        DmzScalingClientConfig.setShowTpRewardNotifications(v);
                    });

            // Essential Gameplay toggles — ONLY shown in Singleplayer or for OP >= 2 on dedicated servers!
            if (canShowGameplayOptionsClient()) {
                registerLiveAction(screen, "configOptions", null, actionM, catGameplay, KEY_PROGRESSION_MODE,
                        () -> progressionModeActionKey(DmzScalingClientState.getSyncedProgressionMode()),
                        DmzConfigMenuBridge::cycleProgressionMode);
                invokeToggle4(toggleM, screen, catGameplay, KEY_FLIGHT_SEAL,
                        DmzScalingClientState.isSyncedFlightSealEnabled(),
                        v -> sendGameplayToggle("flightSeal", String.valueOf(v)));
                invokeToggle4(toggleM, screen, catGameplay, KEY_COMBAT_OVERHAUL,
                        DmzScalingClientState.isSyncedCombatOverhaulEnabled(),
                        v -> sendGameplayToggle("combatOverhaul", String.valueOf(v)));
                invokeToggle4(toggleM, screen, catGameplay, KEY_TP_REWARDS,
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
            Method layoutM = findNoArgDeclaredMethod(pageClass, "layout");
            toggleM.setAccessible(true);
            actionM.setAccessible(true);

            // Essential Visual (INTERFACE) toggles — always visible
            invokeToggle5(toggleM, page, catInterface, KEY_NOTIFICATIONS,
                    DmzScalingClientConfig.isEnableAllNotifications(), v -> {
                        DmzScalingClientConfig.setEnableAllNotifications(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            registerLiveAction(page, "options", layoutM, actionM, catInterface, KEY_HUD_MODE,
                    () -> hudModeActionKey(DmzScalingClientConfig.getHudDisplayMode()),
                    () -> {
                        String next = DmzScalingClientConfig.nextHudDisplayMode(DmzScalingClientConfig.getHudDisplayMode());
                        DmzScalingClientConfig.setHudDisplayMode(next);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            registerLiveAction(page, "options", layoutM, actionM, catInterface, KEY_CARD_POSITION,
                    () -> cardPositionActionKey(DmzScalingClientConfig.getNotificationCardPosition()),
                    DmzConfigMenuBridge::cycleNotificationCardPosition);
            invokeToggle5(toggleM, page, catInterface, KEY_CONTRIBUTION_BAR,
                    DmzScalingClientConfig.isShowBossContributionBar(),
                    DmzScalingClientConfig::setShowBossContributionBar);
            invokeToggle5(toggleM, page, catInterface, KEY_FLIGHT_SEAL_BADGE,
                    DmzScalingClientConfig.isShowFlightSealIndicator(), v -> {
                        DmzScalingClientConfig.setShowFlightSealIndicator(v);
                        DmzHudAdapter.refreshFlightSealPin();
                    });
            invokeToggle5(toggleM, page, catInterface, KEY_PHASE_TP_ALERTS,
                    DmzScalingClientConfig.isShowBossPhaseAlerts(), v -> {
                        DmzScalingClientConfig.setShowBossPhaseAlerts(v);
                        DmzScalingClientConfig.setShowTpRewardNotifications(v);
                    });

            // Essential Gameplay toggles — ONLY shown in Singleplayer or for OP >= 2 on servers!
            if (canShowGameplayOptionsClient()) {
                registerLiveAction(page, "options", layoutM, actionM, catGameplay, KEY_PROGRESSION_MODE,
                        () -> progressionModeActionKey(DmzScalingClientState.getSyncedProgressionMode()),
                        DmzConfigMenuBridge::cycleProgressionMode);
                invokeToggle5(toggleM, page, catGameplay, KEY_FLIGHT_SEAL,
                        DmzScalingClientState.isSyncedFlightSealEnabled(),
                        v -> sendGameplayToggle("flightSeal", String.valueOf(v)));
                invokeToggle5(toggleM, page, catGameplay, KEY_COMBAT_OVERHAUL,
                        DmzScalingClientState.isSyncedCombatOverhaulEnabled(),
                        v -> sendGameplayToggle("combatOverhaul", String.valueOf(v)));
                invokeToggle5(toggleM, page, catGameplay, KEY_TP_REWARDS,
                        DmzScalingClientState.isSyncedTpRewardsEnabled(),
                        v -> sendGameplayToggle("tpRewards", String.valueOf(v)));
            }
            if (layoutM != null) {
                layoutM.invoke(page);
            }
        } catch (Throwable t) {
            if (WARNED_SPARKING_MENU_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to populate DMZ Sparking DragonMineZPage options: {}", t.toString());
            }
        }
    }

    /**
     * Registers a cyclic action button whose label updates LIVE in-place on click (without losing scroll/search state)
     * by replacing its entry at the same index in the screen's option list via the screen's own action() factory.
     */
    @SuppressWarnings("unchecked")
    private static void registerLiveAction(
            Object screenOrPage,
            String listFieldName,
            Method layoutMethod,
            Method actionM,
            Object category,
            String optionKey,
            java.util.function.Supplier<String> buttonKeySupplier,
            Runnable onCycle
    ) throws Exception {
        final Runnable[] self = new Runnable[1];
        self[0] = () -> {
            onCycle.run();
            try {
                Field listField = screenOrPage.getClass().getDeclaredField(listFieldName);
                listField.setAccessible(true);
                Object rawList = listField.get(screenOrPage);
                if (rawList instanceof List<?> raw) {
                    List<Object> list = (List<Object>) raw;
                    int idx = findOptionIndexByKey(list, optionKey);
                    if (idx >= 0) {
                        int sizeBefore = list.size();
                        actionM.invoke(screenOrPage, category, optionKey, buttonKeySupplier.get(), self[0]);
                        if (list.size() > sizeBefore) {
                            Object replacement = list.remove(list.size() - 1);
                            list.set(idx, replacement);
                        }
                        if (layoutMethod != null) {
                            layoutMethod.invoke(screenOrPage);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        };
        actionM.invoke(screenOrPage, category, optionKey, buttonKeySupplier.get(), self[0]);
    }

    private static int findOptionIndexByKey(List<Object> list, String targetKey) {
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            if (item == null) continue;
            try {
                Field kf = findFieldInHierarchy(item.getClass(), "key");
                if (kf == null) {
                    kf = findFieldInHierarchy(item.getClass(), "translationKey");
                }
                if (kf != null) {
                    kf.setAccessible(true);
                    Object v = kf.get(item);
                    if (targetKey.equals(v)) {
                        return i;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return -1;
    }

    private static Field findFieldInHierarchy(Class<?> cls, String name) {
        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            try {
                return cur.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }

    private static Method findNoArgDeclaredMethod(Class<?> cls, String name) {
        try {
            Method m = cls.getDeclaredMethod(name);
            m.setAccessible(true);
            return m;
        } catch (Throwable ignored) {
            return null;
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
}
