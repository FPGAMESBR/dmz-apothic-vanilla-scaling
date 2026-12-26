package com.dmzscaling.scaling;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.config.DmzScalingConfig;

import java.util.List;
import java.util.Locale;

/**
 * Core v2.0 dual-progression scaling engine:
 * - SAGA_FIXED (default): Live QuestRegistry Saga benchmarks * Difficulty * Party * Profile * Dimension
 * - SAGA_THEN_DYNAMIC: SAGA_FIXED while any participant lacks First-Kill; dynamic rematch >= Saga floor after
 * - LEGACY_DYNAMIC: Pure v1.3 BASE-power scaling from Level 1
 * Normal hostile mobs always keep v1.3 strict hard caps.
 */
public final class ScalingEngine {

    public record ScalingContext(
            String entityId,
            DmzScalingHelpers.ScalingTier tier,
            double vanillaBaseHp,
            double vanillaBaseAtk,
            SagaBand band,
            SagaBenchmarks benchmarks,
            EntityProfile profile,
            String dimensionId,
            DmzScalingHelpers.PlayerBasePower partyPower,
            int partyCount,
            boolean anyParticipantLacksFirstKill,
            double activeFormMult,
            boolean uncappedMode,
            String progressionModeOverride
    ) {
        public ScalingContext(
                String entityId,
                DmzScalingHelpers.ScalingTier tier,
                double vanillaBaseHp,
                double vanillaBaseAtk,
                SagaBand band,
                SagaBenchmarks benchmarks,
                EntityProfile profile,
                String dimensionId,
                DmzScalingHelpers.PlayerBasePower partyPower,
                int partyCount,
                boolean anyParticipantLacksFirstKill,
                double activeFormMult,
                boolean uncappedMode
        ) {
            this(entityId, tier, vanillaBaseHp, vanillaBaseAtk, band, benchmarks, profile, dimensionId,
                    partyPower, partyCount, anyParticipantLacksFirstKill, activeFormMult, uncappedMode, null);
        }
    }

    public record ScalingResult(
            DmzScalingHelpers.ComputedScaling scaling,
            String effectiveMode,
            double lockedFormFactor,
            double targetHp,
            double sagaFloorHp
    ) {
    }

    private ScalingEngine() {
    }

    /**
     * Combines nearby/party players' DMZ BASE power using WEAKEST (v2.0 default), STRONGEST, AVERAGE, or NEAREST.
     * Index 0 is assumed to be the nearest player.
     */
    public static DmzScalingHelpers.PlayerBasePower aggregatePartyPower(
            List<DmzScalingHelpers.PlayerBasePower> partyPowers,
            String modeRaw
    ) {
        if (partyPowers == null || partyPowers.isEmpty()) {
            return DmzScalingHelpers.PlayerBasePower.VANILLA_DEFAULT;
        }
        if (partyPowers.size() == 1) {
            return partyPowers.get(0);
        }
        String mode = DmzScalingConfig.normalizePartyScalingMode(modeRaw);
        if ("WEAKEST".equals(mode)) {
            DmzScalingHelpers.PlayerBasePower weakest = partyPowers.get(0);
            double weakestScore = powerScore(weakest);
            for (int i = 1; i < partyPowers.size(); i++) {
                DmzScalingHelpers.PlayerBasePower cand = partyPowers.get(i);
                double score = powerScore(cand);
                if (score < weakestScore) {
                    weakestScore = score;
                    weakest = cand;
                }
            }
            return weakest;
        }
        return DmzScalingHelpers.aggregatePartyPower(partyPowers, mode);
    }

    private static double powerScore(DmzScalingHelpers.PlayerBasePower p) {
        return Math.max(4.0, p.baseOffense()) * 100.0 + Math.max(20.0, p.baseMaxHp()) + Math.max(1, p.dmzLevel());
    }

