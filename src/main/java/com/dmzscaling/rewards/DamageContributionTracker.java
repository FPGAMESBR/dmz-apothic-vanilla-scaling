package com.dmzscaling.rewards;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.compat.NoeaCompatBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks real per-player combat damage contribution on scaled Bosses & Mini-Bosses.
 * - Clamps overkill damage to remaining entity/barrier HP so late 1%-HP finishers cannot steal %.
 * - Attributes projectiles, Ki blasts, spells, and pets/summons to their owning player.
 * - Persists across player death/reconnect for the boss's entire lifetime (cleared on boss death/despawn).
 * - Enforces Anti-Carry minimum contribution thresholds scaling smoothly for legit multi-player raids.
 */
public final class DamageContributionTracker {

    public record PlayerContribution(
            UUID playerId,
            double damageDealt,
            double percentOfEffectivePool,
            double requiredPercent,
            boolean qualified,
            int rank,
            int totalContributors
    ) {
    }

    private static final DamageContributionTracker GLOBAL = new DamageContributionTracker();

    private final Map<UUID, Map<UUID, Double>> bossContributions = new ConcurrentHashMap<>();

    public DamageContributionTracker() {
    }

    public static DamageContributionTracker global() {
        return GLOBAL;
    }

    /**
     * Records damage dealt by playerId to bossUuid, clamped to remainingTargetHp to prevent overkill inflation.
     */
    public void recordDamage(UUID bossUuid, UUID playerId, double rawDamage, double remainingTargetHp) {
        if (bossUuid == null || playerId == null || !Double.isFinite(rawDamage) || rawDamage <= 0.0) {
            return;
        }
        double clamped = (Double.isFinite(remainingTargetHp) && remainingTargetHp > 0.0)
                ? Math.min(rawDamage, remainingTargetHp)
                : rawDamage;
        if (clamped <= 0.0) {
            return;
        }
        bossContributions
                .computeIfAbsent(bossUuid, k -> new ConcurrentHashMap<>())
                .merge(playerId, clamped, Double::sum);
    }

    public int getContributorCount(UUID bossUuid) {
        if (bossUuid == null) return 0;
        Map<UUID, Double> map = bossContributions.get(bossUuid);
        return (map == null) ? 0 : map.size();
    }

    public Set<UUID> getContributorUuids(UUID bossUuid) {
        if (bossUuid == null) return Collections.emptySet();
        Map<UUID, Double> map = bossContributions.get(bossUuid);
        return (map == null || map.isEmpty()) ? Collections.emptySet() : Set.copyOf(map.keySet());
    }

    public void clearBoss(UUID bossUuid) {
        if (bossUuid != null) {
            bossContributions.remove(bossUuid);
        }
    }

    public void clearAll() {
        bossContributions.clear();
    }

    public static double computeRequiredShare(int contributorCount, double minShareConfig, double hardFloorConfig) {
        double floor = DmzScalingHelpers.clamp(hardFloorConfig, 0.01, 0.50);
        double minShare = DmzScalingHelpers.clamp(minShareConfig, floor, 1.0);
        int n = Math.max(1, contributorCount);
        double raidAdjusted = 0.60 / n;
        return Math.max(floor, Math.min(minShare, raidAdjusted));
    }

    public List<PlayerContribution> evaluateContributions(
            UUID bossUuid,
            double bossScaledMaxHp,
            double minShareConfig,
            double hardFloorConfig
    ) {
        if (bossUuid == null) {
            return Collections.emptyList();
        }
        Map<UUID, Double> rawMap = bossContributions.get(bossUuid);
        if (rawMap == null || rawMap.isEmpty()) {
            return Collections.emptyList();
        }
        double totalRecorded = 0.0;
        List<Map.Entry<UUID, Double>> entries = new ArrayList<>(rawMap.size());
        for (Map.Entry<UUID, Double> e : rawMap.entrySet()) {
            if (e.getKey() != null && e.getValue() != null && e.getValue() > 0.0) {
                totalRecorded += e.getValue();
                entries.add(e);
            }
        }
        if (entries.isEmpty() || totalRecorded <= 0.0) {
            return Collections.emptyList();
        }
        entries.sort(Comparator.comparingDouble((Map.Entry<UUID, Double> e) -> e.getValue()).reversed());

        // Denominator uses max(bossScaledMaxHp, totalRecorded) so boss regen/barrier damage cannot inflate >100%
        double denom = Math.max(Math.max(1.0, bossScaledMaxHp), totalRecorded);
        int n = entries.size();
        double requiredShare = computeRequiredShare(n, minShareConfig, hardFloorConfig);

        List<PlayerContribution> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Map.Entry<UUID, Double> e = entries.get(i);
            double dmg = e.getValue();
            double pct = DmzScalingHelpers.clamp(dmg / denom, 0.0, 1.0);
            boolean qualified = pct + 1.0e-6 >= requiredShare;
            out.add(new PlayerContribution(e.getKey(), dmg, pct, requiredShare, qualified, i + 1, n));
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Resolves the real owning player UUID for direct attacks, projectiles (Ki blasts/spells/arrows),
     * and owned pets/summons while honoring companionDamageCountsForFirstKill for Noea companions.
     */
    public static UUID resolveAttributablePlayer(DamageSource source, boolean allowNoeaCompanionCredit) {
        if (source == null) {
            return null;
        }
        Entity indirect = source.m_7639_();
        Entity direct = source.m_7640_();

        if (indirect instanceof ServerPlayer sp) {
            return sp.m_20148_();
        }
        if (direct instanceof ServerPlayer sp) {
            return sp.m_20148_();
        }
        if (direct instanceof Projectile proj) {
            Entity owner = proj.m_19749_();
            if (owner instanceof ServerPlayer sp) {
                return sp.m_20148_();
            }
            if (owner != null) {
                UUID u = resolveOwnedEntityOwner(owner, allowNoeaCompanionCredit);
                if (u != null) return u;
            }
        }
        if (indirect != null) {
            UUID u = resolveOwnedEntityOwner(indirect, allowNoeaCompanionCredit);
            if (u != null) return u;
        }
        if (direct != null) {
            return resolveOwnedEntityOwner(direct, allowNoeaCompanionCredit);
        }
        return null;
    }

    private static UUID resolveOwnedEntityOwner(Entity entity, boolean allowNoeaCompanionCredit) {
        if (NoeaCompatBridge.isNoeaCompanion(entity)) {
            return allowNoeaCompanionCredit ? NoeaCompatBridge.extractNoeaCompanionOwner(entity) : null;
        }
        if (entity instanceof TamableAnimal tamable && tamable.m_21824_() && tamable.m_21805_() != null) {
            return tamable.m_21805_();
        }
        if (entity instanceof OwnableEntity ownable && ownable.m_21805_() != null) {
            return ownable.m_21805_();
        }
        return null;
    }
}
