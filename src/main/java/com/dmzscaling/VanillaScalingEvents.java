package com.dmzscaling;

import com.dmzscaling.combat.BossCombatManager;
import com.dmzscaling.combat.BossCombatState;
import com.dmzscaling.combat.EnderDragonController;
import com.dmzscaling.compat.ApotheosisInvaderScaler;
import com.dmzscaling.compat.DmzStatsBridge;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.network.BossContributionS2C;
import com.dmzscaling.network.BossNotifyS2C;
import com.dmzscaling.network.DmzScalingNetwork;
import com.dmzscaling.network.FlightSealStateS2C;
import com.dmzscaling.rewards.DamageContributionTracker;
import com.dmzscaling.rewards.TpRewardManager;
import com.dmzscaling.scaling.DefCalibrationMath;
import com.dmzscaling.scaling.EntityClassifier;
import com.dmzscaling.scaling.EntityProfile;
import com.dmzscaling.scaling.ProfileRegistry;
import com.dmzscaling.scaling.SagaBand;
import com.dmzscaling.scaling.SagaBenchmarkResolver;
import com.dmzscaling.scaling.ScalingEngine;
import com.dmzscaling.scaling.TransformationBalance;
import com.dmzscaling.seal.DomainKiSuppressionManager;
import com.dmzscaling.seal.FlightSealManager;
import com.dragonminez.common.init.entities.ki.AbstractKiProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Modular v2.0 server event orchestrator connecting live Saga scaling, DEF-aware two-stage combat,
 * First-Kill DMZ Ki Flight Seals, Vanilla Boss Combat Overhaul, anti-carry contribution tracking,
 * DMZ TP rewards, Apotheosis 2.0 dynamic invaders, and dedicated-server per-player syncing.
 */
public final class VanillaScalingEvents {

    public static final String TAG_SCALED = "dmzscaling.scaled";
    public static final String TAG_NEEDS_RESCALE = "dmzscaling.needs_rescale";
    public static final String TAG_COMBAT_LOCKED = "dmzscaling.combat_locked";
    public static final String TAG_ANNOUNCED = "dmzscaling.announced";
    public static final String TAG_TIER = "dmzscaling.tier";
    public static final String TAG_EFFECTIVE_MODE = "dmzscaling.mode";
    public static final String TAG_SAGA_BAND = "dmzscaling.band";
    public static final String TAG_HP_MULT = "dmzscaling.hp_mult";
    public static final String TAG_DMG_MULT = "dmzscaling.dmg_mult";
    public static final String TAG_LOCKED_FORM_FACTOR = "dmzscaling.form_factor";
    public static final String TAG_SAMPLE_LVL = "dmzscaling.sample_lvl";
    public static final String TAG_PARTY_SIZE = "dmzscaling.party_size";
    public static final String TAG_DIFFICULTY_LABEL = "dmzscaling.difficulty_label";
    public static final String TAG_WITHER_TOPPED = "dmzscaling.wither_topped";
    public static final String TAG_LAST_RAW_DMG = "dmzscaling.last_raw_dmg";
    public static final String TAG_LAST_PLAYER_HIT_PRE = "dmzscaling.last_player_pre_dmg";
    private static final String APOTH_BOSS_TAG = "apoth.boss";

    private static final UUID HP_MOD_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c10001");
    private static final UUID DMG_MOD_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c10002");
    private static final UUID ARMOR_MOD_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c10003");
    private static final UUID TOUGH_MOD_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c10004");
    private static final UUID KB_MOD_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c10005");

    private static final Set<UUID> TRACKED_BOSSES = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Integer> CATACLYSM_CLAMP_HITS = new ConcurrentHashMap<>();
    private static final AtomicBoolean WARNED_CATACLYSM_CAP = new AtomicBoolean(false);

    private VanillaScalingEvents() {
    }

