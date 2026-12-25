package com.dmzscaling.client;

import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.network.BossContributionS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * Slim DMZ-styled Boss Contribution & Ender Dragon Void Barrier meter rendered directly below
 * the active Minecraft Boss Health Bar stack (adapts automatically to HudStyle & BossBar count).
 */
public final class BossContributionOverlay implements IGuiOverlay {

    public static final BossContributionOverlay INSTANCE = new BossContributionOverlay();

    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;
    private static final int BG_COLOR = 0xAA0B101B;
    private static final int BORDER_COLOR = 0xCC2A3548;
    private static final int TRACK_COLOR = 0xCC1B2230;
    private static final int THRESHOLD_TICK_COLOR = 0xFFFFFFFF;
    private static final int BARRIER_FILL_COLOR = 0xFFAE52FF;
    private static final int BARRIER_TRACK_COLOR = 0xCC261238;

    private static volatile Field bossEventsMapField;
    private static volatile boolean bossFieldChecked = false;

    private BossContributionOverlay() {
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
        if (!DmzScalingClientConfig.isEnableAllNotifications()
                || !DmzScalingClientConfig.isShowBossContributionBar()
                || "OFF".equals(DmzScalingClientConfig.getHudDisplayMode())) {
            return;
        }
        Minecraft mc = Minecraft.m_91087_();
        if (mc == null || mc.f_91074_ == null || mc.f_91066_.f_92062_) {
            return;
        }
        BossContributionS2C snap = DmzScalingClientState.getActiveContribution();
        if (snap == null) {
            return;
        }

        Font font = mc.f_91062_;
        int bossBarCount = countVisibleBossBars(mc);
        // Position cleanly right below Minecraft's BossBar stack (12px start + 19px per bar)
        int topY = (bossBarCount > 0) ? (12 + bossBarCount * 19 + 4) : 14;
        int x = (screenWidth - BAR_WIDTH) / 2;

        boolean hasBarrier = snap.barrierMaxHp() > 0.0 && snap.barrierHp() > 0.0;
        int panelHeight = hasBarrier ? 30 : 19;

        // Sleek translucent DMZ panel frame
        g.m_280509_(x - 4, topY - 2, x + BAR_WIDTH + 4, topY + panelHeight, BG_COLOR);
        g.m_280509_(x - 4, topY - 2, x + BAR_WIDTH + 4, topY - 1, BORDER_COLOR);
        g.m_280509_(x - 4, topY + panelHeight - 1, x + BAR_WIDTH + 4, topY + panelHeight, BORDER_COLOR);

        // Header text: Left = Damage & %, Right = Threshold/Qualified + Co-op Rank
        String dmgTxt = DmzHudAdapter.formatCompactNumber(snap.playerDamage());
        int pctInt = (int) Math.round(snap.playerPercent() * 100.0);
        int reqInt = (int) Math.round(snap.requiredPercent() * 100.0);
        String leftLabel = dmgTxt + " (" + pctInt + "%)";
        String statusMark = snap.qualified() ? "✓" : ("/" + reqInt + "%");
        String coopTag = (snap.contributorCount() > 1)
                ? (" #" + snap.rank() + "/" + snap.contributorCount() + "P")
                : "";
        String rightLabel = statusMark + coopTag;

        int accent = DmzHudAdapter.resolveAccentColorFromDmzHudStyle(snap.qualified());
        g.m_280488_(font, leftLabel, x, topY, 0xFFE2E8F0);
        int rightW = font.m_92895_(rightLabel);
        g.m_280488_(font, rightLabel, x + BAR_WIDTH - rightW, topY, accent);

        // Slim contribution progress bar + vertical Anti-Carry threshold tick
        int barY = topY + 10;
        g.m_280509_(x, barY, x + BAR_WIDTH, barY + BAR_HEIGHT, TRACK_COLOR);
        double fillFrac = Math.max(0.0, Math.min(1.0, snap.playerPercent()));
        int fillW = (int) Math.round(BAR_WIDTH * fillFrac);
        if (fillW > 0) {
            g.m_280509_(x, barY, x + fillW, barY + BAR_HEIGHT, accent);
        }
        int reqX = x + (int) Math.round(BAR_WIDTH * Math.max(0.0, Math.min(1.0, snap.requiredPercent())));
        g.m_280509_(reqX, barY - 1, Math.min(x + BAR_WIDTH, reqX + 1), barY + BAR_HEIGHT + 1, THRESHOLD_TICK_COLOR);

        // Optional Void Barrier sub-bar (Ender Dragon Phase II/III)
        if (hasBarrier) {
            int barrierTextY = barY + BAR_HEIGHT + 3;
            String barrierTxt = "Void Barrier: " + DmzHudAdapter.formatCompactNumber(snap.barrierHp())
                    + " (" + Math.max(0, snap.barrierSecondsLeft()) + "s)";
            g.m_280488_(font, barrierTxt, x, barrierTextY, 0xFFD8B4FE);

            int bBarY = barrierTextY + 9;
            g.m_280509_(x, bBarY, x + BAR_WIDTH, bBarY + 3, BARRIER_TRACK_COLOR);
            double bFrac = Math.max(0.0, Math.min(1.0, snap.barrierHp() / snap.barrierMaxHp()));
            int bW = (int) Math.round(BAR_WIDTH * bFrac);
            if (bW > 0) {
                g.m_280509_(x, bBarY, x + bW, bBarY + 3, BARRIER_FILL_COLOR);
            }
        }
    }

    private static int countVisibleBossBars(Minecraft mc) {
        try {
            BossHealthOverlay overlay = mc.f_91065_.m_93090_();
            if (overlay == null) {
                return 0;
            }
            if (!bossFieldChecked) {
                bossFieldChecked = true;
                try {
                    Field f = BossHealthOverlay.class.getDeclaredField("f_93699_");
                    f.setAccessible(true);
                    bossEventsMapField = f;
                } catch (Throwable ignored) {
                }
            }
            Field f = bossEventsMapField;
            if (f != null && f.get(overlay) instanceof Map<?, ?> map) {
                return Math.min(4, map.size());
            }
        } catch (Throwable ignored) {
        }
        return 1;
    }
}
