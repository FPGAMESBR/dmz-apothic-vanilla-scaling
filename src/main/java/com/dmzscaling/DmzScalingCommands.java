package com.dmzscaling;

import com.dmzscaling.config.DmzScalingConfig;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.Map;

/**
 * Registers /dmzscaling commands:
 * - /dmzscaling status  -> shows player's DMZ BASE power and live scaling preview for Mob / Miniboss / Boss
 * - /dmzscaling bosses  -> shows surviving Apotheosis BossRegistry counts per dimension
 * - /dmzscaling rescale -> forces immediate re-scaling of all Bosses & Mini-Bosses within 128 blocks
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
                        .then(Commands.m_82127_("bosses")
                                .executes(ctx -> executeBosses(ctx.getSource())))
                        .then(Commands.m_82127_("rescale")
                                .requires(src -> src.m_6761_(2))
                                .executes(ctx -> executeRescale(ctx.getSource())))
        );
    }

    private static int executeStatus(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        DmzScalingHelpers.PlayerPowerDiagnostics diag = VanillaScalingEvents.readPlayerDiagnostics(player);
        DmzScalingHelpers.PlayerBasePower power = diag.power();

        DmzScalingHelpers.ComputedScaling mob = DmzScalingHelpers.computeVanillaMobScaling(power);
        DmzScalingHelpers.ComputedScaling warden = DmzScalingHelpers.computeVanillaMinibossScaling(500.0, power, diag.uncappedOverhaulMode());
        DmzScalingHelpers.ComputedScaling dragon = DmzScalingHelpers.computeVanillaBossScaling(200.0, power, diag.uncappedOverhaulMode());
        DmzScalingHelpers.ComputedScaling wither = DmzScalingHelpers.computeVanillaBossScaling(300.0, power, diag.uncappedOverhaulMode());

        StringBuilder addonParts = new StringBuilder();
        if (diag.overhaulDetected()) {
            addonParts.append("§aOVERHAUL");
        }
        if (diag.sparkingDetected()) {
            if (addonParts.length() > 0) addonParts.append(" §8| ");
            addonParts.append("§bSparking");
        }
        if (diag.ultraDetected()) {
            if (addonParts.length() > 0) addonParts.append(" §8| ");
            addonParts.append("§dUltra");
        }
        String addonsSummary = (addonParts.length() > 0) ? addonParts.toString() : "§7None (Pure DMZ)";
        String modeTag = diag.uncappedOverhaulMode()
                ? "§aUncapped Boss HP/DMG"
                : "§eStandard Caps";
        String speedTag = diag.ignoreStrikeAsSpeed() ? " §8| §eSPD ignored" : "";
        String overhaulStatus = addonsSummary + " §8(" + modeTag + speedTag + "§8)";

        String offenseBreakdown = diag.ignoreStrikeAsSpeed()
                ? String.format("Melee %.1f | Ki %.1f | Strike IGNORED [SPD]", diag.normalizedMelee(), diag.normalizedKi())
                : String.format("Melee %.1f | Strike %.1f | Ki %.1f", diag.normalizedMelee(), diag.normalizedStrike(), diag.normalizedKi());

        DmzScalingHelpers.PlayerDataState dataState = diag.safeDataState();
        String dataStateDisplay = switch (dataState) {
            case LOADED -> "§aLoaded";
            case NEW_WORLD_CHARACTER -> "§eNew World Character";
            case NOT_CREATED -> "§7Not Created";
        };

        DmzScalingHelpers.DifficultyBreakdown breakdown = diag.safeDifficultyBreakdown();
        String storyDisplay = breakdown.storyChosen()
                ? String.format("§e%s §8(x%.2f HP | x%.2f DMG)", breakdown.storyLabel(), breakdown.storyHpMultiplier(), breakdown.storyDamageMultiplier())
                : "§7Not Selected";
        String ultraDisplay = breakdown.ultraChosen()
                ? String.format("§d%s §8(x%.2f HP | x%.2f DMG)", breakdown.ultraLabel(), breakdown.ultraEffectiveHpMultiplier(), breakdown.ultraEffectiveDamageMultiplier())
                : "§7Standard";

        DmzScalingHelpers.DifficultyScale diff = power.safeDifficulty();
        String effectiveDiffStatus;
        if (!DmzScalingConfig.isEnableDifficultyScaling()) {
            effectiveDiffStatus = "§8Disabled in config §7(1.00x)";
        } else if (!diff.chosen()) {
            effectiveDiffStatus = "§7Not Selected §8(Normal 1.00x until chosen)";
        } else {
            effectiveDiffStatus = String.format(
                    "§e%s §8[%s -> x%.2f HP | x%.2f DMG]",
                    diff.label(), breakdown.dualMode(), diff.hpMultiplier(), diff.damageMultiplier()
            );
        }

        String header = String.format(
                "§5=== [DMZ Apothic & Vanilla Scaling v1.3.0] ===\n"
                        + "§7DMZ Addons: %s\n"
                        + "§7Player Data State: %s\n"
                        + "§7DMZ / Overhaul Story: %s\n"
                        + "§7DMZ Ultra Tier: %s\n"
                        + "§7Effective Difficulty: %s\n"
                        + "§7Player BASE Power: §eLv.%d §8| §cBase MaxHP: %.0f §8| §6Base Offense: %.1f §8(Release %d%% -> 100%%)\n"
                        + "§7Normalized Offense: §f%s\n"
                        + "§7Party Mode: §b%s §8(+%.0f%% HP/extra player, cap %.1fx | Pets Protected: %s)\n"
                        + "§7- §aHostile Mob (20 HP): §f%.0f HP §8(x%.2f HP [HardCap %.1fx] | x%.2f DMG | +%.1f Armor)\n"
                        + "§7- §bWarden Mini-Boss (500 HP): §f%,.0f HP §8(x%.2f HP | x%.2f DMG | Cap %.0f%% | DoT %.0f%%)\n"
                        + "§7- §dEnder Dragon (200 HP): §f%,.0f HP §8(x%.2f HP | x%.2f DMG | Cap %.0f%% | DoT %.0f%%)\n"
                        + "§7- §dWither Boss (300 HP): §f%,.0f HP §8(x%.2f HP | x%.2f DMG | Regen Scaled: %s)",
                overhaulStatus,
                dataStateDisplay,
                storyDisplay,
                ultraDisplay,
                effectiveDiffStatus,
                power.dmzLevel(), power.baseMaxHp(), power.baseOffense(), diag.powerReleasePercent(),
                offenseBreakdown,
                DmzScalingConfig.getPartyScalingMode(),
                DmzScalingConfig.getPartyBonusHpPerExtraPlayer() * 100.0,
                DmzScalingConfig.getMaxPartyHpBonusMultiplier(),
                DmzScalingConfig.isSkipTamedAndOwnedEntities() ? "ON" : "OFF",
                20.0 * mob.hpMultiplier(), mob.hpMultiplier(), DmzScalingConfig.getMobHardMaxHpMult(), mob.damageMultiplier(), mob.bonusArmor(),
                500.0 * warden.hpMultiplier(), warden.hpMultiplier(), warden.damageMultiplier(),
                DmzScalingConfig.getMinibossMaxHitPct() * 100.0, DmzScalingConfig.getMinibossMaxDotHitPct() * 100.0,
                200.0 * dragon.hpMultiplier(), dragon.hpMultiplier(), dragon.damageMultiplier(),
                DmzScalingConfig.getBossMaxHitPct() * 100.0, DmzScalingConfig.getBossMaxDotHitPct() * 100.0,
                300.0 * wither.hpMultiplier(), wither.hpMultiplier(), wither.damageMultiplier(),
                DmzScalingConfig.isScaleWitherPassiveRegen() ? "ON" : "OFF"
        );
        source.m_288197_(() -> Component.m_237113_(header), false);
        return 1;
    }

    private static int executeBosses(CommandSourceStack source) {
        Map<String, Integer> byDim = DmzScalingHelpers.getLastLoadedBossCountsByDimension();
        int total = DmzScalingHelpers.getLastLoadedBossTotal();
        StringBuilder sb = new StringBuilder();
        sb.append("§5=== [Apotheosis BossRegistry Status] ===\n");
        sb.append("§7Total active Apotheosis boss definitions: §e").append(total).append("\n");
        if (byDim.isEmpty()) {
            sb.append("§8(No Apotheosis BossRegistry entries recorded or running in standalone mode without Apotheosis.)");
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
            if (key == null) {
                continue;
            }
            DmzScalingHelpers.ScalingTier tier = VanillaScalingEvents.classifyEntity(living, key.toString());
            if (tier == DmzScalingHelpers.ScalingTier.VANILLA_BOSS || tier == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS) {
                if (VanillaScalingEvents.isTamedOrOwned(living)) {
                    skippedPets++;
                    continue;
                }
                VanillaScalingEvents.applyOrRefreshScaling(level, living, tier, true);
                rescaled++;
            }
        }
        int finalCount = rescaled;
        int finalSkippedPets = skippedPets;
        String suffix = (finalSkippedPets > 0)
                ? " §8(skipped " + finalSkippedPets + " tamed/owned pet(s))"
                : "";
        source.m_288197_(() -> Component.m_237113_(
                "§5[DMZ Scaling] §aRe-scaled §e" + finalCount + " §aboss(es)/mini-boss(es) within 128 blocks." + suffix
        ), true);
        return finalCount;
    }
}
