package com.dmzscaling.combat;

import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.phys.Vec3;

/**
 * Terrain-safe 3-phase Ender Dragon combat overhaul:
 * - Phase clamping at 60% & 25% HP with an End-of-Saga Void Barrier attached directly to the Dragon
 *   (zero hardcoded pillar crystal spawns -> 100% compatible with End arena mods/datapacks).
 * - Fan Dragon Barrage fireballs with light target velocity lead.
 * - Telegraphed Void Wing Slam perch punish.
 */
public final class EnderDragonController {

    public static final int VOID_BARRIER_MAX_TICKS = 240; // 12 seconds hard anti-softlock cap
    public static final double PHASE_2_THRESHOLD = 0.60;
    public static final double PHASE_3_THRESHOLD = 0.25;
    public static final float STAGGER_VULNERABILITY_MULT = 1.25f;

    public record BarrierHitOutcome(
            float hpDamageToDragon,
            double damageAbsorbedByBarrier,
            boolean triggeredPhaseTransition,
            int newPhase,
            boolean barrierShattered
    ) {
    }

    private EnderDragonController() {
    }

    /**
     * End-of-Saga Void Barrier HP calibration:
     * Unbreakable within 12s by a player at the Dragon's own tier (start of Final Saga),
     * shatterable in ~3-6 hits by a player who completed the Final Saga (Kid Buu / Revamp end tier).
     */
    public static double computeVoidBarrierHp(double dragonScaledMaxHp, double finalSagaEndHp) {
        double safeDragon = Math.max(200.0, dragonScaledMaxHp);
        double safeEnd = Math.max(safeDragon, finalSagaEndHp);
        return Math.max(safeDragon * 0.50, safeEnd * 0.28);
    }

    /**
     * Pure-Java phase-clamping and Void Barrier hit state machine (100% unit-testable).
     */
    public static BarrierHitOutcome processDragonHit(
            BossCombatState state,
            float currentHp,
            float maxHp,
            float incomingDamage,
            double finalSagaEndHp,
            int maxBarrierTicks
    ) {
        if (state == null || incomingDamage <= 0.0f || maxHp <= 0.0f) {
            return new BarrierHitOutcome(incomingDamage, 0.0, false, state != null ? state.getPhase() : 1, false);
        }

        // 1. If Void Barrier is currently active, redirect damage to shield pool (clamped to remaining barrier HP)
        if (state.isBarrierActive()) {
            double absorbed = state.absorbBarrierDamage(incomingDamage);
            boolean shattered = !state.isBarrierActive();
            return new BarrierHitOutcome(0.0f, absorbed, false, state.getPhase(), shattered);
        }

        // 2. Stagger bonus vulnerability after shattering barrier
        float effectiveDmg = state.isStaggered() ? incomingDamage * STAGGER_VULNERABILITY_MULT : incomingDamage;

        // 3. Phase II clamp at 60% HP
        float p2Floor = (float) (maxHp * PHASE_2_THRESHOLD);
        if (!state.isPhase2Triggered() && currentHp > p2Floor && (currentHp - effectiveDmg) <= p2Floor) {
            float clamped = Math.max(0.0f, currentHp - p2Floor);
            state.setPhase2Triggered(true);
            state.setPhase(2);
            state.activateBarrier(computeVoidBarrierHp(maxHp, finalSagaEndHp), maxBarrierTicks);
            return new BarrierHitOutcome(clamped, 0.0, true, 2, false);
        }

        // 4. Phase III clamp at 25% HP
        float p3Floor = (float) (maxHp * PHASE_3_THRESHOLD);
        if (!state.isPhase3Triggered() && currentHp > p3Floor && (currentHp - effectiveDmg) <= p3Floor) {
            float clamped = Math.max(0.0f, currentHp - p3Floor);
            state.setPhase3Triggered(true);
            state.setPhase(3);
            state.activateBarrier(computeVoidBarrierHp(maxHp, finalSagaEndHp), maxBarrierTicks);
            return new BarrierHitOutcome(clamped, 0.0, true, 3, false);
        }

        return new BarrierHitOutcome(effectiveDmg, 0.0, false, state.getPhase(), false);
    }

