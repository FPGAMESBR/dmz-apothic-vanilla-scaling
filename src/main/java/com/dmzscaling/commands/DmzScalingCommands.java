package com.dmzscaling.commands;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.VanillaScalingEvents;
import com.dmzscaling.client.DmzHudAdapter;
import com.dmzscaling.combat.BossCombatManager;
import com.dmzscaling.combat.BossCombatState;
import com.dmzscaling.compat.DmzStatsBridge;
import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.config.PresetManager;
import com.dmzscaling.network.DmzScalingNetwork;
import com.dmzscaling.network.FlightSealStateS2C;
import com.dmzscaling.rewards.TpRewardManager;
import com.dmzscaling.scaling.EntityClassifier;
import com.dmzscaling.scaling.EntityProfile;
import com.dmzscaling.scaling.ProfileRegistry;
import com.dmzscaling.scaling.SagaBand;
import com.dmzscaling.scaling.SagaBenchmarkResolver;
import com.dmzscaling.scaling.SagaBenchmarks;
import com.dmzscaling.scaling.ScalingEngine;
import com.dmzscaling.seal.FirstKillProgressData;
import com.dmzscaling.seal.FlightSealManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registers the full v2.0 /dmzscaling command suite:
 * - /dmzscaling status
 * - /dmzscaling inspect
 * - /dmzscaling simulate <entityId> [dmzLevel]
 * - /dmzscaling preset <casual|balanced|hardcore|anime>   (OP 2)
 * - /dmzscaling seal status | grant <player> <boss|all> | reset <player> <boss|all>
 * - /dmzscaling hud <on|off|native|minimal>
 * - /dmzscaling bosses
 * - /dmzscaling rescale                                  (OP 2)
 * - /dmzscaling reload                                   (OP 2)
 */
public final class DmzScalingCommands {

