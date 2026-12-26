package com.dmzscaling.compat;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.scaling.DefCalibrationMath;
import com.dmzscaling.scaling.ScalingEngine;
import com.dmzscaling.seal.FlightSealManager;
import com.dragonminez.common.init.entities.IBattlePower;
import com.dragonminez.common.quest.Difficulty;
import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Method;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Clean bridge for reading DragonMine Z player diagnostics, dual difficulty layers,
 * active transformation/stack multipliers, DEF mitigation calibration, native DMZ Party, and Fusion state.
 */
public final class DmzStatsBridge {

    public record PartyContext(
            DmzScalingHelpers.PlayerBasePower aggregatedPower,
            int effectivePartyCount,
            boolean foundLoadedPlayer,
            boolean anyParticipantLacksFirstKill,
            double maxActiveFormMultiplier,
            ServerPlayer referencePlayer
    ) {
        public static final PartyContext DEFAULT = new PartyContext(
                DmzScalingHelpers.PlayerBasePower.VANILLA_DEFAULT, 1, false, true, 1.0, null);
    }

    private static final AtomicBoolean WARNED_DIAG_ERROR = new AtomicBoolean(false);
    private static final AtomicBoolean WARNED_DIFF_ERROR = new AtomicBoolean(false);
    private static final AtomicBoolean WARNED_FORM_ERROR = new AtomicBoolean(false);
    private static volatile boolean revampBpSyncChecked = false;
    private static volatile Method revampSyncBattlePowerMethod = null;

    private DmzStatsBridge() {
    }

    public static DmzScalingHelpers.PlayerPowerDiagnostics readPlayerDiagnostics(ServerPlayer player) {
        if (player == null) {
            return DmzScalingHelpers.PlayerPowerDiagnostics.defaultDiagnostics();
        }
        DmzScalingHelpers.PlayerPowerDiagnostics loaded = readLoadedPlayerDiagnostics(player);
        return (loaded != null) ? loaded : DmzScalingHelpers.PlayerPowerDiagnostics.defaultDiagnostics();
    }

