package com.dmzscaling.combat;

import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.rewards.DamageContributionTracker;
import com.dmzscaling.scaling.SagaBenchmarkResolver;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraftforge.entity.PartEntity;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central O(1) server-side combat overhaul dispatcher for tracked Vanilla Bosses & Mini-Bosses.
 */
public final class BossCombatManager {

    @FunctionalInterface
    public interface PhaseNotifier {
        void onPhaseTransition(ServerLevel level, LivingEntity boss, String phaseTitle);
    }

    private static final Map<UUID, BossCombatState> STATES = new ConcurrentHashMap<>();
    private static volatile PhaseNotifier phaseNotifier = null;

    private BossCombatManager() {
    }

    public static void setPhaseNotifier(PhaseNotifier notifier) {
        phaseNotifier = notifier;
    }

    public static BossCombatState getOrCreateState(UUID bossUuid) {
        return STATES.computeIfAbsent(bossUuid, k -> new BossCombatState());
    }

    public static Optional<BossCombatState> getState(UUID bossUuid) {
        return (bossUuid == null) ? Optional.empty() : Optional.ofNullable(STATES.get(bossUuid));
    }

    public static void remove(UUID bossUuid) {
        if (bossUuid != null) {
            STATES.remove(bossUuid);
        }
    }

    public static void clearAll() {
        STATES.clear();
        EnderDragonController.clearCrystalBarriers();
    }

    public static LivingEntity resolveParentBoss(LivingEntity victim) {
        if (victim == null) return null;
        return victim;
    }

    public static LivingEntity resolveParentBoss(Entity victim) {
        if (victim instanceof EnderDragonPart part) {
            return part.f_31010_;
        }
        if (victim instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parent) {
            return parent;
        }
        return (victim instanceof LivingEntity le) ? le : null;
    }

    public static void tickBoss(ServerLevel level, LivingEntity boss, String entityId) {
        if (level == null || boss == null || !DmzScalingConfig.isBossCombatOverhaulEnabled()) {
            return;
        }
        BossCombatState state = getOrCreateState(boss.m_20148_());
        if (boss instanceof EnderDragon dragon) {
            EnderDragonController.tick(level, dragon, state);
        } else if (boss instanceof WitherBoss wither) {
            WitherController.tick(level, wither, state, phaseNotifier);
        } else if (boss instanceof Warden warden) {
            WardenController.tick(level, warden, state, phaseNotifier);
        } else if (boss instanceof ElderGuardian guardian) {
            ElderGuardianController.tick(level, guardian, state, phaseNotifier);
        } else {
            MinibossController.tick(level, boss, state);
        }
    }

    /**
     * Handles incoming damage on a tracked boss (routing EnderDragon Void Barrier clamping &
     * Wither ranged-kite detection). Returns the final damage amount that should apply to the boss's HP.
     */
    public static float onTrackedBossHurt(
            ServerLevel level,
            LivingEntity rawVictim,
            DamageSource source,
            float incomingAmount,
            DamageContributionTracker tracker
    ) {
        LivingEntity boss = resolveParentBoss((Entity) rawVictim);
        if (boss == null || incomingAmount <= 0.0f || !DmzScalingConfig.isBossCombatOverhaulEnabled()) {
            return incomingAmount;
        }

        BossCombatState state = getOrCreateState(boss.m_20148_());

        // Track ranged kiting on Wither for anti-kite Shadow Blink / Gravity Well
        if (boss instanceof WitherBoss && source != null && source.m_7639_() instanceof ServerPlayer attacker) {
            if (attacker.m_20280_(boss) > 784.0) { // > 28 blocks
                state.incrementRangedKiteStacks();
            } else if (attacker.m_20280_(boss) <= 144.0) {
                state.resetRangedKiteStacks();
            }
        }

        // Ender Dragon 3-phase Void Barrier + clamping
        if (boss instanceof EnderDragon dragon && DmzScalingConfig.isEnderDragonOverhaulEnabled()) {
            double finalEndHp = SagaBenchmarkResolver.current().finalEndHp();
            EnderDragonController.BarrierHitOutcome outcome = EnderDragonController.processDragonHit(
                    state,
                    dragon.m_21223_(),
                    dragon.m_21233_(),
                    incomingAmount,
                    finalEndHp,
                    EnderDragonController.VOID_BARRIER_MAX_TICKS
            );
            if (outcome.damageAbsorbedByBarrier() > 0.0 && tracker != null) {
                UUID contributor = DamageContributionTracker.resolveAttributablePlayer(
                        source, DmzScalingConfig.isCompanionDamageCountsForFirstKill());
                if (contributor != null) {
                    tracker.recordDamage(dragon.m_20148_(), contributor,
                            outcome.damageAbsorbedByBarrier(), outcome.damageAbsorbedByBarrier());
                }
            }
            if (outcome.triggeredPhaseTransition()) {
                EnderDragonController.onPhaseTransitionEffects(level, dragon);
                PhaseNotifier pn = phaseNotifier;
                if (pn != null) {
                    String title = (outcome.newPhase() == 2)
                            ? "Phase II — Void Barrier"
                            : "Phase III — Final Void Barrier";
                    pn.onPhaseTransition(level, dragon, title);
                }
            }
            if (outcome.barrierShattered()) {
                PhaseNotifier pn = phaseNotifier;
                if (pn != null) {
                    pn.onPhaseTransition(level, dragon, "Void Barrier Shattered! (Staggered)");
                }
            }
            return outcome.hpDamageToDragon();
        }

        return incomingAmount;
    }

    public static ServerPlayer findNearestTarget(ServerLevel level, LivingEntity boss, double maxRange) {
        double bestSq = maxRange * maxRange;
        ServerPlayer best = null;
        for (ServerPlayer sp : level.m_6907_()) {
            if (!sp.m_6084_() || sp.m_5833_() || sp.m_7500_()) {
                continue;
            }
            double dSq = sp.m_20280_(boss);
            if (dSq < bestSq) {
                bestSq = dSq;
                best = sp;
            }
        }
        return best;
    }
}
