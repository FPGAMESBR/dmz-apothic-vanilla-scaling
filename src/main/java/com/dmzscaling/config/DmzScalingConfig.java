package com.dmzscaling.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Common server/world configuration specification for DMZ Apothic & Vanilla Scaling v2.0.
 * All hot-path collections are baked into immutable sets/maps on ModConfigEvent load/reload.
 */
public final class DmzScalingConfig {
    public static final ForgeConfigSpec SPEC;

    // --- [BossProgression] (v2.0 Live Saga-Anchored & Rematch Modes) ---
    public static final ForgeConfigSpec.ConfigValue<String> BOSS_PROGRESSION_MODE;
    public static final ForgeConfigSpec.ConfigValue<String> SAGA_ANCHOR_SCOPE;
    public static final ForgeConfigSpec.ConfigValue<String> CUSTOM_FINAL_SAGA_ID;
    public static final ForgeConfigSpec.ConfigValue<String> CUSTOM_PENULTIMATE_SAGA_ID;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_BENCHMARK_SAGA_IDS;
    public static final ForgeConfigSpec.DoubleValue SAGA_BENCHMARK_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue UNDERLEVELED_SOFT_CAP_BYPASS_RATIO;

    // --- [TransformationBalance] (v2.0 Light Sublinear Form Scaling) ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_TRANSFORMATION_BALANCE;
    public static final ForgeConfigSpec.DoubleValue TRANSFORMATION_BALANCE_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue TRANSFORMATION_BALANCE_EXPONENT;
    public static final ForgeConfigSpec.DoubleValue MAX_TRANSFORMATION_SCALE_FACTOR;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FIXED_BOSS_FORM_BALANCE;
    public static final ForgeConfigSpec.DoubleValue FIXED_BOSS_FORM_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue FIXED_BOSS_FORM_WEIGHT;

    // --- [FlightSeal] (v2.0 First-Kill DMZ Ki Flight Seal) ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_FLIGHT_SEAL;
    public static final ForgeConfigSpec.ConfigValue<String> FIRST_KILL_SCOPE;
    public static final ForgeConfigSpec.BooleanValue IMPORT_VANILLA_DRAGON_ADVANCEMENT;
    public static final ForgeConfigSpec.DoubleValue DOMAIN_SEAL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue DOMAIN_SEAL_VERTICAL_RANGE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DOMAIN_FLIGHT_SEAL_BOSSES;

    // --- [BossCombatOverhaul] (v2.0 Terrain-Safe Vanilla Boss & Mini-Boss Rework) ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_DOMAIN_KI_SUPPRESSION;
    public static final ForgeConfigSpec.BooleanValue DOMAIN_KI_SUPPRESSION_FIRST_KILL_ONLY;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DOMAIN_KI_SUPPRESSION_BOSSES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_BOSS_COMBAT_OVERHAUL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ENDER_DRAGON_OVERHAUL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_WITHER_OVERHAUL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_WARDEN_OVERHAUL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ELDER_GUARDIAN_OVERHAUL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_MINIBOSS_OVERHAUL;
    public static final ForgeConfigSpec.DoubleValue BOSS_KNOCKBACK_RESISTANCE;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_KNOCKBACK_RESISTANCE;

    // --- [TpRewards] (v2.0 Anti-Carry Contribution & DMZ Training Points) ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_TP_REWARDS;
    public static final ForgeConfigSpec.DoubleValue TP_REWARD_SCALE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue FIRST_KILL_TP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MIN_FIRST_KILL_DAMAGE_SHARE;
    public static final ForgeConfigSpec.DoubleValue MIN_HARD_BOSS_HP_FRACTION;
    public static final ForgeConfigSpec.IntValue TP_ANTI_FARM_WINDOW_SECONDS;
    public static final ForgeConfigSpec.BooleanValue COMPANION_DAMAGE_COUNTS_FOR_FIRST_KILL;

    // --- [AutoDetectionAndProfiles] (v2.0 Universal Bosses & Dimension Multipliers) ---
    public static final ForgeConfigSpec.BooleanValue AUTO_DETECT_FORGE_BOSS_TAG;
    public static final ForgeConfigSpec.ConfigValue<String> AUTO_DETECTED_BOSS_DEFAULT_BAND;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DIMENSION_HP_MULTIPLIERS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DIMENSION_DAMAGE_MULTIPLIERS;

    // --- [ApotheosisBossFilter] ---
    public static final ForgeConfigSpec.BooleanValue RESTRICT_BOSSES_TO_DMZ;
    public static final ForgeConfigSpec.BooleanValue KEEP_TWILIGHT_FOREST_BOSSES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ALLOWED_BOSS_NAMESPACES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRESERVED_BOSS_DIMENSIONS;
    public static final ForgeConfigSpec.BooleanValue PRESERVE_DIMENSION_IF_EMPTY;
    public static final ForgeConfigSpec.BooleanValue ENABLE_EXTRA_DMZ_OVERWORLD_BOSSES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_EXTRA_DMZ_NAMEK_BOSSES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_EXTRA_DMZ_NETHER_AND_DEMON_BOSSES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_EXTRA_DMZ_END_AND_OTHERWORLD_BOSSES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_EXTRA_DMZ_SPARKING_BOSSES;
    public static final ForgeConfigSpec.BooleanValue SCALE_APOTHEOSIS_INVADERS;
    public static final ForgeConfigSpec.BooleanValue DISABLE_VANILLA_MINIBOSSES;

    // --- [VanillaMobScaling] (Light scaling with strict hard cap) ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_VANILLA_MOB_SCALING;
    public static final ForgeConfigSpec.DoubleValue MOB_BASE_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_HP_PER_DMZ_LEVEL;
    public static final ForgeConfigSpec.DoubleValue MOB_MAX_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_BASE_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_DAMAGE_PER_DMZ_LEVEL;
    public static final ForgeConfigSpec.DoubleValue MOB_MAX_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_MAX_BONUS_ARMOR;
    public static final ForgeConfigSpec.DoubleValue MOB_DIFFICULTY_SCALE_FACTOR;
    public static final ForgeConfigSpec.DoubleValue MOB_HARD_MAX_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_HARD_MAX_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_PLAYER_SCAN_RANGE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENTITY_BLACKLIST;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA_MOB_NAMESPACES;

    // --- [VanillaMinibossScaling] ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_VANILLA_MINIBOSS_SCALING;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> VANILLA_MINIBOSS_IDS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_MODDED_MINIBOSS_PRESETS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODDED_MINIBOSS_IDS;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_MIN_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_MAX_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_TARGET_BASE_HITS;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_MIN_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_MAX_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_MAX_HIT_PERCENT_PLAYER_HP;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_MAX_DOT_HIT_PERCENT_PLAYER_HP;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_BONUS_ARMOR;
    public static final ForgeConfigSpec.DoubleValue MINIBOSS_BONUS_TOUGHNESS;

    // --- [VanillaBossScaling] ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_VANILLA_BOSS_SCALING;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> VANILLA_BOSS_IDS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_MODDED_BOSS_PRESETS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODDED_BOSS_IDS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_CATACLYSM_BOSS_SCALING;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> CATACLYSM_BOSS_IDS;
    public static final ForgeConfigSpec.DoubleValue BOSS_MIN_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue BOSS_MAX_HP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue BOSS_TARGET_BASE_HITS;
    public static final ForgeConfigSpec.DoubleValue BOSS_MIN_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue BOSS_MAX_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue BOSS_MAX_HIT_PERCENT_PLAYER_HP;
    public static final ForgeConfigSpec.DoubleValue BOSS_MAX_DOT_HIT_PERCENT_PLAYER_HP;
    public static final ForgeConfigSpec.DoubleValue BOSS_BONUS_ARMOR;
    public static final ForgeConfigSpec.DoubleValue BOSS_BONUS_TOUGHNESS;
    public static final ForgeConfigSpec.DoubleValue BOSS_PLAYER_SCAN_RANGE;
    public static final ForgeConfigSpec.BooleanValue SCALE_ENDER_DRAGON_CRYSTAL_HEALING;
    public static final ForgeConfigSpec.DoubleValue CRYSTAL_HEAL_SCALE_FACTOR;
    public static final ForgeConfigSpec.DoubleValue MAX_CRYSTAL_HEAL_PERCENT_PER_SECOND;
    public static final ForgeConfigSpec.BooleanValue SCALE_WITHER_PASSIVE_REGEN;
    public static final ForgeConfigSpec.DoubleValue WITHER_REGEN_SCALE_FACTOR;
    public static final ForgeConfigSpec.DoubleValue MAX_WITHER_REGEN_PERCENT_PER_SECOND;

