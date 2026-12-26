package com.dmzscaling.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Locale;

/**
 * Client-side HUD & notification preferences for DMZ Apothic & Vanilla Scaling v2.0.
 * Safe to reference from common/test code without loading any Minecraft client rendering classes.
 */
public final class DmzScalingClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_ALL_NOTIFICATIONS;
    public static final ForgeConfigSpec.ConfigValue<String> HUD_DISPLAY_MODE;
    public static final ForgeConfigSpec.ConfigValue<String> NOTIFICATION_CARD_POSITION;
    public static final ForgeConfigSpec.BooleanValue SHOW_BOSS_CONTRIBUTION_BAR;
    public static final ForgeConfigSpec.BooleanValue SHOW_BOSS_ENCOUNTER_BANNER;
    public static final ForgeConfigSpec.BooleanValue SHOW_FLIGHT_SEAL_INDICATOR;
    public static final ForgeConfigSpec.BooleanValue SHOW_BOSS_PHASE_ALERTS;
    public static final ForgeConfigSpec.BooleanValue SHOW_TP_REWARD_NOTIFICATIONS;
    public static final ForgeConfigSpec.BooleanValue SHOW_COOP_TOP_CONTRIBUTORS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment(
                "Client HUD & notification preferences for DMZ Apothic & Vanilla Scaling v2.0.",
                "Synced with DragonMine Z's native NotificationHUD & HudStyle (and also toggleable inside DMZ / Sparking's Config Menu)."
        ).push("HudAndNotifications");

        ENABLE_ALL_NOTIFICATIONS = b
                .comment("Master toggle for all DMZ Scaling visual alerts and HUD notifications.")
                .define("enableAllNotifications", true);

        HUD_DISPLAY_MODE = b
                .comment("Visual presentation style: DMZ_NATIVE (follows DMZ HudStyle), MINIMAL_ACTIONBAR (ultra-short 1-line text), or OFF.")
                .define("hudDisplayMode", "DMZ_NATIVE");

        NOTIFICATION_CARD_POSITION = b
                .comment(
                        "Screen corner for DMZ Scaling notification cards & Flight Seal badge (useful to avoid overlapping minimap mods).",
                        "Values: DMZ_DEFAULT (uses DMZ's built-in NotificationHUD), TOP_LEFT, TOP_CENTER, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_RIGHT."
                )
                .define("notificationCardPosition", "DMZ_DEFAULT");

        SHOW_BOSS_CONTRIBUTION_BAR = b
                .comment("Show the slim DMZ-styled Boss Contribution & Void Barrier meter right below the Boss Health Bar.")
                .define("showBossContributionBar", true);

        SHOW_BOSS_ENCOUNTER_BANNER = b
                .comment("Show a clean DMZ notification card when engaging a scaled Boss or Mini-Boss.")
                .define("showBossEncounterBanner", true);

        SHOW_FLIGHT_SEAL_INDICATOR = b
                .comment("Show a subtle pinned DMZ indicator while your DMZ Ki Flight is sealed.")
                .define("showFlightSealIndicator", true);

        SHOW_BOSS_PHASE_ALERTS = b
                .comment("Show short phase-transition alerts during boss fights (e.g. Void Barrier, Armor Nova).")
                .define("showBossPhaseAlerts", true);

        SHOW_TP_REWARD_NOTIFICATIONS = b
                .comment("Show a short DMZ toast when earning Training Points (TP) from a scaled Boss or Mini-Boss.")
                .define("showTpRewardNotifications", true);

        SHOW_COOP_TOP_CONTRIBUTORS = b
                .comment("When true, shows compact rank details when multiple players fight the same boss.")
                .define("showCoopTopContributors", false);

        b.pop();
        SPEC = b.build();
    }

    private DmzScalingClientConfig() {
    }

    public static String normalizeHudDisplayMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "DMZ_NATIVE";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "DMZ_NATIVE", "MINIMAL_ACTIONBAR", "OFF" -> raw.trim().toUpperCase(Locale.ROOT);
            default -> "DMZ_NATIVE";
        };
    }

    public static String nextHudDisplayMode(String current) {
        return switch (normalizeHudDisplayMode(current)) {
            case "DMZ_NATIVE" -> "MINIMAL_ACTIONBAR";
            case "MINIMAL_ACTIONBAR" -> "OFF";
            default -> "DMZ_NATIVE";
        };
    }

    public static String normalizeNotificationCardPosition(String raw) {
        if (raw == null || raw.isBlank()) {
            return "DMZ_DEFAULT";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "DMZ_DEFAULT", "TOP_LEFT", "TOP_CENTER", "BOTTOM_LEFT", "BOTTOM_RIGHT", "TOP_RIGHT" ->
                    raw.trim().toUpperCase(Locale.ROOT);
            default -> "DMZ_DEFAULT";
        };
    }

    public static String nextNotificationCardPosition(String current) {
        return switch (normalizeNotificationCardPosition(current)) {
            case "DMZ_DEFAULT" -> "TOP_LEFT";
            case "TOP_LEFT" -> "TOP_CENTER";
            case "TOP_CENTER" -> "BOTTOM_LEFT";
            case "BOTTOM_LEFT" -> "BOTTOM_RIGHT";
            case "BOTTOM_RIGHT" -> "TOP_RIGHT";
            default -> "DMZ_DEFAULT";
        };
    }

    public static boolean isEnableAllNotifications() { return safeBool(ENABLE_ALL_NOTIFICATIONS, true); }
    public static String getHudDisplayMode() { return normalizeHudDisplayMode(safeString(HUD_DISPLAY_MODE, "DMZ_NATIVE")); }
    public static String getNotificationCardPosition() { return normalizeNotificationCardPosition(safeString(NOTIFICATION_CARD_POSITION, "DMZ_DEFAULT")); }
    public static boolean isShowBossContributionBar() { return safeBool(SHOW_BOSS_CONTRIBUTION_BAR, true); }
    public static boolean isShowBossEncounterBanner() { return safeBool(SHOW_BOSS_ENCOUNTER_BANNER, true); }
    public static boolean isShowFlightSealIndicator() { return safeBool(SHOW_FLIGHT_SEAL_INDICATOR, true); }
    public static boolean isShowBossPhaseAlerts() { return safeBool(SHOW_BOSS_PHASE_ALERTS, true); }
    public static boolean isShowTpRewardNotifications() { return safeBool(SHOW_TP_REWARD_NOTIFICATIONS, true); }
    public static boolean isShowCoopTopContributors() { return safeBool(SHOW_COOP_TOP_CONTRIBUTORS, false); }

    public static void setEnableAllNotifications(boolean v) { trySet(ENABLE_ALL_NOTIFICATIONS, v); }
    public static void setHudDisplayMode(String mode) { trySet(HUD_DISPLAY_MODE, normalizeHudDisplayMode(mode)); }
    public static void setNotificationCardPosition(String pos) { trySet(NOTIFICATION_CARD_POSITION, normalizeNotificationCardPosition(pos)); }
    public static void setShowBossContributionBar(boolean v) { trySet(SHOW_BOSS_CONTRIBUTION_BAR, v); }
    public static void setShowBossEncounterBanner(boolean v) { trySet(SHOW_BOSS_ENCOUNTER_BANNER, v); }
    public static void setShowFlightSealIndicator(boolean v) { trySet(SHOW_FLIGHT_SEAL_INDICATOR, v); }
    public static void setShowBossPhaseAlerts(boolean v) { trySet(SHOW_BOSS_PHASE_ALERTS, v); }
    public static void setShowTpRewardNotifications(boolean v) { trySet(SHOW_TP_REWARD_NOTIFICATIONS, v); }
    public static void setShowCoopTopContributors(boolean v) { trySet(SHOW_COOP_TOP_CONTRIBUTORS, v); }

    private static <T> void trySet(ForgeConfigSpec.ConfigValue<T> entry, T value) {
        try {
            entry.set(value);
            SPEC.save();
        } catch (IllegalStateException ignored) {
        }
    }

    private static boolean safeBool(ForgeConfigSpec.BooleanValue v, boolean fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }

    private static String safeString(ForgeConfigSpec.ConfigValue<String> v, String fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }
}
