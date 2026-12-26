package com.dmzscaling.rewards;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.scaling.EntityProfile;
import com.dmzscaling.scaling.ProfileRegistry;
import com.dmzscaling.seal.FirstKillProgressData;
import com.dragonminez.common.config.TpSource;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.StatsSyncS2C;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntUnaryOperator;

/**
 * Grants real DragonMine Z Training Points (TP) and First-Kill unlocks upon scaled Boss/Mini-Boss deaths.
 * Enforces Anti-Carry minimum damage contribution, First-Kill 2.0x jackpot, and anti-farm diminishing returns.
 */
public final class TpRewardManager {

    public record KillRewardOutcome(
            UUID playerId,
            boolean newlyUnlockedFirstKill,
            boolean qualified,
            double damagePercent,
            double requiredPercent,
            int tpGranted
    ) {
    }

    private static final Map<String, Deque<Long>> RECENT_KILL_TIMESTAMPS = new ConcurrentHashMap<>();
    private static final AtomicBoolean WARNED_TP_ERROR = new AtomicBoolean(false);

    private TpRewardManager() {
    }

    /**
     * Smooth raw TP curve calibrated against DMZ saga progression (before DMZ race/gravity/difficulty multipliers).
     */
    public static double computeBaseRawTp(
            DmzScalingHelpers.ScalingTier tier,
            double bossScaledMaxHp,
            double configScale
    ) {
        if (tier == null || tier == DmzScalingHelpers.ScalingTier.NONE || tier == DmzScalingHelpers.ScalingTier.VANILLA_MOB) {
            return 0.0;
        }
        if (!Double.isFinite(bossScaledMaxHp) || bossScaledMaxHp <= 0.0 || configScale <= 0.0) {
            return 0.0;
        }
        double tierFactor = (tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS) ? 1.0 : 0.55;
        // Sublinear power curve: 5K HP -> ~220 raw TP, 60K HP -> ~1.5K raw TP, 180K HP -> ~3.7K raw TP, 425K HP -> ~7.5K raw TP
        double raw = Math.pow(bossScaledMaxHp, 0.80) * 0.23 * tierFactor * configScale;
        return Math.max(25.0 * configScale, Math.min(2_500_000.0, raw));
    }

    public static double computeAntiFarmFactor(int recentKillsInWindow) {
        if (recentKillsInWindow <= 0) return 1.0;
        if (recentKillsInWindow == 1) return 0.50;
        if (recentKillsInWindow == 2) return 0.25;
        return 0.10;
    }

    public static int computePlayerFinalTp(
            double baseRawTp,
            double damageShare,
            boolean firstKill,
            double firstKillMult,
            double antiFarmFactor,
            IntUnaryOperator dmzCalculateTpGainFn
    ) {
        if (baseRawTp <= 0.0 || damageShare <= 0.0 || antiFarmFactor <= 0.0) {
            return 0;
        }
        // Fair co-op share curve: solo (1.0) gets 100%, duo 50/50 gets ~75% each so co-op feels rewarding
        double shareScale = Math.min(1.0, 0.35 + 0.65 * Math.sqrt(DmzScalingHelpers.clamp(damageShare, 0.0, 1.0)));
        double fkMult = firstKill ? Math.max(1.0, firstKillMult) : 1.0;
        int preBoost = (int) Math.max(1L, Math.round(baseRawTp * shareScale * fkMult * antiFarmFactor));
        if (dmzCalculateTpGainFn != null) {
            try {
                int boosted = dmzCalculateTpGainFn.applyAsInt(preBoost);
                return Math.max(preBoost, boosted);
            } catch (Throwable ignored) {
            }
        }
        return preBoost;
    }