    // --- [PartyAndCombatScaling] ---
    public static final ForgeConfigSpec.ConfigValue<String> PARTY_SCALING_MODE;
    public static final ForgeConfigSpec.DoubleValue PARTY_SCAN_RANGE;
    public static final ForgeConfigSpec.DoubleValue PARTY_BONUS_HP_PER_EXTRA_PLAYER;
    public static final ForgeConfigSpec.DoubleValue MAX_PARTY_HP_BONUS_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue DYNAMIC_COOP_JOIN_SCALING;
    public static final ForgeConfigSpec.BooleanValue ENABLE_LAZY_COMBAT_RESCALE;
    public static final ForgeConfigSpec.BooleanValue ANNOUNCE_SCALED_BOSSES;
    public static final ForgeConfigSpec.BooleanValue SKIP_TAMED_AND_OWNED_ENTITIES;

    // --- [DmzOverhaulCompat] ---
    public static final ForgeConfigSpec.BooleanValue AUTO_DETECT_DMZ_OVERHAUL;
    public static final ForgeConfigSpec.BooleanValue UNCAPPED_BOSS_SCALING_WITH_OVERHAUL;

    // --- [DmzSparkingAndUltraCompat] ---
    public static final ForgeConfigSpec.BooleanValue AUTO_DETECT_DMZ_SPARKING;
    public static final ForgeConfigSpec.BooleanValue UNCAPPED_BOSS_SCALING_WITH_SPARKING;
    public static final ForgeConfigSpec.BooleanValue AUTO_DETECT_DMZ_ULTRA;
    public static final ForgeConfigSpec.BooleanValue UNCAPPED_BOSS_SCALING_WITH_ULTRA;

    // --- [DmzNoeaCompat] ---
    public static final ForgeConfigSpec.BooleanValue AUTO_DETECT_DMZ_NOEA;
    public static final ForgeConfigSpec.BooleanValue UNCAPPED_BOSS_SCALING_WITH_NOEA;

    // --- [DifficultyScaling] ---
    public static final ForgeConfigSpec.BooleanValue ENABLE_DIFFICULTY_SCALING;
    public static final ForgeConfigSpec.BooleanValue DIFFICULTY_AFFECTS_NORMAL_MOBS;
    public static final ForgeConfigSpec.ConfigValue<String> DUAL_DIFFICULTY_MODE;
    public static final ForgeConfigSpec.BooleanValue INCLUDE_OVERHAUL_PRESTIGE_DIFFICULTY;

    // Default Lists
    public static final List<String> DEFAULT_ALLOWED_BOSS_NAMESPACES = List.of(
            "dragonminez", "dmzsparking", "dmzultra", "dmzrevamp", "noeabosses"
    );
    public static final List<String> DEFAULT_PRESERVED_BOSS_DIMS = List.of(
            "twilightforest:twilight_forest",
            "noeabosses:tournament_of_power",
            "noeabosses:sparring_arena",
            "noeabosses:legendary_arena",
            "noeabosses:treasure_vault",
            "dmzsuper:space",
            "dmzsuper:beerus_planet",
            "dmzsuper:planet_surface"
    );
    public static final List<String> DEFAULT_EXCLUDED_BENCHMARK_SAGAS = List.of(
            "movies_saga", "future_saga", "prestige_saga"
    );
    public static final List<String> DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES = List.of(
            "minecraft:wither",
            "minecraft:warden",
            "minecraft:elder_guardian",
            "irons_spellbooks:dead_king",
            "irons_spellbooks:fire_boss",
            "born_in_chaos_v1:lord_pumpkinhead",
            "born_in_chaos_v1:lord_pumpkinhead_withouta_horse",
            "born_in_chaos_v1:lord_pumpkinhead_head",
            "born_in_chaos_v1:krampus",
            "twilightforest:naga",
            "twilightforest:lich",
            "twilightforest:minoshroom",
            "twilightforest:knight_phantom",
            "twilightforest:ur_ghast",
            "twilightforest:snow_queen",
            "twilightforest:hydra",
            "twilightforest:alpha_yeti",
            "alexscaves:luxtructosaurus",
            "alexscaves:forsaken",
            "alexscaves:hullbreaker",
            "iceandfire:gorgon",
            "cataclysm:ignis",
            "cataclysm:netherite_monstrosity",
            "cataclysm:ender_guardian",
            "cataclysm:ancient_remnant",
            "cataclysm:maledictus"
    );
    public static final List<String> DEFAULT_DOMAIN_KI_SUPPRESSION_BOSSES = List.of(
            "minecraft:warden",
            "twilightforest:ur_ghast"
    );
    public static final List<String> DEFAULT_ENTITY_BLACKLIST = List.of(
            "minecraft:silverfish",
            "minecraft:endermite",
            "born_in_chaos_v1:phantom_bomb_entity",
            "born_in_chaos_v1:pumpkin_bomb",
            "born_in_chaos_v1:maggot",
            "dmzsparking:training_post",
            "dmzsparking:sparking_wave"
    );
    public static final List<String> DEFAULT_EXTRA_MOB_NAMESPACES = List.of("born_in_chaos_v1");
    public static final List<String> DEFAULT_VANILLA_MINIBOSS_IDS = List.of(
            "minecraft:warden",
            "minecraft:elder_guardian",
            "minecraft:ravager",
            "minecraft:evoker",
            "minecraft:piglin_brute"
    );
    public static final List<String> DEFAULT_MODDED_MINIBOSS_IDS = List.of(
            "irons_spellbooks:citadel_keeper",
            "irons_spellbooks:archevoker",
            "irons_spellbooks:cryomancer",
            "irons_spellbooks:pyromancer",
            "irons_spellbooks:apothecarist",
            "alexscaves:hullbreaker",
            "alexscaves:forsaken",
            "alexscaves:tremorzilla",
            "iceandfire:hydra",
            "iceandfire:sea_serpent",
            "iceandfire:cyclops",
            "iceandfire:gorgon",
            "iceandfire:dread_lich",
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
    );
    public static final List<String> DEFAULT_VANILLA_BOSS_IDS = List.of(
            "minecraft:ender_dragon",
            "minecraft:wither"
    );
    public static final List<String> DEFAULT_MODDED_BOSS_IDS = List.of(
            "twilightforest:naga",
            "twilightforest:lich",
            "twilightforest:minoshroom",
            "twilightforest:hydra",
            "twilightforest:knight_phantom",
            "twilightforest:ur_ghast",
            "twilightforest:alpha_yeti",
            "twilightforest:snow_queen",
            "iceandfire:fire_dragon",
            "iceandfire:ice_dragon",
            "iceandfire:lightning_dragon",
            "alexscaves:luxtructosaurus",
            "alexscaves:gum_worm",
            "irons_spellbooks:dead_king",
            "irons_spellbooks:fire_boss",
            "born_in_chaos_v1:lord_pumpkinhead",
            "born_in_chaos_v1:lord_pumpkinhead_withouta_horse",
            "born_in_chaos_v1:lord_pumpkinhead_head",
            "born_in_chaos_v1:krampus"
    );
    public static final List<String> DEFAULT_CATACLYSM_BOSS_IDS = List.of(
            "cataclysm:ignis",
            "cataclysm:netherite_monstrosity",
            "cataclysm:ender_guardian",
            "cataclysm:the_harbinger",
            "cataclysm:the_leviathan",
            "cataclysm:ancient_remnant",
            "cataclysm:maledictus",
            "cataclysm:scylla"
    );

    // Immutable O(1) runtime caches (re-baked on ModConfigEvent)
    private static volatile Set<String> cachedAllowedBossNamespaces = null;
    private static volatile Set<String> cachedPreservedBossDimensions = null;
    private static volatile Set<String> cachedExcludedBenchmarkSagas = null;
    private static volatile Set<String> cachedDomainFlightSealBosses = null;
    private static volatile Set<String> cachedDomainKiSuppressionBosses = null;
    private static volatile Set<String> cachedEntityBlacklist = null;
    private static volatile Set<String> cachedAllowedMobNamespaces = null;
    private static volatile Set<String> cachedMinibossIds = null;
    private static volatile Set<String> cachedBossIds = null;
    private static volatile Set<String> cachedCataclysmIds = null;
    private static volatile Map<String, Double> cachedDimensionHpMults = null;
    private static volatile Map<String, Double> cachedDimensionDmgMults = null;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment(
                "v2.0 Live Saga-Anchored Boss Progression (reads loaded DMZ/Revamp/Sparking/Ultra QuestRegistry sagas at runtime).",
                "SAGA_FIXED: fixed Saga-tier boss stats (cannot defeat Ender Dragon at Lv.1).",
                "SAGA_THEN_DYNAMIC: fixed Saga stats on 1st kill, dynamic endgame scaling on rematches (Saga floor preserved).",
                "LEGACY_DYNAMIC: v1.3 pure dynamic BASE-power scaling from Lv.1."
        ).push("BossProgression");

        BOSS_PROGRESSION_MODE = b
                .comment("Boss progression mode: SAGA_FIXED (default), SAGA_THEN_DYNAMIC, or LEGACY_DYNAMIC.")
                .define("bossProgressionMode", "SAGA_FIXED");

