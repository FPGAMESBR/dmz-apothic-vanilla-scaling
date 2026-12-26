package com.dmzscaling.combat;

import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 2-phase Wither combat overhaul:
 * - Rapid Skull Barrage (mixing charged blue skull in Phase II).
 * - Anti-Kite Shadow Blink / Gravity Well pull (respects Noea CloseRangeCombatService locks & air validation).
 * - 50% HP Wither Armor Nova + air-validated Wither Skeleton escorts.
 */
public final class WitherController {

    private WitherController() {
    }

    public static void tick(ServerLevel level, WitherBoss wither, BossCombatState state, BossCombatManager.PhaseNotifier notifier) {
        if (!DmzScalingConfig.isWitherOverhaulEnabled() || !wither.m_6084_() || wither.m_31502_() > 0) {
            return;
        }
        state.tickTimers();

        float maxHp = wither.m_21233_();
        float curHp = wither.m_21223_();
        if (!state.isPhase2Triggered() && maxHp > 0 && curHp <= maxHp * 0.50f) {
            state.setPhase2Triggered(true);
            state.setPhase(2);
            state.startTelegraph("armor_nova", 25);
            level.m_6263_(null, wither.m_20185_(), wither.m_20186_(), wither.m_20189_(),
                    SoundEvents.f_12558_, SoundSource.HOSTILE, 2.2f, 0.55f);
            if (notifier != null) {
                notifier.onPhaseTransition(level, wither, "Phase II — Wither Armor Nova");
            }
        }

        if ("armor_nova".equals(state.getPendingAbility())) {
            if (state.getTelegraphTicksRemaining() > 0) {
                if (wither.f_19797_ % 4 == 0) {
                    level.m_8767_(ParticleTypes.f_123755_, wither.m_20185_(), wither.m_20186_() + 1.5, wither.m_20189_(),
                            22, 3.0, 2.0, 3.0, 0.08);
                }
                return;
            }
            executeArmorNova(level, wither, state);
            state.clearTelegraph();
            return;
        }

        ServerPlayer target = BossCombatManager.findNearestTarget(level, wither, 72.0);
        if (target == null) {
            return;
        }
        double distSq = wither.m_20280_(target);

        // Anti-kite Shadow Blink or Gravity Well when player keeps damaging from > 28 blocks
        if (state.getRangedKiteStacks() >= 3 && state.getSecondaryCooldownTicks() == 0 && distSq > 784.0) {
            state.resetRangedKiteStacks();
            state.setSecondaryCooldownTicks(180);
            if (!tryShadowBlinkToward(level, wither, target)) {
                applyGravityPull(level, wither, target);
            }
            return;
        }

        // Rapid 3-skull barrage
        if (state.getPrimaryCooldownTicks() == 0 && distSq > 36.0 && distSq < 4900.0) {
            fireSkullBarrage(level, wither, target, state.getPhase() >= 2);
            state.setPrimaryCooldownTicks(state.getPhase() >= 2 ? 95 : 135);
        }
    }

    private static void fireSkullBarrage(ServerLevel level, WitherBoss wither, ServerPlayer target, boolean enraged) {
        Vec3 origin = wither.m_20182_().m_82520_(0.0, 2.4, 0.0);
        Vec3 dir = target.m_20182_().m_82520_(0.0, 1.0, 0.0).m_82546_(origin).m_82541_();
        for (int i = -1; i <= 1; i++) {
            double angle = i * 0.14;
            double dx = dir.f_82479_ * Math.cos(angle) - dir.f_82481_ * Math.sin(angle);
            double dz = dir.f_82479_ * Math.sin(angle) + dir.f_82481_ * Math.cos(angle);
            WitherSkull skull = new WitherSkull(level, wither, dx, dir.f_82480_, dz);
            if (enraged && i == 0) {
                skull.m_37629_(true); // Charged blue skull in center of Phase II salvo
            }
            skull.m_6034_(origin.f_82479_ + dx * 1.6, origin.f_82480_, origin.f_82481_ + dz * 1.6);
            level.m_7967_(skull);
        }
        level.m_6263_(null, origin.f_82479_, origin.f_82480_, origin.f_82481_,
                SoundEvents.f_12558_, SoundSource.HOSTILE, 1.5f, enraged ? 0.85f : 1.0f);
    }

