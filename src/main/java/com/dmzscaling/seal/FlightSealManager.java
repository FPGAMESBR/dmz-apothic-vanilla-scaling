package com.dmzscaling.seal;

import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.scaling.EntityProfile;
import com.dmzscaling.scaling.ProfileRegistry;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.ProgressionSyncS2C;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

/**
 * Enforces First-Kill DragonMine Z Ki Flight Seals strictly per ServerPlayer:
 * - Dimension-wide seal in minecraft:the_end until first Ender Dragon defeat.
 * - Cylindrical Arena Domain seal (horizontal radius + vertical +/- Y tolerance) around
 *   active ground/dungeon bosses until their first defeat.
 * Blocks ONLY DMZ Ki flight ("fly" skill), never Elytra, Flying Nimbus, or modded flight.
 */
public final class FlightSealManager {

    public static final String THE_END_DIM = "minecraft:the_end";
    public static final String ENDER_DRAGON_ID = "minecraft:ender_dragon";
    private static final ResourceLocation VANILLA_DRAGON_ADV = new ResourceLocation("minecraft", "end/kill_dragon");

    public enum SealType {
        NONE,
        DIMENSION_END,
        BOSS_DOMAIN
    }

    public record ActiveDomainBoss(
            UUID entityUuid,
            String entityId,
            String displayName,
            String dimensionId,
            double x,
            double y,
            double z
    ) {
    }

    public record SealEvaluation(
            SealType type,
            String bossEntityId,
            String bossDisplayName,
            String dimensionId
    ) {
        public static final SealEvaluation UNSEALED = new SealEvaluation(SealType.NONE, "", "", "");

        public boolean isSealed() {
            return type != SealType.NONE;
        }
    }

    private static final Map<UUID, ActiveDomainBoss> ACTIVE_DOMAIN_BOSSES = new ConcurrentHashMap<>();
    private static final Map<UUID, SealEvaluation> LAST_PLAYER_SEAL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_DENY_HINT_TICK = new ConcurrentHashMap<>();
    private static final AtomicBoolean WARNED_SEAL_ERROR = new AtomicBoolean(false);

    private FlightSealManager() {
    }

    public static Collection<ActiveDomainBoss> getActiveDomainBosses() {
        return Collections.unmodifiableCollection(ACTIVE_DOMAIN_BOSSES.values());
    }

    public static void registerOrUpdateDomainBoss(LivingEntity boss, String entityId) {
        if (boss == null || entityId == null || entityId.isEmpty() || !boss.m_6084_()) {
            return;
        }
        String lower = entityId.toLowerCase(Locale.ROOT);
        if (!isDomainSealBoss(lower) && !DmzScalingConfig.getDomainKiSuppressionBossesSet().contains(lower)) {
            return;
        }
        String dimId = boss.m_9236_().m_46472_().m_135782_().toString().toLowerCase(Locale.ROOT);
        if (NoeaCompatBridge.isNoeaDimension(dimId)) {
            return;
        }
        ACTIVE_DOMAIN_BOSSES.put(
                boss.m_20148_(),
                new ActiveDomainBoss(
                        boss.m_20148_(),
                        lower,
                        boss.m_5446_().getString(),
                        dimId,
                        boss.m_20185_(),
                        boss.m_20186_(),
                        boss.m_20189_()
                )
        );
    }

    public static void unregisterDomainBoss(UUID uuid) {
        if (uuid != null) {
            ACTIVE_DOMAIN_BOSSES.remove(uuid);
        }
    }

    public static void clearPlayerState(UUID playerId) {
        if (playerId != null) {
            LAST_PLAYER_SEAL.remove(playerId);
            LAST_DENY_HINT_TICK.remove(playerId);
        }
    }

    public static void clearAll() {
        ACTIVE_DOMAIN_BOSSES.clear();
        LAST_PLAYER_SEAL.clear();
        LAST_DENY_HINT_TICK.clear();
    }