        SAGA_ANCHOR_SCOPE = b
                .comment("Live QuestRegistry saga anchor scope: CORE_DMZ_CHAIN (default, up to buu_saga — auto-adapts to dmzrevamp), FULL_INSTALLED_CHAIN (up to GT/Sparking/Ultra final saga), or CUSTOM_SAGAS.")
                .define("sagaAnchorScope", "CORE_DMZ_CHAIN");

        CUSTOM_FINAL_SAGA_ID = b
                .comment("Final saga ID used when sagaAnchorScope = CUSTOM_SAGAS (default: buu_saga).")
                .define("customFinalSagaId", "buu_saga");

        CUSTOM_PENULTIMATE_SAGA_ID = b
                .comment("Penultimate saga ID used when sagaAnchorScope = CUSTOM_SAGAS (default: android_saga).")
                .define("customPenultimateSagaId", "android_saga");

        EXCLUDED_BENCHMARK_SAGA_IDS = b
                .comment("Side/branch/repeatable saga IDs excluded when determining the main DMZ story chain.")
                .defineList("excludedBenchmarkSagaIds", DEFAULT_EXCLUDED_BENCHMARK_SAGAS, o -> o instanceof String && !((String) o).isBlank());

        SAGA_BENCHMARK_MULTIPLIER = b
                .comment("Global multiplier applied to resolved Saga benchmark HP & damage (default 1.0; presets modify this cleanly).")
                .defineInRange("sagaBenchmarkMultiplier", 1.0, 0.1, 20.0);

        UNDERLEVELED_SOFT_CAP_BYPASS_RATIO = b
                .comment("In SAGA_FIXED mode, if a boss's post-DEF damage exceeds victimMaxHp * ratio (default 4.0x), the Stage 2 anti-oneshot soft cap is bypassed so massively under-leveled players (e.g. Lv.1 vs Buu-tier Ender Dragon) face real lethal danger. Set 0 to disable bypass.")
                .defineInRange("underleveledSoftCapBypassRatio", 4.0, 0.0, 100.0);

        b.pop();

        b.comment(
                "Light sublinear transformation balance so Sparking/Ultra/Overhaul/Noea high-multiplier forms remain impactful without 1-shotting bosses."
        ).push("TransformationBalance");

        ENABLE_TRANSFORMATION_BALANCE = b
                .comment("Enable light sublinear transformation balance in dynamic/rematch modes.")
                .define("enabled", true);

        TRANSFORMATION_BALANCE_WEIGHT = b
                .comment("Sublinear weight (default 0.35: 2x SSJ -> 1.35x boss HP, 20x Blue+KK -> ~2.32x boss HP).")
                .defineInRange("weight", 0.35, 0.0, 2.0);

        TRANSFORMATION_BALANCE_EXPONENT = b
                .comment("Sublinear exponent (default 0.45).")
                .defineInRange("exponent", 0.45, 0.1, 1.0);

        MAX_TRANSFORMATION_SCALE_FACTOR = b
                .comment("Maximum boss HP/dampener factor from transformations (default 3.0).")
                .defineInRange("maxScaleFactor", 3.0, 1.0, 20.0);

        ENABLE_FIXED_BOSS_FORM_BALANCE = b
                .comment("When true, SAGA_FIXED bosses also apply a gentle dampener ONLY when a player's total form multiplier exceeds fixedBossFormThreshold (leaving SSJ1/SSJ2 untouched while preventing 20x-40x addon forms from 1-shotting Saga bosses).")
                .define("enableOnFixedBosses", true);

        FIXED_BOSS_FORM_THRESHOLD = b
                .comment("Minimum total form multiplier before light form dampening kicks in on SAGA_FIXED bosses (default 3.0).")
                .defineInRange("fixedBossFormThreshold", 3.0, 1.0, 100.0);

        FIXED_BOSS_FORM_WEIGHT = b
                .comment("Sublinear weight applied above fixedBossFormThreshold on SAGA_FIXED bosses (default 0.20).")
                .defineInRange("fixedBossFormWeight", 0.20, 0.0, 1.5);

        b.pop();

        b.comment(
                "First-Kill DMZ Ki Flight Seal: blocks ONLY DragonMine Z Ki flight ('fly' skill) — never Elytra, Flying Nimbus, or modded flight.",
                "Dimension-wide in minecraft:the_end until first Ender Dragon defeat; arena-domain radius around selected ground/dungeon bosses until first defeat."
        ).push("FlightSeal");

        ENABLE_FLIGHT_SEAL = b
                .comment("Enable First-Kill DMZ Ki Flight Seal.")
                .define("enabled", true);

        FIRST_KILL_SCOPE = b
                .comment("First-kill tracking scope: PER_PLAYER (default, dedicated-server friendly with anti-carry) or WORLD.")
                .define("firstKillScope", "PER_PLAYER");

        IMPORT_VANILLA_DRAGON_ADVANCEMENT = b
                .comment("Optional migration helper for pre-existing worlds: when true, players who already hold minecraft:end/kill_dragon count as having unlocked Ender Dragon First-Kill.")
                .define("importVanillaDragonAdvancement", false);

        DOMAIN_SEAL_RADIUS = b
                .comment("Horizontal radius (blocks) for Boss Domain Flight Seals (default 72.0).")
                .defineInRange("domainSealRadius", 72.0, 16.0, 256.0);

        DOMAIN_SEAL_VERTICAL_RANGE = b
                .comment("Vertical tolerance (+/- Y blocks) for Boss Domain Flight Seals so underground Wardens/Guardians never seal surface flyers (default 40.0).")
                .defineInRange("domainSealVerticalRange", 40.0, 8.0, 256.0);

        DOMAIN_FLIGHT_SEAL_BOSSES = b
                .comment("Entity IDs that emit a First-Kill Boss Domain Flight Seal while alive (aerial bosses excluded by default).")
                .defineList("domainFlightSealBosses", DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES, o -> o instanceof String && ((String) o).contains(":"));

        ENABLE_DOMAIN_KI_SUPPRESSION = b
                .comment("Enable Boss Domain Ki Suppression: select ground bosses nullify player ranged Ki attacks inside their Domain, forcing melee combat (never applies in The End or Creative).")
                .define("enableDomainKiSuppression", true);

        DOMAIN_KI_SUPPRESSION_FIRST_KILL_ONLY = b
                .comment("When true (default), Domain Ki Suppression only applies until your first qualifying defeat of that boss (same philosophy as Flight Seal).")
                .define("domainKiSuppressionFirstKillOnly", true);

        DOMAIN_KI_SUPPRESSION_BOSSES = b
                .comment("Entity IDs whose Boss Domain suppresses ranged DMZ Ki attacks (default: minecraft:warden & twilightforest:ur_ghast; add any boss ID as desired).")
                .defineList("domainKiSuppressionBosses", DEFAULT_DOMAIN_KI_SUPPRESSION_BOSSES, o -> o instanceof String && ((String) o).contains(":"));

        b.pop();

        b.comment(
                "Terrain-safe server-side combat overhaul for Vanilla Bosses & Mini-Bosses (multi-phase attacks, Ender Dragon Void Barrier, telegraphed AoEs, anti-stunlock)."
        ).push("BossCombatOverhaul");

        ENABLE_BOSS_COMBAT_OVERHAUL = b
                .comment("Master toggle for Vanilla Boss & Mini-Boss Combat Overhaul.")
                .define("enabled", true);

        ENABLE_ENDER_DRAGON_OVERHAUL = b
                .comment("Enable Ender Dragon 3-phase Void Barrier, Dragon Barrage, and Void Wing Slam.")
                .define("enableEnderDragonOverhaul", true);

        ENABLE_WITHER_OVERHAUL = b
                .comment("Enable Wither Skull Barrage, Shadow Blink/Gravity Pull, and 50% Armor Nova.")
                .define("enableWitherOverhaul", true);

        ENABLE_WARDEN_OVERHAUL = b
                .comment("Enable Warden Chained Sonic Boom, Seismic Sculk Slam, and Abyssal Lunge.")
                .define("enableWardenOverhaul", true);

        ENABLE_ELDER_GUARDIAN_OVERHAUL = b
                .comment("Enable Elder Guardian Rapid Beam, Whirlpool Surge, and 50% escorts.")
                .define("enableElderGuardianOverhaul", true);

        ENABLE_MINIBOSS_OVERHAUL = b
                .comment("Enable signature combat abilities for Ravager, Evoker, and Piglin Brute.")
                .define("enableMinibossOverhaul", true);

        BOSS_KNOCKBACK_RESISTANCE = b
                .comment("Bonus knockback resistance granted to scaled main bosses to prevent infinite combo stunlock (default 0.60).")
                .defineInRange("bossKnockbackResistance", 0.60, 0.0, 1.0);