    private static boolean tryShadowBlinkToward(ServerLevel level, WitherBoss wither, ServerPlayer target) {
        if (NoeaCompatBridge.isInLockedCombat(wither) || NoeaCompatBridge.isInLockedCombat(target)) {
            return false;
        }
        Vec3 fromTarget = wither.m_20182_().m_82546_(target.m_20182_()).m_82541_();
        Vec3 dest = target.m_20182_().m_82549_(fromTarget.m_82490_(10.0)).m_82520_(0.0, 3.0, 0.0);
        AABB box = wither.m_20191_().m_82383_(new Vec3(dest.f_82479_ - wither.m_20185_(), dest.f_82480_ - wither.m_20186_(), dest.f_82481_ - wither.m_20189_()));
        if (!level.m_45756_(wither, box)) {
            return false;
        }
        level.m_8767_(ParticleTypes.f_123755_, wither.m_20185_(), wither.m_20186_() + 1.5, wither.m_20189_(), 20, 1.2, 1.5, 1.2, 0.05);
        wither.m_6021_(dest.f_82479_, dest.f_82480_, dest.f_82481_);
        level.m_8767_(ParticleTypes.f_123760_, dest.f_82479_, dest.f_82480_ + 1.5, dest.f_82481_, 20, 1.2, 1.5, 1.2, 0.08);
        return true;
    }

    private static void applyGravityPull(ServerLevel level, WitherBoss wither, ServerPlayer target) {
        if (NoeaCompatBridge.isInLockedCombat(target)) {
            return;
        }
        Vec3 pull = wither.m_20182_().m_82546_(target.m_20182_()).m_82541_();
        target.m_5997_(pull.f_82479_ * 1.15, 0.25, pull.f_82481_ * 1.15);
        target.f_19864_ = true;
        level.m_8767_(ParticleTypes.f_123760_, target.m_20185_(), target.m_20186_() + 1.0, target.m_20189_(), 16, 0.8, 0.8, 0.8, 0.06);
    }

    private static void executeArmorNova(ServerLevel level, WitherBoss wither, BossCombatState state) {
        level.m_6263_(null, wither.m_20185_(), wither.m_20186_(), wither.m_20189_(),
                SoundEvents.f_11913_, SoundSource.HOSTILE, 2.4f, 0.65f);
        level.m_8767_(ParticleTypes.f_123755_, wither.m_20185_(), wither.m_20186_() + 1.5, wither.m_20189_(), 42, 4.5, 2.5, 4.5, 0.14);
        double radiusSq = 12.0 * 12.0;
        for (ServerPlayer sp : level.m_6907_()) {
            if (!sp.m_6084_() || sp.m_5833_() || sp.m_7500_()) continue;
            if (sp.m_20280_(wither) <= radiusSq) {
                sp.m_6469_(level.m_269111_().m_269333_(wither), 14.0f);
                if (!NoeaCompatBridge.isInLockedCombat(sp)) {
                    Vec3 push = sp.m_20182_().m_82546_(wither.m_20182_()).m_82541_();
                    sp.m_5997_(push.f_82479_ * 1.2, 0.45, push.f_82481_ * 1.2);
                    sp.f_19864_ = true;
                }
            }
        }
        if (!state.isEscortsSpawned()) {
            state.setEscortsSpawned(true);
            for (int i = 0; i < 3; i++) {
                double angle = i * (Math.PI * 2.0 / 3.0);
                double sx = wither.m_20185_() + Math.cos(angle) * 4.0;
                double sy = wither.m_20186_();
                double sz = wither.m_20189_() + Math.sin(angle) * 4.0;
                WitherSkeleton escort = EntityType.f_20497_.m_20615_(level);
                if (escort != null) {
                    escort.m_6034_(sx, sy, sz);
                    if (level.m_45786_(escort)) {
                        escort.getPersistentData().m_128379_("dmzscaling.combat_escort", true);
                        level.m_7967_(escort);
                    }
                }
            }
        }
    }
}
