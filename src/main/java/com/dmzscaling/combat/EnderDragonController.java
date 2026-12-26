package com.dmzscaling.combat;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import com.dragonminez.common.init.entities.ki.AbstractKiProjectile;
import com.dragonminez.common.init.entities.ki.KiBlastEntity;
import com.dragonminez.common.init.entities.ki.KiExplosionEntity;
import com.dragonminez.common.init.entities.ki.KiLaserEntity;
import com.dragonminez.common.init.entities.ki.KiWaveEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Terrain-safe 3-phase Ender Dragon combat overhaul:
 * - Phase clamping at 60% & 25% HP with an End-of-Saga Void Barrier attached directly to the Dragon
 *   (zero hardcoded pillar crystal spawns -> 100% compatible with End arena mods/datapacks).
 * - End Crystal Void Barrier aura & DMZ Ki Attack shatter support (Ki Blasts, Waves, Lasers, Explosions
 *   can chip and shatter vanilla End Crystals with a live floating barrier HP bar!).
 * - Fan Dragon Barrage fireballs with light target velocity lead.
 * - Telegraphed Void Wing Slam perch punish.
 */
public final class EnderDragonController {

    public static final int VOID_BARRIER_MAX_TICKS = 240; // 12 seconds hard anti-softlock cap
    public static final double PHASE_2_THRESHOLD = 0.60;
    public static final double PHASE_3_THRESHOLD = 0.25;
    public static final float STAGGER_VULNERABILITY_MULT = 1.25f;

    private static final Map<UUID, Double> CRYSTAL_BARRIER_HP = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> KI_HIT_COOLDOWN_TICK = new ConcurrentHashMap<>();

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

    public static void clearCrystalBarriers() {
        CRYSTAL_BARRIER_HP.clear();
        KI_HIT_COOLDOWN_TICK.clear();
    }

    /**
     * End-of-Saga Void Barrier HP calibration for the Ender Dragon itself:
     * Unbreakable within 12s by a player at the Dragon's own tier (start of Final Saga),
     * shatterable in ~3-6 hits by a player who completed the Final Saga (Kid Buu / Revamp end tier).
     */
    public static double computeVoidBarrierHp(double dragonScaledMaxHp, double finalSagaEndHp) {
        double safeDragon = Math.max(200.0, dragonScaledMaxHp);
        double safeEnd = Math.max(safeDragon, finalSagaEndHp);
        return Math.max(safeDragon * 0.50, safeEnd * 0.28);
    }

    /**
     * Calibrates each End Crystal's Ki-breakable Void Barrier HP (1.5% of Dragon HP, clamped 250..25,000)
     * so Saga-tier Ki blasts/beams break crystals cleanly in 1-3 hits while weaker attacks visibly chip the shield.
     */
    public static double computeEndCrystalBarrierHp(double dragonScaledMaxHp) {
        double safeDragon = Math.max(200.0, dragonScaledMaxHp);
        return DmzScalingHelpers.clamp(safeDragon * 0.015, 250.0, 25_000.0);
    }