        MINIBOSS_KNOCKBACK_RESISTANCE = b
                .comment("Bonus knockback resistance granted to scaled mini-bosses (default 0.35).")
                .defineInRange("minibossKnockbackResistance", 0.35, 0.0, 1.0);

        b.pop();

        b.comment(
                "Anti-Carry damage contribution gating and DragonMine Z Training Point (TP) rewards on scaled Boss & Mini-Boss kills."
        ).push("TpRewards");

        ENABLE_TP_REWARDS = b
                .comment("Grant real DragonMine Z Training Points (TP) when defeating scaled Bosses & Mini-Bosses.")
                .define("enabled", true);

        TP_REWARD_SCALE_MULTIPLIER = b
                .comment("Global multiplier on boss/miniboss TP rewards (default 1.0).")
                .defineInRange("tpRewardScaleMultiplier", 1.0, 0.0, 20.0);

        FIRST_KILL_TP_MULTIPLIER = b
                .comment("Bonus TP multiplier on a player's first qualifying defeat of a boss type (default 2.0).")
                .defineInRange("firstKillTpMultiplier", 2.0, 1.0, 10.0);

        MIN_FIRST_KILL_DAMAGE_SHARE = b
                .comment("Minimum fraction of boss scaled HP / combat damage a player must deal to earn First-Kill Flight Unlock & TP (default 0.15 = 15%, adjusts smoothly in large raids down to minHardBossHpFraction).")
                .defineInRange("minFirstKillDamageShare", 0.15, 0.01, 1.0);

        MIN_HARD_BOSS_HP_FRACTION = b
                .comment("Absolute floor fraction of boss scaled HP required even in large raids (default 0.05 = 5%).")
                .defineInRange("minHardBossHpFraction", 0.05, 0.01, 0.50);

        TP_ANTI_FARM_WINDOW_SECONDS = b
                .comment("Diminishing-returns window in seconds for repeatedly killing the same boss type (default 600s = 10 min; 100% -> 50% -> 25% -> 10%).")
                .defineInRange("tpAntiFarmWindowSeconds", 600, 0, 86400);

        COMPANION_DAMAGE_COUNTS_FOR_FIRST_KILL = b
                .comment("When false (default), damage dealt by Noea Companions (WaifuCompanionEntity) does not count toward a player's personal Anti-Carry First-Kill threshold.")
                .define("companionDamageCountsForFirstKill", false);

        b.pop();

        b.comment(
                "Universal boss auto-detection (#forge:bosses / #c:bosses) and per-dimension multipliers."
        ).push("AutoDetectionAndProfiles");

        AUTO_DETECT_FORGE_BOSS_TAG = b
                .comment("When true, unknown modded bosses tagged with #forge:bosses or #c:bosses (excluding DMZ/addon/Cataclysm namespaces and pets) automatically receive boss scaling.")
                .define("autoDetectForgeBossTag", true);

        AUTO_DETECTED_BOSS_DEFAULT_BAND = b
                .comment("Default Saga Band for auto-detected #forge:bosses entities (EARLY_SAGA, MID_SAGA, PENULTIMATE_SAGA_START, PENULTIMATE_SAGA_MID, FINAL_SAGA_START).")
                .define("autoDetectedBossDefaultBand", "PENULTIMATE_SAGA_START");

        DIMENSION_HP_MULTIPLIERS = b
                .comment("Optional per-dimension HP multipliers in 'namespace:dim=mult' format (e.g. 'minecraft:the_nether=1.15').")
                .defineList("dimensionHpMultipliers", Collections.emptyList(), o -> o instanceof String && ((String) o).contains("="));

        DIMENSION_DAMAGE_MULTIPLIERS = b
                .comment("Optional per-dimension damage multipliers in 'namespace:dim=mult' format (e.g. 'minecraft:the_end=1.10').")
                .defineList("dimensionDamageMultipliers", Collections.emptyList(), o -> o instanceof String && ((String) o).contains("="));

        b.pop();

        b.comment(
                "Controls which Apotheosis world invaders and minibosses can spawn, plus v2.0 dynamic rarity-weighted invader scaling."
        ).push("ApotheosisBossFilter");

        RESTRICT_BOSSES_TO_DMZ = b
                .comment("When true, removes non-allowed Apotheosis bosses from BossRegistry.")
                .define("restrictBossesToDmz", true);

        KEEP_TWILIGHT_FOREST_BOSSES = b
                .comment("When true, preserves dimension-specific Apotheosis bosses inside dimensions listed in preservedBossDimensions.")
                .define("keepTwilightForestBosses", true);

        ALLOWED_BOSS_NAMESPACES = b
                .comment("Entity namespaces always kept as Apotheosis bosses and minibosses when restrictBossesToDmz is true.")
                .defineList("allowedBossNamespaces", DEFAULT_ALLOWED_BOSS_NAMESPACES, o -> o instanceof String && !((String) o).isBlank());

        PRESERVED_BOSS_DIMENSIONS = b
                .comment("Dimension IDs whose native Apotheosis bosses/minibosses are preserved.")
                .defineList("preservedBossDimensions", DEFAULT_PRESERVED_BOSS_DIMS, o -> o instanceof String && ((String) o).contains(":"));

        PRESERVE_DIMENSION_IF_EMPTY = b
                .comment("Safety fallback: keep original dimension entries if filtering would leave 0 bosses.")
                .define("preserveDimensionIfEmpty", true);

        ENABLE_EXTRA_DMZ_OVERWORLD_BOSSES = b
                .comment("Enable the 10 bundled DragonMine Z Overworld Apotheosis bosses.")
                .define("enableExtraDmzOverworldBosses", true);

        ENABLE_EXTRA_DMZ_NAMEK_BOSSES = b
                .comment("Enable the 8 bundled DragonMine Z Namek Apotheosis bosses.")
                .define("enableExtraDmzNamekBosses", true);

        ENABLE_EXTRA_DMZ_NETHER_AND_DEMON_BOSSES = b
                .comment("Enable the 4 bundled DragonMine Z Nether & Demon Realm Apotheosis bosses.")
                .define("enableExtraDmzNetherAndDemonBosses", true);

        ENABLE_EXTRA_DMZ_END_AND_OTHERWORLD_BOSSES = b
                .comment("Enable the 4 bundled DragonMine Z End & Otherworld Apotheosis bosses.")
                .define("enableExtraDmzEndAndOtherworldBosses", true);

        ENABLE_EXTRA_DMZ_SPARKING_BOSSES = b
                .comment("When true and DMZ: Sparking (dmzsparking) is installed, enables bundled Sparking Apotheosis invaders (automatically pruned if dmzsparking is absent).")
                .define("enableExtraDmzSparkingBosses", true);

        SCALE_APOTHEOSIS_INVADERS = b
                .comment("v2.0: Dynamically scale Apotheosis invaders ('apoth.boss') by player power & Apotheosis rarity while preserving affixes/loot.")
                .define("scaleApotheosisInvaders", true);

        DISABLE_VANILLA_MINIBOSSES = b
                .comment("Prevent non-DMZ Apotheosis minibosses outside preservedBossDimensions.")
                .define("disableVanillaApotheosisMinibosses", true);

        b.pop();

        b.comment(
                "Light, strictly capped scaling for standard hostile mobs (never becomes 900+ HP sponges)."
        ).push("VanillaMobScaling");

        ENABLE_VANILLA_MOB_SCALING = b.define("enabled", true);
        MOB_BASE_HP_MULTIPLIER = b.defineInRange("baseHpMultiplier", 1.25, 1.0, 50.0);
        MOB_HP_PER_DMZ_LEVEL = b.defineInRange("hpMultiplierPerDmzLevel", 0.006, 0.0, 5.0);
        MOB_MAX_HP_MULTIPLIER = b.defineInRange("maxHpMultiplier", 4.0, 1.0, 200.0);
        MOB_BASE_DAMAGE_MULTIPLIER = b.defineInRange("baseDamageMultiplier", 1.10, 1.0, 20.0);
        MOB_DAMAGE_PER_DMZ_LEVEL = b.defineInRange("damageMultiplierPerDmzLevel", 0.004, 0.0, 2.0);
        MOB_MAX_DAMAGE_MULTIPLIER = b.defineInRange("maxDamageMultiplier", 2.5, 1.0, 100.0);
        MOB_MAX_BONUS_ARMOR = b.defineInRange("maxBonusArmor", 4.0, 0.0, 30.0);
        MOB_DIFFICULTY_SCALE_FACTOR = b.defineInRange("difficultyScaleFactor", 0.25, 0.0, 1.0);
        MOB_HARD_MAX_HP_MULTIPLIER = b.defineInRange("hardMaxHpMultiplier", 6.0, 1.0, 50.0);
        MOB_HARD_MAX_DAMAGE_MULTIPLIER = b.defineInRange("hardMaxDamageMultiplier", 3.5, 1.0, 20.0);
        MOB_PLAYER_SCAN_RANGE = b.defineInRange("playerScanRange", 96.0, 16.0, 512.0);
        ENTITY_BLACKLIST = b.defineList("entityBlacklist", DEFAULT_ENTITY_BLACKLIST, o -> o instanceof String && ((String) o).contains(":"));
        EXTRA_MOB_NAMESPACES = b.defineList("extraMobNamespaces", DEFAULT_EXTRA_MOB_NAMESPACES, o -> o instanceof String && !((String) o).isBlank());

