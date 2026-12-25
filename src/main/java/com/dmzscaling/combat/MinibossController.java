package com.dmzscaling.combat;

import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Signature combat enhancements for Vanilla Mini-Bosses:
 * - Ravager: Seismic Roar shockwave when surrounded.
 * - Evoker: Double EvokerFang ring + air-validated defensive blink when cornered.
 * - Piglin Brute: Heavy Leap Slam + fiery cleave burst.
 */
public final class MinibossController {

    private MinibossController() {
    }

    public static void tick(ServerLevel level, LivingEntity mob, BossCombatState state) {
        if (!DmzScalingConfig.isMinibossOverhaulEnabled() || !mob.m_6084_()) {
            return;
        }
        state.tickTimers();
        ServerPlayer target = BossCombatManager.findNearestTarget(level, mob, 28.0);
        if (target == null) {
            return;
        }

        if (mob instanceof Ravager ravager) {
            tickRavager(level, ravager, target, state);
        } else if (mob instanceof Evoker evoker) {
            tickEvoker(level, evoker, target, state);
        } else if (mob instanceof PiglinBrute brute) {
            tickPiglinBrute(level, brute, target, state);
        }
    }

    private static void tickRavager(ServerLevel level, Ravager ravager, ServerPlayer target, BossCombatState state) {
        if (state.getPrimaryCooldownTicks() == 0 && ravager.m_20280_(target) <= 64.0) {
            state.setPrimaryCooldownTicks(140);
            level.m_6263_(null, ravager.m_20185_(), ravager.m_20186_(), ravager.m_20189_(),
                    SoundEvents.f_12363_, SoundSource.HOSTILE, 1.8f, 0.85f);
            level.m_8767_(ParticleTypes.f_123755_, ravager.m_20185_(), ravager.m_20186_() + 1.0, ravager.m_20189_(),
                    20, 3.5, 0.6, 3.5, 0.08);
            for (ServerPlayer sp : level.m_6907_()) {
                if (!sp.m_6084_() || sp.m_5833_() || sp.m_7500_()) continue;
                if (sp.m_20280_(ravager) <= 64.0) {
                    sp.m_6469_(level.m_269111_().m_269333_(ravager), 9.0f);
                    if (!NoeaCompatBridge.isInLockedCombat(sp)) {
                        Vec3 push = sp.m_20182_().m_82546_(ravager.m_20182_()).m_82541_();
                        sp.m_5997_(push.f_82479_ * 1.05, 0.35, push.f_82481_ * 1.05);
                        sp.f_19864_ = true;
                    }
                }
            }
        }
    }

    private static void tickEvoker(ServerLevel level, Evoker evoker, ServerPlayer target, BossCombatState state) {
        double distSq = evoker.m_20280_(target);
        if (state.getPrimaryCooldownTicks() == 0 && distSq <= 400.0) {
            state.setPrimaryCooldownTicks(130);
            level.m_6263_(null, evoker.m_20185_(), evoker.m_20186_(), evoker.m_20189_(),
                    SoundEvents.f_11867_, SoundSource.HOSTILE, 1.5f, 1.0f);
            // Double EvokerFang ring around target
            for (int ring = 0; ring < 2; ring++) {
                double radius = (ring == 0) ? 1.8 : 3.4;
                int count = (ring == 0) ? 5 : 8;
                int delay = ring * 6;
                for (int i = 0; i < count; i++) {
                    double angle = i * (Math.PI * 2.0 / count);
                    double fx = target.m_20185_() + Math.cos(angle) * radius;
                    double fz = target.m_20189_() + Math.sin(angle) * radius;
                    EvokerFangs fang = new EvokerFangs(level, fx, target.m_20186_(), fz, (float) angle, delay, evoker);
                    level.m_7967_(fang);
                }
            }
        }
        // Defensive blink when cornered within 4.5 blocks
        if (state.getSecondaryCooldownTicks() == 0 && distSq <= 20.25 && !NoeaCompatBridge.isInLockedCombat(evoker)) {
            Vec3 away = evoker.m_20182_().m_82546_(target.m_20182_()).m_82541_();
            Vec3 dest = evoker.m_20182_().m_82549_(away.m_82490_(7.0));
            AABB box = evoker.m_20191_().m_82383_(new Vec3(dest.f_82479_ - evoker.m_20185_(), 0.2, dest.f_82481_ - evoker.m_20189_()));
            if (level.m_45756_(evoker, box)) {
                level.m_8767_(ParticleTypes.f_123760_, evoker.m_20185_(), evoker.m_20186_() + 1.0, evoker.m_20189_(), 12, 0.5, 0.8, 0.5, 0.05);
                evoker.m_6021_(dest.f_82479_, dest.f_82480_ + 0.2, dest.f_82481_);
                state.setSecondaryCooldownTicks(120);
            }
        }
    }

    private static void tickPiglinBrute(ServerLevel level, PiglinBrute brute, ServerPlayer target, BossCombatState state) {
        double distSq = brute.m_20280_(target);
        if (state.getPrimaryCooldownTicks() == 0 && distSq >= 25.0 && distSq <= 225.0 && brute.m_20096_()
                && !NoeaCompatBridge.isInLockedCombat(brute)) {
            Vec3 leap = target.m_20182_().m_82546_(brute.m_20182_()).m_82541_();
            brute.m_5997_(leap.f_82479_ * 1.15, 0.45, leap.f_82481_ * 1.15);
            level.m_8767_(ParticleTypes.f_123744_, brute.m_20185_(), brute.m_20186_() + 0.5, brute.m_20189_(), 16, 0.6, 0.4, 0.6, 0.06);
            state.setPrimaryCooldownTicks(110);
        } else if (state.getSecondaryCooldownTicks() == 0 && distSq <= 20.25) {
            state.setSecondaryCooldownTicks(120);
            level.m_8767_(ParticleTypes.f_123744_, brute.m_20185_(), brute.m_20186_() + 1.0, brute.m_20189_(), 22, 2.5, 0.5, 2.5, 0.08);
            target.m_6469_(level.m_269111_().m_269333_(brute), 10.0f);
        }
    }
}
