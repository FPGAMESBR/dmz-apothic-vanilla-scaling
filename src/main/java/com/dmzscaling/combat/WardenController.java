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
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;

/**
 * Warden combat overhaul:
 * - Chained Sonic Booms (2 sequential shots; 3 below 40% HP) punishing elevated/walled kiting.
 * - Telegraphed Seismic Sculk Slam with radial shockwave + Darkness refresh.
 * - Abyssal Lunge impulse at mid-range.
 */
public final class WardenController {

    private WardenController() {
    }

    public static void tick(ServerLevel level, Warden warden, BossCombatState state, BossCombatManager.PhaseNotifier notifier) {
        if (!DmzScalingConfig.isWardenOverhaulEnabled() || !warden.m_6084_()) {
            return;
        }
        state.tickTimers();

        if (!state.isPhase2Triggered() && warden.m_21233_() > 0 && warden.m_21223_() <= warden.m_21233_() * 0.40f) {
            state.setPhase2Triggered(true);
            state.setPhase(2);
            level.m_6263_(null, warden.m_20185_(), warden.m_20186_(), warden.m_20189_(),
                    SoundEvents.f_215769_, SoundSource.HOSTILE, 2.5f, 0.75f);
            if (notifier != null) {
                notifier.onPhaseTransition(level, warden, "Enraged — Abyssal Resonance");
            }
        }

        ServerPlayer target = BossCombatManager.findNearestTarget(level, warden, 42.0);
        if (target == null) {
            state.setPendingChainCount(0);
            return;
        }

        // Execute queued Chained Sonic Booms
        if (state.getPendingChainCount() > 0 && state.getChainDelayTicks() == 0) {
            fireSonicBoom(level, warden, target);
            state.setPendingChainCount(state.getPendingChainCount() - 1);
            state.setChainDelayTicks(18);
            return;
        }

        // Execute telegraphed Seismic Sculk Slam
        if ("sculk_slam".equals(state.getPendingAbility())) {
            if (state.getTelegraphTicksRemaining() > 0) {
                if (warden.f_19797_ % 4 == 0) {
                    level.m_8767_(ParticleTypes.f_235898_, warden.m_20185_(), warden.m_20186_() + 1.0, warden.m_20189_(),
                            18, 2.5, 0.8, 2.5, 0.05);
                }
                return;
            }
            executeSeismicSlam(level, warden);
            state.clearTelegraph();
            state.setSecondaryCooldownTicks(160);
            return;
        }

        double distSq = warden.m_20280_(target);

        // Start Chained Sonic Boom when target kites or elevates (> 12 blocks or Y diff > 4)
        if (state.getPrimaryCooldownTicks() == 0 && (distSq > 144.0 || Math.abs(target.m_20186_() - warden.m_20186_()) > 4.0)) {
            int shots = (state.getPhase() >= 2) ? 3 : 2;
            state.setPendingChainCount(shots);
            state.setChainDelayTicks(14);
            state.setPrimaryCooldownTicks(state.getPhase() >= 2 ? 120 : 165);
            level.m_6263_(null, warden.m_20185_(), warden.m_20186_(), warden.m_20189_(),
                    SoundEvents.f_215769_, SoundSource.HOSTILE, 2.0f, 1.15f);
            return;
        }

        // Mid-range Abyssal Lunge (10-24 blocks) or Close-range Seismic Slam (<= 9 blocks)
        if (state.getSecondaryCooldownTicks() == 0) {
            if (distSq <= 81.0) {
                state.startTelegraph("sculk_slam", 20);
                level.m_6263_(null, warden.m_20185_(), warden.m_20186_(), warden.m_20189_(),
                        SoundEvents.f_215769_, SoundSource.HOSTILE, 1.8f, 0.65f);
            } else if (distSq >= 100.0 && distSq <= 576.0 && warden.m_20096_() && !NoeaCompatBridge.isInLockedCombat(warden)) {
                Vec3 lunge = target.m_20182_().m_82546_(warden.m_20182_()).m_82541_();
                warden.m_5997_(lunge.f_82479_ * 1.35, 0.48, lunge.f_82481_ * 1.35);
                state.setSecondaryCooldownTicks(110);
            }
        }
    }

    private static void fireSonicBoom(ServerLevel level, Warden warden, ServerPlayer target) {
        Vec3 start = warden.m_20182_().m_82520_(0.0, 1.6, 0.0);
        Vec3 end = target.m_20182_().m_82520_(0.0, 1.0, 0.0);
        Vec3 delta = end.m_82546_(start);
        double dist = Math.min(36.0, delta.m_82553_());
        Vec3 step = delta.m_82541_();
        int points = Math.max(4, (int) dist);
        for (int i = 1; i <= points; i++) {
            Vec3 p = start.m_82549_(step.m_82490_(i));
            level.m_8767_(ParticleTypes.f_235902_, p.f_82479_, p.f_82480_, p.f_82481_, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.m_6263_(null, start.f_82479_, start.f_82480_, start.f_82481_,
                SoundEvents.f_215771_, SoundSource.HOSTILE, 2.4f, 1.0f);
        target.m_6469_(level.m_269111_().m_269364_(warden), 10.0f);
        if (!NoeaCompatBridge.isInLockedCombat(target)) {
            target.m_5997_(step.f_82479_ * 1.1, 0.35, step.f_82481_ * 1.1);
            target.f_19864_ = true;
        }
    }

    private static void executeSeismicSlam(ServerLevel level, Warden warden) {
        level.m_6263_(null, warden.m_20185_(), warden.m_20186_(), warden.m_20189_(),
                SoundEvents.f_11913_, SoundSource.HOSTILE, 2.0f, 0.6f);
        level.m_8767_(ParticleTypes.f_235898_, warden.m_20185_(), warden.m_20186_() + 0.6, warden.m_20189_(),
                36, 5.0, 0.8, 5.0, 0.12);
        double rSq = 10.0 * 10.0;
        for (ServerPlayer sp : level.m_6907_()) {
            if (!sp.m_6084_() || sp.m_5833_() || sp.m_7500_()) continue;
            if (sp.m_20280_(warden) <= rSq) {
                sp.m_6469_(level.m_269111_().m_269333_(warden), 14.0f);
                sp.m_7292_(new MobEffectInstance(MobEffects.f_216964_, 120, 0, true, false));
                if (!NoeaCompatBridge.isInLockedCombat(sp)) {
                    Vec3 push = sp.m_20182_().m_82546_(warden.m_20182_()).m_82541_();
                    sp.m_5997_(push.f_82479_ * 1.25, 0.45, push.f_82481_ * 1.25);
                    sp.f_19864_ = true;
                }
            }
        }
    }
}
