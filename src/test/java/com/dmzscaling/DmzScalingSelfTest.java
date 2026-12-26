package com.dmzscaling;

import com.dmzscaling.client.DmzConfigMenuBridge;
import com.dmzscaling.client.DmzHudAdapter;
import com.dmzscaling.client.DmzScalingCardOverlay;
import com.dmzscaling.client.DmzScalingClientState;
import com.dmzscaling.combat.BossCombatState;
import com.dmzscaling.combat.EnderDragonController;
import com.dmzscaling.commands.DmzScalingCommands;
import com.dmzscaling.compat.ApotheosisFilter;
import com.dmzscaling.compat.ApotheosisInvaderScaler;
import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.network.BossContributionS2C;
import com.dmzscaling.network.UpdateGameplayConfigC2S;
import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.config.PresetManager;
import com.dmzscaling.mixin.DmzScalingMixinPlugin;
import com.dmzscaling.rewards.DamageContributionTracker;
import com.dmzscaling.rewards.TpRewardManager;
import com.dmzscaling.scaling.DefCalibrationMath;
import com.dmzscaling.scaling.EntityClassifier;
import com.dmzscaling.scaling.EntityProfile;
import com.dmzscaling.scaling.ProfileRegistry;
import com.dmzscaling.scaling.SagaBand;
import com.dmzscaling.scaling.SagaBenchmarkResolver;
import com.dmzscaling.scaling.SagaBenchmarks;
import com.dmzscaling.scaling.ScalingEngine;
import com.dmzscaling.scaling.TransformationBalance;
import com.dmzscaling.seal.DomainKiSuppressionManager;
import com.dmzscaling.seal.FirstKillProgressData;
import com.dmzscaling.seal.FlightSealManager;
import net.minecraft.nbt.CompoundTag;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DmzScalingSelfTest {
    private static int passed = 0;

    private static void assertTrue(String label, boolean cond) {
        if (!cond) throw new AssertionError("FAILED (expected true): " + label);
        passed++;
    }

    private static void assertFalse(String label, boolean cond) {
        if (cond) throw new AssertionError("FAILED (expected false): " + label);
        passed++;
    }

    private static void assertNear(String label, double actual, double expected, double eps) {
        if (Math.abs(actual - expected) > eps) {
            throw new AssertionError("FAILED " + label + ": actual=" + actual + " expected=" + expected);
        }
        passed++;
    }

    public static void main(String[] args) {
        DmzScalingConfig.bakeCaches();

        // 1. Apotheosis BossRegistry filter classification & configurable namespaces
        assertTrue("DMZ Raditz kept",
                DmzScalingHelpers.classifyApotheosisBoss("dragonminez:saga_raditz", false, true, true) == DmzScalingHelpers.Decision.KEEP_DMZ);
        assertTrue("DMZ Bandit kept",
                DmzScalingHelpers.classifyApotheosisBoss("dragonminez:bandit", false, true, true) == DmzScalingHelpers.Decision.KEEP_DMZ);
        assertTrue("DMZ Ultra entity kept via allowedBossNamespaces",
                DmzScalingHelpers.classifyApotheosisBoss("dmzultra:arrancar", false, true, true) == DmzScalingHelpers.Decision.KEEP_DMZ);
        assertTrue("DMZ Sparking entity kept via allowedBossNamespaces",
                DmzScalingHelpers.classifyApotheosisBoss("dmzsparking:saga_beerus", false, true, true) == DmzScalingHelpers.Decision.KEEP_DMZ);
        assertTrue("DMZ Revamp entity kept via allowedBossNamespaces",
                DmzScalingHelpers.classifyApotheosisBoss("dmzrevamp:saga_gogeta_base", false, true, true) == DmzScalingHelpers.Decision.KEEP_DMZ);
        assertTrue("Vanilla Zombie removed",
                DmzScalingHelpers.classifyApotheosisBoss("minecraft:zombie", false, true, true) == DmzScalingHelpers.Decision.REMOVE);
        assertTrue("Vanilla Vindicator removed",
                DmzScalingHelpers.classifyApotheosisBoss("minecraft:vindicator", false, true, true) == DmzScalingHelpers.Decision.REMOVE);
        assertTrue("Vanilla Blaze removed",
                DmzScalingHelpers.classifyApotheosisBoss("minecraft:blaze", false, true, true) == DmzScalingHelpers.Decision.REMOVE);
        assertTrue("Vanilla Enderman removed",
                DmzScalingHelpers.classifyApotheosisBoss("minecraft:enderman", false, true, true) == DmzScalingHelpers.Decision.REMOVE);
        assertTrue("Twilight Kobold kept when keepTwilight=true",
                DmzScalingHelpers.classifyApotheosisBoss("twilightforest:kobold", true, true, true) == DmzScalingHelpers.Decision.KEEP_TWILIGHT);
        assertTrue("Twilight Kobold removed when keepTwilight=false",
                DmzScalingHelpers.classifyApotheosisBoss("twilightforest:kobold", true, true, false) == DmzScalingHelpers.Decision.REMOVE);

        // 2. End-to-end map filtering + Empty-Dimension Fallback Protection
        Map<ResourceLocation, JsonElement> bossMap = new LinkedHashMap<>();
        bossMap.put(new ResourceLocation("apotheosis", "overworld/zombie"),
                JsonParser.parseString("{\"entity\":\"minecraft:zombie\",\"dimensions\":[\"minecraft:overworld\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "the_nether/blaze"),
                JsonParser.parseString("{\"entity\":\"minecraft:blaze\",\"dimensions\":[\"minecraft:the_nether\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "the_end/enderman"),
                JsonParser.parseString("{\"entity\":\"minecraft:enderman\",\"dimensions\":[\"minecraft:the_end\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "twilight/kobold"),
                JsonParser.parseString("{\"entity\":\"twilightforest:kobold\",\"dimensions\":[\"twilightforest:twilight_forest\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "dmz/saga_raditz"),
                JsonParser.parseString("{\"entity\":\"dragonminez:saga_raditz\",\"dimensions\":[\"minecraft:overworld\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "dmz_extra/bandit"),
                JsonParser.parseString("{\"entity\":\"dragonminez:bandit\",\"dimensions\":[\"minecraft:overworld\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "dmz_extra/namek_zarbon"),
                JsonParser.parseString("{\"entity\":\"dragonminez:saga_zarbon\",\"dimensions\":[\"dragonminez:namek\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "dmz_extra/nether_dabura"),
                JsonParser.parseString("{\"entity\":\"dragonminez:saga_dabura\",\"dimensions\":[\"minecraft:the_nether\",\"dragonminez:demon_realm\"]}"));
        bossMap.put(new ResourceLocation("apotheosis", "dmz_extra/end_cooler"),
                JsonParser.parseString("{\"entity\":\"dragonminez:saga_cooler\",\"dimensions\":[\"minecraft:the_end\",\"dragonminez:otherworld\"]}"));

        DmzScalingHelpers.filterBossRegistryMap(bossMap);
        assertFalse("overworld/zombie filtered out", bossMap.containsKey(new ResourceLocation("apotheosis", "overworld/zombie")));
        assertFalse("the_nether/blaze filtered out because nether_dabura covers nether", bossMap.containsKey(new ResourceLocation("apotheosis", "the_nether/blaze")));
        assertFalse("the_end/enderman filtered out because end_cooler covers end", bossMap.containsKey(new ResourceLocation("apotheosis", "the_end/enderman")));
        assertTrue("twilight/kobold preserved", bossMap.containsKey(new ResourceLocation("apotheosis", "twilight/kobold")));
        assertTrue("dmz/saga_raditz preserved", bossMap.containsKey(new ResourceLocation("apotheosis", "dmz/saga_raditz")));
        assertTrue("dmz_extra/bandit preserved", bossMap.containsKey(new ResourceLocation("apotheosis", "dmz_extra/bandit")));
        assertTrue("dmz_extra/namek_zarbon preserved", bossMap.containsKey(new ResourceLocation("apotheosis", "dmz_extra/namek_zarbon")));
        assertTrue("dmz_extra/nether_dabura preserved", bossMap.containsKey(new ResourceLocation("apotheosis", "dmz_extra/nether_dabura")));
        assertTrue("dmz_extra/end_cooler preserved", bossMap.containsKey(new ResourceLocation("apotheosis", "dmz_extra/end_cooler")));

        // 2b. Verify Empty-Dimension Fallback when a dimension would otherwise become empty
        Map<ResourceLocation, JsonElement> fallbackMap = new LinkedHashMap<>();
        fallbackMap.put(new ResourceLocation("apotheosis", "overworld/zombie"),
                JsonParser.parseString("{\"entity\":\"minecraft:zombie\",\"dimensions\":[\"minecraft:overworld\"]}"));
        fallbackMap.put(new ResourceLocation("apotheosis", "dmz/saga_raditz"),
                JsonParser.parseString("{\"entity\":\"dragonminez:saga_raditz\",\"dimensions\":[\"minecraft:overworld\"]}"));
        fallbackMap.put(new ResourceLocation("apotheosis", "custom_dim/boss"),
                JsonParser.parseString("{\"entity\":\"minecraft:wither_skeleton\",\"dimensions\":[\"custommod:void_dim\"]}"));

        DmzScalingHelpers.filterBossRegistryMap(
                fallbackMap, true, true, true, true, true, true, true,
                Set.of("dragonminez"), Set.of("twilightforest:twilight_forest")
        );
        assertFalse("overworld/zombie removed", fallbackMap.containsKey(new ResourceLocation("apotheosis", "overworld/zombie")));
        assertTrue("custom_dim/boss restored by empty-dimension fallback", fallbackMap.containsKey(new ResourceLocation("apotheosis", "custom_dim/boss")));

        // 2c. Bundled extra toggle logic by prefix (overworld, namek_, nether_, end_)
        assertTrue("namek_ disabled when enableNamek=false",
                DmzScalingHelpers.isBundledExtraDisabled("dmz_extra/namek_cui", true, false, true, true));
        assertFalse("namek_ enabled when enableNamek=true",
                DmzScalingHelpers.isBundledExtraDisabled("dmz_extra/namek_cui", false, true, false, false));
        assertTrue("nether_ disabled when enableNether=false",
                DmzScalingHelpers.isBundledExtraDisabled("dmz_extra/nether_dabura", true, true, false, true));
        assertTrue("end_ disabled when enableEnd=false",
                DmzScalingHelpers.isBundledExtraDisabled("dmz_extra/end_cooler", true, true, true, false));

        // 3. Miniboss filtering (FinalizeSpawn + MinibossRegistry)
        assertTrue("Vanilla miniboss blocked in overworld",
                DmzScalingHelpers.shouldBlockApotheosisMiniboss("minecraft:skeleton", "minecraft:overworld"));
        assertFalse("Twilight miniboss allowed in twilight_forest",
                DmzScalingHelpers.shouldBlockApotheosisMiniboss("minecraft:skeleton", "twilightforest:twilight_forest"));
        assertFalse("DMZ entity allowed everywhere",
                DmzScalingHelpers.shouldBlockApotheosisMiniboss("dragonminez:bandit", "minecraft:overworld"));

        Map<ResourceLocation, JsonElement> minibossMap = new LinkedHashMap<>();
        minibossMap.put(new ResourceLocation("apotheosis", "overworld/craig"),
                JsonParser.parseString("{\"entities\":[\"minecraft:goat\"],\"dimensions\":[\"minecraft:overworld\"]}"));
        minibossMap.put(new ResourceLocation("apotheosis", "twilight/druid"),
                JsonParser.parseString("{\"entities\":[\"twilightforest:skeleton_druid\"],\"dimensions\":[\"twilightforest:twilight_forest\"]}"));
        DmzScalingHelpers.filterMinibossRegistryMap(minibossMap);
        assertFalse("Craig filtered from MinibossRegistry", minibossMap.containsKey(new ResourceLocation("apotheosis", "overworld/craig")));
        assertTrue("Twilight miniboss preserved in MinibossRegistry", minibossMap.containsKey(new ResourceLocation("apotheosis", "twilight/druid")));

        // 4. Optional Apotheosis MixinConfigPlugin
        DmzScalingMixinPlugin plugin = new DmzScalingMixinPlugin();
        assertTrue("Plugin finds existing Apotheosis BossRegistry on test classpath",
                plugin.shouldApplyMixin("dev.shadowsoffire.apotheosis.adventure.boss.BossRegistry", "com.dmzscaling.mixin.BossRegistryMixin"));
        assertFalse("Plugin cleanly skips absent target class when mod is missing",
                plugin.shouldApplyMixin("com.nonexistent.mod.FakeClass", "com.dmzscaling.mixin.FakeMixin"));

        // 5. Entity Blacklist (including minecraft:silverfish!) & Modded Boss/Miniboss Presets
        assertTrue("minecraft:silverfish is blacklisted by default",
                DmzScalingConfig.isBlacklistedEntity("minecraft:silverfish"));
        assertTrue("Silverfish classifies as NONE even if Enemy",
                DmzScalingHelpers.classifyEntityId("minecraft:silverfish", true) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Endermite classifies as NONE",
                DmzScalingHelpers.classifyEntityId("minecraft:endermite", true) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Sparking training_post is blacklisted as NONE",
                DmzScalingHelpers.classifyEntityId("dmzsparking:training_post", true) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Sparking sparking_wave is blacklisted as NONE",
                DmzScalingHelpers.classifyEntityId("dmzsparking:sparking_wave", true) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Sparking saga entity is NOT treated as normal VANILLA_MOB",
                DmzScalingHelpers.classifyEntityId("dmzsparking:saga_beerus", true) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Zombie classifies as VANILLA_MOB",
                DmzScalingHelpers.classifyEntityId("minecraft:zombie", true) == DmzScalingHelpers.ScalingTier.VANILLA_MOB);
        assertTrue("Warden classifies as VANILLA_MINIBOSS",
                DmzScalingHelpers.classifyEntityId("minecraft:warden", true) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Iron's Spellbooks Dead King promoted to VANILLA_BOSS preset",
                DmzScalingHelpers.classifyEntityId("irons_spellbooks:dead_king", true) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Iron's Spellbooks Fire Boss (Tyros) classifies as VANILLA_BOSS preset",
                DmzScalingHelpers.classifyEntityId("irons_spellbooks:fire_boss", true) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Iron's Spellbooks Citadel Keeper classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("irons_spellbooks:citadel_keeper", true) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Alex's Caves Tremorzilla classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("alexscaves:tremorzilla", false) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Alex's Caves Gum Worm classifies as VANILLA_BOSS preset",
                DmzScalingHelpers.classifyEntityId("alexscaves:gum_worm", true) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Ender Dragon classifies as VANILLA_BOSS",
                DmzScalingHelpers.classifyEntityId("minecraft:ender_dragon", false) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Twilight Forest Hydra classifies as VANILLA_BOSS preset",
                DmzScalingHelpers.classifyEntityId("twilightforest:hydra", false) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Ice & Fire Dragon classifies as VANILLA_BOSS preset",
                DmzScalingHelpers.classifyEntityId("iceandfire:fire_dragon", false) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Ice & Fire Hydra classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("iceandfire:hydra", false) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Ice & Fire Sea Serpent classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("iceandfire:sea_serpent", false) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Ice & Fire Cyclops classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("iceandfire:cyclops", false) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Ice & Fire Gorgon classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("iceandfire:gorgon", false) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Ice & Fire Dread Lich classifies as VANILLA_MINIBOSS preset",
                DmzScalingHelpers.classifyEntityId("iceandfire:dread_lich", false) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        assertTrue("Cataclysm Ignis excluded by default because Cataclysm has own damageCap/dpsCap",
                DmzScalingHelpers.classifyEntityId("cataclysm:ignis", false) == DmzScalingHelpers.ScalingTier.NONE);

        // 5b. Born in Chaos (born_in_chaos_v1) full compatibility: Bosses, Mini-Bosses, Capped Normal Mobs, Blacklist & Friendly Safety
        for (String bicBoss : List.of(
                "born_in_chaos_v1:lord_pumpkinhead",
                "born_in_chaos_v1:lord_pumpkinhead_withouta_horse",
                "born_in_chaos_v1:lord_pumpkinhead_head",
                "born_in_chaos_v1:krampus"
        )) {
            assertTrue("Born in Chaos Boss: " + bicBoss,
                    DmzScalingHelpers.classifyEntityId(bicBoss, true) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        }
        for (String bicMini : List.of(
                "born_in_chaos_v1:lord_the_headless",
                "born_in_chaos_v1:lords_felsteed",
                "born_in_chaos_v1:sir_pumpkinhead",
                "born_in_chaos_v1:sir_pumpkinhead_without_horse",
                "born_in_chaos_v1:pumpkinhead",
                "born_in_chaos_v1:sir_the_headless",
                "born_in_chaos_v1:felsteed",
                "born_in_chaos_v1:missioner",
                "born_in_chaos_v1:missionary_raider",
                "born_in_chaos_v1:lifestealer",
                "born_in_chaos_v1:lifestealer_true_form",
                "born_in_chaos_v1:dire_hound_leader",
                "born_in_chaos_v1:mother_spider",
                "born_in_chaos_v1:glutton_fish",
                "born_in_chaos_v1:nightmare_stalker",
                "born_in_chaos_v1:supreme_bonescaller",
                "born_in_chaos_v1:supreme_bonescaller_not_despawn",
                "born_in_chaos_v1:supreme_bonescaller_stage_2"
        )) {
            assertTrue("Born in Chaos Mini-Boss: " + bicMini,
                    DmzScalingHelpers.classifyEntityId(bicMini, true) == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS);
        }
        for (String bicMob : List.of(
                "born_in_chaos_v1:fallen_chaos_knight",
                "born_in_chaos_v1:skeleton_thrasher",
                "born_in_chaos_v1:pumpkin_bruiser",
                "born_in_chaos_v1:zombie_bruiser",
                "born_in_chaos_v1:seared_spirit",
                "born_in_chaos_v1:phantom_creeper",
                "born_in_chaos_v1:dark_vortex"
        )) {
            assertTrue("Born in Chaos normal Enemy mob scales as VANILLA_MOB: " + bicMob,
                    DmzScalingHelpers.classifyEntityId(bicMob, true) == DmzScalingHelpers.ScalingTier.VANILLA_MOB);
        }
        for (String bicFriendly : List.of(
                "born_in_chaos_v1:infernal_spirit",
                "born_in_chaos_v1:pumpkin_spirit",
                "born_in_chaos_v1:riding_felsteed",
                "born_in_chaos_v1:riding_lords_felsteed",
                "born_in_chaos_v1:thornshell_crab",
                "born_in_chaos_v1:controlled_baby_skeleton",
                "born_in_chaos_v1:mr_pumpkin_controlled"
        )) {
            assertTrue("Born in Chaos friendly/non-Enemy mob is NOT scaled: " + bicFriendly,
                    DmzScalingHelpers.classifyEntityId(bicFriendly, false) == DmzScalingHelpers.ScalingTier.NONE);
        }
        for (String bicBlacklisted : List.of(
                "born_in_chaos_v1:phantom_bomb_entity",
                "born_in_chaos_v1:pumpkin_bomb",
                "born_in_chaos_v1:maggot"
        )) {
            assertTrue("Born in Chaos bomb/maggot blacklisted: " + bicBlacklisted,
                    DmzScalingConfig.isBlacklistedEntity(bicBlacklisted));
            assertTrue("Born in Chaos bomb/maggot classifies as NONE even if Enemy: " + bicBlacklisted,
                    DmzScalingHelpers.classifyEntityId(bicBlacklisted, true) == DmzScalingHelpers.ScalingTier.NONE);
        }

        // 6. Party Scaling (STRONGEST, AVERAGE, NEAREST + Bonus HP per Extra Player)
        List<DmzScalingHelpers.PlayerBasePower> party = List.of(
                new DmzScalingHelpers.PlayerBasePower(20, 100.0, 25.0),
                new DmzScalingHelpers.PlayerBasePower(200, 900.0, 225.0),
                new DmzScalingHelpers.PlayerBasePower(80, 500.0, 110.0)
        );
        DmzScalingHelpers.PlayerBasePower nearest = DmzScalingHelpers.aggregatePartyPower(party, "NEAREST");
        assertTrue("NEAREST picks index 0 (Lv.20)", nearest.dmzLevel() == 20);

        DmzScalingHelpers.PlayerBasePower strongest = DmzScalingHelpers.aggregatePartyPower(party, "STRONGEST");
        assertTrue("STRONGEST picks Lv.200", strongest.dmzLevel() == 200);

        DmzScalingHelpers.PlayerBasePower avg = DmzScalingHelpers.aggregatePartyPower(party, "AVERAGE");
        assertTrue("AVERAGE computes mean level 100", avg.dmzLevel() == 100);
        assertNear("AVERAGE computes mean HP 500", avg.baseMaxHp(), 500.0, 0.01);

        DmzScalingHelpers.ComputedScaling soloDragon = DmzScalingHelpers.computeVanillaBossScaling(
                200.0, new DmzScalingHelpers.PlayerBasePower(200, 600.0, 100.0));
        DmzScalingHelpers.ComputedScaling trioDragon = DmzScalingHelpers.applyPartyHpBonus(
                soloDragon, 3, 0.35, 2.5, 250.0);
        // 3 players -> 1 + 2 * 0.35 = 1.70x HP
        assertNear("3-player party boosts Dragon HP mult by 1.70x", trioDragon.hpMultiplier(), soloDragon.hpMultiplier() * 1.70, 0.01);

        // 7. Hybrid Scaling — Tier 3, Tier 2, Tier 1
        DmzScalingHelpers.ComputedScaling mobLv1 = DmzScalingHelpers.computeVanillaMobScaling(
                new DmzScalingHelpers.PlayerBasePower(1, 20.0, 4.0));
        assertNear("Mob Lv1 HP mult", mobLv1.hpMultiplier(), 1.25, 0.001);
        assertNear("Mob Lv1 Dmg mult", mobLv1.damageMultiplier(), 1.10, 0.001);

        DmzScalingHelpers.ComputedScaling mobLv999 = DmzScalingHelpers.computeVanillaMobScaling(
                new DmzScalingHelpers.PlayerBasePower(999, 5000.0, 3000.0));
        assertNear("Mob Lv999 HP capped at 4.0x on Normal", mobLv999.hpMultiplier(), 4.0, 0.001);
        assertNear("Mob Lv999 Dmg capped at 2.5x on Normal", mobLv999.damageMultiplier(), 2.5, 0.001);

        DmzScalingHelpers.ComputedScaling wardenLate = DmzScalingHelpers.computeVanillaMinibossScaling(
                500.0, new DmzScalingHelpers.PlayerBasePower(500, 1800.0, 500.0), false);
        assertNear("Warden late HP = 20x", wardenLate.hpMultiplier(), 20.0, 0.001);

        DmzScalingHelpers.ComputedScaling dragonGodKi = DmzScalingHelpers.computeVanillaBossScaling(
                200.0, new DmzScalingHelpers.PlayerBasePower(2000, 5000.0, 10000.0), false);
        assertNear("Dragon GodKi HP capped at 1500x in standard mode", dragonGodKi.hpMultiplier(), 1500.0, 0.001);
        assertNear("Dragon GodKi Dmg capped at 60x in standard mode", dragonGodKi.damageMultiplier(), 60.0, 0.001);

        // 7b. DMZ: OVERHAUL (dmzrevamp), Sparking (dmzsparking) & Ultra (dmzultra) Compatibility
        assertTrue("Pet protection enabled by default", DmzScalingConfig.isSkipTamedAndOwnedEntities());
        assertTrue("Auto-detect DMZ Overhaul enabled by default", DmzScalingConfig.isAutoDetectDmzOverhaul());
        assertTrue("Uncapped boss scaling with Overhaul enabled by default", DmzScalingConfig.isUncappedBossScalingWithOverhaul());
        assertTrue("Auto-detect DMZ Sparking enabled by default", DmzScalingConfig.isAutoDetectDmzSparking());
        assertTrue("Uncapped boss scaling with Sparking enabled by default", DmzScalingConfig.isUncappedBossScalingWithSparking());
        assertTrue("Auto-detect DMZ Ultra enabled by default", DmzScalingConfig.isAutoDetectDmzUltra());
        assertTrue("Uncapped boss scaling with Ultra enabled by default", DmzScalingConfig.isUncappedBossScalingWithUltra());
        assertTrue("shouldIgnoreStrikeAsSpeed true when revampLoaded", DmzScalingHelpers.shouldIgnoreStrikeAsSpeed(true));
        assertFalse("shouldIgnoreStrikeAsSpeed false when revamp not loaded", DmzScalingHelpers.shouldIgnoreStrikeAsSpeed(false));
        assertTrue("Overhaul uncapped mode active when revampLoaded", DmzScalingHelpers.isEffectiveOverhaulUncappedMode(true));
        assertFalse("Overhaul uncapped mode inactive when revamp not loaded", DmzScalingHelpers.isEffectiveOverhaulUncappedMode(false));
        assertTrue("Uncapped boss mode active when Sparking loaded", DmzScalingHelpers.isEffectiveUncappedBossMode(false, true, false));
        assertTrue("Uncapped boss mode active when Ultra loaded", DmzScalingHelpers.isEffectiveUncappedBossMode(false, false, true));
        assertFalse("Uncapped boss mode inactive when no scaling addon loaded", DmzScalingHelpers.isEffectiveUncappedBossMode(false, false, false));

        // Power Release normalization (5% suppressed, 50%, 100%, 150% overcharge, 0% guard, fist base 1.0 guard)
        assertNear("Melee at 5% release (51.0) normalizes back to 1001.0",
                DmzScalingHelpers.normalizeForPowerRelease(51.0, 5, 1.0), 1001.0, 0.001);
        assertNear("Melee at 150% overcharge (1501.0) normalizes back to 1001.0",
                DmzScalingHelpers.normalizeForPowerRelease(1501.0, 150, 1.0), 1001.0, 0.001);
        assertNear("Ki at 5% release (50.0) normalizes back to 1000.0",
                DmzScalingHelpers.normalizeForPowerRelease(50.0, 5, 0.0), 1000.0, 0.001);
        assertNear("Level 1 fist (1.0) at 5% release is NOT inflated",
                DmzScalingHelpers.normalizeForPowerRelease(1.0, 5, 1.0), 1.0, 0.001);
        assertNear("0% release safely returns raw value without NaN/Inf",
                DmzScalingHelpers.normalizeForPowerRelease(42.0, 0, 1.0), 42.0, 0.001);

        // SPD vs Strike fix
        double offenseWithOverhaul = DmzScalingHelpers.computeBaseOffense(51.0, 50000.0, 40.0, 5, true);
        assertNear("With Overhaul active, 50,000 Speed (Strike slot) is IGNORED and 5% Melee normalizes to 1001",
                offenseWithOverhaul, 1001.0, 0.01);
        double offenseWithoutOverhaul = DmzScalingHelpers.computeBaseOffense(51.0, 250.0, 40.0, 5, false);
        assertNear("Without Overhaul, Strike at 5% release (250) normalizes to 5000 and is used",
                offenseWithoutOverhaul, 5000.0, 0.01);

        // Uncapped Boss & Miniboss scaling under Overhaul + 1B HP float-overflow safety ceiling
        DmzScalingHelpers.ComputedScaling dragonOverhaul = DmzScalingHelpers.computeVanillaBossScaling(
                200.0, new DmzScalingHelpers.PlayerBasePower(50000, 100000.0, 20000.0), true);
        assertNear("Overhaul Dragon uncapped HP = 900,000 (4500x of 200 HP)", dragonOverhaul.hpMultiplier(), 4500.0, 0.01);
        assertTrue("Overhaul Dragon uncapped DMG exceeds standard 25x cap", dragonOverhaul.damageMultiplier() > 100.0);

        DmzScalingHelpers.ComputedScaling wardenOverhaul = DmzScalingHelpers.computeVanillaMinibossScaling(
                500.0, new DmzScalingHelpers.PlayerBasePower(50000, 100000.0, 20000.0), true);
        assertNear("Overhaul Warden uncapped HP = 400,000 (800x of 500 HP)", wardenOverhaul.hpMultiplier(), 800.0, 0.01);
        assertTrue("Overhaul Warden uncapped DMG exceeds standard 12x cap", wardenOverhaul.damageMultiplier() > 50.0);

        DmzScalingHelpers.ComputedScaling dragonSafetyCap = DmzScalingHelpers.computeVanillaBossScaling(
                200.0, new DmzScalingHelpers.PlayerBasePower(1000000, 1.0E9, 1.0E12), true);
        assertNear("Overhaul float-overflow safety ceiling caps Dragon at 1B HP (5,000,000x)",
                dragonSafetyCap.hpMultiplier() * 200.0, DmzScalingHelpers.SAFE_MAX_ENTITY_HP, 1.0);
        assertTrue("Overhaul DMG multiplier remains finite under extreme stats",
                Double.isFinite(dragonSafetyCap.damageMultiplier()) && dragonSafetyCap.damageMultiplier() <= DmzScalingHelpers.SAFE_MAX_DMG_MULTIPLIER);

        // Normal hostile mobs (Vanilla & Born in Chaos) ALWAYS obey hardMaxHpMultiplier / hardMaxDamageMultiplier caps even at extreme stats or You Must DIE
        DmzScalingHelpers.ComputedScaling mobOverhaulExtreme = DmzScalingHelpers.computeVanillaMobScaling(
                new DmzScalingHelpers.PlayerBasePower(50000, 100000.0, 20000.0, DmzScalingHelpers.DifficultyScale.NORMAL));
        assertNear("Normal mob HP stays strictly capped at 4.0x on Normal even at Overhaul Lv.50000",
                mobOverhaulExtreme.hpMultiplier(), 4.0, 0.001);
        assertNear("Normal mob DMG stays strictly capped at 2.5x on Normal even at Overhaul Lv.50000",
                mobOverhaulExtreme.damageMultiplier(), 2.5, 0.001);

        DmzScalingHelpers.DifficultyScale ymdDiff = new DmzScalingHelpers.DifficultyScale(true, "You Must DIE", 8.0, 5.0);
        DmzScalingHelpers.ComputedScaling mobYmdExtreme = DmzScalingHelpers.computeVanillaMobScaling(
                new DmzScalingHelpers.PlayerBasePower(50000, 100000.0, 20000.0, ymdDiff));
        assertNear("Normal mob HP on You Must DIE (8x) is hard-capped at 6.0x (120 HP zombie, NEVER 960 HP!)",
                mobYmdExtreme.hpMultiplier(), 6.0, 0.001);
        assertNear("Normal mob DMG on You Must DIE (5x) is hard-capped at 3.5x",
                mobYmdExtreme.damageMultiplier(), 3.5, 0.001);

        // 8. Two-Stage Damage Scaling (Pre-DEF @ HIGHEST + Post-DEF Soft Cap @ HIGH) & Expanded Modded DoT Cap
        float rawHit = 15.0f;
        float preDef = DmzScalingHelpers.computePreDefenseScaledDamage(rawHit, 20.0, false);
        assertNear("Stage 1 scales 15 -> 300 before DMZ DEF", preDef, 300.0, 0.01);
        // Simulate DMZ DEF reducing 300 -> 180 on a 400 HP player; Stage 2 soft-caps at 28% of 400 = 112
        float postDefCapped = DmzScalingHelpers.applyPostDefenseSoftCap(180.0f, rawHit, 400.0f, 0.28);
        assertNear("Stage 2 caps post-DEF 180 to 112 (28% of 400 HP)", postDefCapped, 112.0, 0.01);
        // Simulate tanky DMZ DEF reducing 300 -> 65 on a 400 HP player; stays 65!
        float postDefTank = DmzScalingHelpers.applyPostDefenseSoftCap(65.0f, rawHit, 400.0f, 0.28);
        assertNear("Stage 2 preserves 65 when tanky DEF already reduced hit below cap", postDefTank, 65.0, 0.01);

        // Verify attribute-scaled melee (alreadyScaled = true, e.g. Warden melee 30 * 10x = 300) is ALSO soft-capped!
        float wardenAttrMelee = DmzScalingHelpers.computeScaledHitDamage(300.0f, 10.0, true, 400.0f, 0.22);
        assertNear("Warden attribute-scaled 300 melee soft-capped to 22% of 400 HP = 88", wardenAttrMelee, 88.0, 0.01);

        // Continuous DoT detection (Vanilla + Ice&Fire + TwilightForest + Alex's Caves + Iron's Spellbooks)
        assertTrue("dragonBreath detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("dragonBreath"));
        assertTrue("wither detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("wither"));
        assertTrue("Ice & Fire dragon_fire detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("dragon_fire"));
        assertTrue("Ice & Fire dragon_ice detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("dragon_ice"));
        assertTrue("Ice & Fire dragon_lightning detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("dragon_lightning"));
        assertTrue("Twilight Forest hydraFire detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("twilightforest.hydraFire"));
        assertTrue("Twilight Forest chillingBreath detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("twilightforest.chillingBreath"));
        assertTrue("Twilight Forest ghastTear detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("twilightforest.ghastTear"));
        assertTrue("Twilight Forest acid_rain detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("twilightforest.acid_rain"));
        assertTrue("Alex's Caves tremorzilla_beam detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("tremorzilla_beam"));
        assertTrue("Alex's Caves acid detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("acid"));
        assertTrue("Alex's Caves radiation detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("radiation"));
        assertTrue("Iron's Spellbooks dragon_breath_pool detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("dragon_breath_pool"));
        assertTrue("Iron's Spellbooks fire_field detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("fire_field"));
        assertTrue("Iron's Spellbooks poison_cloud detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("poison_cloud"));
        assertFalse("mob melee not detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("mob"));
        assertFalse("Twilight Forest hydraBite not detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("twilightforest.hydraBite"));
        assertFalse("Alex's Caves forsaken_sonic_boom not detected as DoT", DmzScalingHelpers.isContinuousDotMsgId("forsaken_sonic_boom"));
        float dotCapped = DmzScalingHelpers.applyPostDefenseSoftCap(90.0f, 6.0f, 400.0f, 0.08);
        assertNear("Dragon breath DoT capped at 8% of 400 HP = 32", dotCapped, 32.0, 0.01);

        // 9. Scaled Boss Mechanics: Ender Dragon End Crystal Heal & Wither Passive Regen
        float crystalBonus = DmzScalingHelpers.computeBonusCrystalHealPer10Ticks(100.0, 20000.0f, 0.65, 0.012);
        assertTrue("Scaled Dragon crystal bonus heal > 50 HP per 10 ticks", crystalBonus > 50.0f && crystalBonus <= 119.0f);

        float witherHeal = DmzScalingHelpers.computeScaledWitherPassiveHeal(1.0f, 80.0, 24000.0f, 0.50, 0.005);
        assertTrue("Scaled Wither passive regen > 20 HP/s and <= 120 HP/s (0.5% cap)", witherHeal > 20.0f && witherHeal <= 120.0f);

        // 10. Story Difficulty Scaling (DMZ Easy/Normal/Hard + DMZ Ultra Beyond Hard + DMZ: OVERHAUL Nightmare/You Must DIE + LATER unselected)
        assertTrue("Difficulty scaling enabled by default", DmzScalingConfig.isEnableDifficultyScaling());
        assertTrue("Difficulty affects normal mobs by default", DmzScalingConfig.isDifficultyAffectsNormalMobs());
        assertTrue("Dual difficulty mode defaults to HIGHEST", "HIGHEST".equals(DmzScalingConfig.getDualDifficultyMode()));
        assertFalse("Overhaul prestige difficulty multiplier disabled by default", DmzScalingConfig.isIncludeOverhaulPrestigeDifficulty());

        // 10a. New World StatsData readiness classification (Bug #1 fix)
        assertTrue("isDataLoaded=true classifies as LOADED",
                DmzScalingHelpers.classifyPlayerDataState(true, false, false, 1, 20.0f) == DmzScalingHelpers.PlayerDataState.LOADED);
        assertTrue("New world created character (isDataLoaded=false, hasCreatedCharacter=true) classifies as NEW_WORLD_CHARACTER",
                DmzScalingHelpers.classifyPlayerDataState(false, true, false, 1, 20.0f) == DmzScalingHelpers.PlayerDataState.NEW_WORLD_CHARACTER);
        assertTrue("New world chosen difficulty (isDataLoaded=false, difficultyChosen=true) classifies as NEW_WORLD_CHARACTER",
                DmzScalingHelpers.classifyPlayerDataState(false, false, true, 1, 20.0f) == DmzScalingHelpers.PlayerDataState.NEW_WORLD_CHARACTER);
        assertTrue("New world progressed level (isDataLoaded=false, level=5) classifies as NEW_WORLD_CHARACTER",
                DmzScalingHelpers.classifyPlayerDataState(false, false, false, 5, 20.0f) == DmzScalingHelpers.PlayerDataState.NEW_WORLD_CHARACTER);
        assertTrue("New world progressed maxHP (isDataLoaded=false, maxHp=60) classifies as NEW_WORLD_CHARACTER",
                DmzScalingHelpers.classifyPlayerDataState(false, false, false, 1, 60.0f) == DmzScalingHelpers.PlayerDataState.NEW_WORLD_CHARACTER);
        assertTrue("Brand new player without character or difficulty classifies as NOT_CREATED",
                DmzScalingHelpers.classifyPlayerDataState(false, false, false, 1, 20.0f) == DmzScalingHelpers.PlayerDataState.NOT_CREATED);
        assertTrue("NEW_WORLD_CHARACTER is ready for scaling",
                DmzScalingHelpers.PlayerDataState.NEW_WORLD_CHARACTER.isReadyForScaling());
        assertFalse("NOT_CREATED is not ready for scaling",
                DmzScalingHelpers.PlayerDataState.NOT_CREATED.isReadyForScaling());

        DmzScalingHelpers.DifficultyScale diffUnselected = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                false, "NORMAL", 1.0, 1.0, false, 2.0, 1.5, false, "standard", 1.0, 1.0);
        assertFalse("Unselected (neither Story nor Ultra chosen) marks chosen=false", diffUnselected.chosen());
        assertNear("Unselected HP stays 1.0x", diffUnselected.hpMultiplier(), 1.0, 0.001);
        assertNear("Unselected DMG stays 1.0x", diffUnselected.damageMultiplier(), 1.0, 0.001);

        // 10b. Dual difficulty independent evaluation across HIGHEST, STACK, STORY_ONLY, ULTRA_ONLY (Bug #2 fix)
        DmzScalingHelpers.DifficultyBreakdown ultraOnlyNoStory = DmzScalingHelpers.evaluateDualDifficulty(
                false, "NORMAL", 1.0, 1.0, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5, "HIGHEST", 1.0);
        assertTrue("Ultra Instinct works even when DMZ Story is Not Selected (HIGHEST)", ultraOnlyNoStory.effective().chosen());
        assertNear("Not Selected + Ultra Instinct HP = 4.60x", ultraOnlyNoStory.effective().hpMultiplier(), 4.60, 0.001);
        assertNear("Not Selected + Ultra Instinct DMG = 2.25x", ultraOnlyNoStory.effective().damageMultiplier(), 2.25, 0.001);

        DmzScalingHelpers.DifficultyBreakdown normalPlusUltraHighest = DmzScalingHelpers.evaluateDualDifficulty(
                true, "NORMAL", 1.0, 1.0, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5, "HIGHEST", 1.0);
        assertNear("Normal Story + Ultra Instinct in HIGHEST uses Ultra 4.60x HP", normalPlusUltraHighest.effective().hpMultiplier(), 4.60, 0.001);
        assertNear("Normal Story + Ultra Instinct in HIGHEST uses Ultra 2.25x DMG", normalPlusUltraHighest.effective().damageMultiplier(), 2.25, 0.001);

        DmzScalingHelpers.DifficultyBreakdown nightmarePlusUltraStack = DmzScalingHelpers.evaluateDualDifficulty(
                true, "NIGHTMARE", 4.0, 2.5, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5, "STACK", 1.0);
        assertNear("Nightmare + Ultra Instinct in STACK multiplies HP = 9.20x", nightmarePlusUltraStack.effective().hpMultiplier(), 9.20, 0.001);
        assertNear("Nightmare + Ultra Instinct in STACK multiplies DMG = 3.75x", nightmarePlusUltraStack.effective().damageMultiplier(), 3.75, 0.001);
        assertTrue("STACK label combines Story + Ultra", "Nightmare + Ultra Instinct".equals(nightmarePlusUltraStack.effective().label()));

        DmzScalingHelpers.DifficultyBreakdown storyOnlyMode = DmzScalingHelpers.evaluateDualDifficulty(
                true, "NIGHTMARE", 4.0, 2.5, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5, "STORY_ONLY", 1.0);
        assertNear("STORY_ONLY ignores Ultra HP and keeps Nightmare 4.0x", storyOnlyMode.effective().hpMultiplier(), 4.0, 0.001);
        assertNear("STORY_ONLY ignores Ultra DMG and keeps Nightmare 2.5x", storyOnlyMode.effective().damageMultiplier(), 2.5, 0.001);

        DmzScalingHelpers.DifficultyBreakdown storyOnlyUnselected = DmzScalingHelpers.evaluateDualDifficulty(
                false, "NORMAL", 1.0, 1.0, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5, "STORY_ONLY", 1.0);
        assertFalse("STORY_ONLY stays unselected when Story not chosen even if Ultra is set", storyOnlyUnselected.effective().chosen());

        DmzScalingHelpers.DifficultyBreakdown ultraOnlyMode = DmzScalingHelpers.evaluateDualDifficulty(
                true, "YOU_MUST_DIE", 8.0, 5.0, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5, "ULTRA_ONLY", 1.0);
        assertNear("ULTRA_ONLY ignores You Must DIE and uses Ultra Instinct 4.60x HP", ultraOnlyMode.effective().hpMultiplier(), 4.60, 0.001);
        assertNear("ULTRA_ONLY ignores You Must DIE and uses Ultra Instinct 2.25x DMG", ultraOnlyMode.effective().damageMultiplier(), 2.25, 0.001);

        DmzScalingHelpers.DifficultyBreakdown ultraOnlyStandard = DmzScalingHelpers.evaluateDualDifficulty(
                true, "HARD", 2.0, 1.5, 2.0, 1.5, false, "standard", 1.0, 1.0, "ULTRA_ONLY", 1.0);
        assertFalse("ULTRA_ONLY stays unselected when Ultra tier is Standard", ultraOnlyStandard.effective().chosen());

        DmzScalingHelpers.DifficultyBreakdown withPrestige = DmzScalingHelpers.evaluateDualDifficulty(
                true, "HARD", 2.0, 1.5, 2.0, 1.5, false, "standard", 1.0, 1.0, "HIGHEST", 1.5);
        assertNear("Overhaul Prestige 1.5x multiplies Hard HP 2.0 -> 3.0x", withPrestige.effective().hpMultiplier(), 3.0, 0.001);
        assertNear("Overhaul Prestige 1.5x multiplies Hard DMG 1.5 -> 2.25x", withPrestige.effective().damageMultiplier(), 2.25, 0.001);
        assertTrue("Unknown dualDifficultyMode normalizes to HIGHEST",
                "HIGHEST".equals(DmzScalingHelpers.normalizeDualDifficultyMode("invalid_mode")));

        DmzScalingHelpers.DifficultyScale diffEasy = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "EASY", 0.75, 0.5, false, 2.0, 1.5, false, "standard", 1.0, 1.0);
        assertNear("Easy HP 0.75x", diffEasy.hpMultiplier(), 0.75, 0.001);
        assertNear("Easy DMG 0.50x", diffEasy.damageMultiplier(), 0.50, 0.001);

        DmzScalingHelpers.DifficultyScale diffHard = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "HARD", 2.0, 1.5, true, 2.0, 1.5, false, "standard", 1.0, 1.0);
        assertNear("Hard HP 2.0x", diffHard.hpMultiplier(), 2.0, 0.001);
        assertNear("Hard DMG 1.5x", diffHard.damageMultiplier(), 1.5, 0.001);

        DmzScalingHelpers.DifficultyScale diffExtreme = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "HARD", 2.0, 1.5, true, 2.0, 1.5, true, "extreme", 1.55, 1.25);
        assertTrue("Extreme label shows DMZ Ultra", "Extreme (DMZ Ultra)".equals(diffExtreme.label()));
        assertNear("Extreme HP 2.0 * 1.55 = 3.10x", diffExtreme.hpMultiplier(), 3.10, 0.001);
        assertNear("Extreme DMG 1.5 * 1.25 = 1.875x", diffExtreme.damageMultiplier(), 1.875, 0.001);

        DmzScalingHelpers.DifficultyScale diffUI = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "HARD", 2.0, 1.5, true, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5);
        assertTrue("Ultra Instinct label shows DMZ Ultra", "Ultra Instinct (DMZ Ultra)".equals(diffUI.label()));
        assertNear("Ultra Instinct HP 2.0 * 2.3 = 4.60x", diffUI.hpMultiplier(), 4.60, 0.001);
        assertNear("Ultra Instinct DMG 1.5 * 1.5 = 2.25x", diffUI.damageMultiplier(), 2.25, 0.001);

        DmzScalingHelpers.DifficultyScale diffNightmare = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "NIGHTMARE", 4.0, 2.5, true, 2.0, 1.5, false, "standard", 1.0, 1.0);
        assertTrue("Nightmare label", "Nightmare".equals(diffNightmare.label()));
        assertNear("Nightmare HP 4.0x", diffNightmare.hpMultiplier(), 4.0, 0.001);
        assertNear("Nightmare DMG 2.5x", diffNightmare.damageMultiplier(), 2.5, 0.001);

        DmzScalingHelpers.DifficultyScale diffNightmarePlusUI = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "NIGHTMARE", 4.0, 2.5, true, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5);
        assertNear("Nightmare + UI uses max(4.0, 4.6) = 4.6x (no double multiply!)", diffNightmarePlusUI.hpMultiplier(), 4.6, 0.001);
        assertNear("Nightmare + UI uses max(2.5, 2.25) = 2.5x", diffNightmarePlusUI.damageMultiplier(), 2.5, 0.001);

        DmzScalingHelpers.DifficultyScale diffYmd = DmzScalingHelpers.combineStoryAndUltraDifficulty(
                true, "YOU_MUST_DIE", 8.0, 5.0, true, 2.0, 1.5, true, "ultra_instinct", 2.3, 1.5);
        assertTrue("You Must DIE label preserved", "You Must DIE".equals(diffYmd.label()));
        assertNear("You Must DIE HP 8.0x", diffYmd.hpMultiplier(), 8.0, 0.001);
        assertNear("You Must DIE DMG 5.0x", diffYmd.damageMultiplier(), 5.0, 0.001);

        // End-to-end scaling effect on Mobs and Bosses across difficulties
        DmzScalingHelpers.PlayerBasePower pNormal = new DmzScalingHelpers.PlayerBasePower(200, 600.0, 100.0, DmzScalingHelpers.DifficultyScale.NORMAL);
        DmzScalingHelpers.PlayerBasePower pUnselected = new DmzScalingHelpers.PlayerBasePower(200, 600.0, 100.0, diffUnselected);
        DmzScalingHelpers.PlayerBasePower pEasy = new DmzScalingHelpers.PlayerBasePower(200, 600.0, 100.0, diffEasy);
        DmzScalingHelpers.PlayerBasePower pHard = new DmzScalingHelpers.PlayerBasePower(200, 600.0, 100.0, diffHard);
        DmzScalingHelpers.PlayerBasePower pYmd = new DmzScalingHelpers.PlayerBasePower(200, 600.0, 100.0, diffYmd);

        DmzScalingHelpers.ComputedScaling dNorm = DmzScalingHelpers.computeVanillaBossScaling(200.0, pNormal, false);
        DmzScalingHelpers.ComputedScaling dUnsel = DmzScalingHelpers.computeVanillaBossScaling(200.0, pUnselected, false);
        DmzScalingHelpers.ComputedScaling dEasy = DmzScalingHelpers.computeVanillaBossScaling(200.0, pEasy, false);
        DmzScalingHelpers.ComputedScaling dHard = DmzScalingHelpers.computeVanillaBossScaling(200.0, pHard, false);
        DmzScalingHelpers.ComputedScaling dYmd = DmzScalingHelpers.computeVanillaBossScaling(200.0, pYmd, true);

        assertNear("Unselected Dragon matches Normal HP exactly", dUnsel.hpMultiplier(), dNorm.hpMultiplier(), 0.001);
        assertNear("Unselected Dragon matches Normal DMG exactly", dUnsel.damageMultiplier(), dNorm.damageMultiplier(), 0.001);
        assertNear("Easy Dragon scales HP by 0.75x", dEasy.hpMultiplier(), dNorm.hpMultiplier() * 0.75, 0.01);
        assertNear("Easy Dragon scales DMG by 0.50x", dEasy.damageMultiplier(), dNorm.damageMultiplier() * 0.50, 0.01);
        assertNear("Hard Dragon scales HP by 2.0x", dHard.hpMultiplier(), dNorm.hpMultiplier() * 2.0, 0.01);
        assertNear("Hard Dragon scales DMG by 1.5x", dHard.damageMultiplier(), dNorm.damageMultiplier() * 1.5, 0.01);
        assertNear("You Must DIE Dragon scales HP by 8.0x", dYmd.hpMultiplier(), dNorm.hpMultiplier() * 8.0, 0.01);
        assertNear("You Must DIE Dragon scales DMG by 5.0x", dYmd.damageMultiplier(), dNorm.damageMultiplier() * 5.0, 0.01);

        // Normal mob difficulty scaling (dampened 0.25x weight + hard-capped; Easy stays >= 1.0x, Hard = 1.25x, YMD Lv.200 <= 6.0x)
        DmzScalingHelpers.ComputedScaling mobNorm = DmzScalingHelpers.computeVanillaMobScaling(pNormal);
        DmzScalingHelpers.ComputedScaling mobHard = DmzScalingHelpers.computeVanillaMobScaling(pHard);
        DmzScalingHelpers.ComputedScaling mobYmdLv200 = DmzScalingHelpers.computeVanillaMobScaling(pYmd);
        DmzScalingHelpers.ComputedScaling mobEasyLv1 = DmzScalingHelpers.computeVanillaMobScaling(
                new DmzScalingHelpers.PlayerBasePower(1, 20.0, 4.0, diffEasy));
        assertNear("Hard Mob HP uses dampened 1.25x of Normal Mob HP", mobHard.hpMultiplier(), mobNorm.hpMultiplier() * 1.25, 0.01);
        assertNear("You Must DIE Lv.200 Mob HP is capped at 6.0x (120 HP zombie)", mobYmdLv200.hpMultiplier(), 6.0, 0.01);
        assertTrue("Easy Lv1 Mob DMG never drops below 1.0x vanilla", mobEasyLv1.damageMultiplier() >= 1.0);

        // Party aggregation preserves hardest chosen difficulty in STRONGEST mode
        DmzScalingHelpers.PlayerBasePower partyDiff = DmzScalingHelpers.aggregatePartyPower(
                List.of(pUnselected, pYmd), "STRONGEST");
        assertTrue("STRONGEST party picks chosen You Must DIE difficulty over unselected",
                partyDiff.safeDifficulty().chosen() && "You Must DIE".equals(partyDiff.safeDifficulty().label()));

        // === v2.0 Task 1: Modular Config, Client Config & Presets (Review Focus #1) ===
        assertTrue("Empty progressionMode normalizes to SAGA_FIXED",
                "SAGA_FIXED".equals(DmzScalingConfig.normalizeProgressionMode("")));
        assertTrue("Lowercase saga_then_dynamic normalizes",
                "SAGA_THEN_DYNAMIC".equals(DmzScalingConfig.normalizeProgressionMode("saga_then_dynamic")));
        assertTrue("Invalid progressionMode falls back to SAGA_FIXED",
                "SAGA_FIXED".equals(DmzScalingConfig.normalizeProgressionMode("INVALID")));
        assertTrue("Invalid partyScalingMode falls back to WEAKEST",
                "WEAKEST".equals(DmzScalingConfig.normalizePartyScalingMode("UNKNOWN")));
        assertTrue("Lowercase strongest normalizes",
                "STRONGEST".equals(DmzScalingConfig.normalizePartyScalingMode("strongest")));
        assertTrue("FULL_INSTALLED_CHAIN normalizes",
                "FULL_INSTALLED_CHAIN".equals(DmzScalingConfig.normalizeSagaAnchorScope("FULL_INSTALLED_CHAIN")));
        assertTrue("Invalid sagaAnchorScope falls back to CORE_DMZ_CHAIN",
                "CORE_DMZ_CHAIN".equals(DmzScalingConfig.normalizeSagaAnchorScope("bad")));
        assertTrue("Lowercase world firstKillScope normalizes",
                "WORLD".equals(DmzScalingConfig.normalizeFirstKillScope("world")));
        assertTrue("Null firstKillScope falls back to PER_PLAYER",
                "PER_PLAYER".equals(DmzScalingConfig.normalizeFirstKillScope(null)));
        assertTrue("Negative min contribution ratio clamps safely",
                DmzScalingConfig.clampRatio(-0.5, 0.15) == 0.0);
        assertTrue("Allowed boss namespaces includes noeabosses and dmzsparking",
                DmzScalingConfig.DEFAULT_ALLOWED_BOSS_NAMESPACES.contains("noeabosses")
                        && DmzScalingConfig.DEFAULT_ALLOWED_BOSS_NAMESPACES.contains("dmzsparking"));
        assertTrue("Invalid client HUD mode normalizes to DMZ_NATIVE",
                "DMZ_NATIVE".equals(DmzScalingClientConfig.normalizeHudDisplayMode("invalid_hud")));
        assertTrue("MINIMAL_ACTIONBAR client HUD mode normalizes",
                "MINIMAL_ACTIONBAR".equals(DmzScalingClientConfig.normalizeHudDisplayMode("minimal_actionbar")));
        assertTrue("Preset parse anime succeeds",
                PresetManager.parse("anime").orElse(null) == PresetManager.Preset.ANIME);
        assertNear("Casual preset sagaMultiplier == 0.65",
                PresetManager.valuesFor(PresetManager.Preset.CASUAL).sagaMultiplier(), 0.65, 0.001);
        assertTrue("Hardcore preset uses SAGA_THEN_DYNAMIC",
                "SAGA_THEN_DYNAMIC".equals(PresetManager.valuesFor(PresetManager.Preset.HARDCORE).progressionMode()));

        // === v2.0 Task 2: Live Saga Benchmark Resolver, Profiles, Auto-Detect & Noea Compat (Review Focus #2) ===
        List<SagaBenchmarkResolver.SagaSnapshot> vanillaSnaps = List.of(
                new SagaBenchmarkResolver.SagaSnapshot("saiyan_saga", "", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(450, 39),
                        new SagaBenchmarkResolver.CombatQuestSample(3200, 180)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("frieza_saga", "saiyan_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(2652, 179),
                        new SagaBenchmarkResolver.CombatQuestSample(37570, 1768)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("android_saga", "frieza_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(59500, 2400),
                        new SagaBenchmarkResolver.CombatQuestSample(287000, 11700)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("buu_saga", "android_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(217000, 9000),
                        new SagaBenchmarkResolver.CombatQuestSample(770000, 32400)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("movies_saga", "", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(1540000, 64800)
                ))
        );
        SagaBenchmarks vanillaBench = SagaBenchmarkResolver.resolveFromSnapshots(
                vanillaSnaps, "CORE_DMZ_CHAIN", Set.of("movies_saga", "future_saga", "prestige_saga"), "buu_saga", "android_saga", false);
        assertTrue("Vanilla live benchmarks resolved", vanillaBench.resolvedFromLiveRegistry());
        assertNear("Vanilla Ender Dragon anchor = Buu start 217000", vanillaBench.finalStartHp(), 217000.0, 1.0);
        assertNear("Vanilla Wither anchor = Android start 59500", vanillaBench.penultimateStartHp(), 59500.0, 1.0);
        assertNear("Vanilla Final End HP = Kid Buu 770000", vanillaBench.finalEndHp(), 770000.0, 1.0);

        // Revamp + Sparking: CORE_DMZ_CHAIN picks Revamp Buu (425K, ignoring 21K Goten outlier); FULL picks Sparking Superhero
        List<SagaBenchmarkResolver.SagaSnapshot> revampSparkSnaps = List.of(
                new SagaBenchmarkResolver.SagaSnapshot("saiyan_saga", "classic_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(1140, 318)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("frieza_saga", "saiyan_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(15000, 3200)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("android_saga", "frieza_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(137000, 33400)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("buu_saga", "android_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(425000, 131000),
                        new SagaBenchmarkResolver.CombatQuestSample(2200000, 450000)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("gt_saga", "buu_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(1800000, 400000)
                )),
                new SagaBenchmarkResolver.SagaSnapshot("dmzsparking_s7_superhero", "gt_saga", List.of(
                        new SagaBenchmarkResolver.CombatQuestSample(6520000, 1500000)
                ))
        );
        SagaBenchmarks revampCoreBench = SagaBenchmarkResolver.resolveFromSnapshots(
                revampSparkSnaps, "CORE_DMZ_CHAIN", Set.of("movies_saga", "future_saga", "prestige_saga"), "buu_saga", "android_saga", true);
        assertNear("Revamp CORE_DMZ_CHAIN picks modified Buu 425000", revampCoreBench.finalStartHp(), 425000.0, 1.0);
        assertNear("Revamp CORE_DMZ_CHAIN picks modified Android 137000", revampCoreBench.penultimateStartHp(), 137000.0, 1.0);
        SagaBenchmarks fullChainBench = SagaBenchmarkResolver.resolveFromSnapshots(
                revampSparkSnaps, "FULL_INSTALLED_CHAIN", Set.of("movies_saga", "future_saga", "prestige_saga"), "buu_saga", "android_saga", true);
        assertNear("FULL_INSTALLED_CHAIN anchors Final Saga to Sparking 6.52M", fullChainBench.finalStartHp(), 6520000.0, 1.0);

        // Review Focus #2: Cyclic previousSaga graph and empty/talk-only sagas terminate cleanly and fall back
        List<SagaBenchmarkResolver.SagaSnapshot> cyclicSnaps = List.of(
                new SagaBenchmarkResolver.SagaSnapshot("a_saga", "b_saga", List.of()),
                new SagaBenchmarkResolver.SagaSnapshot("b_saga", "a_saga", List.of())
        );
        SagaBenchmarks fallbackBench = SagaBenchmarkResolver.resolveFromSnapshots(
                cyclicSnaps, "CORE_DMZ_CHAIN", Set.of(), "buu_saga", "android_saga", false);
        assertFalse("Cyclic talk-only sagas fall back cleanly", fallbackBench.resolvedFromLiveRegistry());
        assertTrue("Fallback Final HP > 100000", fallbackBench.finalStartHp() > 100000.0);

        // Universal #forge:bosses auto-detection & Noea/Cataclysm/Pet exclusions
        assertTrue("Unknown mod boss tagged #forge:bosses auto-detects as VANILLA_BOSS",
                EntityClassifier.classify("mowziesmobs:ferrous_wroughtnaut", true, true, false) == DmzScalingHelpers.ScalingTier.VANILLA_BOSS);
        assertTrue("Noea boss excluded from auto-detection",
                EntityClassifier.classify("noeabosses:beerus_boss", true, true, false) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("DMZ Sparking boss excluded from auto-detection",
                EntityClassifier.classify("dmzsparking:saga_beerus", true, true, false) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Cataclysm excluded when disabled even with #forge:bosses tag",
                EntityClassifier.classify("cataclysm:ignis", true, true, false) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Tamed/Companion entity excluded even with #forge:bosses tag",
                EntityClassifier.classify("iceandfire:fire_dragon", true, true, true) == DmzScalingHelpers.ScalingTier.NONE);
        assertTrue("Noea dimensions recognized",
                NoeaCompatBridge.isNoeaDimension("noeabosses:tournament_of_power")
                        && NoeaCompatBridge.isNoeaDimension("dmzsuper:space")
                        && !NoeaCompatBridge.isNoeaDimension("minecraft:the_end"));

        // Data-driven ProfileRegistry override test
        Map<String, com.google.gson.JsonObject> profileJsons = new LinkedHashMap<>();
        profileJsons.put("custom:test_boss", JsonParser.parseString(
                "{\"entity\":\"custom:test_boss\",\"tier\":\"VANILLA_BOSS\",\"sagaBand\":\"FINAL_SAGA_START\",\"hpMultiplier\":1.5,\"damageMultiplier\":1.2,\"tpMultiplier\":2.0}"
        ).getAsJsonObject());
        profileJsons.put("dim_overrides", JsonParser.parseString(
                "{\"dimensionOverrides\":{\"minecraft:the_nether\":{\"hpMultiplier\":1.25,\"damageMultiplier\":1.10}}}"
        ).getAsJsonObject());
        ProfileRegistry.clearAndLoadFromJsonMap(profileJsons);
        EntityProfile customProf = ProfileRegistry.getEntityProfile("custom:test_boss").orElse(null);
        assertTrue("ProfileRegistry loaded custom entity profile", customProf != null && customProf.sagaBand() == SagaBand.FINAL_SAGA_START);
        assertNear("ProfileRegistry entity hpMultiplier == 1.5", customProf.hpMultiplier(), 1.5, 0.001);
        assertNear("ProfileRegistry dimension HP override == 1.25", ProfileRegistry.getDimensionHpMultiplier("minecraft:the_nether"), 1.25, 0.001);
        ProfileRegistry.clearAndLoadFromJsonMap(Map.of());

        // === v2.0 Task 3: Dual Progression Engine, Transformation Balance & DEF Calibration (Review Focus #3) ===
        DmzScalingHelpers.PlayerBasePower pWeak20 = new DmzScalingHelpers.PlayerBasePower(20, 80.0, 12.0, DmzScalingHelpers.DifficultyScale.NORMAL);
        DmzScalingHelpers.PlayerBasePower pVet500 = new DmzScalingHelpers.PlayerBasePower(500, 15000.0, 6000.0, diffHard);
        DmzScalingHelpers.PlayerBasePower aggWeak = ScalingEngine.aggregatePartyPower(List.of(pVet500, pWeak20), "WEAKEST");
        assertTrue("WEAKEST party mode picks Lv.20 player", aggWeak.dmzLevel() == 20);
        assertNear("WEAKEST party mode keeps weaker player difficulty", aggWeak.safeDifficulty().hpMultiplier(), 1.0, 0.001);

        // SAGA_FIXED at Level 1: Ender Dragon MUST stay at Buu-start Saga HP (180K Pure DMZ / 425K Revamp)
        SagaBenchmarks pureFallback = SagaBenchmarks.defaultFallback(false);
        SagaBenchmarks revampFallback = SagaBenchmarks.defaultFallback(true);
        DmzScalingHelpers.PlayerBasePower lv1Normal = new DmzScalingHelpers.PlayerBasePower(1, 20.0, 4.0, DmzScalingHelpers.DifficultyScale.NORMAL);
        ScalingEngine.ScalingResult dragonLv1Fixed = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:ender_dragon", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 200.0, 10.0,
                SagaBand.FINAL_SAGA_START, pureFallback, EntityProfile.NONE, "minecraft:the_end",
                lv1Normal, 1, true, 1.0, false, "SAGA_FIXED"
        ));
        assertNear("SAGA_FIXED Ender Dragon Lv.1 Normal = 180K HP", dragonLv1Fixed.targetHp(), 180_000.0, 10.0);

        ScalingEngine.ScalingResult dragonLv1Hard = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:ender_dragon", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 200.0, 10.0,
                SagaBand.FINAL_SAGA_START, pureFallback, EntityProfile.NONE, "minecraft:the_end",
                new DmzScalingHelpers.PlayerBasePower(1, 20.0, 4.0, diffHard), 1, true, 1.0, false, "SAGA_FIXED"
        ));
        assertNear("SAGA_FIXED Ender Dragon Lv.1 Hard (2x) = 360K HP", dragonLv1Hard.targetHp(), 360_000.0, 10.0);

        ScalingEngine.ScalingResult dragonRevampFixed = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:ender_dragon", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 200.0, 10.0,
                SagaBand.FINAL_SAGA_START, revampFallback, EntityProfile.NONE, "minecraft:the_end",
                lv1Normal, 1, true, 1.0, true, "SAGA_FIXED"
        ));
        assertNear("SAGA_FIXED Ender Dragon with Revamp = 425K HP", dragonRevampFixed.targetHp(), 425_000.0, 10.0);

        // SAGA_THEN_DYNAMIC co-op precedence: if ANY participant lacks first-kill -> SAGA_FIXED; else dynamic rematch >= floor
        DmzScalingHelpers.PlayerBasePower endgameVet = new DmzScalingHelpers.PlayerBasePower(1000, 100_000.0, 40_000.0, DmzScalingHelpers.DifficultyScale.NORMAL);
        ScalingEngine.ScalingResult coopFirstKill = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:ender_dragon", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 200.0, 10.0,
                SagaBand.FINAL_SAGA_START, pureFallback, EntityProfile.NONE, "minecraft:the_end",
                endgameVet, 2, true, 1.0, true, "SAGA_THEN_DYNAMIC"
        ));
        assertTrue("Co-op with 1st-kill newcomer stays SAGA_FIXED", "SAGA_FIXED".equals(coopFirstKill.effectiveMode()));

        ScalingEngine.ScalingResult soloRematch = ScalingEngine.computeEntityScaling(new ScalingEngine.ScalingContext(
                "minecraft:ender_dragon", DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 200.0, 10.0,
                SagaBand.FINAL_SAGA_START, pureFallback, EntityProfile.NONE, "minecraft:the_end",
                endgameVet, 1, false, 1.0, true, "SAGA_THEN_DYNAMIC"
        ));
        assertTrue("Rematch switches to DYNAMIC_REMATCH", "DYNAMIC_REMATCH".equals(soloRematch.effectiveMode()));
        assertTrue("Rematch scales dynamically above Saga floor (40k * 45 = 1.8M > 180k)", soloRematch.targetHp() > 1_500_000.0);

        // Light Sublinear Transformation Balance & Mid-Fight Dampener (Review Focus #3)
        assertNear("Form 1.0x -> 1.00x", TransformationBalance.computeSublinearFormFactor(1.0, 0.45, 0.35, 3.0), 1.0, 0.001);
        assertNear("Form 2.0x (SSJ1) -> 1.35x", TransformationBalance.computeSublinearFormFactor(2.0, 0.45, 0.35, 3.0), 1.35, 0.01);
        double f20 = TransformationBalance.computeSublinearFormFactor(20.0, 0.45, 0.35, 3.0);
        assertTrue("Form 20.0x -> ~2.32x (between 2.2 and 2.5)", f20 > 2.2 && f20 < 2.5);
        assertNear("Fixed mode threshold 3.0 leaves SSJ2 (2.5x) untouched",
                TransformationBalance.computeFixedModeFormFactor(2.5, 3.0, 0.45, 0.20, 3.0), 1.0, 0.001);
        assertTrue("Fixed mode dampens 20x Sparking form above threshold",
                TransformationBalance.computeFixedModeFormFactor(20.0, 3.0, 0.45, 0.20, 3.0) > 1.3);
        float damp = TransformationBalance.computeMidFightExcessDampener(1.0, f20);
        assertNear("Mid-fight transform dampener == locked/current", damp, 1.0 / f20, 0.01);

        // DEF-Aware binary search & Stage 2 under-leveled danger guard (Review Focus #3)
        double solvedRaw = DefCalibrationMath.solvePreMitigationRawDamage(
                1000.0, 10.0, 100_000.0, raw -> Math.max(1.0, raw * 0.25 - 500.0));
        assertNear("DEF binary search solves raw ~= 6000 for post-DEF 1000", solvedRaw, 6000.0, 60.0);
        float lethalLv1 = DefCalibrationMath.applyStage2SoftCap(5000.0f, 10.0f, 20.0f, 0.28, true, 4.0);
        assertNear("Lv.1 player vs Buu boss bypasses soft cap (lethal 5000 dmg)", lethalLv1, 5000.0f, 0.01);
        float guardedSage = DefCalibrationMath.applyStage2SoftCap(9000.0f, 10.0f, 25000.0f, 0.28, true, 4.0);
        assertNear("Saga-tier player (25K HP) protected by 28% soft cap (7000 dmg)", guardedSage, 7000.0f, 0.01);

        // Mid-fight co-op join HP-ratio preservation
        assertNear("Mid-fight co-op join keeps 80% HP bar ratio",
                ScalingEngine.computeMidFightCoopJoinNewHealth(144_000f, 180_000f, 243_000f), 194_400f, 1.0);

        // === v2.0 Task 4: First-Kill Persistence & Per-Player DMZ Ki Flight Seal (Review Focus #4) ===
        java.util.UUID playerA = java.util.UUID.fromString("00000000-0000-0000-0000-000000000001");
        java.util.UUID playerB = java.util.UUID.fromString("00000000-0000-0000-0000-000000000002");
        FirstKillProgressData fkData = new FirstKillProgressData();
        assertTrue("First markFirstKill for playerA returns true (newly unlocked)",
                fkData.markFirstKill(playerA, "minecraft:ender_dragon"));
        assertFalse("Duplicate markFirstKill for playerA returns false",
                fkData.markFirstKill(playerA, "minecraft:ender_dragon"));
        assertTrue("PER_PLAYER scope: playerA unlocked",
                fkData.hasFirstKill(playerA, "minecraft:ender_dragon", "PER_PLAYER"));
        assertFalse("PER_PLAYER scope: playerB still locked",
                fkData.hasFirstKill(playerB, "minecraft:ender_dragon", "PER_PLAYER"));
        assertTrue("WORLD scope: playerB unlocked when playerA defeated boss",
                fkData.hasFirstKill(playerB, "minecraft:ender_dragon", "WORLD"));

        // NBT serialization roundtrip
        CompoundTag fkSaved = fkData.m_7176_(new CompoundTag());
        FirstKillProgressData fkReloaded = FirstKillProgressData.load(fkSaved);
        assertTrue("NBT reload preserves playerA first-kill",
                fkReloaded.hasFirstKill(playerA, "minecraft:ender_dragon", "PER_PLAYER"));
        assertFalse("NBT reload keeps playerB locked",
                fkReloaded.hasFirstKill(playerB, "minecraft:ender_dragon", "PER_PLAYER"));

        // Review Focus #4: Dedicated-Server per-player split in The End
        FlightSealManager.SealEvaluation endA = FlightSealManager.evaluateSeal(
                playerA, "minecraft:the_end", 0, 70, 0, false, true, "PER_PLAYER",
                boss -> fkReloaded.hasFirstKill(playerA, boss, "PER_PLAYER"), List.of(), 72.0, 40.0);
        FlightSealManager.SealEvaluation endB = FlightSealManager.evaluateSeal(
                playerB, "minecraft:the_end", 0, 70, 0, false, true, "PER_PLAYER",
                boss -> fkReloaded.hasFirstKill(playerB, boss, "PER_PLAYER"), List.of(), 72.0, 40.0);
        assertTrue("Dedicated server The End: Player A (unlocked) flies freely", endA.type() == FlightSealManager.SealType.NONE);
        assertTrue("Dedicated server The End: Player B (locked) is DIMENSION_END sealed",
                endB.type() == FlightSealManager.SealType.DIMENSION_END && "minecraft:ender_dragon".equals(endB.bossEntityId()));

        // Review Focus #4: Underground Warden at Y=-50 MUST NOT seal surface flyer at Y=+70
        FlightSealManager.ActiveDomainBoss deepWarden = new FlightSealManager.ActiveDomainBoss(
                java.util.UUID.randomUUID(), "minecraft:warden", "Warden", "minecraft:overworld", 0.0, -50.0, 0.0);
        FlightSealManager.SealEvaluation wardenNearby = FlightSealManager.evaluateSeal(
                playerB, "minecraft:overworld", 15.0, -45.0, 15.0, false, true, "PER_PLAYER",
                boss -> false, List.of(deepWarden), 72.0, 40.0);
        FlightSealManager.SealEvaluation wardenSurface = FlightSealManager.evaluateSeal(
                playerB, "minecraft:overworld", 15.0, 70.0, 15.0, false, true, "PER_PLAYER",
                boss -> false, List.of(deepWarden), 72.0, 40.0);
        assertTrue("Nearby Warden seals flight (BOSS_DOMAIN)", wardenNearby.type() == FlightSealManager.SealType.BOSS_DOMAIN);
        assertTrue("Underground Warden does NOT seal surface player 120 blocks above", wardenSurface.type() == FlightSealManager.SealType.NONE);

        // Creative exemption & Noea dimension exemption & non-domain aerial dragon exemption
        FlightSealManager.SealEvaluation creativeEnd = FlightSealManager.evaluateSeal(
                playerB, "minecraft:the_end", 0, 70, 0, true, true, "PER_PLAYER",
                boss -> false, List.of(), 72.0, 40.0);
        assertTrue("Creative/Spectator player is never sealed", creativeEnd.type() == FlightSealManager.SealType.NONE);
        FlightSealManager.SealEvaluation noeaDim = FlightSealManager.evaluateSeal(
                playerB, "noeabosses:tournament_of_power", 0, 70, 0, false, true, "PER_PLAYER",
                boss -> false, List.of(new FlightSealManager.ActiveDomainBoss(
                        java.util.UUID.randomUUID(), "minecraft:wither", "Wither", "noeabosses:tournament_of_power", 0, 70, 0)),
                72.0, 40.0);
        assertTrue("Noea arena dimension is never flight-sealed", noeaDim.type() == FlightSealManager.SealType.NONE);
        FlightSealManager.SealEvaluation iceFireAerial = FlightSealManager.evaluateSeal(
                playerB, "minecraft:overworld", 0, 70, 0, false, true, "PER_PLAYER",
                boss -> false, List.of(new FlightSealManager.ActiveDomainBoss(
                        java.util.UUID.randomUUID(), "iceandfire:fire_dragon", "Fire Dragon", "minecraft:overworld", 0, 70, 0)),
                72.0, 40.0);
        assertTrue("Aerial Ice & Fire dragon does not emit domain flight seal", iceFireAerial.type() == FlightSealManager.SealType.NONE);

        fkReloaded.resetPlayer(playerA, "all");
        assertFalse("resetPlayer clears playerA unlocks", fkReloaded.hasFirstKill(playerA, "minecraft:ender_dragon", "PER_PLAYER"));

        // === v2.0 Task 5: Anti-Carry Damage Contribution Tracker & DMZ TP Rewards (Review Focus #5) ===
        DamageContributionTracker tracker = new DamageContributionTracker();
        java.util.UUID bossOverkill = java.util.UUID.randomUUID();
        tracker.recordDamage(bossOverkill, playerA, 179_000.0, 180_000.0);
        // Review Focus #5: Endgame late-arriver hits for 500,000 when only 1,000 HP remains!
        tracker.recordDamage(bossOverkill, playerB, 500_000.0, 1_000.0);
        List<DamageContributionTracker.PlayerContribution> okContribs =
                tracker.evaluateContributions(bossOverkill, 180_000.0, 0.15, 0.05);
        assertTrue("Overkill clamping preserves playerA as rank #1",
                okContribs.size() == 2 && okContribs.get(0).playerId().equals(playerA) && okContribs.get(0).qualified());
        assertNear("Overkill clamping caps playerB to 1000 dmg (not 500K)", okContribs.get(1).damageDealt(), 1_000.0, 0.01);
        assertFalse("Late overkill striker (0.56%) does NOT qualify for anti-carry unlock/TP", okContribs.get(1).qualified());

        // Duo carry test: veteran deals 179,500, leech deals 500 -> leech unqualified
        java.util.UUID bossCarry = java.util.UUID.randomUUID();
        tracker.recordDamage(bossCarry, playerA, 179_500.0, 180_000.0);
        tracker.recordDamage(bossCarry, playerB, 500.0, 500.0);
        List<DamageContributionTracker.PlayerContribution> carryContribs =
                tracker.evaluateContributions(bossCarry, 180_000.0, 0.15, 0.05);
        assertTrue("Veteran qualifies in duo", carryContribs.get(0).qualified());
        assertFalse("Level 1 leech (0.28%) fails anti-carry 15% gate", carryContribs.get(1).qualified());

        // Legit 4-player party (25% each >= 15%) -> all 4 qualify
        java.util.UUID bossRaid4 = java.util.UUID.randomUUID();
        for (int i = 0; i < 4; i++) {
            tracker.recordDamage(bossRaid4, java.util.UUID.randomUUID(), 45_000.0, 180_000.0);
        }
        List<DamageContributionTracker.PlayerContribution> raid4 = tracker.evaluateContributions(bossRaid4, 180_000.0, 0.15, 0.05);
        assertTrue("All 4 legit fighters (25% each) qualify",
                raid4.size() == 4 && raid4.stream().allMatch(DamageContributionTracker.PlayerContribution::qualified));

        // 6-player raid scales required share to max(0.05, 0.60/6) = 0.10
        java.util.UUID bossRaid6 = java.util.UUID.randomUUID();
        java.util.UUID lowLeech = java.util.UUID.randomUUID();
        for (int i = 0; i < 5; i++) {
            tracker.recordDamage(bossRaid6, java.util.UUID.randomUUID(), 35_000.0, 180_000.0);
        }
        tracker.recordDamage(bossRaid6, lowLeech, 5_000.0, 5_000.0);
        List<DamageContributionTracker.PlayerContribution> raid6 = tracker.evaluateContributions(bossRaid6, 180_000.0, 0.15, 0.05);
        assertNear("6-player raid threshold adjusts to 10%", raid6.get(0).requiredPercent(), 0.10, 0.001);
        assertFalse("2.7% leech in 6-player raid still fails 10% threshold",
                raid6.stream().filter(c -> c.playerId().equals(lowLeech)).findFirst().orElseThrow().qualified());

        // Non-combat kill (no recorded damage) produces empty contributions -> 0 TP
        assertTrue("Non-combat void kill has 0 contributors",
                tracker.evaluateContributions(java.util.UUID.randomUUID(), 180_000.0, 0.15, 0.05).isEmpty());

        // TP reward curve, First-Kill 2.0x bonus & anti-farm diminishing returns
        double rawTpBoss = TpRewardManager.computeBaseRawTp(DmzScalingHelpers.ScalingTier.VANILLA_BOSS, 180_000.0, 1.0);
        double rawTpMini = TpRewardManager.computeBaseRawTp(DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS, 15_000.0, 1.0);
        assertTrue("Boss raw TP > Mini-Boss raw TP > 0", rawTpBoss > rawTpMini && rawTpMini > 0.0);
        assertNear("Anti-farm 0 recent kills = 1.0x", TpRewardManager.computeAntiFarmFactor(0), 1.0, 0.001);
        assertNear("Anti-farm 1 recent kill = 0.5x", TpRewardManager.computeAntiFarmFactor(1), 0.50, 0.001);
        assertNear("Anti-farm 2 recent kills = 0.25x", TpRewardManager.computeAntiFarmFactor(2), 0.25, 0.001);
        assertNear("Anti-farm 3+ recent kills = 0.10x floor", TpRewardManager.computeAntiFarmFactor(5), 0.10, 0.001);
        int tpNormal = TpRewardManager.computePlayerFinalTp(rawTpBoss, 1.0, false, 2.0, 1.0, raw -> raw);
        int tpFirstKill = TpRewardManager.computePlayerFinalTp(rawTpBoss, 1.0, true, 2.0, 1.0, raw -> raw);
        assertNear("First-Kill TP bonus is 2.0x normal TP", tpFirstKill, tpNormal * 2.0, 2.0);

        // === v2.0 Task 6: Vanilla Boss Combat Overhaul & Ender Dragon Void Barrier ===
        double barrierHp = EnderDragonController.computeVoidBarrierHp(180_000.0, 770_000.0);
        assertNear("Void Barrier HP = max(50% dragon, 28% Kid Buu 770K) = 215,600", barrierHp, 215_600.0, 1.0);

        BossCombatState dState = new BossCombatState();
        // Giant 150K burst hit on 180K/180K dragon MUST clamp at 60% (108K remaining -> 72K damage dealt) and activate Phase II barrier
        EnderDragonController.BarrierHitOutcome p2Trigger = EnderDragonController.processDragonHit(
                dState, 180_000f, 180_000f, 150_000f, 770_000.0, 240);
        assertNear("Burst hit clamped at 60% HP threshold (72K dealt)", p2Trigger.hpDamageToDragon(), 72_000f, 1.0);
        assertTrue("Phase II triggered with active Void Barrier",
                p2Trigger.triggeredPhaseTransition() && p2Trigger.newPhase() == 2 && dState.getBarrierHp() > 200_000.0 && dState.getBarrierTicksRemaining() == 240);

        // Next 30K hit while barrier is active redirects 100% into barrier (0 HP damage to dragon, 30K barrier contribution!)
        EnderDragonController.BarrierHitOutcome shieldHit = EnderDragonController.processDragonHit(
                dState, 108_000f, 180_000f, 30_000f, 770_000.0, 240);
        assertNear("While Void Barrier active, Dragon HP takes 0 damage", shieldHit.hpDamageToDragon(), 0.0f, 0.001);
        assertNear("30K damage absorbed by Void Barrier", shieldHit.damageAbsorbedByBarrier(), 30_000.0, 0.01);
        assertFalse("Barrier not shattered yet after 30K", shieldHit.barrierShattered());

        // End-of-saga player shatters remaining barrier -> stagger window 60 ticks (3s) + 1.25x vulnerability
        EnderDragonController.BarrierHitOutcome shatter = EnderDragonController.processDragonHit(
                dState, 108_000f, 180_000f, 250_000f, 770_000.0, 240);
        assertTrue("Barrier shatters and grants 60-tick stagger window",
                shatter.barrierShattered() && dState.getBarrierHp() <= 0.0 && dState.getStaggerTicksRemaining() == 60);
        assertNear("Barrier absorption clamped to remaining barrier HP (no overkill leak)",
                shatter.damageAbsorbedByBarrier(), 185_600.0, 1.0);

        // Subsequent hit during stagger receives 1.25x bonus vulnerability
        EnderDragonController.BarrierHitOutcome staggeredHit = EnderDragonController.processDragonHit(
                dState, 108_000f, 180_000f, 10_000f, 770_000.0, 240);
        assertNear("Staggered Dragon takes 1.25x damage (12,500)", staggeredHit.hpDamageToDragon(), 12_500f, 1.0);

        // Phase III clamps at 25% HP (45K) and expires cleanly after 240 ticks with zero softlock
        EnderDragonController.BarrierHitOutcome p3Trigger = EnderDragonController.processDragonHit(
                dState, 95_500f, 180_000f, 200_000f, 770_000.0, 240);
        assertTrue("Phase III triggered at 25% HP", p3Trigger.triggeredPhaseTransition() && p3Trigger.newPhase() == 3);
        assertNear("Phase III burst clamped to 50,500 (leaves 45K = 25%)", p3Trigger.hpDamageToDragon(), 50_500f, 1.0);
        for (int t = 0; t < 240; t++) {
            dState.tickTimers();
        }
        assertTrue("Void Barrier auto-expires after 240 ticks (zero softlock)", dState.getBarrierHp() <= 0.0 && dState.getBarrierTicksRemaining() == 0);

        // === v2.0 Task 7: Network, DMZ HUD Formatting, Contribution State & OP Server Menu Visibility ===
        assertTrue("formatCompactNumber(180000) == 180K", "180K".equals(DmzHudAdapter.formatCompactNumber(180_000)));
        assertTrue("formatCompactNumber(1450000) == 1.45M", "1.45M".equals(DmzHudAdapter.formatCompactNumber(1_450_000)));
        assertTrue("formatCompactNumber(950) == 950", "950".equals(DmzHudAdapter.formatCompactNumber(950)));
        assertTrue("Singleplayer always shows Gameplay options",
                DmzConfigMenuBridge.shouldShowGameplayOptions(true, false));
        assertFalse("Dedicated server non-OP HIDES Gameplay options",
                DmzConfigMenuBridge.shouldShowGameplayOptions(false, false));
        assertTrue("Dedicated server OP >= 2 SHOWS Gameplay options",
                DmzConfigMenuBridge.shouldShowGameplayOptions(false, true));
        assertTrue("UpdateGameplayConfigC2S allows progressionMode",
                UpdateGameplayConfigC2S.isAllowedKey("progressionMode"));
        assertFalse("UpdateGameplayConfigC2S rejects unknown key",
                UpdateGameplayConfigC2S.isAllowedKey("arbitraryHackKey"));

        DmzScalingClientState.updateContribution(
                new BossContributionS2C(java.util.UUID.randomUUID(), "Ender Dragon", 108_000, 180_000,
                        28_000, 0.155, 0.15, true, 1, 2, 150_000, 215_600, 9),
                1000L
        );
        assertTrue("Contribution snapshot active within 3s window", DmzScalingClientState.getActiveContribution(3500L) != null);
        assertTrue("Contribution snapshot expires cleanly after 3s", DmzScalingClientState.getActiveContribution(5000L) == null);
        DmzScalingClientState.clearAll();

        // === v2.0 Task 8: Apotheosis 2.0 (Conditional Sparking Pool & Dynamic Rarity Invader Scaling) ===
        Map<ResourceLocation, JsonElement> sparkMap = new LinkedHashMap<>();
        sparkMap.put(new ResourceLocation("apotheosis", "dmz_extra/end_cooler"),
                JsonParser.parseString("{\"entity\":\"dragonminez:saga_cooler\",\"dimensions\":[\"minecraft:the_end\"]}"));
        sparkMap.put(new ResourceLocation("apotheosis", "dmz_sparking/sparking_goku_black"),
                JsonParser.parseString("{\"entity\":\"dmzsparking:saga_goku_black_rose\",\"dimensions\":[\"minecraft:the_end\"]}"));
        ApotheosisFilter.pruneSparkingEntries(sparkMap, false, true);
        assertFalse("Sparking invader pruned cleanly when dmzsparking is NOT loaded",
                sparkMap.containsKey(new ResourceLocation("apotheosis", "dmz_sparking/sparking_goku_black")));
        assertTrue("Core DMZ boss preserved when dmzsparking absent",
                sparkMap.containsKey(new ResourceLocation("apotheosis", "dmz_extra/end_cooler")));

        sparkMap.put(new ResourceLocation("apotheosis", "dmz_sparking/sparking_goku_black"),
                JsonParser.parseString("{\"entity\":\"dmzsparking:saga_goku_black_rose\",\"dimensions\":[\"minecraft:the_end\"]}"));
        ApotheosisFilter.pruneSparkingEntries(sparkMap, true, true);
        assertTrue("Sparking invader kept when dmzsparking IS loaded and enabled",
                sparkMap.containsKey(new ResourceLocation("apotheosis", "dmz_sparking/sparking_goku_black")));

        assertNear("Mythic rarity weight == 2.10", ApotheosisInvaderScaler.rarityWeightFor("mythic"), 2.10, 0.001);
        assertNear("Ancient rarity weight == 2.80", ApotheosisInvaderScaler.rarityWeightFor("ancient"), 2.80, 0.001);
        assertNear("Unknown rarity weight falls back to 1.0", ApotheosisInvaderScaler.rarityWeightFor("unknown"), 1.0, 0.001);
        DmzScalingHelpers.ComputedScaling invRare = ApotheosisInvaderScaler.computeInvaderScaling(250.0, pNormal, "rare", false);
        DmzScalingHelpers.ComputedScaling invAncient = ApotheosisInvaderScaler.computeInvaderScaling(250.0, pNormal, "ancient", false);
        assertTrue("Ancient Apotheosis invader scales higher HP than Rare invader",
                invAncient.hpMultiplier() > invRare.hpMultiplier() && invRare.hpMultiplier() >= 1.0);

        // === v2.0 Task 9: Event Orchestration Helpers & Cataclysm Cap Guard ===
        assertTrue("Cataclysm severe damage clamp detected (pre 5000 -> post 25)",
                VanillaScalingEvents.isSevereCataclysmDamageClamp("cataclysm:ignis", 5000.0f, 25.0f));
        assertFalse("Normal non-Cataclysm boss does not trigger Cataclysm clamp warning",
                VanillaScalingEvents.isSevereCataclysmDamageClamp("minecraft:ender_dragon", 5000.0f, 25.0f));
        assertFalse("Uncapped Cataclysm hit (pre 5000 -> post 4200) does not trigger warning",
                VanillaScalingEvents.isSevereCataclysmDamageClamp("cataclysm:ignis", 5000.0f, 4200.0f));

        // === v2.0 Task 10: v2.0 Commands Simulation Preview ===
        String simDragon = DmzScalingCommands.formatSimulationPreview(
                "minecraft:ender_dragon", 200.0, 10.0, pNormal, pureFallback, "minecraft:the_end", false);
        assertTrue("Simulation preview contains Ender Dragon HP & Saga Band",
                simDragon.contains("minecraft:ender_dragon") && simDragon.contains("Final Saga") && simDragon.contains("180K"));
        String simWither = DmzScalingCommands.formatSimulationPreview(
                "minecraft:wither", 300.0, 8.0, pNormal, pureFallback, "minecraft:overworld", false);
        assertTrue("Simulation preview contains Wither Penultimate Saga",
                simWither.contains("minecraft:wither") && simWither.contains("Penultimate Saga"));

        // === Final Review Fix Pass (RED -> GREEN) ===
        // Fix #1: Non-player damage (TNT/End Crystal/Noea companion with contributorId=null) MUST still route through Void Barrier & Phase Clamps
        assertTrue("Non-player damage on tracked boss routes through BossCombatManager (Void Barrier/clamps)",
                VanillaScalingEvents.shouldRouteBossCombatHurt(true, false, false));
        assertFalse("Tamed/companion entity does NOT route through BossCombatManager",
                VanillaScalingEvents.shouldRouteBossCombatHurt(true, true, true));

        // Fix #2: WORLD scope First-Kill only triggers newlyUnlocked=true on the FIRST world kill, not subsequent players
        FirstKillProgressData worldScopeFk = new FirstKillProgressData();
        assertTrue("WORLD scope: first player kill returns newlyUnlocked=true",
                worldScopeFk.markFirstKill(playerA, "minecraft:ender_dragon", "WORLD"));
        assertFalse("WORLD scope: second player kill on already-defeated boss returns newlyUnlocked=false",
                worldScopeFk.markFirstKill(playerB, "minecraft:ender_dragon", "WORLD"));
        assertTrue("PER_PLAYER scope: second player still unlocks their own First-Kill independently",
                worldScopeFk.markFirstKill(playerB, "minecraft:wither", "PER_PLAYER")
                        && worldScopeFk.markFirstKill(playerA, "minecraft:wither", "PER_PLAYER"));

        // Fix #3: Power Release == 0% must NOT collapse Base Offense to 4.0 (fall back to getMax*Damage / totalMult)
        assertNear("0% Power Release base melee recovers full 480.0 offense from getMaxMeleeDamage",
                DmzScalingHelpers.resolveBaseDamageAtFullRelease(1.0, 480.0, 1.0, 0, 1.0), 480.0, 0.01);
        assertNear("0% Power Release transformed melee (3x form) strips form back to 480.0",
                DmzScalingHelpers.resolveBaseDamageAtFullRelease(1.0, 1438.0, 3.0, 0, 1.0), 480.0, 0.01);
        assertNear("0% Power Release Ki (2x form) strips form back to 450.0",
                DmzScalingHelpers.resolveBaseDamageAtFullRelease(0.0, 900.0, 2.0, 0, 0.0), 450.0, 0.01);
        assertNear("50% Power Release normalizes rawNoForms cleanly to 480.0",
                DmzScalingHelpers.resolveBaseDamageAtFullRelease(240.5, 480.0, 1.0, 50, 1.0), 480.0, 0.01);
        assertNear("Debuffed totalMult (<1.0) never inflates base offense",
                DmzScalingHelpers.resolveBaseDamageAtFullRelease(1.0, 200.0, 0.5, 0, 1.0), 200.0, 0.01);

        // Playtest Fix #1: Dead / skeletal Ice & Fire dragon corpses MUST never be scaled
        assertTrue("Dead/skeletal dragon (modelDead=true) detected as corpse",
                EntityClassifier.isCorpseState(true, false, true, false, false, 0));
        assertTrue("Skeletal dragon (skeletal=true) detected as corpse",
                EntityClassifier.isCorpseState(true, false, false, false, true, 0));
        assertTrue("Dragon with deathStage > 0 detected as corpse",
                EntityClassifier.isCorpseState(true, false, false, false, false, 3));
        assertFalse("Living healthy dragon is NOT a corpse",
                EntityClassifier.isCorpseState(true, false, false, false, false, 0));

        // Playtest Fix #2: Dragon Breath / magic DoT MUST NEVER trigger under-leveled soft-cap bypass
        assertFalse("Dragon Breath DoT never bypasses Stage 2 soft cap even in SAGA_FIXED",
                VanillaScalingEvents.shouldAllowUnderleveledBypass(true, true, false));
        assertFalse("DMZ-DEF-bypassing magic damage never bypasses Stage 2 soft cap",
                VanillaScalingEvents.shouldAllowUnderleveledBypass(true, false, true));
        assertTrue("Normal physical SAGA_FIXED hit allows under-leveled danger bypass",
                VanillaScalingEvents.shouldAllowUnderleveledBypass(true, false, false));

        // Playtest Fix #3: Configurable Notification Card Position (minimap avoidance)
        assertTrue("Empty card position normalizes to DMZ_DEFAULT",
                "DMZ_DEFAULT".equals(DmzScalingClientConfig.normalizeNotificationCardPosition("")));
        assertTrue("Lowercase bottom_left normalizes to BOTTOM_LEFT",
                "BOTTOM_LEFT".equals(DmzScalingClientConfig.normalizeNotificationCardPosition("bottom_left")));
        assertTrue("Card position cycle DMZ_DEFAULT -> TOP_LEFT -> TOP_CENTER -> BOTTOM_LEFT -> BOTTOM_RIGHT -> TOP_RIGHT -> DMZ_DEFAULT",
                "TOP_LEFT".equals(DmzScalingClientConfig.nextNotificationCardPosition("DMZ_DEFAULT"))
                        && "TOP_CENTER".equals(DmzScalingClientConfig.nextNotificationCardPosition("TOP_LEFT"))
                        && "BOTTOM_LEFT".equals(DmzScalingClientConfig.nextNotificationCardPosition("TOP_CENTER"))
                        && "BOTTOM_RIGHT".equals(DmzScalingClientConfig.nextNotificationCardPosition("BOTTOM_LEFT"))
                        && "TOP_RIGHT".equals(DmzScalingClientConfig.nextNotificationCardPosition("BOTTOM_RIGHT"))
                        && "DMZ_DEFAULT".equals(DmzScalingClientConfig.nextNotificationCardPosition("TOP_RIGHT")));
        int[] tl = DmzScalingCardOverlay.computeCardXY("TOP_LEFT", 800, 450, 170, 42, 0);
        int[] br = DmzScalingCardOverlay.computeCardXY("BOTTOM_RIGHT", 800, 450, 170, 42, 0);
        assertTrue("TOP_LEFT anchor near left edge", tl[0] == 10 && tl[1] >= 10);
        assertTrue("BOTTOM_RIGHT anchor near bottom-right corner", br[0] == 800 - 170 - 10 && br[1] > 350);

        // Playtest Fix #4: Sparking/DMZ menu keys must NOT double-prefix gui.dragonminez.gui.*
        assertFalse("Menu option key does not start with 'gui.' (DMZ/Sparking prepends gui.dragonminez.)",
                DmzConfigMenuBridge.KEY_NOTIFICATIONS.startsWith("gui."));
        assertTrue("Menu option key starts with 'dmzscaling.'",
                DmzConfigMenuBridge.KEY_CARD_POSITION.startsWith("dmzscaling."));

        // Playtest Fix #5: End Crystal Void Barrier HP & Ki Beam ray-segment intersection
        assertNear("End Crystal Barrier HP on 180K Dragon = 2,700",
                EnderDragonController.computeEndCrystalBarrierHp(180_000.0), 2_700.0, 1.0);
        assertNear("End Crystal Barrier HP capped at 25,000 on 3.74M Dragon",
                EnderDragonController.computeEndCrystalBarrierHp(3_740_000.0), 25_000.0, 1.0);
        assertNear("Point directly on Ki beam segment has distanceSq == 0",
                EnderDragonController.distancePointToSegmentSq(5.0, 10.0, 0.0, 0.0, 10.0, 0.0, 20.0, 10.0, 0.0), 0.0, 0.001);
        assertNear("Point 2 blocks off Ki beam segment has distanceSq == 4",
                EnderDragonController.distancePointToSegmentSq(5.0, 12.0, 0.0, 0.0, 10.0, 0.0, 20.0, 10.0, 0.0), 4.0, 0.001);

        // Playtest Fix #6: Twilight Forest / Ice & Fire / Cataclysm DoT & DMZ-DEF-excluded magic coverage
        assertTrue("Twilight Forest chilling_breath / hydra_fire / ghast_tear recognized as DoT",
                DmzScalingHelpers.isContinuousDotMsgId("chilling_breath")
                        && DmzScalingHelpers.isContinuousDotMsgId("hydra_fire")
                        && DmzScalingHelpers.isContinuousDotMsgId("ghast_tear"));
        assertTrue("Lich bolt, Twilight breath, dragon_ice, indirectMagic recognized as DMZ-DEF-excluded",
                VanillaScalingEvents.isDmzDefenseExcludedMsgId("twilightforest.lichBolt")
                        && VanillaScalingEvents.isDmzDefenseExcludedMsgId("chilling_breath")
                        && VanillaScalingEvents.isDmzDefenseExcludedMsgId("dragon_ice")
                        && VanillaScalingEvents.isDmzDefenseExcludedMsgId("indirectMagic"));
        assertFalse("Standard melee 'mob' is NOT DMZ-DEF-excluded",
                VanillaScalingEvents.isDmzDefenseExcludedMsgId("mob"));

        // Playtest Fix #7: Boss Domain Ki Suppression mechanic
        FlightSealManager.ActiveDomainBoss wardenDom = new FlightSealManager.ActiveDomainBoss(
                java.util.UUID.randomUUID(), "minecraft:warden", "Warden", "minecraft:overworld", 0.0, -40.0, 0.0);
        DomainKiSuppressionManager.SuppressionResult supNear = DomainKiSuppressionManager.evaluateSuppression(
                "minecraft:overworld", 10.0, -38.0, 10.0, false, true, true,
                boss -> false, Set.of("minecraft:warden"), List.of(wardenDom), 72.0, 40.0);
        assertTrue("Warden domain suppresses player Ki before first kill", supNear.suppressed() && "Warden".equals(supNear.bossDisplayName()));
        DomainKiSuppressionManager.SuppressionResult supSurface = DomainKiSuppressionManager.evaluateSuppression(
                "minecraft:overworld", 10.0, 70.0, 10.0, false, true, true,
                boss -> false, Set.of("minecraft:warden"), List.of(wardenDom), 72.0, 40.0);
        assertFalse("Underground Warden does NOT suppress surface player Ki", supSurface.suppressed());
        DomainKiSuppressionManager.SuppressionResult supUnlocked = DomainKiSuppressionManager.evaluateSuppression(
                "minecraft:overworld", 10.0, -38.0, 10.0, false, true, true,
                boss -> true, Set.of("minecraft:warden"), List.of(wardenDom), 72.0, 40.0);
        assertFalse("Warden Ki suppression unlocks after first kill when firstKillOnly=true", supUnlocked.suppressed());
        DomainKiSuppressionManager.SuppressionResult supEnd = DomainKiSuppressionManager.evaluateSuppression(
                "minecraft:the_end", 0.0, 70.0, 0.0, false, true, true,
                boss -> false, Set.of("minecraft:warden", "minecraft:ender_dragon"), List.of(wardenDom), 72.0, 40.0);
        assertFalse("The End NEVER suppresses Ki (Ki must work against Dragon & End Crystals)", supEnd.suppressed());

        // Verify Ur-Ghast is included in BOTH Ki Suppression & Flight Seal defaults + Cataclysm/Alex's Caves bands
        assertTrue("Ur-Ghast included in default Domain Ki Suppression & Flight Seal lists",
                DmzScalingConfig.DEFAULT_DOMAIN_KI_SUPPRESSION_BOSSES.contains("twilightforest:ur_ghast")
                        && DmzScalingConfig.DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES.contains("twilightforest:ur_ghast")
                        && DmzScalingConfig.DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES.contains("twilightforest:naga")
                        && DmzScalingConfig.DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES.contains("alexscaves:luxtructosaurus")
                        && DmzScalingConfig.DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES.contains("cataclysm:ignis"));
        assertTrue("Cataclysm Ignis defaults to FINAL_SAGA_START band",
                ProfileRegistry.resolveDefaultBandFor("cataclysm:ignis", DmzScalingHelpers.ScalingTier.VANILLA_BOSS) == SagaBand.FINAL_SAGA_START);

        System.out.println("ALL " + passed + " UNIT ASSERTIONS PASSED!");
    }
}