    public static void tick(ServerLevel level, EnderDragon dragon, BossCombatState state) {
        if (!DmzScalingConfig.isEnderDragonOverhaulEnabled() || !dragon.m_6084_()) {
            return;
        }
        state.tickTimers();

        // Pulsing Void Barrier aura ring directly on the Dragon (zero world-coordinate dependency!)
        if (state.isBarrierActive() && dragon.f_19797_ % 5 == 0) {
            level.m_8767_(ParticleTypes.f_123799_, dragon.m_20185_(), dragon.m_20186_() + 2.0, dragon.m_20189_(),
                    18, 3.2, 2.0, 3.2, 0.04);
            level.m_8767_(ParticleTypes.f_123810_, dragon.m_20185_(), dragon.m_20186_() + 2.5, dragon.m_20189_(),
                    8, 2.8, 1.8, 2.8, 0.02);
        }

        ServerPlayer target = BossCombatManager.findNearestTarget(level, dragon, 96.0);
        if (target == null) {
            state.setPerchProximityTicks(0);
            return;
        }

        // Execute telegraphed Void Wing Slam on completion
        if ("wing_slam".equals(state.getPendingAbility())) {
            if (state.getTelegraphTicksRemaining() > 0) {
                if (dragon.f_19797_ % 4 == 0) {
                    level.m_8767_(ParticleTypes.f_123760_, dragon.m_20185_(), dragon.m_20186_() + 1.0, dragon.m_20189_(),
                            20, 4.0, 1.0, 4.0, 0.12);
                }
                return;
            }
            executeVoidWingSlam(level, dragon);
            state.clearTelegraph();
            state.setSecondaryCooldownTicks(160);
            return;
        }

        // Perch punish detection: if a player hugs within 7.5 blocks for > 2.5s (50 ticks) while perched/low speed
        double distSq = dragon.m_20280_(target);
        if (distSq <= 56.25 && dragon.m_20184_().m_82556_() < 0.08) {
            state.setPerchProximityTicks(state.getPerchProximityTicks() + 1);
            if (state.getPerchProximityTicks() >= 50 && state.getSecondaryCooldownTicks() == 0) {
                state.setPerchProximityTicks(0);
                state.startTelegraph("wing_slam", 20);
                level.m_6263_(null, dragon.m_20185_(), dragon.m_20186_(), dragon.m_20189_(),
                        SoundEvents.f_11894_, SoundSource.HOSTILE, 2.2f, 0.75f);
            }
        } else {
            state.setPerchProximityTicks(Math.max(0, state.getPerchProximityTicks() - 2));
        }

        // Dragon Barrage fan fireballs (more aggressive in Phase 2 & 3)
        if (state.getPrimaryCooldownTicks() == 0 && !state.isStaggered() && distSq > 100.0 && distSq < 6400.0) {
            int count = (state.getPhase() >= 3) ? 5 : (state.getPhase() == 2 ? 3 : 2);
            fireDragonBarrage(level, dragon, target, count);
            state.setPrimaryCooldownTicks(state.getPhase() >= 3 ? 110 : (state.getPhase() == 2 ? 140 : 180));
        }
    }

    public static void onPhaseTransitionEffects(ServerLevel level, EnderDragon dragon) {
        level.m_6263_(null, dragon.m_20185_(), dragon.m_20186_(), dragon.m_20189_(),
                SoundEvents.f_11894_, SoundSource.HOSTILE, 3.0f, 0.65f);
        level.m_8767_(ParticleTypes.f_123799_, dragon.m_20185_(), dragon.m_20186_() + 2.0, dragon.m_20189_(),
                40, 4.5, 2.5, 4.5, 0.08);
        // Spawn a terrain-safe dragon-breath cloud with 1s telegraph (waitTime=20) and standard amplifier 0
        ServerPlayer target = BossCombatManager.findNearestTarget(level, dragon, 96.0);
        if (target != null) {
            AreaEffectCloud cloud = new AreaEffectCloud(level, target.m_20185_(), target.m_20186_() + 0.1, target.m_20189_());
            cloud.m_19718_(dragon);
            cloud.m_19724_(ParticleTypes.f_123799_);
            cloud.m_19712_(3.0f);
            cloud.m_19714_(20);  // 1-second telegraph before dealing damage
            cloud.m_19734_(100); // 5 seconds duration
            cloud.m_19716_(new MobEffectInstance(MobEffects.f_19602_, 1, 0));
            level.m_7967_(cloud);
        }
    }

    private static void fireDragonBarrage(ServerLevel level, EnderDragon dragon, ServerPlayer target, int count) {
        Vec3 origin = dragon.m_20182_().m_82520_(0.0, 2.0, 0.0);
        Vec3 leadPos = target.m_20182_().m_82549_(target.m_20184_().m_82490_(8.0)).m_82520_(0.0, 1.0, 0.0);
        Vec3 baseDir = leadPos.m_82546_(origin).m_82541_();
        double spreadRad = 0.18;
        int half = count / 2;

        for (int i = 0; i < count; i++) {
            double angle = (i - half) * spreadRad;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double dx = baseDir.f_82479_ * cos - baseDir.f_82481_ * sin;
            double dz = baseDir.f_82479_ * sin + baseDir.f_82481_ * cos;
            DragonFireball fb = new DragonFireball(level, dragon, dx, baseDir.f_82480_, dz);
            fb.m_6034_(origin.f_82479_ + dx * 3.0, origin.f_82480_, origin.f_82481_ + dz * 3.0);
            level.m_7967_(fb);
        }
        level.m_6263_(null, origin.f_82479_, origin.f_82480_, origin.f_82481_,
                SoundEvents.f_11894_, SoundSource.HOSTILE, 1.8f, 1.1f);
    }

    private static void executeVoidWingSlam(ServerLevel level, EnderDragon dragon) {
        level.m_6263_(null, dragon.m_20185_(), dragon.m_20186_(), dragon.m_20189_(),
                SoundEvents.f_11913_, SoundSource.HOSTILE, 2.0f, 0.7f);
        level.m_8767_(ParticleTypes.f_123799_, dragon.m_20185_(), dragon.m_20186_() + 1.0, dragon.m_20189_(),
                36, 5.5, 1.2, 5.5, 0.12);
        double radiusSq = 10.5 * 10.5;
        for (ServerPlayer sp : level.m_6907_()) {
            if (!sp.m_6084_() || sp.m_5833_() || sp.m_7500_()) continue;
            if (sp.m_20280_(dragon) <= radiusSq) {
                sp.m_6469_(level.m_269111_().m_269333_(dragon), 12.0f);
                if (!NoeaCompatBridge.isInLockedCombat(sp)) {
                    Vec3 push = sp.m_20182_().m_82546_(dragon.m_20182_()).m_82541_();
                    sp.m_5997_(push.f_82479_ * 1.4, 0.55, push.f_82481_ * 1.4);
                    sp.f_19864_ = true;
                }
            }
        }
    }
}
