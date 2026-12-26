package com.dmzscaling.client;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.network.BossNotifyS2C;
import com.dmzscaling.network.FlightSealStateS2C;
import com.dmzscaling.seal.FlightSealManager;
import com.dragonminez.client.gui.hud.HudStyle;
import com.dragonminez.client.gui.hud.NotificationHUD;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client-only adapter integrating DMZ Scaling notifications cleanly into DragonMine Z's
 * native NotificationHUD and active HudStyle (XENOVERSE / MODERN / COMPACT / VANILLA).
 */
public final class DmzHudAdapter {

    private static final String PIN_FLIGHT_SEAL = "dmzscaling_flight_seal";
    private static final AtomicBoolean WARNED_HUD_ERROR = new AtomicBoolean(false);

    private DmzHudAdapter() {
    }

    public static String formatCompactNumber(double value) {
        if (!Double.isFinite(value) || value <= 0.0) {
            return "0";
        }
        if (value >= 1_000_000_000.0) {
            return trimTrailingZeros(String.format(Locale.ROOT, "%.2f", value / 1_000_000_000.0)) + "B";
        }
        if (value >= 1_000_000.0) {
            return trimTrailingZeros(String.format(Locale.ROOT, "%.2f", value / 1_000_000.0)) + "M";
        }
        if (value >= 1_000.0) {
            double k = value / 1_000.0;
            return (k >= 100.0)
                    ? Math.round(k) + "K"
                    : trimTrailingZeros(String.format(Locale.ROOT, "%.1f", k)) + "K";
        }
        return String.valueOf(Math.round(value));
    }

    private static String trimTrailingZeros(String raw) {
        if (!raw.contains(".")) return raw;
        int end = raw.length();
        while (end > 0 && raw.charAt(end - 1) == '0') end--;
        if (end > 0 && raw.charAt(end - 1) == '.') end--;
        return raw.substring(0, end);
    }

    public static void handleBossNotify(BossNotifyS2C msg) {
        if (msg == null || !DmzScalingClientConfig.isEnableAllNotifications()) {
            return;
        }
        String mode = DmzScalingClientConfig.getHudDisplayMode();
        if ("OFF".equals(mode)) {
            return;
        }
        if (!isNotifyTypeEnabled(msg.type())) {
            return;
        }

        if ("MINIMAL_ACTIONBAR".equals(mode)) {
            Minecraft mc = Minecraft.m_91087_();
            if (mc != null && mc.f_91074_ != null) {
                String compact = msg.title() + (msg.subtitle().isEmpty() ? "" : " • " + msg.subtitle());
                mc.f_91074_.m_5661_(Component.m_237113_("§f" + compact), true);
            }
            return;
        }

        // Custom anchor position (avoids minimap mods in TOP_RIGHT)
        String cardPos = DmzScalingClientConfig.getNotificationCardPosition();
        if (!"DMZ_DEFAULT".equals(cardPos)) {
            int accent = resolveAccentForNotifyType(msg.type());
            String detailLine = msg.detail().isEmpty() ? msg.extra() : msg.detail();
            DmzScalingCardOverlay.pushCard(msg.title(), msg.subtitle(), detailLine, accent);
            return;
        }

        // Default: DMZ_NATIVE -> push sleek animated card to DragonMine Z's NotificationHUD
        try {
            int priority = switch (msg.type()) {
                case PHASE_TRANSITION, SEAL_BROKEN -> NotificationHUD.PRIORITY_HIGH;
                case TP_REWARD, INSUFFICIENT_CONTRIBUTION -> NotificationHUD.PRIORITY_NORMAL;
                default -> NotificationHUD.PRIORITY_LOW;
            };
            NotificationHUD.push(
                    Component.m_237113_(msg.title()),
                    msg.subtitle().isEmpty() ? null : Component.m_237113_(msg.subtitle()),
                    msg.detail().isEmpty() ? null : Component.m_237113_(msg.detail()),
                    msg.extra().isEmpty() ? null : Component.m_237113_(msg.extra()),
                    priority
            );
        } catch (Throwable t) {
            warnOnce(t);
            Minecraft mc = Minecraft.m_91087_();
            if (mc != null && mc.f_91074_ != null) {
                mc.f_91074_.m_5661_(Component.m_237113_(msg.title() + " • " + msg.subtitle()), true);
            }
        }
    }