        b.pop();

        b.comment("Mini-boss scaling settings (Saga-anchored in SAGA_FIXED/SAGA_THEN_DYNAMIC, or dynamic BASE-power in LEGACY_DYNAMIC).").push("VanillaMinibossScaling");
        ENABLE_VANILLA_MINIBOSS_SCALING = b.define("enabled", true);
        VANILLA_MINIBOSS_IDS = b.defineList("entityIds", DEFAULT_VANILLA_MINIBOSS_IDS, o -> o instanceof String && ((String) o).contains(":"));
        ENABLE_MODDED_MINIBOSS_PRESETS = b.define("enableModdedMinibossPresets", true);
        MODDED_MINIBOSS_IDS = b.defineList("moddedMinibossIds", DEFAULT_MODDED_MINIBOSS_IDS, o -> o instanceof String && ((String) o).contains(":"));
        MINIBOSS_MIN_HP_MULTIPLIER = b.defineInRange("minHpMultiplier", 2.5, 1.0, 500.0);
        MINIBOSS_MAX_HP_MULTIPLIER = b.defineInRange("maxHpMultiplier", 200.0, 1.0, 5000.0);
        MINIBOSS_TARGET_BASE_HITS = b.defineInRange("targetBasePowerHits", 20.0, 1.0, 500.0);
        MINIBOSS_MIN_DAMAGE_MULTIPLIER = b.defineInRange("minDamageMultiplier", 1.5, 1.0, 100.0);
        MINIBOSS_MAX_DAMAGE_MULTIPLIER = b.defineInRange("maxDamageMultiplier", 25.0, 1.0, 500.0);
        MINIBOSS_MAX_HIT_PERCENT_PLAYER_HP = b.defineInRange("maxHitPercentOfPlayerHp", 0.22, 0.0, 1.0);
        MINIBOSS_MAX_DOT_HIT_PERCENT_PLAYER_HP = b.defineInRange("maxDotHitPercentOfPlayerHp", 0.06, 0.0, 1.0);
        MINIBOSS_BONUS_ARMOR = b.defineInRange("bonusArmor", 8.0, 0.0, 30.0);
        MINIBOSS_BONUS_TOUGHNESS = b.defineInRange("bonusToughness", 4.0, 0.0, 20.0);
        b.pop();

        b.comment("Main boss scaling settings.").push("VanillaBossScaling");
        ENABLE_VANILLA_BOSS_SCALING = b.define("enabled", true);
        VANILLA_BOSS_IDS = b.defineList("entityIds", DEFAULT_VANILLA_BOSS_IDS, o -> o instanceof String && ((String) o).contains(":"));
        ENABLE_MODDED_BOSS_PRESETS = b.define("enableModdedBossPresets", true);
        MODDED_BOSS_IDS = b.defineList("moddedBossIds", DEFAULT_MODDED_BOSS_IDS, o -> o instanceof String && ((String) o).contains(":"));
        ENABLE_CATACLYSM_BOSS_SCALING = b.define("enableCataclysmBossScaling", false);
        CATACLYSM_BOSS_IDS = b.defineList("cataclysmBossIds", DEFAULT_CATACLYSM_BOSS_IDS, o -> o instanceof String && ((String) o).contains(":"));
        BOSS_MIN_HP_MULTIPLIER = b.defineInRange("minHpMultiplier", 5.0, 1.0, 1000.0);
        BOSS_MAX_HP_MULTIPLIER = b.defineInRange("maxHpMultiplier", 1500.0, 1.0, 50000.0);
        BOSS_TARGET_BASE_HITS = b.defineInRange("targetBasePowerHits", 45.0, 5.0, 1000.0);
        BOSS_MIN_DAMAGE_MULTIPLIER = b.defineInRange("minDamageMultiplier", 2.0, 1.0, 200.0);
        BOSS_MAX_DAMAGE_MULTIPLIER = b.defineInRange("maxDamageMultiplier", 60.0, 1.0, 1000.0);
        BOSS_MAX_HIT_PERCENT_PLAYER_HP = b.defineInRange("maxHitPercentOfPlayerHp", 0.28, 0.0, 1.0);
        BOSS_MAX_DOT_HIT_PERCENT_PLAYER_HP = b.defineInRange("maxDotHitPercentOfPlayerHp", 0.08, 0.0, 1.0);
        BOSS_BONUS_ARMOR = b.defineInRange("bonusArmor", 14.0, 0.0, 30.0);
        BOSS_BONUS_TOUGHNESS = b.defineInRange("bonusToughness", 8.0, 0.0, 20.0);
        BOSS_PLAYER_SCAN_RANGE = b.defineInRange("playerScanRange", 256.0, 32.0, 2048.0);
        SCALE_ENDER_DRAGON_CRYSTAL_HEALING = b.define("scaleEnderDragonCrystalHealing", true);
        CRYSTAL_HEAL_SCALE_FACTOR = b.defineInRange("crystalHealScaleFactor", 0.65, 0.0, 5.0);
        MAX_CRYSTAL_HEAL_PERCENT_PER_SECOND = b.defineInRange("maxCrystalHealPercentPerSecond", 0.012, 0.001, 0.20);
        SCALE_WITHER_PASSIVE_REGEN = b.define("scaleWitherPassiveRegen", true);
        WITHER_REGEN_SCALE_FACTOR = b.defineInRange("witherRegenScaleFactor", 0.50, 0.0, 5.0);
        MAX_WITHER_REGEN_PERCENT_PER_SECOND = b.defineInRange("maxWitherRegenPercentPerSecond", 0.005, 0.0005, 0.10);
        b.pop();

        b.comment("Multiplayer party scaling (default WEAKEST for fair anti-carry co-op), mid-fight join scaling, and pet protection.").push("PartyAndCombatScaling");
        PARTY_SCALING_MODE = b.define("partyScalingMode", "WEAKEST");
        PARTY_SCAN_RANGE = b.defineInRange("partyScanRange", 96.0, 16.0, 512.0);
        PARTY_BONUS_HP_PER_EXTRA_PLAYER = b.defineInRange("partyBonusHpPerExtraPlayer", 0.35, 0.0, 5.0);
        MAX_PARTY_HP_BONUS_MULTIPLIER = b.defineInRange("maxPartyHpBonusMultiplier", 2.5, 1.0, 20.0);
        DYNAMIC_COOP_JOIN_SCALING = b.define("dynamicCoopJoinScaling", true);
        ENABLE_LAZY_COMBAT_RESCALE = b.define("enableLazyCombatRescale", true);
        ANNOUNCE_SCALED_BOSSES = b.define("announceScaledBosses", true);
        SKIP_TAMED_AND_OWNED_ENTITIES = b.define("skipTamedAndOwnedEntities", true);
        b.pop();

        b.comment("Automatic compatibility with DragonMine Z: OVERHAUL (dmzrevamp).").push("DmzOverhaulCompat");
        AUTO_DETECT_DMZ_OVERHAUL = b.define("autoDetectDmzOverhaul", true);
        UNCAPPED_BOSS_SCALING_WITH_OVERHAUL = b.define("uncappedBossScalingWithOverhaul", true);
        b.pop();

        b.comment("Automatic compatibility with DMZ: Sparking (dmzsparking) and DMZ: Ultra (dmzultra).").push("DmzSparkingAndUltraCompat");
        AUTO_DETECT_DMZ_SPARKING = b.define("autoDetectDmzSparking", true);
        UNCAPPED_BOSS_SCALING_WITH_SPARKING = b.define("uncappedBossScalingWithSparking", true);
        AUTO_DETECT_DMZ_ULTRA = b.define("autoDetectDmzUltra", true);
        UNCAPPED_BOSS_SCALING_WITH_ULTRA = b.define("uncappedBossScalingWithUltra", true);
        b.pop();

        b.comment("Automatic compatibility with Dragon Block Noea (noeabosses).").push("DmzNoeaCompat");
        AUTO_DETECT_DMZ_NOEA = b.define("autoDetectDmzNoea", true);
        UNCAPPED_BOSS_SCALING_WITH_NOEA = b.define("uncappedBossScalingWithNoea", true);
        b.pop();