    public static DmzScalingHelpers.PlayerPowerDiagnostics readLoadedPlayerDiagnostics(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            boolean overhaulDetected = DmzScalingHelpers.isDmzRevampLoaded();
            boolean sparkingDetected = DmzScalingHelpers.isDmzSparkingLoaded();
            boolean ultraDetected = DmzScalingHelpers.isDmzUltraLoaded();
            boolean noeaDetected = DmzScalingHelpers.isDmzNoeaLoaded();
            boolean ignoreStrikeAsSpeed = DmzScalingHelpers.shouldIgnoreStrikeAsSpeed(overhaulDetected);
            boolean uncappedMode = DmzScalingHelpers.isEffectiveUncappedBossMode(
                    overhaulDetected, sparkingDetected, ultraDetected, noeaDetected);

            DmzScalingHelpers.PlayerDataState dataState;
            if (data == null) {
                dataState = DmzScalingHelpers.PlayerDataState.NOT_CREATED;
            } else {
                boolean hasCreatedChar = (data.getStatus() != null) && data.getStatus().isHasCreatedCharacter();
                boolean diffChosen = (data.getPlayerQuestData() != null) && data.getPlayerQuestData().isDifficultyChosen();
                dataState = DmzScalingHelpers.classifyPlayerDataState(
                        data.isDataLoaded(),
                        hasCreatedChar,
                        diffChosen,
                        data.getLevel(),
                        data.getMaxHealth()
                );
            }

            DmzScalingHelpers.DifficultyBreakdown diffBreakdown = readDifficultyBreakdown(player, data);
            DmzScalingHelpers.DifficultyScale difficulty = diffBreakdown.safeEffective();

            if (data == null || !dataState.isReadyForScaling()) {
                if (!difficulty.chosen()) {
                    return null;
                }
                DmzScalingHelpers.PlayerBasePower power = new DmzScalingHelpers.PlayerBasePower(1, 20.0, 4.0, difficulty);
                return new DmzScalingHelpers.PlayerPowerDiagnostics(
                        power, 100, 4.0, 0.0, 0.0,
                        overhaulDetected, sparkingDetected, ultraDetected,
                        ignoreStrikeAsSpeed, uncappedMode, dataState, diffBreakdown
                );
            }

            int dmzLevel = Math.max(1, data.getLevel());
            double baseMaxHp = Math.max(20.0, data.getMaxHealth());
            int powerRelease = (data.getResources() != null) ? data.getResources().getPowerRelease() : 100;

            double rawMelee = data.getMeleeDamageNoMultipliers();
            double rawStrike = ignoreStrikeAsSpeed ? 0.0 : data.getStrikeDamageNoForms();
            double rawKi = data.getKiDamageNoForms();

            double maxMelee = data.getMaxMeleeDamage();
            double maxStrike = ignoreStrikeAsSpeed ? 0.0 : data.getMaxStrikeDamage();
            double maxKi = data.getMaxKiDamage();

            double strTotalMult = sanitizeMult(data.getTotalMultiplier("STR"));
            double pwrTotalMult = sanitizeMult(data.getTotalMultiplier("PWR"));
            double skpTotalMult = ignoreStrikeAsSpeed ? 1.0 : Math.max(strTotalMult, sanitizeMult(data.getTotalMultiplier("SKP")));

            double normMelee = DmzScalingHelpers.resolveBaseDamageAtFullRelease(
                    rawMelee, maxMelee, strTotalMult, powerRelease, 1.0);
            double normStrike = ignoreStrikeAsSpeed ? 0.0 : DmzScalingHelpers.resolveBaseDamageAtFullRelease(
                    rawStrike, maxStrike, skpTotalMult, powerRelease, 0.0);
            double normKi = DmzScalingHelpers.resolveBaseDamageAtFullRelease(
                    rawKi, maxKi, pwrTotalMult, powerRelease, 0.0);
            double baseOffense = Math.max(4.0, Math.max(normMelee, Math.max(normStrike, normKi)));

            DmzScalingHelpers.PlayerBasePower power = new DmzScalingHelpers.PlayerBasePower(
                    dmzLevel, baseMaxHp, baseOffense, difficulty);
            return new DmzScalingHelpers.PlayerPowerDiagnostics(
                    power, powerRelease, normMelee, normStrike, normKi,
                    overhaulDetected, sparkingDetected, ultraDetected,
                    ignoreStrikeAsSpeed, uncappedMode, dataState, diffBreakdown
            );
        } catch (Throwable t) {
            if (WARNED_DIAG_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to read player DMZ diagnostics: {}", t.toString());
            }
            return null;
        }
    }

    public static DmzScalingHelpers.DifficultyBreakdown readDifficultyBreakdown(ServerPlayer player, StatsData data) {
        try {
            PlayerQuestData questData = (data != null) ? data.getPlayerQuestData() : null;
            boolean storyChosen = (questData != null) && questData.isDifficultyChosen();
            Difficulty storyDiff = (storyChosen && questData.getDifficulty() != null)
                    ? questData.getDifficulty()
                    : Difficulty.NORMAL;
            double storyHp = storyChosen ? storyDiff.hpMultiplier() : 1.0;
            double storyDmg = storyChosen ? storyDiff.damageMultiplier() : 1.0;
            double hardHp = Difficulty.HARD.hpMultiplier();
            double hardDmg = Difficulty.HARD.damageMultiplier();

            UltraDifficultyBridge.UltraTierReading ultra = UltraDifficultyBridge.readCurrentTier(player);
            double prestigeMult = (DmzScalingConfig.isIncludeOverhaulPrestigeDifficulty() && data != null)
                    ? OverhaulPrestigeBridge.readMultiplier(data)
                    : 1.0;

            return DmzScalingHelpers.evaluateDualDifficulty(
                    storyChosen,
                    storyDiff.name(),
                    storyHp,
                    storyDmg,
                    hardHp,
                    hardDmg,
                    ultra.above(),
                    ultra.id(),
                    ultra.health(),
                    ultra.damage(),
                    DmzScalingConfig.getDualDifficultyMode(),
                    prestigeMult
            );
        } catch (Throwable t) {
            if (WARNED_DIFF_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to read player difficulty: {}", t.toString());
            }
            return DmzScalingHelpers.DifficultyBreakdown.UNSELECTED;
        }
    }

    /**
     * Reads the player's current total offensive transformation multiplier (form + stack form).
     */
    public static double readActiveFormMultiplier(ServerPlayer player) {
        if (player == null) {
            return 1.0;
        }
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (data == null) {
                return 1.0;
            }
            double strForm = sanitizeMult(data.getFormMultiplier("STR"));
            double pwrForm = sanitizeMult(data.getFormMultiplier("PWR"));
            double strStack = sanitizeMult(data.getStackFormMultiplier("STR"));
            double pwrStack = sanitizeMult(data.getStackFormMultiplier("PWR"));
            double strTotal = sanitizeMult(data.getTotalMultiplier("STR"));
            double pwrTotal = sanitizeMult(data.getTotalMultiplier("PWR"));
            double combined = Math.max(strForm * strStack, pwrForm * pwrStack);
            return Math.max(1.0, Math.max(combined, Math.max(strTotal, pwrTotal)));
        } catch (Throwable t) {
            if (WARNED_FORM_ERROR.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn("[DMZ Scaling] Failed to read active form multiplier: {}", t.toString());
            }
            return 1.0;
        }
    }

    public static boolean isPlayerFused(ServerPlayer player) {
        if (player == null) return false;
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            return data != null && data.getStatus() != null && data.getStatus().isFused();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Calibrates pre-mitigation boss damage against a reference player's real DMZ Defense curve
     * so unblocked hits deal a meaningful fraction (e.g. 16% Boss / 13% Mini-Boss) of base Max HP.
     */
    public static double calibrateDynamicDamageAgainstDef(
            ServerPlayer player,
            double vanillaBaseAtk,
            double targetPostDefFraction,
            double fallbackDamageMult,
            double maxDamageMult
    ) {
        if (player == null || vanillaBaseAtk <= 0.0) {
            return fallbackDamageMult;
        }
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (data == null) {
                return fallbackDamageMult;
            }
            double baseMaxHp = Math.max(20.0, data.getMaxHealth());
            double targetPostDef = baseMaxHp * DmzScalingHelpers.clamp(targetPostDefFraction, 0.05, 0.30);
            double minRaw = Math.max(vanillaBaseAtk, vanillaBaseAtk * fallbackDamageMult * 0.5);
            double maxRaw = Math.max(minRaw, vanillaBaseAtk * Math.max(fallbackDamageMult, maxDamageMult));
            double solvedRaw = DefCalibrationMath.solvePreMitigationRawDamage(
                    targetPostDef,
                    minRaw,
                    maxRaw,
                    raw -> data.calculatePostMitigationDamage(raw, false, 0.0)
            );
            return DmzScalingHelpers.clamp(solvedRaw / vanillaBaseAtk, 1.0, Math.max(1.0, maxDamageMult));
        } catch (Throwable ignored) {
            return fallbackDamageMult;
        }
    }

    /**
     * Samples nearby and native DMZ Party participants around an entity, factoring in Fusion weight
     * and checking whether ANY participant lacks First-Kill for that boss.
     */
    public static PartyContext samplePartyContext(
            ServerLevel level,
            LivingEntity entity,
            String bossEntityId,
            double maxScanRange,
            double partyRange,
            boolean fallbackAnyInDimension
    ) {
        List<ServerPlayer> players = level.m_6907_();
        if (players.isEmpty()) {
            return PartyContext.DEFAULT;
        }
        double maxDistSq = maxScanRange * maxScanRange;
        double partyDistSq = partyRange * partyRange;

        ServerPlayer nearest = null;
        DmzScalingHelpers.PlayerBasePower nearestPower = null;
        double bestDistSq = Double.MAX_VALUE;

        List<ServerPlayer> partyPlayers = new ArrayList<>();
        List<DmzScalingHelpers.PlayerBasePower> partyPowers = new ArrayList<>();
        ServerPlayer weakestFallbackPlayer = null;
        DmzScalingHelpers.PlayerBasePower weakestFallbackPower = null;

        for (ServerPlayer sp : players) {
            if (!sp.m_6084_() || sp.m_5833_()) {
                continue;
            }
            DmzScalingHelpers.PlayerPowerDiagnostics diag = readLoadedPlayerDiagnostics(sp);
            if (diag == null) {
                continue;
            }
            DmzScalingHelpers.PlayerBasePower p = diag.power();
            double distSq = sp.m_20280_(entity);
            if (distSq <= maxDistSq && distSq < bestDistSq) {
                bestDistSq = distSq;
                nearest = sp;
                nearestPower = p;
            }
            if (distSq <= partyDistSq) {
                partyPlayers.add(sp);
                partyPowers.add(p);
            }
            if (fallbackAnyInDimension) {
                if (weakestFallbackPower == null || p.dmzLevel() < weakestFallbackPower.dmzLevel()) {
                    weakestFallbackPower = p;
                    weakestFallbackPlayer = sp;
                }
            }
        }

        // Also pull in native DMZ Party members of the nearest player within maxScanRange
        if (nearest != null) {
            Set<UUID> existing = new HashSet<>();
            for (ServerPlayer p : partyPlayers) existing.add(p.m_20148_());
            try {
                StatsData nd = StatsProvider.get(StatsCapability.INSTANCE, nearest).orElse(null);
                PlayerQuestData qd = (nd != null) ? nd.getPlayerQuestData() : null;
                if (qd != null && qd.isInParty() && qd.getPartyMemberIds() != null) {
                    for (UUID memberId : qd.getPartyMemberIds()) {
                        if (existing.contains(memberId)) continue;
                        for (ServerPlayer sp : players) {
                            if (sp.m_20148_().equals(memberId) && sp.m_6084_() && !sp.m_5833_()
                                    && sp.m_20280_(entity) <= maxDistSq) {
                                DmzScalingHelpers.PlayerPowerDiagnostics md = readLoadedPlayerDiagnostics(sp);
                                if (md != null) {
                                    partyPlayers.add(sp);
                                    partyPowers.add(md.power());
                                    existing.add(memberId);
                                }
                                break;
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (!partyPowers.isEmpty()) {
            if (nearestPower != null) {
                int idx = partyPowers.indexOf(nearestPower);
                if (idx > 0) {
                    partyPowers.remove(idx);
                    partyPowers.add(0, nearestPower);
                }
            }
            DmzScalingHelpers.PlayerBasePower agg = ScalingEngine.aggregatePartyPower(
                    partyPowers, DmzScalingConfig.getPartyScalingMode());
            boolean anyLacksFk = false;
            double maxForm = 1.0;
            double extraFusionSlots = 0.0;
            ServerPlayer refPlayer = partyPlayers.get(0);
            int lowestLvl = Integer.MAX_VALUE;
            for (int i = 0; i < partyPlayers.size(); i++) {
                ServerPlayer sp = partyPlayers.get(i);
                if (!FlightSealManager.hasPlayerUnlockedBoss(sp, bossEntityId)) {
                    anyLacksFk = true;
                }
                maxForm = Math.max(maxForm, readActiveFormMultiplier(sp));
                if (isPlayerFused(sp)) {
                    extraFusionSlots += 0.5;
                }
                int lvl = partyPowers.get(i).dmzLevel();
                if (lvl < lowestLvl) {
                    lowestLvl = lvl;
                    refPlayer = sp;
                }
            }
            int effectiveCount = (int) Math.max(1, Math.round(partyPlayers.size() + extraFusionSlots));
            return new PartyContext(agg, effectiveCount, true, anyLacksFk, maxForm, refPlayer);
        }

        if (nearest != null && nearestPower != null) {
            boolean lacksFk = !FlightSealManager.hasPlayerUnlockedBoss(nearest, bossEntityId);
            return new PartyContext(nearestPower, isPlayerFused(nearest) ? 2 : 1, true, lacksFk,
                    readActiveFormMultiplier(nearest), nearest);
        }
        if (weakestFallbackPlayer != null && weakestFallbackPower != null) {
            boolean lacksFk = !FlightSealManager.hasPlayerUnlockedBoss(weakestFallbackPlayer, bossEntityId);
            return new PartyContext(weakestFallbackPower, 1, true, lacksFk,
                    readActiveFormMultiplier(weakestFallbackPlayer), weakestFallbackPlayer);
        }
        return PartyContext.DEFAULT;
    }

    /**
     * Mitigates boss magic/breath DoT hits that DMZ's CombatEvent.isExcludedSource skips,
     * applying the player's real DMZ Defense curve so high-DEF endgame players are never
     * one-shot by Dragon Breath or magic clouds.
     */
    public static float applyDmzDefenseToExcludedSource(ServerPlayer player, float rawDamage) {
        if (player == null || rawDamage <= 0.0f) {
            return rawDamage;
        }
        try {
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, player).orElse(null);
            if (data == null || data.getStatus() == null || !data.getStatus().isHasCreatedCharacter()) {
                return rawDamage;
            }
            double post = data.calculatePostMitigationDamage(rawDamage, false, 0.0);
            if (!Double.isFinite(post)) {
                return rawDamage;
            }
            return (float) Math.max(0.0, Math.min(rawDamage, post));
        } catch (Throwable ignored) {
            return rawDamage;
        }
    }

    /**
     * Forces DragonMine Z (IBattlePower cache) and DMZ: OVERHAUL (ManualBattlePowerStatEvents)
     * to recalculate the entity's Battle Power immediately after our mod applies scaled attributes.
     */
    public static void refreshEntityBattlePower(LivingEntity entity) {
        if (entity == null || entity.m_9236_().m_5776_()) {
            return;
        }
        try {
            if (entity instanceof IBattlePower bp) {
                bp.setBattlePower(0);
            }
        } catch (Throwable ignored) {
        }
        if (!DmzScalingHelpers.isDmzRevampLoaded()) {
            return;
        }
        try {
            if (!revampBpSyncChecked) {
                revampBpSyncChecked = true;
                Class<?> cls = Class.forName("com.dmzrevamp.revamp.battlepower.ManualBattlePowerStatEvents");
                Method m = cls.getMethod("syncDmzBattlePower", LivingEntity.class);
                m.setAccessible(true);
                revampSyncBattlePowerMethod = m;
            }
            Method sync = revampSyncBattlePowerMethod;
            if (sync != null) {
                sync.invoke(null, entity);
            }
        } catch (Throwable ignored) {
        }
    }

    private static double sanitizeMult(double v) {
        return (Double.isFinite(v) && v > 1.0) ? v : 1.0;
    }
}