    /**
     * Pure-Java Cataclysm damage_cap/dps_cap clamp detector tested standalone.
     */
    public static boolean isSevereCataclysmDamageClamp(String entityId, float preDamage, float postDamage) {
        if (entityId == null || !entityId.toLowerCase(Locale.ROOT).startsWith("cataclysm:")) {
            return false;
        }
        return preDamage >= 200.0f && postDamage > 0.0f && postDamage <= 35.0f && preDamage >= postDamage * 8.0f;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        DmzScalingConfig.bakeCaches();
        SagaBenchmarkResolver.refreshFromQuestRegistry();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        TRACKED_BOSSES.clear();
        CATACLYSM_CLAMP_HITS.clear();
        FlightSealManager.clearAll();
        DomainKiSuppressionManager.clearAll();
        BossCombatManager.clearAll();
        DamageContributionTracker.global().clearAll();
        TpRewardManager.clearAntiFarmHistory();
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncPlayerStateOnServer(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncPlayerStateOnServer(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncPlayerStateOnServer(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            FlightSealManager.clearPlayerState(sp.m_20148_());
        }
    }

    private static void syncPlayerStateOnServer(ServerPlayer sp) {
        FlightSealManager.SealEvaluation eval = FlightSealManager.evaluateForPlayer(sp);
        FlightSealManager.setLastEvaluation(sp.m_20148_(), eval);
        if (eval.isSealed()) {
            FlightSealManager.suppressDmzKiFlightSafely(sp, eval);
        }
        DmzScalingNetwork.sendFlightSealState(sp, new FlightSealStateS2C(eval.type(), eval.bossDisplayName(), eval.dimensionId()));
        DmzScalingNetwork.sendGameplayConfigSync(sp);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) {
            return;
        }
        if (sp.f_19797_ % 5 != 0) {
            return;
        }
        FlightSealManager.SealEvaluation changed = FlightSealManager.enforceTick(sp);
        if (changed != null) {
            DmzScalingNetwork.sendFlightSealState(sp,
                    new FlightSealStateS2C(changed.type(), changed.bossDisplayName(), changed.dimensionId()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().m_5776_() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Entity raw = event.getEntity();
        // Domain Ki Suppression: immediately nullify player Ki projectiles spawned inside a Ki-Suppression Boss Domain
        if (raw instanceof AbstractKiProjectile kiProj) {
            if (DomainKiSuppressionManager.trySuppressKiProjectile(level, kiProj)) {
                event.setCanceled(true);
            }
            return;
        }
        if (!(raw instanceof LivingEntity living) || raw instanceof Player) {
            return;
        }
        if (EntityClassifier.isTamedOwnedOrCompanion(living) || EntityClassifier.isDeadOrSkeletalCorpse(living)) {
            stripScalingFromCorpseOrPet(living);
            return;
        }

        CompoundTag pdata = living.getPersistentData();
        // Apotheosis 2.0 dynamic invader scaling (rarity-weighted, preserving affixes/gear)
        if (pdata.m_128471_(APOTH_BOSS_TAG)) {
            if (DmzScalingConfig.isScaleApotheosisInvaders() && !pdata.m_128471_(ApotheosisInvaderScaler.TAG_APOTH_SCALED)) {
                ResourceLocation key = EntityType.m_20613_(living.m_6095_());
                String idStr = (key != null) ? key.toString() : "";
                DmzStatsBridge.PartyContext ctx = DmzStatsBridge.samplePartyContext(
                        level, living, idStr, DmzScalingConfig.getBossScanRange(), DmzScalingConfig.getPartyScanRange(), true);
                if (ctx.foundLoadedPlayer()) {
                    ApotheosisInvaderScaler.scaleApotheosisInvader(living, ctx.aggregatedPower(), DmzScalingHelpers.isEffectiveUncappedBossMode());
                    DmzStatsBridge.refreshEntityBattlePower(living);
                }
            }
            return;
        }

        ResourceLocation entityId = EntityType.m_20613_(living.m_6095_());
        if (entityId == null) {
            return;
        }
        String idStr = entityId.toString();
        DmzScalingHelpers.ScalingTier tier = EntityClassifier.classifyLiving(living, idStr);
        if (tier == DmzScalingHelpers.ScalingTier.NONE) {
            return;
        }

        if (tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS || tier == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS) {
            TRACKED_BOSSES.add(living.m_20148_());
            FlightSealManager.registerOrUpdateDomainBoss(living, idStr);
        }

        if (pdata.m_128471_(TAG_SCALED) && !pdata.m_128471_(TAG_NEEDS_RESCALE)) {
            return;
        }
        applyOrRefreshScaling(level, living, tier, false);
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractKiProjectile kiProj)) {
            return;
        }
        if (kiProj.m_9236_().m_5776_() || !(kiProj.m_9236_() instanceof ServerLevel level)) {
            return;
        }
        if (DomainKiSuppressionManager.trySuppressKiProjectile(level, kiProj)) {
            event.setCanceled(true);
            return;
        }
        if (event.getRayTraceResult() != null) {
            EnderDragonController.onKiProjectileImpact(level, kiProj, event.getRayTraceResult().m_82450_());
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().m_5776_()) {
            return;
        }
        Entity e = event.getEntity();
        if (e != null) {
            UUID id = e.m_20148_();
            TRACKED_BOSSES.remove(id);
            CATACLYSM_CLAMP_HITS.remove(id);
            FlightSealManager.unregisterDomainBoss(id);
            BossCombatManager.remove(id);
            DamageContributionTracker.global().clearBoss(id);
        }
    }

    public static boolean isTamedOrOwned(LivingEntity living) {
        return EntityClassifier.isTamedOwnedOrCompanion(living);
    }

    public static DmzScalingHelpers.ScalingTier classifyEntity(LivingEntity living, String idStr) {
        return EntityClassifier.classifyLiving(living, idStr);
    }

    public static DmzScalingHelpers.PlayerPowerDiagnostics readPlayerDiagnostics(ServerPlayer player) {
        return DmzStatsBridge.readPlayerDiagnostics(player);
    }

    /**
     * Applies or refreshes v2.0 dual-progression scaling (SAGA_FIXED / SAGA_THEN_DYNAMIC / LEGACY_DYNAMIC)
     * plus DEF-aware Stage 1 damage calibration and anti-stunlock knockback resistance.
     */
    public static boolean applyOrRefreshScaling(
            ServerLevel level,
            LivingEntity living,
            DmzScalingHelpers.ScalingTier tier,
            boolean forceAnnounce
    ) {
        if (EntityClassifier.isTamedOwnedOrCompanion(living) || EntityClassifier.isDeadOrSkeletalCorpse(living)) {
            stripScalingFromCorpseOrPet(living);
            return false;
        }
        ResourceLocation key = EntityType.m_20613_(living.m_6095_());
        String idStr = (key != null) ? key.toString() : "";
        String dimId = level.m_46472_().m_135782_().toString();

        double scanRange = (tier == DmzScalingHelpers.ScalingTier.VANILLA_MOB)
                ? DmzScalingConfig.getMobScanRange()
                : DmzScalingConfig.getBossScanRange();
        boolean fallbackAny = (tier != DmzScalingHelpers.ScalingTier.VANILLA_MOB);

        DmzStatsBridge.PartyContext party = DmzStatsBridge.samplePartyContext(
                level, living, idStr, scanRange, DmzScalingConfig.getPartyScanRange(), fallbackAny);

        AttributeInstance maxHpAttr = living.m_21051_(Attributes.f_22276_);
        double vanillaHp = (maxHpAttr != null) ? Math.max(1.0, maxHpAttr.m_22115_()) : 20.0;
        AttributeInstance atkAttr = living.m_21051_(Attributes.f_22281_);
        double vanillaAtk = (atkAttr != null) ? Math.max(2.0, atkAttr.m_22115_()) : ((tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS) ? 10.0 : 6.0);

        SagaBand band = ProfileRegistry.resolveDefaultBandFor(idStr, tier);
        EntityProfile profile = ProfileRegistry.getEntityProfile(idStr).orElse(EntityProfile.NONE);
        boolean uncapped = DmzScalingHelpers.isEffectiveUncappedBossMode();

        ScalingEngine.ScalingResult result = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                idStr,
                tier,
                vanillaHp,
                vanillaAtk,
                band,
                SagaBenchmarkResolver.current(),
                profile,
                dimId,
                party.aggregatedPower(),
                party.effectivePartyCount(),
                party.anyParticipantLacksFirstKill(),
                party.maxActiveFormMultiplier(),
                uncapped
        ));

        DmzScalingHelpers.ComputedScaling scaling = result.scaling();

        // In dynamic/rematch modes, refine Stage 1 damage against the reference player's real DMZ Defense curve
        double finalDmgMult = scaling.damageMultiplier();
        if (tier != DmzScalingHelpers.ScalingTier.VANILLA_MOB
                && !"SAGA_FIXED".equals(result.effectiveMode())
                && party.referencePlayer() != null) {
            double targetFrac = (tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS) ? 0.16 : 0.13;
            double maxCap = uncapped ? DmzScalingHelpers.SAFE_MAX_DMG_MULTIPLIER
                    : ((tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS)
                    ? DmzScalingConfig.getBossMaxDmgMult()
                    : DmzScalingConfig.getMinibossMaxDmgMult());
            finalDmgMult = DmzStatsBridge.calibrateDynamicDamageAgainstDef(
                    party.referencePlayer(), vanillaAtk, targetFrac, finalDmgMult, maxCap);
        }

        if (maxHpAttr != null) {
            if (scaling.hpMultiplier() > 1.001) {
                replacePermanentModifier(maxHpAttr, HP_MOD_ID, "dmzscaling_hp", scaling.hpMultiplier() - 1.0, AttributeModifier.Operation.MULTIPLY_BASE);
            } else if (maxHpAttr.m_22111_(HP_MOD_ID) != null) {
                maxHpAttr.m_22120_(HP_MOD_ID);
            }
            float newMax = living.m_21233_();
            if (living instanceof WitherBoss wither && wither.m_31502_() > 0) {
                living.m_21153_(Math.max(1.0f, newMax / 3.0f));
            } else {
                living.m_21153_(newMax);
            }
        }

        if (atkAttr != null) {
            if (finalDmgMult > 1.001) {
                replacePermanentModifier(atkAttr, DMG_MOD_ID, "dmzscaling_dmg", finalDmgMult - 1.0, AttributeModifier.Operation.MULTIPLY_BASE);
            } else if (atkAttr.m_22111_(DMG_MOD_ID) != null) {
                atkAttr.m_22120_(DMG_MOD_ID);
            }
        }

        if (scaling.bonusArmor() > 0.01) {
            AttributeInstance armorAttr = living.m_21051_(Attributes.f_22284_);
            if (armorAttr != null) {
                replacePermanentModifier(armorAttr, ARMOR_MOD_ID, "dmzscaling_armor", scaling.bonusArmor(), AttributeModifier.Operation.ADDITION);
            }
        }
        if (scaling.bonusToughness() > 0.01) {
            AttributeInstance toughAttr = living.m_21051_(Attributes.f_22285_);
            if (toughAttr != null) {
                replacePermanentModifier(toughAttr, TOUGH_MOD_ID, "dmzscaling_toughness", scaling.bonusToughness(), AttributeModifier.Operation.ADDITION);
            }
        }
        if (tier != DmzScalingHelpers.ScalingTier.VANILLA_MOB && DmzScalingConfig.isBossCombatOverhaulEnabled()) {
            double kbRes = (tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS)
                    ? DmzScalingConfig.getBossKnockbackResistance()
                    : DmzScalingConfig.getMinibossKnockbackResistance();
            AttributeInstance kbAttr = living.m_21051_(Attributes.f_22278_);
            if (kbAttr != null && kbRes > 0.01) {
                replacePermanentModifier(kbAttr, KB_MOD_ID, "dmzscaling_kb_res", kbRes, AttributeModifier.Operation.ADDITION);
            }
        }

        CompoundTag pdata = living.getPersistentData();
        DmzScalingHelpers.DifficultyScale diff = party.aggregatedPower().safeDifficulty();
        pdata.m_128379_(TAG_SCALED, true);
        pdata.m_128379_(TAG_NEEDS_RESCALE, !party.foundLoadedPlayer());
        pdata.m_128359_(TAG_TIER, tier.name());
        pdata.m_128359_(TAG_EFFECTIVE_MODE, result.effectiveMode());
        pdata.m_128359_(TAG_SAGA_BAND, band.displayName());
        pdata.m_128347_(TAG_HP_MULT, scaling.hpMultiplier());
        pdata.m_128347_(TAG_DMG_MULT, finalDmgMult);
        pdata.m_128347_(TAG_LOCKED_FORM_FACTOR, result.lockedFormFactor());
        pdata.m_128405_(TAG_SAMPLE_LVL, party.aggregatedPower().dmzLevel());
        pdata.m_128405_(TAG_PARTY_SIZE, Math.max(1, party.effectivePartyCount()));
        pdata.m_128359_(TAG_DIFFICULTY_LABEL, (DmzScalingConfig.isEnableDifficultyScaling() && diff.chosen()) ? diff.label() : "");

        // Refresh DMZ / DMZ: OVERHAUL Battle Power cache immediately so F4 Ki Sense sees scaled stats
        DmzStatsBridge.refreshEntityBattlePower(living);

        if (forceAnnounce && party.foundLoadedPlayer()) {
            maybeAnnounceBoss(level, living, pdata, true);
        }
        return party.foundLoadedPlayer();
    }