    public static ScalingResult computeEntityScaling(ScalingContext ctx) {
        double safeVanillaHp = Math.max(1.0, ctx.vanillaBaseHp());
        double safeVanillaAtk = Math.max(1.0, ctx.vanillaBaseAtk());
        DmzScalingHelpers.PlayerBasePower power = (ctx.partyPower() != null)
                ? ctx.partyPower()
                : DmzScalingHelpers.PlayerBasePower.VANILLA_DEFAULT;
        EntityProfile prof = (ctx.profile() != null) ? ctx.profile() : EntityProfile.NONE;
        double dimHpMult = ProfileRegistry.getDimensionHpMultiplier(ctx.dimensionId());
        double dimDmgMult = ProfileRegistry.getDimensionDamageMultiplier(ctx.dimensionId());

        // Normal hostile mobs ALWAYS preserve v1.3 strict hard caps
        if (ctx.tier() == DmzScalingHelpers.ScalingTier.VANILLA_MOB) {
            DmzScalingHelpers.ComputedScaling mob = DmzScalingHelpers.computeVanillaMobScaling(power);
            double hardMaxHp = Math.max(DmzScalingConfig.getMobMaxHpMult(), DmzScalingConfig.getMobHardMaxHpMult());
            double hardMaxDmg = Math.max(DmzScalingConfig.getMobMaxDmgMult(), DmzScalingConfig.getMobHardMaxDmgMult());
            double finalHpMult = DmzScalingHelpers.clamp(mob.hpMultiplier() * dimHpMult * prof.hpMultiplier(), 1.0, hardMaxHp);
            double finalDmgMult = DmzScalingHelpers.clamp(mob.damageMultiplier() * dimDmgMult * prof.damageMultiplier(), 1.0, hardMaxDmg);
            DmzScalingHelpers.ComputedScaling adjusted = new DmzScalingHelpers.ComputedScaling(
                    DmzScalingHelpers.ScalingTier.VANILLA_MOB, finalHpMult, finalDmgMult, mob.bonusArmor(), 0.0);
            return new ScalingResult(adjusted, "NORMAL_MOB", 1.0, safeVanillaHp * finalHpMult, safeVanillaHp);
        }

        String configuredMode = (ctx.progressionModeOverride() != null && !ctx.progressionModeOverride().isBlank())
                ? DmzScalingConfig.normalizeProgressionMode(ctx.progressionModeOverride())
                : DmzScalingConfig.getBossProgressionMode();

        boolean useLegacyDynamic = "LEGACY_DYNAMIC".equals(configuredMode);
        boolean useRematchDynamic = "SAGA_THEN_DYNAMIC".equals(configuredMode) && !ctx.anyParticipantLacksFirstKill();
        String effectiveMode = useLegacyDynamic ? "LEGACY_DYNAMIC" : (useRematchDynamic ? "DYNAMIC_REMATCH" : "SAGA_FIXED");

        SagaBenchmarks benchmarks = (ctx.benchmarks() != null) ? ctx.benchmarks() : SagaBenchmarkResolver.current();
        SagaBand band = (ctx.band() != null) ? ctx.band() : ProfileRegistry.resolveDefaultBandFor(ctx.entityId(), ctx.tier());
        SagaBenchmarks.BandStats bandStats = benchmarks.statsFor(band);

        double diffHp = 1.0;
        double diffDmg = 1.0;
        DmzScalingHelpers.DifficultyScale diff = power.safeDifficulty();
        if (DmzScalingConfig.isEnableDifficultyScaling() && diff.chosen()) {
            diffHp = (Double.isFinite(diff.hpMultiplier()) && diff.hpMultiplier() > 0.0) ? diff.hpMultiplier() : 1.0;
            diffDmg = (Double.isFinite(diff.damageMultiplier()) && diff.damageMultiplier() > 0.0) ? diff.damageMultiplier() : 1.0;
        }

        double sagaGlobalMult = DmzScalingConfig.getSagaBenchmarkMultiplier();
        double sagaBaseHp = Math.max(safeVanillaHp, bandStats.hp() * sagaGlobalMult * diffHp * prof.hpMultiplier() * dimHpMult);
        double sagaBaseDmg = Math.max(safeVanillaAtk, bandStats.damage() * sagaGlobalMult * diffDmg * prof.damageMultiplier() * dimDmgMult);
        double sagaFloorHpMult = sagaBaseHp / safeVanillaHp;
        double sagaFloorDmgMult = sagaBaseDmg / safeVanillaAtk;

        double lockedFormFactor = 1.0;
        if (useLegacyDynamic || useRematchDynamic) {
            if (DmzScalingConfig.isTransformationBalanceEnabled()) {
                lockedFormFactor = TransformationBalance.computeSublinearFormFactor(
                        ctx.activeFormMult(),
                        DmzScalingConfig.getTransformationBalanceExponent(),
                        DmzScalingConfig.getTransformationBalanceWeight(),
                        DmzScalingConfig.getMaxTransformationScaleFactor()
                );
            }
        } else if (DmzScalingConfig.isFixedBossFormBalanceEnabled()) {
            lockedFormFactor = TransformationBalance.computeFixedModeFormFactor(
                    ctx.activeFormMult(),
                    DmzScalingConfig.getFixedBossFormThreshold(),
                    DmzScalingConfig.getTransformationBalanceExponent(),
                    DmzScalingConfig.getFixedBossFormWeight(),
                    DmzScalingConfig.getMaxTransformationScaleFactor()
            );
        }

        double safeMaxHpMult = Math.max(1.0, DmzScalingHelpers.SAFE_MAX_ENTITY_HP / safeVanillaHp);
        double hpMult;
        double dmgMult;
        double bonusArmor = (ctx.tier() == DmzScalingHelpers.ScalingTier.VANILLA_BOSS)
                ? DmzScalingConfig.getBossBonusArmor()
                : DmzScalingConfig.getMinibossBonusArmor();
        double bonusTough = (ctx.tier() == DmzScalingHelpers.ScalingTier.VANILLA_BOSS)
                ? DmzScalingConfig.getBossBonusToughness()
                : DmzScalingConfig.getMinibossBonusToughness();

        if (useLegacyDynamic) {
            DmzScalingHelpers.ComputedScaling dyn = (ctx.tier() == DmzScalingHelpers.ScalingTier.VANILLA_BOSS)
                    ? DmzScalingHelpers.computeVanillaBossScaling(safeVanillaHp, power, ctx.uncappedMode())
                    : DmzScalingHelpers.computeVanillaMinibossScaling(safeVanillaHp, power, ctx.uncappedMode());
            hpMult = dyn.hpMultiplier() * lockedFormFactor * prof.hpMultiplier() * dimHpMult;
            dmgMult = dyn.damageMultiplier() * prof.damageMultiplier() * dimDmgMult;
        } else if (useRematchDynamic) {
            DmzScalingHelpers.ComputedScaling dyn = (ctx.tier() == DmzScalingHelpers.ScalingTier.VANILLA_BOSS)
                    ? DmzScalingHelpers.computeVanillaBossScaling(safeVanillaHp, power, ctx.uncappedMode())
                    : DmzScalingHelpers.computeVanillaMinibossScaling(safeVanillaHp, power, ctx.uncappedMode());
            double dynHpMult = dyn.hpMultiplier() * lockedFormFactor * prof.hpMultiplier() * dimHpMult;
            double dynDmgMult = dyn.damageMultiplier() * prof.damageMultiplier() * dimDmgMult;
            hpMult = Math.max(sagaFloorHpMult, dynHpMult);
            dmgMult = Math.max(sagaFloorDmgMult, dynDmgMult);
        } else { // SAGA_FIXED
            hpMult = sagaFloorHpMult * lockedFormFactor;
            dmgMult = sagaFloorDmgMult;
        }

        // Apply Co-op Party HP Bonus
        int partyCount = Math.max(1, ctx.partyCount());
        if (partyCount > 1 && DmzScalingConfig.getPartyBonusHpPerExtraPlayer() > 0.0) {
            double partyFactor = DmzScalingHelpers.clamp(
                    1.0 + (partyCount - 1) * DmzScalingConfig.getPartyBonusHpPerExtraPlayer(),
                    1.0,
                    Math.max(1.0, DmzScalingConfig.getMaxPartyHpBonusMultiplier())
            );
            hpMult *= partyFactor;
        }

        hpMult = DmzScalingHelpers.clamp(hpMult, 1.0, safeMaxHpMult);
        dmgMult = DmzScalingHelpers.clamp(dmgMult, 1.0, DmzScalingHelpers.SAFE_MAX_DMG_MULTIPLIER);

        DmzScalingHelpers.ComputedScaling computed = new DmzScalingHelpers.ComputedScaling(
                ctx.tier(), hpMult, dmgMult, bonusArmor, bonusTough);
        return new ScalingResult(computed, effectiveMode, lockedFormFactor, safeVanillaHp * hpMult, sagaBaseHp);
    }

    /**
     * Preserves exact HP ratio when a boss's Max HP increases due to additional players joining mid-fight.
     */
    public static float computeMidFightCoopJoinNewHealth(float currentHp, float oldMaxHp, float newMaxHp) {
        if (oldMaxHp <= 0.0f || newMaxHp <= 0.0f) {
            return Math.max(1.0f, currentHp);
        }
        double ratio = DmzScalingHelpers.clamp(currentHp / (double) oldMaxHp, 0.0, 1.0);
        return (float) Math.max(1.0, Math.min(newMaxHp, newMaxHp * ratio));
    }
}