    /**
     * Pure-Java squared distance from point P to line segment A-B (used for Ki Wave / Laser vs End Crystal collision).
     */
    public static double distancePointToSegmentSq(
            double px, double py, double pz,
            double ax, double ay, double az,
            double bx, double by, double bz
    ) {
        double abx = bx - ax;
        double aby = by - ay;
        double abz = bz - az;
        double apx = px - ax;
        double apy = py - ay;
        double apz = pz - az;
        double abLenSq = abx * abx + aby * aby + abz * abz;
        if (abLenSq <= 1.0e-9) {
            return apx * apx + apy * apy + apz * apz;
        }
        double t = (apx * abx + apy * aby + apz * abz) / abLenSq;
        t = Math.max(0.0, Math.min(1.0, t));
        double cx = ax + abx * t;
        double cy = ay + aby * t;
        double cz = az + abz * t;
        double dx = px - cx;
        double dy = py - cy;
        double dz = pz - cz;
        return dx * dx + dy * dy + dz * dz;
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

        // End Crystal Void Barrier visuals & DMZ Ki Attack shatter support (every tick so fast Alt+RMB Ki Blasts never tunnel!)
        tickEndCrystalKiBarriers(level, dragon);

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

    /**
     * Gives existing End Crystals a subtle Void Barrier aura and allows DMZ Ki attacks
     * (Ki Blasts, Waves, Lasers, Explosions) to chip and shatter them cleanly.
     */
    private static void tickEndCrystalKiBarriers(ServerLevel level, EnderDragon dragon) {
        AABB arena = dragon.m_20191_().m_82400_(140.0);
        List<EndCrystal> crystals = level.m_45976_(EndCrystal.class, arena);
        if (crystals.isEmpty()) {
            return;
        }

        double maxBarrier = computeEndCrystalBarrierHp(dragon.m_21233_());
        boolean emitAura = (dragon.f_19797_ % 8 == 0);
        if (emitAura) {
            for (EndCrystal crystal : crystals) {
                if (!crystal.m_6084_()) continue;
                level.m_8767_(ParticleTypes.f_123799_, crystal.m_20185_(), crystal.m_20186_() + 1.0, crystal.m_20189_(),
                        4, 0.75, 0.75, 0.75, 0.02);
                level.m_8767_(ParticleTypes.f_123810_, crystal.m_20185_(), crystal.m_20186_() + 1.1, crystal.m_20189_(),
                        1, 0.65, 0.65, 0.65, 0.01);
            }
        }

        List<AbstractKiProjectile> kiProjectiles = level.m_45976_(AbstractKiProjectile.class, arena);
        if (kiProjectiles.isEmpty()) {
            return;
        }

        long nowTick = level.m_46467_();
        for (AbstractKiProjectile proj : kiProjectiles) {
            if (!proj.m_6084_() || !(proj.m_19749_() instanceof ServerPlayer owner)) {
                continue;
            }
            Long lastHit = KI_HIT_COOLDOWN_TICK.get(proj.m_20148_());
            if (lastHit != null && (nowTick - lastHit) < 5L) {
                continue;
            }
            double kiDamage = Math.max(15.0, proj.getKiDamage());
            boolean isSingleHitBlast = (proj instanceof KiBlastEntity);

            for (EndCrystal crystal : crystals) {
                if (!crystal.m_6084_()) continue;
                if (!doesKiProjectileHitCrystal(proj, crystal)) {
                    continue;
                }
                applyKiDamageToCrystal(level, crystal, owner, proj, kiDamage, maxBarrier, nowTick, isSingleHitBlast);
                if (isSingleHitBlast) {
                    break;
                }
            }
        }
        if (KI_HIT_COOLDOWN_TICK.size() > 128) {
            KI_HIT_COOLDOWN_TICK.entrySet().removeIf(e -> (nowTick - e.getValue()) > 40L);
        }
    }

    /**
     * Immediate ProjectileImpactEvent handler so fast Alt+RMB quick Ki Blasts (KiBlastC2S) hitting an
     * End Crystal, its obsidian base, or iron-bar cage apply damage BEFORE KiBlastEntity discards itself!
     */
    public static boolean onKiProjectileImpact(ServerLevel level, AbstractKiProjectile proj, Vec3 hitPos) {
        if (level == null || proj == null || hitPos == null || !DmzScalingConfig.isEnderDragonOverhaulEnabled()) {
            return false;
        }
        if (!(proj.m_19749_() instanceof ServerPlayer owner)) {
            return false;
        }
        String dimId = level.m_46472_().m_135782_().toString();
        if (!"minecraft:the_end".equalsIgnoreCase(dimId)) {
            return false;
        }
        long nowTick = level.m_46467_();
        Long lastHit = KI_HIT_COOLDOWN_TICK.get(proj.m_20148_());
        if (lastHit != null && (nowTick - lastHit) < 5L) {
            return false;
        }

        double searchR = Math.max(3.2, proj.getSize() + 2.4);
        AABB box = new AABB(
                hitPos.f_82479_ - searchR, hitPos.f_82480_ - searchR, hitPos.f_82481_ - searchR,
                hitPos.f_82479_ + searchR, hitPos.f_82480_ + searchR, hitPos.f_82481_ + searchR
        );
        List<EndCrystal> crystals = level.m_45976_(EndCrystal.class, box);
        if (crystals.isEmpty()) {
            return false;
        }

        // Resolve active Ender Dragon MaxHP for crystal barrier calibration
        double dragonMaxHp = 180_000.0;
        List<EnderDragon> dragons = level.m_45976_(EnderDragon.class, box.m_82400_(160.0));
        if (!dragons.isEmpty()) {
            dragonMaxHp = dragons.get(0).m_21233_();
        }
        double maxBarrier = computeEndCrystalBarrierHp(dragonMaxHp);
        double kiDamage = Math.max(15.0, proj.getKiDamage());
        boolean isSingleHitBlast = (proj instanceof KiBlastEntity);

        EndCrystal nearest = null;
        double bestDistSq = searchR * searchR;
        for (EndCrystal crystal : crystals) {
            if (!crystal.m_6084_()) continue;
            double dx = crystal.m_20185_() - hitPos.f_82479_;
            double dy = (crystal.m_20186_() + 1.0) - hitPos.f_82480_;
            double dz = crystal.m_20189_() - hitPos.f_82481_;
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                nearest = crystal;
            }
        }
        if (nearest == null) {
            return false;
        }
        applyKiDamageToCrystal(level, nearest, owner, proj, kiDamage, maxBarrier, nowTick, isSingleHitBlast);
        return true;
    }