    public static void handleFlightSealState(FlightSealStateS2C msg) {
        if (msg == null) {
            return;
        }
        DmzScalingClientState.updateFlightSeal(msg.sealType(), msg.bossName(), msg.dimensionId());
        refreshFlightSealPin();
    }

    public static void refreshFlightSealPin() {
        try {
            boolean useNativeDmzHud = "DMZ_DEFAULT".equals(DmzScalingClientConfig.getNotificationCardPosition());
            boolean show = useNativeDmzHud
                    && DmzScalingClientState.isSealActive()
                    && DmzScalingClientConfig.isEnableAllNotifications()
                    && DmzScalingClientConfig.isShowFlightSealIndicator()
                    && "DMZ_NATIVE".equals(DmzScalingClientConfig.getHudDisplayMode());
            if (!show) {
                NotificationHUD.unpin(PIN_FLIGHT_SEAL);
                return;
            }
            NotificationHUD.pin(PIN_FLIGHT_SEAL, () -> {
                if (!DmzScalingClientState.isSealActive()
                        || !DmzScalingClientConfig.isEnableAllNotifications()
                        || !DmzScalingClientConfig.isShowFlightSealIndicator()) {
                    return null;
                }
                boolean isEnd = DmzScalingClientState.getActiveSealType() == FlightSealManager.SealType.DIMENSION_END;
                String boss = DmzScalingClientState.getActiveSealBossName();
                String sub = isEnd ? "The End — Ki Flight Sealed" : (boss + " Domain");
                String desc = isEnd ? "Defeat Ender Dragon once to unlock" : "Defeat boss once to unlock Ki Flight";
                return NotificationHUD.Content.of(
                        Component.m_237113_("Ki Flight Sealed"),
                        Component.m_237113_(sub),
                        Component.m_237113_(desc),
                        null
                );
            }, NotificationHUD.PRIORITY_LOW);
        } catch (Throwable t) {
            warnOnce(t);
        }
    }

    public static void clearPinned() {
        try {
            NotificationHUD.unpin(PIN_FLIGHT_SEAL);
            DmzScalingCardOverlay.clearAll();
        } catch (Throwable ignored) {
        }
    }

    private static int resolveAccentForNotifyType(BossNotifyS2C.NotifyType type) {
        return switch (type) {
            case PHASE_TRANSITION -> 0xA855F7;
            case SEAL_BROKEN -> 0x22C55E;
            case TP_REWARD -> 0x38BDF8;
            case INSUFFICIENT_CONTRIBUTION -> 0xF59E0B;
            default -> resolveAccentColorFromDmzHudStyle(true) & 0x00FFFFFF;
        };
    }

    public static int resolveAccentColorFromDmzHudStyle(boolean qualified) {
        try {
            HudStyle style = HudStyle.current();
            if (qualified) {
                return switch (style) {
                    case XENOVERSE -> 0xFF38E8C6;
                    case COMPACT -> 0xFF4ADE80;
                    case VANILLA -> 0xFF55FF55;
                    default -> 0xFF22D3EE; // MODERN cyan-emerald
                };
            }
            return switch (style) {
                case XENOVERSE -> 0xFFFFB020;
                case COMPACT -> 0xFFF59E0B;
                case VANILLA -> 0xFFFFAA00;
                default -> 0xFFFB923C; // MODERN warm amber
            };
        } catch (Throwable ignored) {
            return qualified ? 0xFF22D3EE : 0xFFFB923C;
        }
    }

    private static boolean isNotifyTypeEnabled(BossNotifyS2C.NotifyType type) {
        return switch (type) {
            case BOSS_ENCOUNTER -> DmzScalingClientConfig.isShowBossEncounterBanner();
            case PHASE_TRANSITION -> DmzScalingClientConfig.isShowBossPhaseAlerts();
            case TP_REWARD -> DmzScalingClientConfig.isShowTpRewardNotifications();
            case SEAL_BROKEN -> DmzScalingClientConfig.isShowFlightSealIndicator();
            case INSUFFICIENT_CONTRIBUTION -> DmzScalingClientConfig.isShowTpRewardNotifications()
                    || DmzScalingClientConfig.isShowFlightSealIndicator();
        };
    }

    private static void warnOnce(Throwable t) {
        if (WARNED_HUD_ERROR.compareAndSet(false, true)) {
            DmzScalingMod.LOGGER.warn("[DMZ Scaling] DMZ HUD integration fallback triggered: {}", t.toString());
        }
    }
}
