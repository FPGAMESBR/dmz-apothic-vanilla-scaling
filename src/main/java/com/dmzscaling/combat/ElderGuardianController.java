package com.dmzscaling.combat;

import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.Vec3;

/**
 * Elder Guardian combat overhaul:
 * - Rapid Prismarine Beam burst below 50% HP.
 * - Whirlpool Surge pull underwater + 2 Guardian escorts once at 50% HP.
 */
public final class ElderGuardianController {

    private ElderGuardianController() {
    }

    public static void tick(ServerLevel level, ElderGuardian guardian, BossCombatState state, BossCombatManager.PhaseNotifier notifier) {
        if (!DmzScalingConfig.isElderGuardianOverhaulEnabled() || !guardian.m_6084_()) {
            return;
        }
        state.tickTimers();

        if (!state.isPhase2Triggered() && guardian.m_21233_() > 0 && guardian.m_21223_() <= guardian.m_21233_() * 0.50f) {
            state.setPhase2Triggered(true);
            state.setPhase(2);
            level.m_6263_(null, guardian.m_20185_(), guardian.m_20186_(), guardian.m_20189_(),
                    SoundEvents.f_11880_, SoundSource.HOSTILE, 2.0f, 0.85f);
            if (notifier != null) {
                notifier.onPhaseTransition(level, guardian, "Phase II — Abyssal Surge");
            }
            if (!state.isEscortsSpawned()) {
                state.setEscortsSpawned(true);
                for (int i = 0; i < 2; i++) {
                    double offset = (i == 0) ? -3.0 : 3.0;
                    Guardian escort = EntityType.f_20455_.m_20615_(level);
                    if (escort != null) {
                        escort.m_6034_(guardian.m_20185_() + offset, guardian.m_20186_(), guardian.m_20189_() + offset);
                        if (level.m_45786_(escort)) {
                            escort.getPersistentData().m_128379_("dmzscaling.combat_escort", true);
                            level.m_7967_(escort);
                        }
                    }
                }
            }
        }

        ServerPlayer target = BossCombatManager.findNearestTarget(level, guardian, 36.0);
        if (target == null) {
            return;
        }

        // Rapid prismarine laser pulse in Phase II
        if (state.getPrimaryCooldownTicks() == 0 && state.getPhase() >= 2) {
            state.setPrimaryCooldownTicks(80);
            Vec3 start = guardian.m_20182_().m_82520_(0.0, 1.0, 0.0);
            Vec3 end = target.m_20182_().m_82520_(0.0, 1.0, 0.0);
            Vec3 delta = end.m_82546_(start);
            int steps = Math.max(4, (int) Math.min(24.0, delta.m_82553_()));
            Vec3 dir = delta.m_82541_();
            for (int i = 1; i <= steps; i++) {
                Vec3 p = start.m_82549_(dir.m_82490_(i));
                level.m_8767_(ParticleTypes.f_123795_, p.f_82479_, p.f_82480_, p.f_82481_, 2, 0.1, 0.1, 0.1, 0.02);
            }
            target.m_6469_(level.m_269111_().m_269104_(guardian, guardian), 8.0f);
        }

        // Whirlpool surge gentle pull
        if (state.getSecondaryCooldownTicks() == 0 && guardian.m_20280_(target) > 64.0 && !NoeaCompatBridge.isInLockedCombat(target)) {
            state.setSecondaryCooldownTicks(130);
            Vec3 pull = guardian.m_20182_().m_82546_(target.m_20182_()).m_82541_();
            target.m_5997_(pull.f_82479_ * 0.9, pull.f_82480_ * 0.5, pull.f_82481_ * 0.9);
            target.f_19864_ = true;
            level.m_8767_(ParticleTypes.f_123795_, target.m_20185_(), target.m_20186_() + 0.8, target.m_20189_(), 16, 0.7, 0.7, 0.7, 0.05);
        }
    }
}