    private static void stripScalingFromCorpseOrPet(LivingEntity living) {
        if (living == null) return;
        UUID id = living.m_20148_();
        TRACKED_BOSSES.remove(id);
        FlightSealManager.unregisterDomainBoss(id);
        BossCombatManager.remove(id);
        CompoundTag pdata = living.getPersistentData();
        if (pdata.m_128471_(TAG_SCALED)) {
            removeModifierIfPresent(living.m_21051_(Attributes.f_22276_), HP_MOD_ID);
            removeModifierIfPresent(living.m_21051_(Attributes.f_22281_), DMG_MOD_ID);
            removeModifierIfPresent(living.m_21051_(Attributes.f_22284_), ARMOR_MOD_ID);
            removeModifierIfPresent(living.m_21051_(Attributes.f_22285_), TOUGH_MOD_ID);
            removeModifierIfPresent(living.m_21051_(Attributes.f_22278_), KB_MOD_ID);
            pdata.m_128473_(TAG_SCALED);
            pdata.m_128473_(TAG_NEEDS_RESCALE);
        }
    }

    private static void removeModifierIfPresent(AttributeInstance inst, UUID modId) {
        if (inst != null && inst.m_22111_(modId) != null) {
            inst.m_22120_(modId);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (TRACKED_BOSSES.isEmpty()) {
            return;
        }
        LivingEntity living = event.getEntity();
        if (living.m_9236_().m_5776_() || !TRACKED_BOSSES.contains(living.m_20148_())) {
            return;
        }
        if (!(living.m_9236_() instanceof ServerLevel level)) {
            return;
        }
        CompoundTag pdata = living.getPersistentData();
        if (EntityClassifier.isTamedOwnedOrCompanion(living) || EntityClassifier.isDeadOrSkeletalCorpse(living)) {
            stripScalingFromCorpseOrPet(living);
            pdata.m_128379_(TAG_NEEDS_RESCALE, false);
            pdata.m_128379_(TAG_COMBAT_LOCKED, true);
            return;
        }

        // 1. Wither post-charge full heal
        if (living instanceof WitherBoss wither && pdata.m_128471_(TAG_SCALED) && !pdata.m_128471_(TAG_WITHER_TOPPED)) {
            if (wither.m_31502_() <= 1) {
                wither.m_21153_(wither.m_21233_());
                pdata.m_128379_(TAG_WITHER_TOPPED, true);
            }
        }

        // 2. Ender Dragon End Crystal scaled healing
        if (living instanceof EnderDragon dragon
                && DmzScalingConfig.isScaleEnderDragonCrystalHealing()
                && dragon.f_31086_ != null
                && !dragon.f_31086_.m_213877_()
                && dragon.f_19797_ % 10 == 0
                && dragon.m_21223_() > 0.0f
                && dragon.m_21223_() < dragon.m_21233_()) {
            double hpMult = pdata.m_128459_(TAG_HP_MULT);
            float bonusHeal = DmzScalingHelpers.computeBonusCrystalHealPer10Ticks(
                    hpMult, dragon.m_21233_(),
                    DmzScalingConfig.getCrystalHealScaleFactor(),
                    DmzScalingConfig.getMaxCrystalHealPercentPerSecond()
            );
            if (bonusHeal > 0.01f) {
                dragon.m_21153_(Math.min(dragon.m_21233_(), dragon.m_21223_() + bonusHeal));
            }
        }

        ResourceLocation key = EntityType.m_20613_(living.m_6095_());
        String idStr = (key != null) ? key.toString() : "";

        // 3. Keep Domain Flight Seal coordinates up to date (every 10 ticks)
        if (living.f_19797_ % 10 == 0 && !idStr.isEmpty()) {
            FlightSealManager.registerOrUpdateDomainBoss(living, idStr);
        }

        // 4. Vanilla Boss & Mini-Boss Combat Overhaul tick
        if (pdata.m_128471_(TAG_SCALED)) {
            BossCombatManager.tickBoss(level, living, idStr);
        }

        // 5. Lazy combat rescale check before combat-lock
        if (living.f_19797_ % 20 == 0
                && DmzScalingConfig.isEnableLazyCombatRescale()
                && !pdata.m_128471_(TAG_COMBAT_LOCKED)) {
            boolean atFullHp = !(living instanceof WitherBoss w && w.m_31502_() > 0)
                    && (living.m_21223_() >= living.m_21233_() * 0.99f);
            if ((pdata.m_128471_(TAG_NEEDS_RESCALE) || atFullHp) && !idStr.isEmpty()) {
                DmzScalingHelpers.ScalingTier tier = EntityClassifier.classifyLiving(living, idStr);
                if ((tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS || tier == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS)
                        && hasLoadedPlayerWithin(level, living, 64.0)) {
                    if (applyOrRefreshScaling(level, living, tier, false)) {
                        pdata.m_128379_(TAG_COMBAT_LOCKED, true);
                        maybeAnnounceBoss(level, living, pdata, false);
                    }
                }
            }
        }

        // 6. Throttled Boss Contribution & Void Barrier HUD broadcast (every 5 ticks to active contributors)
        if (living.f_19797_ % 5 == 0 && pdata.m_128471_(TAG_SCALED)) {
            broadcastBossContributionHud(level, living);
        }
    }

    private static void broadcastBossContributionHud(ServerLevel level, LivingEntity boss) {
        UUID bossUuid = boss.m_20148_();
        if (DamageContributionTracker.global().getContributorCount(bossUuid) == 0) {
            return;
        }
        List<DamageContributionTracker.PlayerContribution> list = DamageContributionTracker.global().evaluateContributions(
                bossUuid,
                boss.m_21233_(),
                DmzScalingConfig.getMinFirstKillDamageShare(),
                DmzScalingConfig.getMinHardBossHpFraction()
        );
        if (list.isEmpty()) {
            return;
        }
        Optional<BossCombatState> stateOpt = BossCombatManager.getState(bossUuid);
        double barrierHp = stateOpt.map(BossCombatState::getBarrierHp).orElse(0.0);
        double barrierMax = stateOpt.map(BossCombatState::getBarrierMaxHp).orElse(0.0);
        int barrierSecs = stateOpt.map(s -> (int) Math.ceil(s.getBarrierTicksRemaining() / 20.0)).orElse(0);
        String bossName = boss.m_5446_().getString();
        MinecraftServer server = level.m_7654_();
        if (server == null) return;

        double maxDistSq = 128.0 * 128.0;
        for (DamageContributionTracker.PlayerContribution c : list) {
            ServerPlayer sp = server.m_6846_().m_11259_(c.playerId());
            if (sp != null && sp.m_9236_() == level && sp.m_20280_(boss) <= maxDistSq) {
                DmzScalingNetwork.sendBossContribution(sp, new BossContributionS2C(
                        bossUuid,
                        bossName,
                        boss.m_21223_(),
                        boss.m_21233_(),
                        c.damageDealt(),
                        c.percentOfEffectivePool(),
                        c.requiredPercent(),
                        c.qualified(),
                        c.rank(),
                        c.totalContributors(),
                        barrierHp,
                        barrierMax,
                        barrierSecs
                ));
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        LivingEntity living = event.getEntity();
        if (!(living instanceof WitherBoss wither) || living.m_9236_().m_5776_()) {
            return;
        }
        if (!DmzScalingConfig.isScaleWitherPassiveRegen() || wither.m_31502_() > 0 || event.getAmount() > 1.05f) {
            return;
        }
        CompoundTag pdata = wither.getPersistentData();
        if (!pdata.m_128471_(TAG_SCALED)) {
            return;
        }
        double hpMult = pdata.m_128459_(TAG_HP_MULT);
        float scaledHeal = DmzScalingHelpers.computeScaledWitherPassiveHeal(
                event.getAmount(), hpMult, wither.m_21233_(),
                DmzScalingConfig.getWitherRegenScaleFactor(),
                DmzScalingConfig.getMaxWitherRegenPercentPerSecond()
        );
        if (scaledHeal > event.getAmount()) {
            event.setAmount(scaledHeal);
        }
    }

    /**
     * STAGE 1 (LivingHurtEvent @ HIGHEST):
     * - Player -> Tracked Boss: lock & announce, mid-fight co-op join HP adjustment, mid-fight form dampener,
     *   Ender Dragon Void Barrier & phase clamping, Cataclysm pre-damage capture.
     * - Scaled Entity -> Victim: pre-DEF outgoing damage scaling.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingHurtPreDefense(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.m_9236_().m_5776_() || !(victim.m_9236_() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = event.getSource();
        if (source == null) {
            return;
        }
        Entity attacker = source.m_7639_();

        // Any damage hitting a tracked Boss/Mini-Boss (players, projectiles, summons, TNT, End Crystals, companions)
        LivingEntity parentBoss = BossCombatManager.resolveParentBoss((Entity) victim);
        if (parentBoss != null && TRACKED_BOSSES.contains(parentBoss.m_20148_())) {
            boolean isTamedOrCompanion = EntityClassifier.isTamedOwnedOrCompanion(parentBoss);
            if (isTamedOrCompanion) {
                TRACKED_BOSSES.remove(parentBoss.m_20148_());
            } else {
                UUID contributorId = DamageContributionTracker.resolveAttributablePlayer(
                        source, DmzScalingConfig.isCompanionDamageCountsForFirstKill());
                float incoming = event.getAmount();

                if (contributorId != null) {
                    lockAndAnnounceOnFirstCombat(level, parentBoss);
                    handleMidFightCoopJoin(level, parentBoss, contributorId);
                    // Apply mid-fight excess transformation dampener (prevents boss Max HP from jumping!)
                    if (attacker instanceof ServerPlayer sp) {
                        incoming = applyMidFightFormDampener(parentBoss, sp, incoming);
                    }
                }

                // Route Ender Dragon Void Barrier / Phase clamping & Wither anti-kite tracking for ALL non-admin hits
                // (including TNT, End Crystals, beds, lightning, and Noea companions when excluded from First-Kill credit)
                boolean isAdminOrVoidKill = isAdminOrVoidKillDamage(source, incoming);
                if (!isAdminOrVoidKill && shouldRouteBossCombatHurt(true, false, contributorId != null)) {
                    incoming = BossCombatManager.onTrackedBossHurt(
                            level, parentBoss, source, incoming, DamageContributionTracker.global());
                }

                if (contributorId != null) {
                    parentBoss.getPersistentData().m_128350_(TAG_LAST_PLAYER_HIT_PRE, incoming);
                }
                if (incoming <= 0.0f) {
                    event.setAmount(0.0f);
                    event.setCanceled(true);
                    return;
                }
                if (incoming != event.getAmount()) {
                    event.setAmount(incoming);
                }
            }
        }

        victim.getPersistentData().m_128473_(TAG_LAST_RAW_DMG);

        if (!(attacker instanceof LivingEntity livingAttacker)) {
            return;
        }
        if (EntityClassifier.isTamedOwnedOrCompanion(livingAttacker)) {
            TRACKED_BOSSES.remove(livingAttacker.m_20148_());
            return;
        }
        if (TRACKED_BOSSES.contains(livingAttacker.m_20148_())) {
            lockAndAnnounceOnFirstCombat(level, livingAttacker);
        }

        CompoundTag pdata = livingAttacker.getPersistentData();
        if (!pdata.m_128471_(TAG_SCALED)) {
            return;
        }
        double dmgMult = pdata.m_128459_(TAG_DMG_MULT);
        if (dmgMult <= 1.001) {
            return;
        }

        Entity direct = source.m_7640_();
        boolean isBossWithHardcodedDamage = (livingAttacker instanceof EnderDragon || livingAttacker instanceof WitherBoss);
        boolean isDirectMelee = (direct == livingAttacker) && !isBossWithHardcodedDamage && isMeleeDamageType(source);
        boolean alreadyScaled = isDirectMelee && livingAttacker.m_21051_(Attributes.f_22281_) != null;

        float rawAmount = event.getAmount();
        float unscaledFloor = alreadyScaled ? (float) (rawAmount / Math.max(1.0, dmgMult)) : rawAmount;
        victim.getPersistentData().m_128350_(TAG_LAST_RAW_DMG, unscaledFloor);

        float scaledPreDef = DmzScalingHelpers.computePreDefenseScaledDamage(rawAmount, dmgMult, alreadyScaled);
        // Dragon Breath / magic / AreaEffectCloud hits bypass DMZ CombatEvent.isExcludedSource,
        // so pass them through the victim's real DMZ Defense curve here so high-DEF endgame players
        // are properly protected instead of taking unmitigated multi-thousand magic damage!
        if (victim instanceof ServerPlayer victimPlayer
                && (DmzScalingHelpers.isContinuousDotDamage(source, direct) || isDmzDefenseExcludedSource(source))) {
            scaledPreDef = DmzStatsBridge.applyDmzDefenseToExcludedSource(victimPlayer, scaledPreDef);
        }
        if (scaledPreDef != rawAmount) {
            event.setAmount(scaledPreDef);
        }
    }

    private static float applyMidFightFormDampener(LivingEntity boss, ServerPlayer attacker, float incoming) {
        CompoundTag pdata = boss.getPersistentData();
        String effMode = pdata.m_128461_(TAG_EFFECTIVE_MODE);
        double lockedFactor = Math.max(1.0, pdata.m_128459_(TAG_LOCKED_FORM_FACTOR));
        double curFormMult = DmzStatsBridge.readActiveFormMultiplier(attacker);
        double curFactor = 1.0;
        if ("SAGA_FIXED".equals(effMode)) {
            if (DmzScalingConfig.isFixedBossFormBalanceEnabled()) {
                curFactor = TransformationBalance.computeFixedModeFormFactor(
                        curFormMult,
                        DmzScalingConfig.getFixedBossFormThreshold(),
                        DmzScalingConfig.getTransformationBalanceExponent(),
                        DmzScalingConfig.getFixedBossFormWeight(),
                        DmzScalingConfig.getMaxTransformationScaleFactor()
                );
            }
        } else if (DmzScalingConfig.isTransformationBalanceEnabled()) {
            curFactor = TransformationBalance.computeSublinearFormFactor(
                    curFormMult,
                    DmzScalingConfig.getTransformationBalanceExponent(),
                    DmzScalingConfig.getTransformationBalanceWeight(),
                    DmzScalingConfig.getMaxTransformationScaleFactor()
            );
        }
        float damp = TransformationBalance.computeMidFightExcessDampener(lockedFactor, curFactor);
        return (damp < 0.999f) ? incoming * damp : incoming;
    }

    private static void handleMidFightCoopJoin(ServerLevel level, LivingEntity boss, UUID contributorId) {
        if (!DmzScalingConfig.isDynamicCoopJoinScaling() || DmzScalingConfig.getPartyBonusHpPerExtraPlayer() <= 0.0) {
            return;
        }
        CompoundTag pdata = boss.getPersistentData();
        if (!pdata.m_128471_(TAG_SCALED)) {
            return;
        }
        int recordedParty = Math.max(1, pdata.m_128451_(TAG_PARTY_SIZE));
        int currentContributors = DamageContributionTracker.global().getContributorCount(boss.m_20148_());
        boolean alreadyKnown = DamageContributionTracker.global().getContributorUuids(boss.m_20148_()).contains(contributorId);
        int newPartyCount = alreadyKnown ? currentContributors : (currentContributors + 1);
        if (newPartyCount <= recordedParty) {
            return;
        }
        double bonusPer = DmzScalingConfig.getPartyBonusHpPerExtraPlayer();
        double maxBonus = Math.max(1.0, DmzScalingConfig.getMaxPartyHpBonusMultiplier());
        double oldFactor = DmzScalingHelpers.clamp(1.0 + (recordedParty - 1) * bonusPer, 1.0, maxBonus);
        double newFactor = DmzScalingHelpers.clamp(1.0 + (newPartyCount - 1) * bonusPer, 1.0, maxBonus);
        if (newFactor <= oldFactor + 1.0e-4) {
            pdata.m_128405_(TAG_PARTY_SIZE, newPartyCount);
            return;
        }
        AttributeInstance maxHpAttr = boss.m_21051_(Attributes.f_22276_);
        if (maxHpAttr == null) return;

        float oldMax = boss.m_21233_();
        float oldCur = boss.m_21223_();
        double oldHpMult = Math.max(1.0, pdata.m_128459_(TAG_HP_MULT));
        double vanillaHp = Math.max(1.0, maxHpAttr.m_22115_());
        double newHpMult = Math.min(DmzScalingHelpers.SAFE_MAX_ENTITY_HP / vanillaHp, oldHpMult * (newFactor / oldFactor));

        replacePermanentModifier(maxHpAttr, HP_MOD_ID, "dmzscaling_hp", newHpMult - 1.0, AttributeModifier.Operation.MULTIPLY_BASE);
        float newMax = boss.m_21233_();
        boss.m_21153_(ScalingEngine.computeMidFightCoopJoinNewHealth(oldCur, oldMax, newMax));
        pdata.m_128347_(TAG_HP_MULT, newHpMult);
        pdata.m_128405_(TAG_PARTY_SIZE, newPartyCount);
    }

    /**
     * STAGE 2 (LivingDamageEvent @ HIGH): Enforces per-player Post-DEF soft cap with
     * under-leveled Saga danger bypass on SAGA_FIXED bosses.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingDamagePostDefense(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim instanceof Player) || victim.m_9236_().m_5776_()) {
            return;
        }
        DamageSource source = event.getSource();
        if (source == null) {
            return;
        }
        Entity attacker = source.m_7639_();
        if (!(attacker instanceof LivingEntity livingAttacker) || EntityClassifier.isTamedOwnedOrCompanion(livingAttacker)) {
            return;
        }
        CompoundTag pdata = livingAttacker.getPersistentData();
        if (!pdata.m_128471_(TAG_SCALED)) {
            return;
        }

        String tierName = pdata.m_128461_(TAG_TIER);
        boolean isDot = DmzScalingHelpers.isContinuousDotDamage(source, source.m_7640_());
        double maxHitPct = 0.0;
        if (DmzScalingHelpers.ScalingTier.VANILLA_BOSS.name().equals(tierName)) {
            maxHitPct = isDot ? DmzScalingConfig.getBossMaxDotHitPct() : DmzScalingConfig.getBossMaxHitPct();
        } else if (DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS.name().equals(tierName)) {
            maxHitPct = isDot ? DmzScalingConfig.getMinibossMaxDotHitPct() : DmzScalingConfig.getMinibossMaxHitPct();
        }
        if (maxHitPct <= 0.0) {
            return;
        }

        float rawFloor = victim.getPersistentData().m_128457_(TAG_LAST_RAW_DMG);
        victim.getPersistentData().m_128473_(TAG_LAST_RAW_DMG);
        double dmgMult = Math.max(1.0, pdata.m_128459_(TAG_DMG_MULT));
        float fallbackFloor = (float) (event.getAmount() / dmgMult);
        boolean isSagaFixed = "SAGA_FIXED".equals(pdata.m_128461_(TAG_EFFECTIVE_MODE));
        boolean bypassesDmzDef = isDmzDefenseExcludedSource(source);
        boolean allowUnderleveledBypass = shouldAllowUnderleveledBypass(isSagaFixed, isDot, bypassesDmzDef);

        float capped = DefCalibrationMath.applyStage2SoftCap(
                event.getAmount(),
                rawFloor > 0.0f ? rawFloor : fallbackFloor,
                victim.m_21233_(),
                maxHitPct,
                allowUnderleveledBypass,
                DmzScalingConfig.getUnderleveledSoftCapBypassRatio()
        );
        if (capped != event.getAmount()) {
            event.setAmount(capped);
        }
    }

    /**
     * Records actual overkill-clamped player damage contribution on tracked Bosses/Mini-Bosses
     * and runs the active Cataclysm damage_cap guard.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTrackedBossDamagedFinal(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0f) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.m_9236_().m_5776_() || !(victim.m_9236_() instanceof ServerLevel level)) {
            return;
        }
        LivingEntity parentBoss = BossCombatManager.resolveParentBoss((Entity) victim);
        if (parentBoss == null || !TRACKED_BOSSES.contains(parentBoss.m_20148_())) {
            return;
        }
        UUID contributorId = DamageContributionTracker.resolveAttributablePlayer(
                event.getSource(), DmzScalingConfig.isCompanionDamageCountsForFirstKill());
        if (contributorId == null) {
            return;
        }

        // Overkill-clamped contribution recording
        DamageContributionTracker.global().recordDamage(
                parentBoss.m_20148_(),
                contributorId,
                event.getAmount(),
                parentBoss.m_21223_()
        );

        // Cataclysm active damage_cap guard
        ResourceLocation key = EntityType.m_20613_(parentBoss.m_6095_());
        String idStr = (key != null) ? key.toString() : "";
        float preDmg = parentBoss.getPersistentData().m_128457_(TAG_LAST_PLAYER_HIT_PRE);
        parentBoss.getPersistentData().m_128473_(TAG_LAST_PLAYER_HIT_PRE);
        if (isSevereCataclysmDamageClamp(idStr, preDmg, event.getAmount())) {
            int hits = CATACLYSM_CLAMP_HITS.merge(parentBoss.m_20148_(), 1, Integer::sum);
            if (hits >= 3 && WARNED_CATACLYSM_CAP.compareAndSet(false, true)) {
                DmzScalingMod.LOGGER.warn(
                        "[DMZ Scaling] Cataclysm boss '{}' appears severely damage-capped ({} -> {} dmg). Raise/disable damage_cap & dps_cap in config/cataclysm-common.toml!",
                        idStr, Math.round(preDmg), Math.round(event.getAmount())
                );
                MinecraftServer server = level.m_7654_();
                ServerPlayer sp = (server != null) ? server.m_6846_().m_11259_(contributorId) : null;
                if (sp != null) {
                    sp.m_213846_(Component.m_237113_(
                            "§6[DMZ Scaling] §eCataclysm boss damage appears capped in §fconfig/cataclysm-common.toml §e(damage_cap / dps_cap). Raise or disable it for scaled DMZ HP!"
                    ));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.m_9236_().m_5776_() || !(dead.m_9236_() instanceof ServerLevel level)) {
            return;
        }
        UUID uuid = dead.m_20148_();
        CompoundTag pdata = dead.getPersistentData();

        // Modest TP reward for scaled Apotheosis invaders
        if (pdata.m_128471_(APOTH_BOSS_TAG) && pdata.m_128471_(ApotheosisInvaderScaler.TAG_APOTH_SCALED)) {
            if (event.getSource() != null && event.getSource().m_7639_() instanceof ServerPlayer killer) {
                TpRewardManager.grantFlatModestTp(killer, dead.m_21233_());
            }
            return;
        }

        if (!TRACKED_BOSSES.remove(uuid)) {
            return;
        }
        CATACLYSM_CLAMP_HITS.remove(uuid);
        FlightSealManager.unregisterDomainBoss(uuid);
        BossCombatManager.remove(uuid);

        if (!pdata.m_128471_(TAG_SCALED)) {
            DamageContributionTracker.global().clearBoss(uuid);
            return;
        }

        ResourceLocation key = EntityType.m_20613_(dead.m_6095_());
        String idStr = (key != null) ? key.toString() : "";
        DmzScalingHelpers.ScalingTier tier = parseTierSafe(pdata.m_128461_(TAG_TIER));
        List<TpRewardManager.KillRewardOutcome> outcomes =
                TpRewardManager.handleScaledBossDeath(level, dead, idStr, tier, dead.m_21233_());

        MinecraftServer server = level.m_7654_();
        if (server == null) {
            return;
        }
        String bossName = dead.m_5446_().getString();
        boolean isSealBoss = FlightSealManager.ENDER_DRAGON_ID.equalsIgnoreCase(idStr) || FlightSealManager.isDomainSealBoss(idStr);

        for (TpRewardManager.KillRewardOutcome out : outcomes) {
            ServerPlayer sp = server.m_6846_().m_11259_(out.playerId());
            if (sp == null) continue;

            if (!out.qualified()) {
                int dealtPct = (int) Math.round(out.damagePercent() * 100.0);
                int reqPct = (int) Math.round(out.requiredPercent() * 100.0);
                DmzScalingNetwork.sendBossNotify(sp, new BossNotifyS2C(
                        BossNotifyS2C.NotifyType.INSUFFICIENT_CONTRIBUTION,
                        bossName,
                        "Contribution too low (" + dealtPct + "% / " + reqPct + "%)",
                        "No First-Kill unlock or TP granted",
                        ""
                ));
                continue;
            }

            if (out.newlyUnlockedFirstKill() && isSealBoss) {
                FlightSealManager.SealEvaluation updated = FlightSealManager.evaluateForPlayer(sp);
                FlightSealManager.setLastEvaluation(sp.m_20148_(), updated);
                DmzScalingNetwork.sendFlightSealState(sp,
                        new FlightSealStateS2C(updated.type(), updated.bossDisplayName(), updated.dimensionId()));
                String sub = FlightSealManager.ENDER_DRAGON_ID.equalsIgnoreCase(idStr)
                        ? "The End — Ki Flight Unlocked!"
                        : (bossName + " Domain — Ki Flight Unlocked!");
                DmzScalingNetwork.sendBossNotify(sp, new BossNotifyS2C(
                        BossNotifyS2C.NotifyType.SEAL_BROKEN,
                        "Flight Seal Broken",
                        sub,
                        "",
                        ""
                ));
            }

            if (out.tpGranted() > 0) {
                String tpStr = "+" + DmzScalingHelpers.formatCompact(out.tpGranted()) + " TP";
                String sub = out.newlyUnlockedFirstKill() ? (bossName + " • First Clear!") : bossName;
                DmzScalingNetwork.sendBossNotify(sp, new BossNotifyS2C(
                        BossNotifyS2C.NotifyType.TP_REWARD,
                        tpStr,
                        sub,
                        "",
                        ""
                ));
            }
        }
    }

    private static void lockAndAnnounceOnFirstCombat(ServerLevel level, LivingEntity boss) {
        CompoundTag pdata = boss.getPersistentData();
        if (pdata.m_128471_(TAG_COMBAT_LOCKED)) {
            return;
        }
        if (DmzScalingConfig.isEnableLazyCombatRescale() && pdata.m_128471_(TAG_NEEDS_RESCALE)) {
            ResourceLocation key = EntityType.m_20613_(boss.m_6095_());
            if (key != null) {
                DmzScalingHelpers.ScalingTier tier = EntityClassifier.classifyLiving(boss, key.toString());
                if (tier != DmzScalingHelpers.ScalingTier.NONE) {
                    applyOrRefreshScaling(level, boss, tier, false);
                }
            }
        }
        pdata.m_128379_(TAG_COMBAT_LOCKED, true);
        maybeAnnounceBoss(level, boss, pdata, false);
    }

    private static void maybeAnnounceBoss(ServerLevel level, LivingEntity boss, CompoundTag pdata, boolean force) {
        if (!DmzScalingConfig.isAnnounceScaledBosses()) {
            return;
        }
        if (!force && pdata.m_128471_(TAG_ANNOUNCED)) {
            return;
        }
        pdata.m_128379_(TAG_ANNOUNCED, true);

        String bossName = boss.m_5446_().getString();
        String hpFormatted = DmzScalingHelpers.formatCompact(boss.m_21233_()) + " HP";
        String bandLabel = pdata.m_128461_(TAG_SAGA_BAND);
        String mode = pdata.m_128461_(TAG_EFFECTIVE_MODE);
        String modeTag = "DYNAMIC_REMATCH".equals(mode) ? "Rematch" : (bandLabel.isEmpty() ? "Boss" : bandLabel);
        String diffLabel = pdata.m_128461_(TAG_DIFFICULTY_LABEL);
        String extra = (diffLabel != null && !diffLabel.isBlank() && !"Normal".equalsIgnoreCase(diffLabel)) ? diffLabel : "";

        BossNotifyS2C packet = new BossNotifyS2C(
                BossNotifyS2C.NotifyType.BOSS_ENCOUNTER,
                bossName,
                hpFormatted + " • " + modeTag,
                "",
                extra
        );
        double rangeSq = 96.0 * 96.0;
        for (ServerPlayer sp : level.m_6907_()) {
            if (sp.m_6084_() && sp.m_20280_(boss) <= rangeSq) {
                DmzScalingNetwork.sendBossNotify(sp, packet);
            }
        }
    }

    /**
     * Pure helper: Stage 2 under-leveled danger bypass MUST NEVER fire for continuous DoT clouds
     * (Dragon Breath / AreaEffectCloud) or magic damage that bypasses DMZ Defense.
     */
    public static boolean shouldAllowUnderleveledBypass(boolean isSagaFixed, boolean isDot, boolean bypassesDmzDef) {
        return isSagaFixed && !isDot && !bypassesDmzDef;
    }

    private static boolean isDmzDefenseExcludedSource(DamageSource source) {
        if (source == null) return false;
        return isDmzDefenseExcludedMsgId(source.m_19385_());
    }

    /**
     * Pure helper identifying magic, breath, frost, fire, laser, and elemental DoT damage types
     * (Vanilla, Twilight Forest, Ice and Fire, Cataclysm, Alex's Caves) that may bypass DMZ's
     * CombatEvent.isExcludedSource or armor, ensuring they still pass through DMZ Defense & Stage 2 soft cap.
     */
    public static boolean isDmzDefenseExcludedMsgId(String msgId) {
        if (msgId == null || msgId.isEmpty()) return false;
        String lower = msgId.toLowerCase(Locale.ROOT);
        return lower.contains("magic")
                || lower.contains("breath")
                || lower.contains("wither")
                || lower.contains("fire")
                || lower.contains("burn")
                || lower.contains("freeze")
                || lower.contains("frost")
                || lower.contains("dragon_ice")
                || lower.contains("dragon_lightning")
                || lower.contains("acid")
                || lower.contains("tear")
                || lower.contains("bolt")
                || lower.contains("sonic")
                || lower.contains("laser")
                || lower.contains("radiation");
    }

    /**
     * Pure helper verifying whether an incoming hit on an entity should route through
     * BossCombatManager (Void Barrier / Phase Clamping / anti-kite). Non-player damage
     * (TNT, End Crystals, beds, companions) MUST still route through combat mechanics.
     */
    public static boolean shouldRouteBossCombatHurt(boolean isTrackedBoss, boolean isTamedOrCompanion, boolean hasContributor) {
        return isTrackedBoss && !isTamedOrCompanion;
    }

    private static boolean isAdminOrVoidKillDamage(DamageSource source, float incoming) {
        if (incoming >= 1.0e8f) {
            return true;
        }
        String msgId = (source != null) ? source.m_19385_() : null;
        return "genericKill".equals(msgId) || "outOfWorld".equals(msgId);
    }

    private static boolean isMeleeDamageType(DamageSource source) {
        String msgId = source.m_19385_();
        return "mob".equals(msgId) || "sting".equals(msgId);
    }

    private static boolean hasLoadedPlayerWithin(ServerLevel level, LivingEntity entity, double range) {
        double maxSq = range * range;
        for (ServerPlayer sp : level.m_6907_()) {
            if (sp.m_6084_() && !sp.m_5833_() && sp.m_20280_(entity) <= maxSq) {
                if (DmzStatsBridge.readLoadedPlayerDiagnostics(sp) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private static DmzScalingHelpers.ScalingTier parseTierSafe(String name) {
        try {
            return DmzScalingHelpers.ScalingTier.valueOf(name);
        } catch (Exception ignored) {
            return DmzScalingHelpers.ScalingTier.VANILLA_BOSS;
        }
    }

    private static void replacePermanentModifier(
            AttributeInstance inst,
            UUID uuid,
            String name,
            double amount,
            AttributeModifier.Operation op
    ) {
        if (inst.m_22111_(uuid) != null) {
            inst.m_22120_(uuid);
        }
        inst.m_22125_(new AttributeModifier(uuid, name, amount, op));
    }
}