    public static List<KillRewardOutcome> handleScaledBossDeath(
            ServerLevel level,
            LivingEntity boss,
            String entityId,
            DmzScalingHelpers.ScalingTier tier,
            double scaledMaxHp
    ) {
        if (level == null || boss == null || entityId == null || entityId.isEmpty()) {
            return Collections.emptyList();
        }
        UUID bossUuid = boss.m_20148_();
        List<DamageContributionTracker.PlayerContribution> contributions =
                DamageContributionTracker.global().evaluateContributions(
                        bossUuid,
                        scaledMaxHp,
                        DmzScalingConfig.getMinFirstKillDamageShare(),
                        DmzScalingConfig.getMinHardBossHpFraction()
                );
        DamageContributionTracker.global().clearBoss(bossUuid);
        if (contributions.isEmpty()) {
            return Collections.emptyList();
        }

        String lowerId = entityId.toLowerCase(Locale.ROOT);
        FirstKillProgressData fkData = FirstKillProgressData.get(level);
        MinecraftServer server = level.m_7654_();
        double profTpMult = ProfileRegistry.getEntityProfile(lowerId).map(EntityProfile::tpMultiplier).orElse(1.0);
        double baseRawTp = computeBaseRawTp(tier, scaledMaxHp, DmzScalingConfig.getTpRewardScaleMultiplier() * profTpMult);
        boolean tpEnabled = DmzScalingConfig.isTpRewardsEnabled() && baseRawTp > 0.0;
        long nowMs = System.currentTimeMillis();
        long windowMs = Math.max(0L, DmzScalingConfig.getTpAntiFarmWindowSeconds() * 1000L);

        String firstKillScope = DmzScalingConfig.getFirstKillScope();
        boolean worldWasAlreadyDefeated = "WORLD".equalsIgnoreCase(firstKillScope)
                && fkData.hasFirstKill(null, lowerId, "WORLD");

        List<KillRewardOutcome> outcomes = new ArrayList<>(contributions.size());
        for (DamageContributionTracker.PlayerContribution contrib : contributions) {
            UUID pid = contrib.playerId();
            if (!contrib.qualified()) {
                outcomes.add(new KillRewardOutcome(pid, false, false, contrib.percentOfEffectivePool(), contrib.requiredPercent(), 0));
                continue;
            }
            boolean newlyUnlocked = fkData.markFirstKill(pid, lowerId, firstKillScope);
            if ("WORLD".equalsIgnoreCase(firstKillScope) && !worldWasAlreadyDefeated) {
                // Every qualified participant on the very first world kill shares the First-Kill unlock & bonus
                newlyUnlocked = true;
            }
            int grantedTp = 0;
            if (tpEnabled && server != null) {
                ServerPlayer sp = server.m_6846_().m_11259_(pid);
                if (sp != null) {
                    int recentCount = countAndRecordRecentKills(pid, lowerId, nowMs, windowMs);
                    double antiFarm = newlyUnlocked ? 1.0 : computeAntiFarmFactor(recentCount);
                    grantedTp = grantTpToPlayer(sp, baseRawTp, contrib.percentOfEffectivePool(), newlyUnlocked, antiFarm);
                }
            }
            outcomes.add(new KillRewardOutcome(
                    pid,
                    newlyUnlocked,
                    true,
                    contrib.percentOfEffectivePool(),
                    contrib.requiredPercent(),
                    grantedTp
            ));
        }
        return Collections.unmodifiableList(outcomes);
    }

    public static void grantFlatModestTp(ServerPlayer player, double bossScaledMaxHp) {
        if (player == null || !DmzScalingConfig.isTpRewardsEnabled()) {
            return;
        }
        double raw = computeBaseRawTp(DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS, bossScaledMaxHp,
                DmzScalingConfig.getTpRewardScaleMultiplier() * 0.55);
        grantTpToPlayer(player, raw, 1.0, false, 1.0);
    }

    private static int grantTpToPlayer(
            ServerPlayer player,
            double baseRawTp,
            double damageShare,
            boolean firstKill,
            double antiFarmFactor
    ) {
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (data == null || data.getResources() == null) {
                return 0;
            }
            int amount = computePlayerFinalTp(
                    baseRawTp,
                    damageShare,
                    firstKill,
                    DmzScalingConfig.getFirstKillTpMultiplier(),
                    antiFarmFactor,
                    raw -> data.calculateTPGain(raw, TpSource.KILL)
            );
            if (amount <= 0) {
                return 0;
            }
            double currentTp = data.getResources().getTrainingPointsExact();
            data.getResources().setTrainingPointsExact(currentTp + amount);
            NetworkHandler.sendToTrackingEntityAndSelf(new StatsSyncS2C(player), player);
            return amount;
        } catch (Throwable t) {
            if (WARNED_TP_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to grant DMZ TP reward: {}", t.toString());
            }
            return 0;
        }
    }

    private static int countAndRecordRecentKills(UUID playerId, String entityId, long nowMs, long windowMs) {
        if (windowMs <= 0L) {
            return 0;
        }
        String key = playerId + "|" + entityId;
        Deque<Long> q = RECENT_KILL_TIMESTAMPS.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && (nowMs - q.peekFirst()) > windowMs) {
                q.pollFirst();
            }
            int countBefore = q.size();
            q.addLast(nowMs);
            return countBefore;
        }
    }

    public static void clearAntiFarmHistory() {
        RECENT_KILL_TIMESTAMPS.clear();
    }
}