    private DmzScalingCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.m_82127_("dmzscaling")
                        .executes(ctx -> executeStatus(ctx.getSource()))
                        .then(Commands.m_82127_("status")
                                .executes(ctx -> executeStatus(ctx.getSource())))
                        .then(Commands.m_82127_("inspect")
                                .executes(ctx -> executeInspect(ctx.getSource())))
                        .then(Commands.m_82127_("simulate")
                                .then(Commands.m_82129_("entityId", StringArgumentType.string())
                                        .executes(ctx -> executeSimulate(ctx.getSource(), StringArgumentType.getString(ctx, "entityId"), -1))
                                        .then(Commands.m_82129_("dmzLevel", IntegerArgumentType.integer(1, 100000))
                                                .executes(ctx -> executeSimulate(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "entityId"),
                                                        IntegerArgumentType.getInteger(ctx, "dmzLevel"))))))
                        .then(Commands.m_82127_("preset")
                                .requires(src -> src.m_6761_(2))
                                .then(Commands.m_82129_("name", StringArgumentType.word())
                                        .executes(ctx -> executePreset(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                        .then(Commands.m_82127_("seal")
                                .then(Commands.m_82127_("status")
                                        .executes(ctx -> executeSealStatus(ctx.getSource())))
                                .then(Commands.m_82127_("grant")
                                        .requires(src -> src.m_6761_(2))
                                        .then(Commands.m_82129_("player", EntityArgument.m_91466_())
                                                .then(Commands.m_82129_("bossId", StringArgumentType.string())
                                                        .executes(ctx -> executeSealGrant(ctx.getSource(),
                                                                EntityArgument.m_91474_(ctx, "player"),
                                                                StringArgumentType.getString(ctx, "bossId"))))))
                                .then(Commands.m_82127_("reset")
                                        .requires(src -> src.m_6761_(2))
                                        .then(Commands.m_82129_("player", EntityArgument.m_91466_())
                                                .then(Commands.m_82129_("bossId", StringArgumentType.string())
                                                        .executes(ctx -> executeSealReset(ctx.getSource(),
                                                                EntityArgument.m_91474_(ctx, "player"),
                                                                StringArgumentType.getString(ctx, "bossId")))))))
                        .then(Commands.m_82127_("hud")
                                .then(Commands.m_82129_("mode", StringArgumentType.word())
                                        .executes(ctx -> executeHud(ctx.getSource(), StringArgumentType.getString(ctx, "mode")))))
                        .then(Commands.m_82127_("bosses")
                                .executes(ctx -> executeBosses(ctx.getSource())))
                        .then(Commands.m_82127_("rescale")
                                .requires(src -> src.m_6761_(2))
                                .executes(ctx -> executeRescale(ctx.getSource())))
                        .then(Commands.m_82127_("reload")
                                .requires(src -> src.m_6761_(2))
                                .executes(ctx -> executeReload(ctx.getSource())))
        );
    }

    /**
     * Pure-Java dry-run preview formatter tested standalone without booting Minecraft.
     */
    public static String formatSimulationPreview(
            String entityId,
            double vanillaHp,
            double vanillaAtk,
            DmzScalingHelpers.PlayerBasePower power,
            SagaBenchmarks benchmarks,
            String dimId,
            boolean uncapped
    ) {
        String id = (entityId != null) ? entityId.trim().toLowerCase(Locale.ROOT) : "minecraft:ender_dragon";
        DmzScalingHelpers.ScalingTier tier = EntityClassifier.classify(id, true, false, false);
        if (tier == DmzScalingHelpers.ScalingTier.NONE) {
            tier = DmzScalingHelpers.ScalingTier.VANILLA_BOSS;
        }
        SagaBand band = ProfileRegistry.resolveDefaultBandFor(id, tier);
        EntityProfile prof = ProfileRegistry.getEntityProfile(id).orElse(EntityProfile.NONE);
        ScalingEngine.ScalingResult firstKillRes = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                id, tier, vanillaHp, vanillaAtk, band, benchmarks, prof, dimId, power, 1, true, 1.0, uncapped));
        double rawTp = TpRewardManager.computeBaseRawTp(tier, firstKillRes.targetHp(), DmzScalingConfig.getTpRewardScaleMultiplier());
        return String.format(
                Locale.ROOT,
                "§5[Simulate] §d%s §8(%s | %s | %s)\n"
                        + "§7- HP: §c%s §8(x%.1f) §8| §7DMG: §6x%.1f §8| §7Base Raw TP: §a+%s TP §8(1st Clear: +%s TP)",
                id, tier.name(), band.displayName(), firstKillRes.effectiveMode(),
                DmzScalingHelpers.formatCompact(firstKillRes.targetHp()),
                firstKillRes.scaling().hpMultiplier(),
                firstKillRes.scaling().damageMultiplier(),
                DmzScalingHelpers.formatCompact(rawTp),
                DmzScalingHelpers.formatCompact(rawTp * DmzScalingConfig.getFirstKillTpMultiplier())
        );
    }

    private static int executeStatus(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        DmzScalingHelpers.PlayerPowerDiagnostics diag = DmzStatsBridge.readPlayerDiagnostics(player);
        DmzScalingHelpers.PlayerBasePower power = diag.power();
        SagaBenchmarks bench = SagaBenchmarkResolver.current();
        double activeForm = (player != null) ? DmzStatsBridge.readActiveFormMultiplier(player) : 1.0;

        StringBuilder addonParts = new StringBuilder();
        if (diag.overhaulDetected()) addonParts.append("§aOVERHAUL");
        if (diag.sparkingDetected()) { if (addonParts.length() > 0) addonParts.append(" §8| "); addonParts.append("§bSparking"); }
        if (diag.ultraDetected()) { if (addonParts.length() > 0) addonParts.append(" §8| "); addonParts.append("§dUltra"); }
        if (DmzScalingHelpers.isDmzNoeaLoaded()) { if (addonParts.length() > 0) addonParts.append(" §8| "); addonParts.append("§3Noea"); }
        String addonsSummary = (addonParts.length() > 0) ? addonParts.toString() : "§7None (Pure DMZ)";

        DmzScalingHelpers.DifficultyBreakdown breakdown = diag.safeDifficultyBreakdown();
        DmzScalingHelpers.DifficultyScale diff = power.safeDifficulty();
        String effDiff = (!DmzScalingConfig.isEnableDifficultyScaling())
                ? "§8Disabled (1.00x)"
                : (!diff.chosen() ? "§7Not Selected (1.00x)" : String.format(Locale.ROOT, "§e%s §8[%s -> x%.2f HP | x%.2f DMG]",
                diff.label(), breakdown.dualMode(), diff.hpMultiplier(), diff.damageMultiplier()));

        int fkCount = (player != null && player.m_9236_() instanceof ServerLevel sl)
                ? FirstKillProgressData.get(sl).getDefeatedByPlayer(player.m_20148_()).size()
                : 0;

        ScalingEngine.ScalingResult mob = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:zombie", DmzScalingHelpers.ScalingTier.VANILLA_MOB, 20.0, 3.0,
                SagaBand.EARLY_SAGA, bench, EntityProfile.NONE, "minecraft:overworld", power, 1, true, activeForm, diag.uncappedOverhaulMode()));
        ScalingEngine.ScalingResult wither = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:wither", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 300.0, 8.0,
                SagaBand.PENULTIMATE_SAGA_START, bench, EntityProfile.NONE, "minecraft:overworld", power, 1, true, activeForm, diag.uncappedOverhaulMode()));
        ScalingEngine.ScalingResult warden = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:warden", DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS, 500.0, 30.0,
                SagaBand.PENULTIMATE_SAGA_MID, bench, EntityProfile.NONE, "minecraft:overworld", power, 1, true, activeForm, diag.uncappedOverhaulMode()));
        ScalingEngine.ScalingResult dragon = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:ender_dragon", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 200.0, 10.0,
                SagaBand.FINAL_SAGA_START, bench, EntityProfile.NONE, "minecraft:the_end", power, 1, true, activeForm, diag.uncappedOverhaulMode()));

        String out = String.format(
                Locale.ROOT,
                "§5=== [DMZ Apothic & Vanilla Scaling v2.0.0] ===\n"
                        + "§7Addons: %s §8| §7Mode: §b%s §8| §7Party: §b%s\n"
                        + "§7Live Sagas (%s): §e%s (%s HP) §8-> §d%s (%s HP, End %s)\n"
                        + "§7Difficulty: %s\n"
                        + "§7Player: §eLv.%d §8| §cBaseHP %.0f §8| §6Offense %.1f §8(Rel %d%%) | §dForm x%.2f §8| §aFirst-Kills: %d\n"
                        + "§7Flight Seal: %s §8| §7Combat Rework: %s §8| §7TP Rewards: %s\n"
                        + "§7- §aHostile Mob (20 HP): §f%s HP §8(x%.2f [HardCap %.1fx])\n"
                        + "§7- §bWither (Penultimate): §f%s HP §8(%s)\n"
                        + "§7- §bWarden (Late Saga): §f%s HP §8(%s)\n"
                        + "§7- §dEnder Dragon (Final Saga): §f%s HP §8(%s)",
                addonsSummary, DmzScalingConfig.getBossProgressionMode(), DmzScalingConfig.getPartyScalingMode(),
                bench.resolvedFromLiveRegistry() ? "§aQuestRegistry" : "§eFallback",
                bench.penultimateSagaId(), DmzScalingHelpers.formatCompact(bench.penultimateStartHp()),
                bench.finalSagaId(), DmzScalingHelpers.formatCompact(bench.finalStartHp()),
                DmzScalingHelpers.formatCompact(bench.finalEndHp()),
                effDiff,
                power.dmzLevel(), power.baseMaxHp(), power.baseOffense(), diag.powerReleasePercent(), activeForm, fkCount,
                DmzScalingConfig.isFlightSealEnabled() ? "§aON" : "§7OFF",
                DmzScalingConfig.isBossCombatOverhaulEnabled() ? "§aON" : "§7OFF",
                DmzScalingConfig.isTpRewardsEnabled() ? "§aON" : "§7OFF",
                DmzScalingHelpers.formatCompact(mob.targetHp()), mob.scaling().hpMultiplier(), DmzScalingConfig.getMobHardMaxHpMult(),
                DmzScalingHelpers.formatCompact(wither.targetHp()), wither.effectiveMode(),
                DmzScalingHelpers.formatCompact(warden.targetHp()), warden.effectiveMode(),
                DmzScalingHelpers.formatCompact(dragon.targetHp()), dragon.effectiveMode()
        );
        source.m_288197_(() -> Component.m_237113_(out), false);
        return 1;
    }

    private static int executeInspect(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        if (player == null || !(player.m_9236_() instanceof ServerLevel level)) {
            source.m_81352_(Component.m_237113_("§c[DMZ Scaling] /dmzscaling inspect must be run by a player."));
            return 0;
        }
        LivingEntity target = raycastLivingEntity(level, player, 32.0);
        if (target == null) {
            source.m_288197_(() -> Component.m_237113_("§7[DMZ Scaling] No living entity found within 32 blocks of crosshair."), false);
            return 0;
        }
        ResourceLocation key = EntityType.m_20613_(target.m_6095_());
        String idStr = (key != null) ? key.toString() : "unknown";
        CompoundTag pdata = target.getPersistentData();
        boolean scaled = pdata.m_128471_(VanillaScalingEvents.TAG_SCALED);
        boolean apothScaled = pdata.m_128471_("dmzscaling.apoth_scaled");
        Optional<BossCombatState> combatState = BossCombatManager.getState(target.m_20148_());
        int phase = combatState.map(BossCombatState::getPhase).orElse(1);
        double barrierHp = combatState.map(BossCombatState::getBarrierHp).orElse(0.0);

        String reason;
        if (scaled) {
            reason = "§aScaled (" + pdata.m_128461_(VanillaScalingEvents.TAG_EFFECTIVE_MODE) + ")";
        } else if (apothScaled) {
            reason = "§dApotheosis 2.0 Scaled";
        } else if (EntityClassifier.isTamedOwnedOrCompanion(target)) {
            reason = "§eSkipped (Tamed / Owned / Noea Companion)";
        } else if (DmzScalingConfig.isBlacklistedEntity(idStr)) {
            reason = "§7Skipped (Blacklisted)";
        } else {
            reason = "§7Unscaled (Tier=" + EntityClassifier.classifyLiving(target, idStr).name() + ")";
        }

        String msg = String.format(
                Locale.ROOT,
                "§5=== [Inspect: %s] ===\n"
                        + "§7Entity ID: §f%s §8| §7Status: %s\n"
                        + "§7HP: §c%s / %s §8(x%.2f HP | x%.2f DMG)\n"
                        + "§7Band: §e%s §8| §7Phase: §d%d §8| §7Barrier: §5%s §8| §7Combat-Locked: %s",
                target.m_5446_().getString(), idStr, reason,
                DmzScalingHelpers.formatCompact(target.m_21223_()), DmzScalingHelpers.formatCompact(target.m_21233_()),
                Math.max(1.0, pdata.m_128459_(VanillaScalingEvents.TAG_HP_MULT)),
                Math.max(1.0, pdata.m_128459_(VanillaScalingEvents.TAG_DMG_MULT)),
                pdata.m_128461_(VanillaScalingEvents.TAG_SAGA_BAND).isEmpty() ? "-" : pdata.m_128461_(VanillaScalingEvents.TAG_SAGA_BAND),
                phase, barrierHp > 0.0 ? DmzScalingHelpers.formatCompact(barrierHp) : "None",
                pdata.m_128471_(VanillaScalingEvents.TAG_COMBAT_LOCKED) ? "§aYES" : "§7NO"
        );
        source.m_288197_(() -> Component.m_237113_(msg), false);
        return 1;
    }

    private static LivingEntity raycastLivingEntity(ServerLevel level, ServerPlayer player, double maxDist) {
        Vec3 eye = player.m_146892_();
        Vec3 look = player.m_20252_(1.0f);
        Vec3 end = eye.m_82549_(look.m_82490_(maxDist));
        AABB searchBox = new AABB(eye, end).m_82400_(1.5);
        List<LivingEntity> candidates = level.m_45976_(LivingEntity.class, searchBox);
        LivingEntity best = null;
        double bestDistSq = maxDist * maxDist;
        for (LivingEntity e : candidates) {
            if (e == player || !e.m_6084_()) continue;
            Optional<Vec3> hit = e.m_20191_().m_82400_(0.35).m_82371_(eye, end);
            if (hit.isPresent()) {
                double dSq = eye.m_82557_(hit.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = e;
                }
            }
        }
        return best;
    }

    private static int executeSimulate(CommandSourceStack source, String entityId, int levelOverride) {
        ServerPlayer player = source.m_230896_();
        DmzScalingHelpers.PlayerPowerDiagnostics diag = DmzStatsBridge.readPlayerDiagnostics(player);
        DmzScalingHelpers.PlayerBasePower power = diag.power();
        if (levelOverride > 0) {
            power = new DmzScalingHelpers.PlayerBasePower(
                    levelOverride,
                    Math.max(20.0, levelOverride * 40.0),
                    Math.max(4.0, levelOverride * 12.0),
                    power.safeDifficulty()
            );
        }
        double baseHp = entityId.contains("warden") ? 500.0 : (entityId.contains("wither") ? 300.0 : 200.0);
        double baseAtk = entityId.contains("warden") ? 30.0 : 10.0;
        String dimId = (player != null) ? player.m_9236_().m_46472_().m_135782_().toString() : "minecraft:overworld";
        String msg = formatSimulationPreview(entityId, baseHp, baseAtk, power, SagaBenchmarkResolver.current(), dimId, diag.uncappedOverhaulMode());
        source.m_288197_(() -> Component.m_237113_(msg), false);
        return 1;
    }

    private static int executePreset(CommandSourceStack source, String rawName) {
        Optional<PresetManager.Preset> parsed = PresetManager.parse(rawName);
        if (parsed.isEmpty()) {
            source.m_81352_(Component.m_237113_("§c[DMZ Scaling] Unknown preset '" + rawName + "'. Valid: casual, balanced, hardcore, anime."));
            return 0;
        }
        PresetManager.Preset preset = parsed.get();
        PresetManager.PresetValues v = PresetManager.valuesFor(preset);
        PresetManager.applyToConfig(preset);
        DmzScalingNetwork.broadcastGameplayConfigSync(source.m_81377_());
        source.m_288197_(() -> Component.m_237113_(
                "§5[DMZ Scaling] §aApplied preset §e" + preset.name() + "§7: " + v.summary()
        ), true);
        return 1;
    }

    private static int executeSealStatus(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        if (player == null || !(player.m_9236_() instanceof ServerLevel level)) {
            source.m_81352_(Component.m_237113_("§c[DMZ Scaling] /dmzscaling seal status must be run by a player."));
            return 0;
        }
        FlightSealManager.SealEvaluation eval = FlightSealManager.evaluateForPlayer(player);
        Set<String> defeated = FirstKillProgressData.get(level).getDefeatedByPlayer(player.m_20148_());
        String statusLine = eval.isSealed()
                ? ("§cSEALED §8(" + eval.type().name() + " — " + eval.bossDisplayName() + ")")
                : "§aUNSEALED (Ki Flight Free)";
        String msg = "§5=== [DMZ Flight Seal Status] ===\n"
                + "§7Current State: " + statusLine + "\n"
                + "§7Tracking Scope: §b" + DmzScalingConfig.getFirstKillScope() + "\n"
                + "§7Your First-Kill Unlocks (§e" + defeated.size() + "§7): §f"
                + (defeated.isEmpty() ? "None" : String.join(", ", defeated));
        source.m_288197_(() -> Component.m_237113_(msg), false);
        return 1;
    }

    private static int executeSealGrant(CommandSourceStack source, ServerPlayer target, String bossId) {
        FirstKillProgressData data = FirstKillProgressData.get(source.m_81372_());
        data.grantPlayer(target.m_20148_(), bossId);
        FlightSealManager.SealEvaluation updated = FlightSealManager.evaluateForPlayer(target);
        FlightSealManager.setLastEvaluation(target.m_20148_(), updated);
        DmzScalingNetwork.sendFlightSealState(target,
                new FlightSealStateS2C(updated.type(), updated.bossDisplayName(), updated.dimensionId()));
        source.m_288197_(() -> Component.m_237113_(
                "§5[DMZ Scaling] §aGranted First-Kill unlock §e" + bossId + " §ato §f" + target.m_5446_().getString() + "§a."
        ), true);
        return 1;
    }

    private static int executeSealReset(CommandSourceStack source, ServerPlayer target, String bossId) {
        FirstKillProgressData data = FirstKillProgressData.get(source.m_81372_());
        data.resetPlayer(target.m_20148_(), bossId);
        FlightSealManager.SealEvaluation updated = FlightSealManager.evaluateForPlayer(target);
        FlightSealManager.setLastEvaluation(target.m_20148_(), updated);
        DmzScalingNetwork.sendFlightSealState(target,
                new FlightSealStateS2C(updated.type(), updated.bossDisplayName(), updated.dimensionId()));
        source.m_288197_(() -> Component.m_237113_(
                "§5[DMZ Scaling] §eReset First-Kill unlock §f" + bossId + " §efor §f" + target.m_5446_().getString() + "§e."
        ), true);
        return 1;
    }

    private static int executeHud(CommandSourceStack source, String rawMode) {
        String norm = rawMode.trim().toLowerCase(Locale.ROOT);
        final boolean[] appliedOnClient = {false};
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            switch (norm) {
                case "on" -> { DmzScalingClientConfig.setEnableAllNotifications(true); appliedOnClient[0] = true; }
                case "off" -> { DmzScalingClientConfig.setEnableAllNotifications(false); appliedOnClient[0] = true; }
                case "native" -> {
                    DmzScalingClientConfig.setEnableAllNotifications(true);
                    DmzScalingClientConfig.setHudDisplayMode("DMZ_NATIVE");
                    appliedOnClient[0] = true;
                }
                case "minimal" -> {
                    DmzScalingClientConfig.setEnableAllNotifications(true);
                    DmzScalingClientConfig.setHudDisplayMode("MINIMAL_ACTIONBAR");
                    appliedOnClient[0] = true;
                }
                case "dmz_default", "top_left", "top_center", "top_right", "bottom_left", "bottom_right" -> {
                    DmzScalingClientConfig.setEnableAllNotifications(true);
                    DmzScalingClientConfig.setHudDisplayMode("DMZ_NATIVE");
                    DmzScalingClientConfig.setNotificationCardPosition(norm.toUpperCase(Locale.ROOT));
                    appliedOnClient[0] = true;
                }
                default -> { }
            }
            if (appliedOnClient[0]) {
                DmzHudAdapter.refreshFlightSealPin();
            }
        });
        if (appliedOnClient[0]) {
            source.m_288197_(() -> Component.m_237113_("§5[DMZ Scaling] §aHUD display updated to §e" + norm + "§a."), false);
            return 1;
        }
        source.m_288197_(() -> Component.m_237113_(
                "§5[DMZ Scaling] §7HUD settings are client-side — toggle them directly in DMZ / Sparking's Config Menu (Interface) or dmz_apothic_vanilla_scaling-client.toml (modes: on, off, native, minimal)."
        ), false);
        return 1;
    }

    private static int executeBosses(CommandSourceStack source) {
        Map<String, Integer> byDim = DmzScalingHelpers.getLastLoadedBossCountsByDimension();
        int total = DmzScalingHelpers.getLastLoadedBossTotal();
        StringBuilder sb = new StringBuilder();
        sb.append("§5=== [Apotheosis BossRegistry Status] ===\n");
        sb.append("§7Total active Apotheosis boss definitions: §e").append(total).append("\n");
        if (byDim.isEmpty()) {
            sb.append("§8(No Apotheosis BossRegistry entries recorded or running standalone without Apotheosis.)");
        } else {
            for (Map.Entry<String, Integer> e : byDim.entrySet()) {
                sb.append("§7- §b").append(e.getKey()).append("§7: §a").append(e.getValue()).append(" bosses\n");
            }
        }
        String out = sb.toString().trim();
        source.m_288197_(() -> Component.m_237113_(out), false);
        return 1;
    }

    private static int executeRescale(CommandSourceStack source) {
        ServerLevel level = source.m_81372_();
        Vec3 pos = source.m_81371_();
        AABB box = new AABB(pos.f_82479_ - 128.0, pos.f_82480_ - 128.0, pos.f_82481_ - 128.0,
                pos.f_82479_ + 128.0, pos.f_82480_ + 128.0, pos.f_82481_ + 128.0);
        List<LivingEntity> entities = level.m_45976_(LivingEntity.class, box);
        int rescaled = 0;
        int skippedPets = 0;
        for (LivingEntity living : entities) {
            ResourceLocation key = EntityType.m_20613_(living.m_6095_());
            if (key == null) continue;
            DmzScalingHelpers.ScalingTier tier = EntityClassifier.classifyLiving(living, key.toString());
            if (tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS || tier == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS) {
                if (EntityClassifier.isTamedOwnedOrCompanion(living)) {
                    skippedPets++;
                    continue;
                }
                VanillaScalingEvents.applyOrRefreshScaling(level, living, tier, true);
                rescaled++;
            }
        }
        int finalCount = rescaled;
        int finalSkipped = skippedPets;
        String suffix = (finalSkipped > 0) ? " §8(skipped " + finalSkipped + " pet(s)/companion(s))" : "";
        source.m_288197_(() -> Component.m_237113_(
                "§5[DMZ Scaling] §aRe-scaled §e" + finalCount + " §aboss(es)/mini-boss(es) within 128 blocks." + suffix
        ), true);
        return finalCount;
    }

    private static int executeReload(CommandSourceStack source) {
        DmzScalingConfig.bakeCaches();
        SagaBenchmarkResolver.refreshFromQuestRegistry();
        DmzScalingNetwork.broadcastGameplayConfigSync(source.m_81377_());
        SagaBenchmarks b = SagaBenchmarkResolver.current();
        source.m_288197_(() -> Component.m_237113_(
                String.format(Locale.ROOT,
                        "§5[DMZ Scaling] §aReloaded caches & live Saga benchmarks (%s: %s=%s HP, %s=%s HP).",
                        b.resolvedFromLiveRegistry() ? "LIVE" : "FALLBACK",
                        b.penultimateSagaId(), DmzScalingHelpers.formatCompact(b.penultimateStartHp()),
                        b.finalSagaId(), DmzScalingHelpers.formatCompact(b.finalStartHp()))
        ), true);
        return 1;
    }
}
