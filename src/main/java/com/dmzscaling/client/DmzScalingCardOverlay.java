package com.dmzscaling.client;

import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.seal.FlightSealManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Custom DMZ-styled notification card & Flight Seal badge overlay rendered at the user's chosen
 * screen anchor (TOP_LEFT, TOP_CENTER, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_RIGHT) so minimap mods
 * in the top-right corner are never obscured.
 */
public final class DmzScalingCardOverlay implements IGuiOverlay {

    public static final DmzScalingCardOverlay INSTANCE = new DmzScalingCardOverlay();

    private static final int CARD_WIDTH = 176;
    private static final int CARD_GAP = 6;
    private static final long DURATION_MS = 5000L;
    private static final int MAX_TRANSIENT = 3;

    private static final int BG_COLOR = 0xCC0B101B;
    private static final int BORDER_COLOR = 0xCC2A3548;

    private record CardEntry(String title, String subtitle, String detail, int accentRgb, long createdAtMs, boolean pinned) {
    }

    private static final Deque<CardEntry> TRANSIENT = new ConcurrentLinkedDeque<>();

    private DmzScalingCardOverlay() {
    }

    public static void pushCard(String title, String subtitle, String detail, int accentRgb) {
        if (title == null || title.isBlank()) {
            return;
        }
        TRANSIENT.addFirst(new CardEntry(
                title,
                subtitle != null ? subtitle : "",
                detail != null ? detail : "",
                accentRgb & 0x00FFFFFF,
                System.currentTimeMillis(),
                false
        ));
        while (TRANSIENT.size() > MAX_TRANSIENT) {
            TRANSIENT.pollLast();
        }
    }

    public static void clearAll() {
        TRANSIENT.clear();
    }

    /**
     * Pure-Java layout calculator tested standalone without booting Minecraft.
     */
    public static int[] computeCardXY(String position, int screenW, int screenH, int cardW, int cardH, int stackIndex) {
        String norm = DmzScalingClientConfig.normalizeNotificationCardPosition(position);
        int marginX = 10;
        int step = cardH + CARD_GAP;
        return switch (norm) {
            case "TOP_LEFT" -> new int[]{marginX, 68 + stackIndex * step};
            case "TOP_CENTER" -> new int[]{Math.max(4, (screenW - cardW) / 2), 66 + stackIndex * step};
            case "BOTTOM_LEFT" -> new int[]{marginX, Math.max(8, screenH - cardH - 14 - stackIndex * step)};
            case "BOTTOM_RIGHT" -> new int[]{Math.max(4, screenW - cardW - marginX), Math.max(8, screenH - cardH - 14 - stackIndex * step)};
            default -> new int[]{Math.max(4, screenW - cardW - marginX), 10 + stackIndex * step}; // TOP_RIGHT
        };
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
        if (!DmzScalingClientConfig.isEnableAllNotifications()
                || !"DMZ_NATIVE".equals(DmzScalingClientConfig.getHudDisplayMode())) {
            return;
        }
        String pos = DmzScalingClientConfig.getNotificationCardPosition();
        if ("DMZ_DEFAULT".equals(pos)) {
            return;
        }
        Minecraft mc = Minecraft.m_91087_();
        if (mc == null || mc.f_91074_ == null || mc.f_91066_.f_92062_) {
            return;
        }

        long now = System.currentTimeMillis();
        List<CardEntry> visible = new ArrayList<>(MAX_TRANSIENT + 1);

        // Optional pinned Ki Flight Sealed badge
        if (DmzScalingClientState.isSealActive() && DmzScalingClientConfig.isShowFlightSealIndicator()) {
            boolean isEnd = DmzScalingClientState.getActiveSealType() == FlightSealManager.SealType.DIMENSION_END;
            String boss = DmzScalingClientState.getActiveSealBossName();
            String sub = isEnd ? "The End — Ki Flight Sealed" : (boss + " Domain");
            String desc = isEnd ? "Defeat Ender Dragon once to unlock" : "Defeat boss once to unlock Ki Flight";
            visible.add(new CardEntry("Ki Flight Sealed", sub, desc, 0xFB923C, now, true));
        }

        Iterator<CardEntry> it = TRANSIENT.iterator();
        while (it.hasNext()) {
            CardEntry e = it.next();
            if ((now - e.createdAtMs()) > DURATION_MS) {
                it.remove();
            } else {
                visible.add(e);
            }
        }
        if (visible.isEmpty()) {
            return;
        }

        Font font = mc.f_91062_;
        for (int i = 0; i < visible.size(); i++) {
            CardEntry entry = visible.get(i);
            boolean hasSub = !entry.subtitle().isEmpty();
            boolean hasDet = !entry.detail().isEmpty();
            int cardH = 16 + (hasSub ? 10 : 0) + (hasDet ? 10 : 0);

            int[] xy = computeCardXY(pos, screenWidth, screenHeight, CARD_WIDTH, cardH, i);
            int x = xy[0];
            int y = xy[1];

            // Background panel + subtle border + DMZ left accent stripe
            g.m_280509_(x, y, x + CARD_WIDTH, y + cardH, BG_COLOR);
            g.m_280509_(x, y, x + CARD_WIDTH, y + 1, BORDER_COLOR);
            g.m_280509_(x, y + cardH - 1, x + CARD_WIDTH, y + cardH, BORDER_COLOR);
            g.m_280509_(x + CARD_WIDTH - 1, y, x + CARD_WIDTH, y + cardH, BORDER_COLOR);
            g.m_280509_(x, y, x + 3, y + cardH, 0xFF000000 | entry.accentRgb());

            int textX = x + 7;
            int textY = y + 4;
            int maxTextW = CARD_WIDTH - 11;

            g.m_280488_(font, trimToWidth(font, entry.title(), maxTextW), textX, textY, 0xFFF8FAFC);
            if (hasSub) {
                textY += 10;
                g.m_280488_(font, trimToWidth(font, entry.subtitle(), maxTextW), textX, textY, 0xFFCBD5E1);
            }
            if (hasDet) {
                textY += 10;
                g.m_280488_(font, trimToWidth(font, entry.detail(), maxTextW), textX, textY, 0xFF94A3B8);
            }
        }
    }

    private static String trimToWidth(Font font, String text, int maxW) {
        if (font.m_92895_(text) <= maxW) {
            return text;
        }
        String trimmed = font.m_92834_(text, Math.max(10, maxW - 8));
        return trimmed + "..";
    }
}
