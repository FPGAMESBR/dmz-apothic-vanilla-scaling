package com.dmzscaling.seal;

import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.scaling.EntityProfile;
import com.dmzscaling.scaling.ProfileRegistry;
import com.dragonminez.common.init.entities.ki.AbstractKiProjectile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Boss Domain Ki Suppression mechanic:
 * Selected ground/dungeon bosses (default: Warden's Deep Dark Silence Domain; configurable via
 * domainKiSuppressionBosses) absorb and nullify player ranged DMZ Ki attacks inside their cylindrical
 * Domain, turning the encounter into a close-quarters martial arts duel.
 * Never suppresses Ki in The End (where Ki is needed for Ender Dragon & End Crystals),
 * Noea arena dimensions, Creative/Spectator mode, or after First-Kill when firstKillOnly=true.
 */
public final class DomainKiSuppressionManager {

    public record SuppressionResult(boolean suppressed, String bossEntityId, String bossDisplayName) {
        public static final SuppressionResult NONE = new SuppressionResult(false, "", "");
    }

    private static final Map<UUID, Long> LAST_SUPPRESS_HINT_TICK = new ConcurrentHashMap<>();

    private DomainKiSuppressionManager() {
    }

    public static void clearPlayerState(UUID playerId) {
        if (playerId != null) {
            LAST_SUPPRESS_HINT_TICK.remove(playerId);
        }
    }

    public static void clearAll() {
        LAST_SUPPRESS_HINT_TICK.clear();
    }

    public static boolean isKiSuppressionDomainBoss(String entityId, Set<String> configuredBossIds) {
        if (entityId == null || entityId.isEmpty()) {
            return false;
        }
        String lower = entityId.toLowerCase(Locale.ROOT);
        java.util.Optional<EntityProfile> prof = ProfileRegistry.getEntityProfile(lower);
        if (prof.isPresent() && prof.get().kiSuppressionOverride() != null) {
            return prof.get().kiSuppressionOverride();
        }
        return configuredBossIds != null && configuredBossIds.contains(lower);
    }

    /**
     * Pure-Java domain Ki suppression evaluator tested standalone without booting Minecraft.
     */
    public static SuppressionResult evaluateSuppression(
            String playerDimId,
            double px,
            double py,
            double pz,
            boolean creativeOrSpectator,
            boolean suppressionEnabled,
            boolean firstKillOnly,
            Predicate<String> hasFirstKillFn,
            Set<String> kiSuppressionBossIds,
            Collection<FlightSealManager.ActiveDomainBoss> activeDomainBosses,
            double horizontalRadius,
            double verticalRange
    ) {
        if (!suppressionEnabled || creativeOrSpectator || playerDimId == null || playerDimId.isEmpty()) {
            return SuppressionResult.NONE;
        }
        String dimLower = playerDimId.toLowerCase(Locale.ROOT);
        if (FlightSealManager.THE_END_DIM.equals(dimLower) || NoeaCompatBridge.isNoeaDimension(dimLower)) {
            return SuppressionResult.NONE;
        }
        if (kiSuppressionBossIds == null || kiSuppressionBossIds.isEmpty()
                || activeDomainBosses == null || activeDomainBosses.isEmpty()) {
            return SuppressionResult.NONE;
        }

        double rSq = horizontalRadius * horizontalRadius;
        double maxDy = Math.max(4.0, verticalRange);
        for (FlightSealManager.ActiveDomainBoss boss : activeDomainBosses) {
            if (boss == null || !dimLower.equals(boss.dimensionId())) {
                continue;
            }
            if (!isKiSuppressionDomainBoss(boss.entityId(), kiSuppressionBossIds)) {
                continue;
            }
            if (firstKillOnly && hasFirstKillFn != null && hasFirstKillFn.test(boss.entityId())) {
                continue;
            }
            double dx = px - boss.x();
            double dz = pz - boss.z();
            double dy = Math.abs(py - boss.y());
            if ((dx * dx + dz * dz) <= rSq && dy <= maxDy) {
                return new SuppressionResult(true, boss.entityId(), boss.displayName());
            }
        }
        return SuppressionResult.NONE;
    }

    /**
     * Evaluates & nullifies a player-owned DMZ Ki projectile if fired inside an active Ki-Suppression Boss Domain.
     * Returns true if the projectile was suppressed and discarded.
     */
    public static boolean trySuppressKiProjectile(ServerLevel level, AbstractKiProjectile proj) {
        if (level == null || proj == null || !proj.m_6084_() || !DmzScalingConfig.isDomainKiSuppressionEnabled()) {
            return false;
        }
        if (!(proj.m_19749_() instanceof ServerPlayer owner)) {
            return false;
        }
        String dimId = level.m_46472_().m_135782_().toString();
        boolean bypass = owner.m_7500_() || owner.m_5833_();
        SuppressionResult res = evaluateSuppression(
                dimId,
                owner.m_20185_(),
                owner.m_20186_(),
                owner.m_20189_(),
                bypass,
                true,
                DmzScalingConfig.isDomainKiSuppressionFirstKillOnly(),
                bossId -> FlightSealManager.hasPlayerUnlockedBoss(owner, bossId),
                DmzScalingConfig.getDomainKiSuppressionBossesSet(),
                FlightSealManager.getActiveDomainBosses(),
                DmzScalingConfig.getDomainSealRadius(),
                DmzScalingConfig.getDomainSealVerticalRange()
        );
        if (!res.suppressed()) {
            return false;
        }

        level.m_8767_(ParticleTypes.f_123799_, proj.m_20185_(), proj.m_20186_(), proj.m_20189_(),
                10, 0.4, 0.4, 0.4, 0.05);
        level.m_8767_(ParticleTypes.f_123810_, proj.m_20185_(), proj.m_20186_(), proj.m_20189_(),
                5, 0.3, 0.3, 0.3, 0.03);
        level.m_6263_(null, proj.m_20185_(), proj.m_20186_(), proj.m_20189_(),
                SoundEvents.f_11894_, SoundSource.HOSTILE, 0.6f, 1.8f);
        proj.m_146870_();

        long nowTick = level.m_46467_();
        Long prev = LAST_SUPPRESS_HINT_TICK.get(owner.m_20148_());
        if (prev == null || (nowTick - prev) >= 40L) {
            LAST_SUPPRESS_HINT_TICK.put(owner.m_20148_(), nowTick);
            owner.m_5661_(Component.m_237113_(
                    "§5✦ " + res.bossDisplayName() + " Domain §7— §dKi Suppressed! Engage in melee!"
            ), true);
        }
        return true;
    }
}