    public static boolean isDomainSealBoss(String entityId) {
        if (entityId == null || entityId.isEmpty()) {
            return false;
        }
        String lower = entityId.toLowerCase(Locale.ROOT);
        Optional<EntityProfile> prof = ProfileRegistry.getEntityProfile(lower);
        if (prof.isPresent() && prof.get().flightSealOverride() != null) {
            return prof.get().flightSealOverride();
        }
        return DmzScalingConfig.getDomainFlightSealBossesSet().contains(lower);
    }

    /**
     * Pure-Java seal evaluator tested standalone without booting Minecraft.
     */
    public static SealEvaluation evaluateSeal(
            UUID playerId,
            String playerDimId,
            double px,
            double py,
            double pz,
            boolean creativeOrSpectator,
            boolean sealEnabled,
            String firstKillScope,
            Predicate<String> hasFirstKillFn,
            Collection<ActiveDomainBoss> activeDomainBosses,
            double horizontalRadius,
            double verticalRange
    ) {
        if (!sealEnabled || creativeOrSpectator || playerDimId == null || playerDimId.isEmpty()) {
            return SealEvaluation.UNSEALED;
        }
        String dimLower = playerDimId.toLowerCase(Locale.ROOT);
        if (NoeaCompatBridge.isNoeaDimension(dimLower)) {
            return SealEvaluation.UNSEALED;
        }

        // 1. Dimension-wide End seal (ONLY for Ender Dragon until first kill)
        if (THE_END_DIM.equals(dimLower)) {
            if (hasFirstKillFn == null || !hasFirstKillFn.test(ENDER_DRAGON_ID)) {
                return new SealEvaluation(SealType.DIMENSION_END, ENDER_DRAGON_ID, "Ender Dragon", dimLower);
            }
            return SealEvaluation.UNSEALED;
        }

        // 2. Cylindrical Boss Domain seal (horizontal radius AND +/- vertical range)
        if (activeDomainBosses == null || activeDomainBosses.isEmpty()) {
            return SealEvaluation.UNSEALED;
        }
        double rSq = horizontalRadius * horizontalRadius;
        double maxDy = Math.max(4.0, verticalRange);
        for (ActiveDomainBoss boss : activeDomainBosses) {
            if (boss == null || !dimLower.equals(boss.dimensionId())) {
                continue;
            }
            if (!isDomainSealBoss(boss.entityId())) {
                continue;
            }
            if (hasFirstKillFn != null && hasFirstKillFn.test(boss.entityId())) {
                continue;
            }
            double dx = px - boss.x();
            double dz = pz - boss.z();
            double dy = Math.abs(py - boss.y());
            if ((dx * dx + dz * dz) <= rSq && dy <= maxDy) {
                return new SealEvaluation(SealType.BOSS_DOMAIN, boss.entityId(), boss.displayName(), dimLower);
            }
        }
        return SealEvaluation.UNSEALED;
    }