        b.comment("Dual Story & Ultra Difficulty scaling plus optional Overhaul Prestige multiplier.").push("DifficultyScaling");
        ENABLE_DIFFICULTY_SCALING = b.define("enableDifficultyScaling", true);
        DIFFICULTY_AFFECTS_NORMAL_MOBS = b.define("difficultyAffectsNormalMobs", true);
        DUAL_DIFFICULTY_MODE = b.define("dualDifficultyMode", "HIGHEST");
        INCLUDE_OVERHAUL_PRESTIGE_DIFFICULTY = b.define("includeOverhaulPrestigeDifficulty", false);
        b.pop();

        SPEC = b.build();
    }

    private DmzScalingConfig() {
    }

    public static void bakeCaches() {
        cachedAllowedBossNamespaces = toImmutableLowerSet(safeList(ALLOWED_BOSS_NAMESPACES, DEFAULT_ALLOWED_BOSS_NAMESPACES));
        cachedPreservedBossDimensions = toImmutableLowerSet(safeList(PRESERVED_BOSS_DIMENSIONS, DEFAULT_PRESERVED_BOSS_DIMS));
        cachedExcludedBenchmarkSagas = toImmutableLowerSet(safeList(EXCLUDED_BENCHMARK_SAGA_IDS, DEFAULT_EXCLUDED_BENCHMARK_SAGAS));
        cachedDomainFlightSealBosses = toImmutableLowerSet(safeList(DOMAIN_FLIGHT_SEAL_BOSSES, DEFAULT_DOMAIN_FLIGHT_SEAL_BOSSES));
        cachedDomainKiSuppressionBosses = toImmutableLowerSet(safeList(DOMAIN_KI_SUPPRESSION_BOSSES, DEFAULT_DOMAIN_KI_SUPPRESSION_BOSSES));
        cachedEntityBlacklist = toImmutableLowerSet(safeList(ENTITY_BLACKLIST, DEFAULT_ENTITY_BLACKLIST));
        cachedCataclysmIds = toImmutableLowerSet(safeList(CATACLYSM_BOSS_IDS, DEFAULT_CATACLYSM_BOSS_IDS));
        cachedDimensionHpMults = parseDimensionMultiplierMap(safeList(DIMENSION_HP_MULTIPLIERS, Collections.emptyList()));
        cachedDimensionDmgMults = parseDimensionMultiplierMap(safeList(DIMENSION_DAMAGE_MULTIPLIERS, Collections.emptyList()));

        Set<String> mobNs = new HashSet<>();
        mobNs.add("minecraft");
        for (String ns : safeList(EXTRA_MOB_NAMESPACES, DEFAULT_EXTRA_MOB_NAMESPACES)) {
            if (ns != null && !ns.isBlank()) {
                mobNs.add(ns.trim().toLowerCase(Locale.ROOT));
            }
        }
        cachedAllowedMobNamespaces = Collections.unmodifiableSet(mobNs);

        Set<String> minibosses = new HashSet<>(toImmutableLowerSet(safeList(VANILLA_MINIBOSS_IDS, DEFAULT_VANILLA_MINIBOSS_IDS)));
        if (isEnableModdedMinibossPresets()) {
            minibosses.addAll(toImmutableLowerSet(safeList(MODDED_MINIBOSS_IDS, DEFAULT_MODDED_MINIBOSS_IDS)));
        }
        cachedMinibossIds = Collections.unmodifiableSet(minibosses);

        Set<String> bosses = new HashSet<>(toImmutableLowerSet(safeList(VANILLA_BOSS_IDS, DEFAULT_VANILLA_BOSS_IDS)));
        if (isEnableModdedBossPresets()) {
            bosses.addAll(toImmutableLowerSet(safeList(MODDED_BOSS_IDS, DEFAULT_MODDED_BOSS_IDS)));
        }
        if (isEnableCataclysmBossScaling()) {
            bosses.addAll(cachedCataclysmIds);
        }
        cachedBossIds = Collections.unmodifiableSet(bosses);
    }

    public static String normalizeProgressionMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "SAGA_FIXED";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "SAGA_FIXED", "SAGA_THEN_DYNAMIC", "LEGACY_DYNAMIC" -> raw.trim().toUpperCase(Locale.ROOT);
            default -> "SAGA_FIXED";
        };
    }

    public static String normalizeSagaAnchorScope(String raw) {
        if (raw == null || raw.isBlank()) {
            return "CORE_DMZ_CHAIN";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "CORE_DMZ_CHAIN", "FULL_INSTALLED_CHAIN", "CUSTOM_SAGAS" -> raw.trim().toUpperCase(Locale.ROOT);
            default -> "CORE_DMZ_CHAIN";
        };
    }

    public static String normalizeFirstKillScope(String raw) {
        if (raw == null || raw.isBlank()) {
            return "PER_PLAYER";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "PER_PLAYER", "WORLD" -> raw.trim().toUpperCase(Locale.ROOT);
            default -> "PER_PLAYER";
        };
    }

    public static String normalizePartyScalingMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "WEAKEST";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "WEAKEST", "STRONGEST", "AVERAGE", "NEAREST" -> raw.trim().toUpperCase(Locale.ROOT);
            default -> "WEAKEST";
        };
    }

    public static double clampRatio(double val, double fallback) {
        if (!Double.isFinite(val)) {
            return Math.max(0.0, Math.min(1.0, fallback));
        }
        return Math.max(0.0, Math.min(1.0, val));
    }

    private static Map<String, Double> parseDimensionMultiplierMap(List<? extends String> entries) {
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Double> map = new HashMap<>();
        for (String line : entries) {
            if (line == null) continue;
            int eq = line.indexOf('=');
            if (eq <= 0 || eq >= line.length() - 1) continue;
            String dim = line.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            try {
                double val = Double.parseDouble(line.substring(eq + 1).trim());
                if (Double.isFinite(val) && val > 0.0) {
                    map.put(dim, Math.max(0.1, Math.min(50.0, val)));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return Collections.unmodifiableMap(map);
    }

    private static Set<String> toImmutableLowerSet(List<? extends String> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> set = new HashSet<>(list.size() * 2);
        for (String s : list) {
            if (s != null && !s.isBlank()) {
                set.add(s.trim().toLowerCase(Locale.ROOT));
            }
        }
        return Collections.unmodifiableSet(set);
    }

    // --- v2.0 Getters ---
    public static String getBossProgressionMode() { return normalizeProgressionMode(safeString(BOSS_PROGRESSION_MODE, "SAGA_FIXED")); }
    public static String getSagaAnchorScope() { return normalizeSagaAnchorScope(safeString(SAGA_ANCHOR_SCOPE, "CORE_DMZ_CHAIN")); }
    public static String getCustomFinalSagaId() { return safeString(CUSTOM_FINAL_SAGA_ID, "buu_saga"); }
    public static String getCustomPenultimateSagaId() { return safeString(CUSTOM_PENULTIMATE_SAGA_ID, "android_saga"); }
    public static double getSagaBenchmarkMultiplier() { return safeDouble(SAGA_BENCHMARK_MULTIPLIER, 1.0); }
    public static double getUnderleveledSoftCapBypassRatio() { return safeDouble(UNDERLEVELED_SOFT_CAP_BYPASS_RATIO, 4.0); }

    public static boolean isTransformationBalanceEnabled() { return safeBool(ENABLE_TRANSFORMATION_BALANCE, true); }
    public static double getTransformationBalanceWeight() { return safeDouble(TRANSFORMATION_BALANCE_WEIGHT, 0.35); }
    public static double getTransformationBalanceExponent() { return safeDouble(TRANSFORMATION_BALANCE_EXPONENT, 0.45); }
    public static double getMaxTransformationScaleFactor() { return safeDouble(MAX_TRANSFORMATION_SCALE_FACTOR, 3.0); }
    public static boolean isFixedBossFormBalanceEnabled() { return safeBool(ENABLE_FIXED_BOSS_FORM_BALANCE, true); }
    public static double getFixedBossFormThreshold() { return safeDouble(FIXED_BOSS_FORM_THRESHOLD, 3.0); }
    public static double getFixedBossFormWeight() { return safeDouble(FIXED_BOSS_FORM_WEIGHT, 0.20); }

    public static boolean isFlightSealEnabled() { return safeBool(ENABLE_FLIGHT_SEAL, true); }
    public static String getFirstKillScope() { return normalizeFirstKillScope(safeString(FIRST_KILL_SCOPE, "PER_PLAYER")); }
    public static boolean isImportVanillaDragonAdvancement() { return safeBool(IMPORT_VANILLA_DRAGON_ADVANCEMENT, false); }
    public static double getDomainSealRadius() { return safeDouble(DOMAIN_SEAL_RADIUS, 72.0); }
    public static double getDomainSealVerticalRange() { return safeDouble(DOMAIN_SEAL_VERTICAL_RANGE, 40.0); }
    public static boolean isDomainKiSuppressionEnabled() { return safeBool(ENABLE_DOMAIN_KI_SUPPRESSION, true); }
    public static boolean isDomainKiSuppressionFirstKillOnly() { return safeBool(DOMAIN_KI_SUPPRESSION_FIRST_KILL_ONLY, true); }

    public static boolean isBossCombatOverhaulEnabled() { return safeBool(ENABLE_BOSS_COMBAT_OVERHAUL, true); }
    public static boolean isEnderDragonOverhaulEnabled() { return isBossCombatOverhaulEnabled() && safeBool(ENABLE_ENDER_DRAGON_OVERHAUL, true); }
    public static boolean isWitherOverhaulEnabled() { return isBossCombatOverhaulEnabled() && safeBool(ENABLE_WITHER_OVERHAUL, true); }
    public static boolean isWardenOverhaulEnabled() { return isBossCombatOverhaulEnabled() && safeBool(ENABLE_WARDEN_OVERHAUL, true); }
    public static boolean isElderGuardianOverhaulEnabled() { return isBossCombatOverhaulEnabled() && safeBool(ENABLE_ELDER_GUARDIAN_OVERHAUL, true); }
    public static boolean isMinibossOverhaulEnabled() { return isBossCombatOverhaulEnabled() && safeBool(ENABLE_MINIBOSS_OVERHAUL, true); }
    public static double getBossKnockbackResistance() { return safeDouble(BOSS_KNOCKBACK_RESISTANCE, 0.60); }
    public static double getMinibossKnockbackResistance() { return safeDouble(MINIBOSS_KNOCKBACK_RESISTANCE, 0.35); }

    public static boolean isTpRewardsEnabled() { return safeBool(ENABLE_TP_REWARDS, true); }
    public static double getTpRewardScaleMultiplier() { return safeDouble(TP_REWARD_SCALE_MULTIPLIER, 1.0); }
    public static double getFirstKillTpMultiplier() { return safeDouble(FIRST_KILL_TP_MULTIPLIER, 2.0); }
    public static double getMinFirstKillDamageShare() { return clampRatio(safeDouble(MIN_FIRST_KILL_DAMAGE_SHARE, 0.15), 0.15); }
    public static double getMinHardBossHpFraction() { return clampRatio(safeDouble(MIN_HARD_BOSS_HP_FRACTION, 0.05), 0.05); }
    public static int getTpAntiFarmWindowSeconds() { return safeInt(TP_ANTI_FARM_WINDOW_SECONDS, 600); }
    public static boolean isCompanionDamageCountsForFirstKill() { return safeBool(COMPANION_DAMAGE_COUNTS_FOR_FIRST_KILL, false); }

    public static boolean isAutoDetectForgeBossTag() { return safeBool(AUTO_DETECT_FORGE_BOSS_TAG, true); }
    public static String getAutoDetectedBossDefaultBand() { return safeString(AUTO_DETECTED_BOSS_DEFAULT_BAND, "PENULTIMATE_SAGA_START"); }

    public static Set<String> getExcludedBenchmarkSagasSet() {
        Set<String> c = cachedExcludedBenchmarkSagas;
        if (c == null) { bakeCaches(); c = cachedExcludedBenchmarkSagas; }
        return c;
    }

    public static Set<String> getDomainFlightSealBossesSet() {
        Set<String> c = cachedDomainFlightSealBosses;
        if (c == null) { bakeCaches(); c = cachedDomainFlightSealBosses; }
        return c;
    }

    public static Set<String> getDomainKiSuppressionBossesSet() {
        Set<String> c = cachedDomainKiSuppressionBosses;
        if (c == null) { bakeCaches(); c = cachedDomainKiSuppressionBosses; }
        return c;
    }

    public static Map<String, Double> getDimensionHpMultipliersMap() {
        Map<String, Double> c = cachedDimensionHpMults;
        if (c == null) { bakeCaches(); c = cachedDimensionHpMults; }
        return c;
    }

    public static Map<String, Double> getDimensionDamageMultipliersMap() {
        Map<String, Double> c = cachedDimensionDmgMults;
        if (c == null) { bakeCaches(); c = cachedDimensionDmgMults; }
        return c;
    }

    // --- Apotheosis & v1.3 Getters ---
    public static boolean isRestrictBossesToDmz() { return safeBool(RESTRICT_BOSSES_TO_DMZ, true); }
    public static boolean isKeepTwilightForestBosses() { return safeBool(KEEP_TWILIGHT_FOREST_BOSSES, true); }
    public static boolean isPreserveDimensionIfEmpty() { return safeBool(PRESERVE_DIMENSION_IF_EMPTY, true); }
    public static boolean isEnableExtraDmzOverworldBosses() { return safeBool(ENABLE_EXTRA_DMZ_OVERWORLD_BOSSES, true); }
    public static boolean isEnableExtraDmzNamekBosses() { return safeBool(ENABLE_EXTRA_DMZ_NAMEK_BOSSES, true); }
    public static boolean isEnableExtraDmzNetherAndDemonBosses() { return safeBool(ENABLE_EXTRA_DMZ_NETHER_AND_DEMON_BOSSES, true); }
    public static boolean isEnableExtraDmzEndAndOtherworldBosses() { return safeBool(ENABLE_EXTRA_DMZ_END_AND_OTHERWORLD_BOSSES, true); }
    public static boolean isEnableExtraDmzSparkingBosses() { return safeBool(ENABLE_EXTRA_DMZ_SPARKING_BOSSES, true); }
    public static boolean isScaleApotheosisInvaders() { return safeBool(SCALE_APOTHEOSIS_INVADERS, true); }
    public static boolean isDisableVanillaMinibosses() { return safeBool(DISABLE_VANILLA_MINIBOSSES, true); }

    public static Set<String> getAllowedBossNamespacesSet() {
        Set<String> c = cachedAllowedBossNamespaces;
        if (c == null) { bakeCaches(); c = cachedAllowedBossNamespaces; }
        return c;
    }

    public static Set<String> getPreservedBossDimensionsSet() {
        Set<String> c = cachedPreservedBossDimensions;
        if (c == null) { bakeCaches(); c = cachedPreservedBossDimensions; }
        return c;
    }

    public static boolean isMobScalingEnabled() { return safeBool(ENABLE_VANILLA_MOB_SCALING, true); }
    public static double getMobBaseHpMult() { return safeDouble(MOB_BASE_HP_MULTIPLIER, 1.25); }
    public static double getMobHpPerLevel() { return safeDouble(MOB_HP_PER_DMZ_LEVEL, 0.006); }
    public static double getMobMaxHpMult() { return safeDouble(MOB_MAX_HP_MULTIPLIER, 4.0); }
    public static double getMobBaseDmgMult() { return safeDouble(MOB_BASE_DAMAGE_MULTIPLIER, 1.10); }
    public static double getMobDmgPerLevel() { return safeDouble(MOB_DAMAGE_PER_DMZ_LEVEL, 0.004); }
    public static double getMobMaxDmgMult() { return safeDouble(MOB_MAX_DAMAGE_MULTIPLIER, 2.5); }
    public static double getMobMaxBonusArmor() { return safeDouble(MOB_MAX_BONUS_ARMOR, 4.0); }
    public static double getMobDifficultyScaleFactor() { return safeDouble(MOB_DIFFICULTY_SCALE_FACTOR, 0.25); }
    public static double getMobHardMaxHpMult() { return safeDouble(MOB_HARD_MAX_HP_MULTIPLIER, 6.0); }
    public static double getMobHardMaxDmgMult() { return safeDouble(MOB_HARD_MAX_DAMAGE_MULTIPLIER, 3.5); }
    public static double getMobScanRange() { return safeDouble(MOB_PLAYER_SCAN_RANGE, 96.0); }

    public static boolean isMinibossScalingEnabled() { return safeBool(ENABLE_VANILLA_MINIBOSS_SCALING, true); }
    public static boolean isEnableModdedMinibossPresets() { return safeBool(ENABLE_MODDED_MINIBOSS_PRESETS, true); }
    public static double getMinibossMinHpMult() { return safeDouble(MINIBOSS_MIN_HP_MULTIPLIER, 2.5); }
    public static double getMinibossMaxHpMult() { return safeDouble(MINIBOSS_MAX_HP_MULTIPLIER, 200.0); }
    public static double getMinibossTargetBaseHits() { return safeDouble(MINIBOSS_TARGET_BASE_HITS, 20.0); }
    public static double getMinibossMinDmgMult() { return safeDouble(MINIBOSS_MIN_DAMAGE_MULTIPLIER, 1.5); }
    public static double getMinibossMaxDmgMult() { return safeDouble(MINIBOSS_MAX_DAMAGE_MULTIPLIER, 25.0); }
    public static double getMinibossMaxHitPct() { return safeDouble(MINIBOSS_MAX_HIT_PERCENT_PLAYER_HP, 0.22); }
    public static double getMinibossMaxDotHitPct() { return safeDouble(MINIBOSS_MAX_DOT_HIT_PERCENT_PLAYER_HP, 0.06); }
    public static double getMinibossBonusArmor() { return safeDouble(MINIBOSS_BONUS_ARMOR, 8.0); }
    public static double getMinibossBonusToughness() { return safeDouble(MINIBOSS_BONUS_TOUGHNESS, 4.0); }

    public static boolean isBossScalingEnabled() { return safeBool(ENABLE_VANILLA_BOSS_SCALING, true); }
    public static boolean isEnableModdedBossPresets() { return safeBool(ENABLE_MODDED_BOSS_PRESETS, true); }
    public static boolean isEnableCataclysmBossScaling() { return safeBool(ENABLE_CATACLYSM_BOSS_SCALING, false); }
    public static double getBossMinHpMult() { return safeDouble(BOSS_MIN_HP_MULTIPLIER, 5.0); }
    public static double getBossMaxHpMult() { return safeDouble(BOSS_MAX_HP_MULTIPLIER, 1500.0); }
    public static double getBossTargetBaseHits() { return safeDouble(BOSS_TARGET_BASE_HITS, 45.0); }
    public static double getBossMinDmgMult() { return safeDouble(BOSS_MIN_DAMAGE_MULTIPLIER, 2.0); }
    public static double getBossMaxDmgMult() { return safeDouble(BOSS_MAX_DAMAGE_MULTIPLIER, 60.0); }
    public static double getBossMaxHitPct() { return safeDouble(BOSS_MAX_HIT_PERCENT_PLAYER_HP, 0.28); }
    public static double getBossMaxDotHitPct() { return safeDouble(BOSS_MAX_DOT_HIT_PERCENT_PLAYER_HP, 0.08); }
    public static double getBossBonusArmor() { return safeDouble(BOSS_BONUS_ARMOR, 14.0); }
    public static double getBossBonusToughness() { return safeDouble(BOSS_BONUS_TOUGHNESS, 8.0); }
    public static double getBossScanRange() { return safeDouble(BOSS_PLAYER_SCAN_RANGE, 256.0); }
    public static boolean isScaleEnderDragonCrystalHealing() { return safeBool(SCALE_ENDER_DRAGON_CRYSTAL_HEALING, true); }
    public static double getCrystalHealScaleFactor() { return safeDouble(CRYSTAL_HEAL_SCALE_FACTOR, 0.65); }
    public static double getMaxCrystalHealPercentPerSecond() { return safeDouble(MAX_CRYSTAL_HEAL_PERCENT_PER_SECOND, 0.012); }
    public static boolean isScaleWitherPassiveRegen() { return safeBool(SCALE_WITHER_PASSIVE_REGEN, true); }
    public static double getWitherRegenScaleFactor() { return safeDouble(WITHER_REGEN_SCALE_FACTOR, 0.50); }
    public static double getMaxWitherRegenPercentPerSecond() { return safeDouble(MAX_WITHER_REGEN_PERCENT_PER_SECOND, 0.005); }

    public static String getPartyScalingMode() { return normalizePartyScalingMode(safeString(PARTY_SCALING_MODE, "WEAKEST")); }
    public static double getPartyScanRange() { return safeDouble(PARTY_SCAN_RANGE, 96.0); }
    public static double getPartyBonusHpPerExtraPlayer() { return safeDouble(PARTY_BONUS_HP_PER_EXTRA_PLAYER, 0.35); }
    public static double getMaxPartyHpBonusMultiplier() { return safeDouble(MAX_PARTY_HP_BONUS_MULTIPLIER, 2.5); }
    public static boolean isDynamicCoopJoinScaling() { return safeBool(DYNAMIC_COOP_JOIN_SCALING, true); }
    public static boolean isEnableLazyCombatRescale() { return safeBool(ENABLE_LAZY_COMBAT_RESCALE, true); }
    public static boolean isAnnounceScaledBosses() { return safeBool(ANNOUNCE_SCALED_BOSSES, true); }
    public static boolean isSkipTamedAndOwnedEntities() { return safeBool(SKIP_TAMED_AND_OWNED_ENTITIES, true); }

    public static boolean isAutoDetectDmzOverhaul() { return safeBool(AUTO_DETECT_DMZ_OVERHAUL, true); }
    public static boolean isUncappedBossScalingWithOverhaul() { return safeBool(UNCAPPED_BOSS_SCALING_WITH_OVERHAUL, true); }
    public static boolean isAutoDetectDmzSparking() { return safeBool(AUTO_DETECT_DMZ_SPARKING, true); }
    public static boolean isUncappedBossScalingWithSparking() { return safeBool(UNCAPPED_BOSS_SCALING_WITH_SPARKING, true); }
    public static boolean isAutoDetectDmzUltra() { return safeBool(AUTO_DETECT_DMZ_ULTRA, true); }
    public static boolean isUncappedBossScalingWithUltra() { return safeBool(UNCAPPED_BOSS_SCALING_WITH_ULTRA, true); }
    public static boolean isAutoDetectDmzNoea() { return safeBool(AUTO_DETECT_DMZ_NOEA, true); }
    public static boolean isUncappedBossScalingWithNoea() { return safeBool(UNCAPPED_BOSS_SCALING_WITH_NOEA, true); }

    public static boolean isEnableDifficultyScaling() { return safeBool(ENABLE_DIFFICULTY_SCALING, true); }
    public static boolean isDifficultyAffectsNormalMobs() { return safeBool(DIFFICULTY_AFFECTS_NORMAL_MOBS, true); }
    public static String getDualDifficultyMode() { return safeString(DUAL_DIFFICULTY_MODE, "HIGHEST"); }
    public static boolean isIncludeOverhaulPrestigeDifficulty() { return safeBool(INCLUDE_OVERHAUL_PRESTIGE_DIFFICULTY, false); }

    public static boolean isBlacklistedEntity(String entityId) {
        if (entityId == null || entityId.isEmpty()) return false;
        Set<String> c = cachedEntityBlacklist;
        if (c == null) { bakeCaches(); c = cachedEntityBlacklist; }
        return c.contains(entityId.toLowerCase(Locale.ROOT));
    }

    public static boolean isCataclysmBossId(String entityId) {
        if (entityId == null || entityId.isEmpty()) return false;
        Set<String> c = cachedCataclysmIds;
        if (c == null) { bakeCaches(); c = cachedCataclysmIds; }
        return c.contains(entityId.toLowerCase(Locale.ROOT));
    }

    public static boolean isAllowedMobNamespace(String namespace) {
        if (namespace == null || namespace.isEmpty()) return false;
        Set<String> c = cachedAllowedMobNamespaces;
        if (c == null) { bakeCaches(); c = cachedAllowedMobNamespaces; }
        return c.contains(namespace.toLowerCase(Locale.ROOT));
    }

    public static boolean isBossEntityId(String entityId) {
        if (entityId == null || entityId.isEmpty()) return false;
        Set<String> c = cachedBossIds;
        if (c == null) { bakeCaches(); c = cachedBossIds; }
        return c.contains(entityId.toLowerCase(Locale.ROOT));
    }

    public static boolean isMinibossEntityId(String entityId) {
        if (entityId == null || entityId.isEmpty()) return false;
        Set<String> c = cachedMinibossIds;
        if (c == null) { bakeCaches(); c = cachedMinibossIds; }
        return c.contains(entityId.toLowerCase(Locale.ROOT));
    }

    public static Set<String> getActiveBossIdsSet() {
        Set<String> c = cachedBossIds;
        if (c == null) { bakeCaches(); c = cachedBossIds; }
        return c;
    }

    public static Set<String> getActiveMinibossIdsSet() {
        Set<String> c = cachedMinibossIds;
        if (c == null) { bakeCaches(); c = cachedMinibossIds; }
        return c;
    }

    public static boolean trySetGameplayOption(String key, String value) {
        if (key == null || value == null) return false;
        try {
            switch (key) {
                case "progressionMode" -> BOSS_PROGRESSION_MODE.set(normalizeProgressionMode(value));
                case "flightSeal" -> ENABLE_FLIGHT_SEAL.set(Boolean.parseBoolean(value));
                case "combatOverhaul" -> ENABLE_BOSS_COMBAT_OVERHAUL.set(Boolean.parseBoolean(value));
                case "tpRewards" -> ENABLE_TP_REWARDS.set(Boolean.parseBoolean(value));
                default -> { return false; }
            }
            SPEC.save();
            bakeCaches();
            return true;
        } catch (IllegalStateException ignored) {
            return false;
        }
    }

    private static boolean safeBool(ForgeConfigSpec.BooleanValue v, boolean fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }

    private static int safeInt(ForgeConfigSpec.IntValue v, int fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }

    private static double safeDouble(ForgeConfigSpec.DoubleValue v, double fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }

    private static String safeString(ForgeConfigSpec.ConfigValue<String> v, String fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }

    private static List<? extends String> safeList(ForgeConfigSpec.ConfigValue<List<? extends String>> v, List<String> fallback) {
        try { return v.get(); } catch (IllegalStateException ignored) { return fallback; }
    }
}