    private static void applyKiDamageToCrystal(
            ServerLevel level,
            EndCrystal crystal,
            ServerPlayer owner,
            AbstractKiProjectile proj,
            double kiDamage,
            double maxBarrier,
            long nowTick,
            boolean discardProj
    ) {
        KI_HIT_COOLDOWN_TICK.put(proj.m_20148_(), nowTick);
        UUID cid = crystal.m_20148_();
        double remaining = CRYSTAL_BARRIER_HP.getOrDefault(cid, maxBarrier) - kiDamage;
        if (remaining <= 0.0) {
            CRYSTAL_BARRIER_HP.remove(cid);
            level.m_8767_(ParticleTypes.f_123799_, crystal.m_20185_(), crystal.m_20186_() + 1.0, crystal.m_20189_(),
                    24, 1.2, 1.2, 1.2, 0.12);
            level.m_8767_(ParticleTypes.f_123810_, crystal.m_20185_(), crystal.m_20186_() + 1.0, crystal.m_20189_(),
                    12, 1.0, 1.0, 1.0, 0.08);
            level.m_6263_(null, crystal.m_20185_(), crystal.m_20186_(), crystal.m_20189_(),
                    SoundEvents.f_11913_, SoundSource.PLAYERS, 1.6f, 1.35f);
            crystal.m_6469_(level.m_269111_().m_269075_(owner), 10.0f);
            owner.m_5661_(Component.m_237113_("§d✦ Crystal Void Barrier Shattered!"), true);
        } else {
            CRYSTAL_BARRIER_HP.put(cid, remaining);
            level.m_8767_(ParticleTypes.f_123810_, crystal.m_20185_(), crystal.m_20186_() + 1.0, crystal.m_20189_(),
                    10, 0.85, 0.85, 0.85, 0.05);
            level.m_6263_(null, crystal.m_20185_(), crystal.m_20186_(), crystal.m_20189_(),
                    SoundEvents.f_11894_, SoundSource.HOSTILE, 0.9f, 1.6f);
            String bar = buildMiniBar(remaining, maxBarrier);
            String label = "§5✦ Barrier §d" + bar + " §f" + DmzScalingHelpers.formatCompact(remaining)
                    + "§7/§d" + DmzScalingHelpers.formatCompact(maxBarrier);
            crystal.m_6593_(Component.m_237113_(label));
            crystal.m_20340_(true);
            owner.m_5661_(Component.m_237113_(label), true);
        }
        if (discardProj) {
            proj.m_146870_();
        }
    }

    private static boolean doesKiProjectileHitCrystal(AbstractKiProjectile proj, EndCrystal crystal) {
        double cx = crystal.m_20185_();
        double cy = crystal.m_20186_() + 1.0;
        double cz = crystal.m_20189_();

        if (proj instanceof KiWaveEntity wave && wave.isFiring() && wave.getBeamLength() > 0.5f) {
            Vec3 start = wave.m_20182_();
            Vec3 dir = directionFromYawPitch(wave.getFixedYaw(), wave.getFixedPitch());
            Vec3 end = start.m_82549_(dir.m_82490_(wave.getBeamLength()));
            double r = Math.max(2.2, wave.getSize() + 1.6);
            return distancePointToSegmentSq(cx, cy, cz,
                    start.f_82479_, start.f_82480_, start.f_82481_,
                    end.f_82479_, end.f_82480_, end.f_82481_) <= (r * r);
        }
        if (proj instanceof KiLaserEntity laser && laser.isFiring() && laser.getBeamLength() > 0.5f) {
            Vec3 start = laser.m_20182_();
            Vec3 dir = directionFromYawPitch(laser.getFixedYaw(), laser.getFixedPitch());
            Vec3 end = start.m_82549_(dir.m_82490_(laser.getBeamLength()));
            double r = Math.max(2.2, laser.getSize() + 1.6);
            return distancePointToSegmentSq(cx, cy, cz,
                    start.f_82479_, start.f_82480_, start.f_82481_,
                    end.f_82479_, end.f_82480_, end.f_82481_) <= (r * r);
        }
        if (proj instanceof KiExplosionEntity exp) {
            double r = Math.max(3.2, exp.getMaxRadius() + 1.0);
            double dx = cx - exp.m_20185_();
            double dy = cy - exp.m_20186_();
            double dz = cz - exp.m_20189_();
            return (dx * dx + dy * dy + dz * dz) <= (r * r);
        }

        // Standard Ki Blast / Alt+RMB quick blast: check full swept segment (xo,yo,zo) -> (cur + vel) to prevent tunneling
        Vec3 prev = new Vec3(proj.f_19854_, proj.f_19855_, proj.f_19856_);
        Vec3 next = proj.m_20182_().m_82549_(proj.m_20184_());
        double r = Math.max(2.4, proj.getSize() + 1.8);
        return distancePointToSegmentSq(cx, cy, cz,
                prev.f_82479_, prev.f_82480_, prev.f_82481_,
                next.f_82479_, next.f_82480_, next.f_82481_) <= (r * r);
    }

    private static Vec3 directionFromYawPitch(float yawDeg, float pitchDeg) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3(-Math.sin(yawRad) * cosPitch, -Math.sin(pitchRad), Math.cos(yawRad) * cosPitch);
    }

    private static String buildMiniBar(double rem, double max) {
        int slots = 8;
        int filled = (int) Math.round(DmzScalingHelpers.clamp(rem / Math.max(1.0, max), 0.0, 1.0) * slots);
        StringBuilder sb = new StringBuilder(slots + 2);
        sb.append('[');
        for (int i = 0; i < slots; i++) {
            sb.append(i < filled ? '█' : '░');
        }
        sb.append(']');
        return sb.toString();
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