    public static boolean hasPlayerUnlockedBoss(ServerPlayer player, String bossEntityId) {
        if (player == null || bossEntityId == null || bossEntityId.isEmpty()) {
            return true;
        }
        if (!(player.m_9236_() instanceof ServerLevel level)) {
            return true;
        }
        String lower = bossEntityId.toLowerCase(Locale.ROOT);
        FirstKillProgressData data = FirstKillProgressData.get(level);
        if (data.hasFirstKill(player.m_20148_(), lower, DmzScalingConfig.getFirstKillScope())) {
            return true;
        }
        // Optional migration support for pre-existing worlds with vanilla dragon advancement
        if (ENDER_DRAGON_ID.equals(lower) && DmzScalingConfig.isImportVanillaDragonAdvancement()) {
            MinecraftServer server = level.m_7654_();
            if (server != null) {
                Advancement adv = server.m_129889_().m_136041_(VANILLA_DRAGON_ADV);
                if (adv != null && player.m_8960_().m_135996_(adv).m_8193_()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static SealEvaluation evaluateForPlayer(ServerPlayer player) {
        if (player == null || !(player.m_9236_() instanceof ServerLevel)) {
            return SealEvaluation.UNSEALED;
        }
        String dimId = player.m_9236_().m_46472_().m_135782_().toString().toLowerCase(Locale.ROOT);
        boolean bypass = player.m_7500_() || player.m_5833_();
        if (!THE_END_DIM.equals(dimId) && ACTIVE_DOMAIN_BOSSES.isEmpty()) {
            return SealEvaluation.UNSEALED;
        }
        return evaluateSeal(
                player.m_20148_(),
                dimId,
                player.m_20185_(),
                player.m_20186_(),
                player.m_20189_(),
                bypass,
                DmzScalingConfig.isFlightSealEnabled(),
                DmzScalingConfig.getFirstKillScope(),
                bossId -> hasPlayerUnlockedBoss(player, bossId),
                ACTIVE_DOMAIN_BOSSES.values(),
                DmzScalingConfig.getDomainSealRadius(),
                DmzScalingConfig.getDomainSealVerticalRange()
        );
    }

    public static boolean isPlayerSealed(ServerPlayer player) {
        return evaluateForPlayer(player).isSealed();
    }

    public static SealEvaluation getLastEvaluation(UUID playerId) {
        return LAST_PLAYER_SEAL.getOrDefault(playerId, SealEvaluation.UNSEALED);
    }

    public static void setLastEvaluation(UUID playerId, SealEvaluation eval) {
        if (playerId != null) {
            LAST_PLAYER_SEAL.put(playerId, eval != null ? eval : SealEvaluation.UNSEALED);
        }
    }

    /**
     * Checks & disables DMZ Ki flight ("fly" skill ONLY) safely without causing fall damage.
     * Returns the current SealEvaluation if changed since last check, or null if unchanged.
     */
    public static SealEvaluation enforceTick(ServerPlayer player) {
        if (player == null || !player.m_6084_()) {
            return null;
        }
        SealEvaluation current = evaluateForPlayer(player);
        if (current.isSealed()) {
            suppressDmzKiFlightSafely(player, current);
        }
        SealEvaluation prev = LAST_PLAYER_SEAL.put(player.m_20148_(), current);
        if (prev == null || !prev.equals(current)) {
            return current;
        }
        return null;
    }

    public static void suppressDmzKiFlightSafely(ServerPlayer player, SealEvaluation eval) {
        if (player == null || NoeaCompatBridge.isInLockedCombat(player)) {
            return;
        }
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (data == null || data.getSkills() == null) {
                return;
            }
            if (data.getSkills().isSkillActive("fly")) {
                data.getSkills().setSkillActive("fly", false);
                player.f_19789_ = 0.0f;
                // Replicate DMZ FlyStatusHandler.disableFlight exactly so mayfly/flying never desyncs jumping
                if (!player.m_7500_() && !player.m_5833_()) {
                    player.m_150110_().f_35936_ = false; // mayfly
                    player.m_150110_().f_35935_ = false; // flying
                    player.m_6885_();                    // onUpdateAbilities
                }
                if (!player.m_20096_()) {
                    player.m_7292_(new MobEffectInstance(MobEffects.f_19591_, 60, 0, true, false, false));
                }
                NetworkHandler.sendToTrackingEntityAndSelf(new ProgressionSyncS2C(player), player);
                sendThrottledDenyHint(player, eval);
            }
        } catch (Throwable t) {
            if (WARNED_SEAL_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to enforce DMZ Ki flight seal: {}", t.toString());
            }
        }
    }

    public static void sendThrottledDenyHint(ServerPlayer player, SealEvaluation eval) {
        if (player == null || eval == null || !eval.isSealed()) {
            return;
        }
        long now = player.m_9236_().m_46467_();
        Long last = LAST_DENY_HINT_TICK.get(player.m_20148_());
        if (last != null && (now - last) < 60L) {
            return;
        }
        LAST_DENY_HINT_TICK.put(player.m_20148_(), now);
        String msg = (eval.type() == SealType.DIMENSION_END)
                ? "§5[DMZ] §7Ki Flight sealed in The End — defeat the §dEnder Dragon §7once to unlock."
                : "§5[DMZ] §7Ki Flight sealed by §d" + eval.bossDisplayName() + "§7's Domain until first defeat.";
        player.m_5661_(Component.m_237113_(msg), true);
    }

    public static Set<UUID> getTrackedDomainBossUuids() {
        return Set.copyOf(ACTIVE_DOMAIN_BOSSES.keySet());
    }
}
