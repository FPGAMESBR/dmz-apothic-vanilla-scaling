package com.dmzscaling;

import com.dmzscaling.config.DmzScalingConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure, immutable-friendly helpers for Apotheosis boss/miniboss filtering, empty-dimension protection,
 * party aggregation, 2-stage DMZ Defense-aware scaling, DoT soft caps, and boss regen scaling.
 */
public final class DmzScalingHelpers {

    public static final String TWILIGHT_FOREST_DIM = "twilightforest:twilight_forest";
    public static final String DMZ_OVERHAUL_MOD_ID = "dmzrevamp";
    public static final String DMZ_SPARKING_MOD_ID = "dmzsparking";
    public static final String DMZ_ULTRA_MOD_ID = "dmzultra";
    /** Internal float-overflow safety ceiling (1 billion HP) when Overhaul uncapped mode is active. */
    public static final double SAFE_MAX_ENTITY_HP = 1_000_000_000.0;
    /** Internal float-overflow safety ceiling for uncapped Overhaul damage multiplier (Stage 2 soft cap still applies). */
    public static final double SAFE_MAX_DMG_MULTIPLIER = 1_000_000.0;

    private static volatile Map<String, Integer> lastLoadedBossCountsByDimension = Collections.emptyMap();
    private static volatile int lastLoadedBossTotal = 0;

    public enum ScalingTier {
        NONE,
        VANILLA_MOB,
        VANILLA_MINIBOSS,
        VANILLA_BOSS
    }

    public enum PlayerDataState {
        LOADED("Loaded"),
        NEW_WORLD_CHARACTER("New World Character"),
        NOT_CREATED("Not Created");

        private final String displayName;

        PlayerDataState(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }

        public boolean isReadyForScaling() {
            return this != NOT_CREATED;
        }
    }

    public record DifficultyScale(
            boolean chosen,
            String label,
            double hpMultiplier,
            double damageMultiplier
    ) {
        public static final DifficultyScale UNSELECTED = new DifficultyScale(false, "Not Selected (Normal)", 1.0, 1.0);
        public static final DifficultyScale NORMAL = new DifficultyScale(true, "Normal", 1.0, 1.0);
    }

    public record DifficultyBreakdown(
            boolean storyChosen,
            String storyLabel,
            double storyHpMultiplier,
            double storyDamageMultiplier,
            boolean ultraChosen,
            String ultraLabel,
            double ultraRawHpMultiplier,
            double ultraRawDamageMultiplier,
            double ultraEffectiveHpMultiplier,
            double ultraEffectiveDamageMultiplier,
            double prestigeMultiplier,
            String dualMode,
            DifficultyScale effective
    ) {
        public static final DifficultyBreakdown UNSELECTED = new DifficultyBreakdown(
                false, "Not Selected", 1.0, 1.0,
                false, "Standard", 1.0, 1.0, 1.0, 1.0,
                1.0, "HIGHEST", DifficultyScale.UNSELECTED
        );

        public DifficultyScale safeEffective() {
            return (effective != null) ? effective : DifficultyScale.UNSELECTED;
        }
    }

    public record PlayerBasePower(
            int dmzLevel,
            double baseMaxHp,
            double baseOffense,
            DifficultyScale difficulty
    ) {
        public static final PlayerBasePower VANILLA_DEFAULT = new PlayerBasePower(1, 20.0, 4.0, DifficultyScale.UNSELECTED);

        public PlayerBasePower(int dmzLevel, double baseMaxHp, double baseOffense) {
            this(dmzLevel, baseMaxHp, baseOffense, DifficultyScale.NORMAL);
        }

        public DifficultyScale safeDifficulty() {
            return (difficulty != null) ? difficulty : DifficultyScale.UNSELECTED;
        }
    }

    public record PlayerPowerDiagnostics(
            PlayerBasePower power,
            int powerReleasePercent,
            double normalizedMelee,
            double normalizedStrike,
            double normalizedKi,
            boolean overhaulDetected,
            boolean sparkingDetected,
            boolean ultraDetected,
            boolean ignoreStrikeAsSpeed,
            boolean uncappedOverhaulMode,
            PlayerDataState dataState,
            DifficultyBreakdown difficultyBreakdown
    ) {
        public PlayerPowerDiagnostics(
                PlayerBasePower power,
                int powerReleasePercent,
                double normalizedMelee,
                double normalizedStrike,
                double normalizedKi,
                boolean overhaulDetected,
                boolean ignoreStrikeAsSpeed,
                boolean uncappedOverhaulMode
        ) {
            this(
                    power,
                    powerReleasePercent,
                    normalizedMelee,
                    normalizedStrike,
                    normalizedKi,
                    overhaulDetected,
                    false,
                    false,
                    ignoreStrikeAsSpeed,
                    uncappedOverhaulMode,
                    PlayerDataState.LOADED,
                    DifficultyBreakdown.UNSELECTED
            );
        }

        public PlayerPowerDiagnostics(
                PlayerBasePower power,
                int powerReleasePercent,
                double normalizedMelee,
                double normalizedStrike,
                double normalizedKi,
                boolean overhaulDetected,
                boolean ignoreStrikeAsSpeed,
                boolean uncappedOverhaulMode,
                PlayerDataState dataState,
                DifficultyBreakdown difficultyBreakdown
        ) {
            this(
                    power,
                    powerReleasePercent,
                    normalizedMelee,
                    normalizedStrike,
                    normalizedKi,
                    overhaulDetected,
                    false,
                    false,
                    ignoreStrikeAsSpeed,
                    uncappedOverhaulMode,
                    dataState,
                    difficultyBreakdown
            );
        }

        public PlayerDataState safeDataState() {
            return (dataState != null) ? dataState : PlayerDataState.NOT_CREATED;
        }

        public DifficultyBreakdown safeDifficultyBreakdown() {
            return (difficultyBreakdown != null) ? difficultyBreakdown : DifficultyBreakdown.UNSELECTED;
        }

        public static PlayerPowerDiagnostics defaultDiagnostics() {
            boolean overhaul = isDmzRevampLoaded();
            boolean sparking = isDmzSparkingLoaded();
            boolean ultra = isDmzUltraLoaded();
            return new PlayerPowerDiagnostics(
                    PlayerBasePower.VANILLA_DEFAULT,
                    100,
                    4.0,
                    0.0,
                    0.0,
                    overhaul,
                    sparking,
                    ultra,
                    shouldIgnoreStrikeAsSpeed(overhaul),
                    isEffectiveUncappedBossMode(overhaul, sparking, ultra),
                    PlayerDataState.NOT_CREATED,
                    DifficultyBreakdown.UNSELECTED
            );
        }
    }

    public record ComputedScaling(
            ScalingTier tier,
            double hpMultiplier,
            double damageMultiplier,
            double bonusArmor,
            double bonusToughness
    ) {
    }

    private DmzScalingHelpers() {
    }

    public static Map<String, Integer> getLastLoadedBossCountsByDimension() {
        return lastLoadedBossCountsByDimension;
    }

    public static int getLastLoadedBossTotal() {
        return lastLoadedBossTotal;
    }

    // -------------------------------------------------------------------------
    // 1. Apotheosis BossRegistry & MinibossRegistry JSON Filters
    // -------------------------------------------------------------------------

    public static void filterBossRegistryMap(Map<ResourceLocation, JsonElement> map) {
        filterBossRegistryMap(
                map,
                DmzScalingConfig.isRestrictBossesToDmz(),
                DmzScalingConfig.isKeepTwilightForestBosses(),
                DmzScalingConfig.isPreserveDimensionIfEmpty(),
                DmzScalingConfig.isEnableExtraDmzOverworldBosses(),
                DmzScalingConfig.isEnableExtraDmzNamekBosses(),
                DmzScalingConfig.isEnableExtraDmzNetherAndDemonBosses(),
                DmzScalingConfig.isEnableExtraDmzEndAndOtherworldBosses(),
                DmzScalingConfig.getAllowedBossNamespacesSet(),
                DmzScalingConfig.getPreservedBossDimensionsSet()
        );
    }

    public static void filterBossRegistryMap(
            Map<ResourceLocation, JsonElement> map,
            boolean restrictToDmz,
            boolean keepPreservedDims,
            boolean preserveDimIfEmpty,
            boolean enableExtraOverworld,
            boolean enableExtraNamek,
            boolean enableExtraNetherDemon,
            boolean enableExtraEndOtherworld,
            Set<String> allowedNamespaces,
            Set<String> preservedDimensions
    ) {
        if (map == null || map.isEmpty()) {
            return;
        }

        // Snapshot original non-bundled entries per dimension for empty-dimension fallback protection
        Map<String, Map<ResourceLocation, JsonElement>> originalByDim = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : map.entrySet()) {
            ResourceLocation key = entry.getKey();
            JsonElement elem = entry.getValue();
            if (key != null && isBundledExtraDisabled(
                    key.m_135815_(),
                    enableExtraOverworld,
                    enableExtraNamek,
                    enableExtraNetherDemon,
                    enableExtraEndOtherworld
            )) {
                continue;
            }
            if (elem != null && elem.isJsonObject()) {
                for (String dim : extractDimensionList(elem.getAsJsonObject())) {
                    originalByDim.computeIfAbsent(dim, k -> new LinkedHashMap<>()).put(key, elem);
                }
            }
        }

        int keptDmz = 0;
        int keptPreserved = 0;
        int removed = 0;

        Iterator<Map.Entry<ResourceLocation, JsonElement>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, JsonElement> entry = it.next();
            ResourceLocation key = entry.getKey();
            JsonElement elem = entry.getValue();

            if (key != null && isBundledExtraDisabled(
                    key.m_135815_(),
                    enableExtraOverworld,
                    enableExtraNamek,
                    enableExtraNetherDemon,
                    enableExtraEndOtherworld
            )) {
                it.remove();
                removed++;
                continue;
            }

            if (!restrictToDmz) {
                continue;
            }

            if (elem == null || !elem.isJsonObject()) {
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            String entityId = obj.has("entity") && obj.get("entity").isJsonPrimitive()
                    ? obj.get("entity").getAsString()
                    : "";
            List<String> dims = extractDimensionList(obj);
            boolean hasPreservedDim = hasAnyPreservedDimension(dims, preservedDimensions);

            Decision decision = classifyApotheosisBoss(
                    entityId,
                    hasPreservedDim,
                    restrictToDmz,
                    keepPreservedDims,
                    allowedNamespaces
            );
            if (decision == Decision.KEEP_DMZ) {
                keptDmz++;
            } else if (decision == Decision.KEEP_TWILIGHT) {
                keptPreserved++;
            } else {
                it.remove();
                removed++;
            }
        }

        // Empty-dimension safety fallback: never leave a dimension with 0 bosses if it had bosses before
        int restoredFallback = 0;
        if (restrictToDmz && preserveDimIfEmpty && !originalByDim.isEmpty()) {
            Set<String> survivingDims = new HashSet<>();
            for (JsonElement elem : map.values()) {
                if (elem != null && elem.isJsonObject()) {
                    survivingDims.addAll(extractDimensionList(elem.getAsJsonObject()));
                }
            }
            for (Map.Entry<String, Map<ResourceLocation, JsonElement>> dimEntry : originalByDim.entrySet()) {
                String dim = dimEntry.getKey();
                if (!survivingDims.contains(dim)) {
                    for (Map.Entry<ResourceLocation, JsonElement> restore : dimEntry.getValue().entrySet()) {
                        if (!map.containsKey(restore.getKey())) {
                            map.put(restore.getKey(), restore.getValue());
                            restoredFallback++;
                            removed = Math.max(0, removed - 1);
                        }
                    }
                }
            }
        }

        // Record dimension summary for /dmzscaling bosses command
        Map<String, Integer> dimCounts = new LinkedHashMap<>();
        for (JsonElement elem : map.values()) {
            if (elem != null && elem.isJsonObject()) {
                for (String d : extractDimensionList(elem.getAsJsonObject())) {
                    dimCounts.put(d, dimCounts.getOrDefault(d, 0) + 1);
                }
            }
        }
        lastLoadedBossCountsByDimension = Collections.unmodifiableMap(dimCounts);
        lastLoadedBossTotal = map.size();

        DmzScalingMod.LOGGER.info(
                "[DMZ Scaling] Filtered Apotheosis BossRegistry: kept {} DMZ bosses, {} preserved-dimension bosses, restored {} empty-dimension fallback entries, removed {} non-DMZ bosses.",
                keptDmz, keptPreserved, restoredFallback, removed
        );
    }

    public static boolean isBundledExtraDisabled(
            String resourcePath,
            boolean enableOverworld,
            boolean enableNamek,
            boolean enableNetherDemon,
            boolean enableEndOtherworld
    ) {
        if (resourcePath == null || !resourcePath.startsWith("dmz_extra/")) {
            return false;
        }
        String file = resourcePath.substring("dmz_extra/".length());
        if (file.startsWith("namek_")) {
            return !enableNamek;
        }
        if (file.startsWith("nether_")) {
            return !enableNetherDemon;
        }
        if (file.startsWith("end_")) {
            return !enableEndOtherworld;
        }
        return !enableOverworld;
    }

    public static void filterMinibossRegistryMap(Map<ResourceLocation, JsonElement> map) {
        if (map == null || map.isEmpty() || !DmzScalingConfig.isDisableVanillaMinibosses()) {
            return;
        }
        boolean keepPreservedDims = DmzScalingConfig.isKeepTwilightForestBosses();
        Set<String> allowedNamespaces = DmzScalingConfig.getAllowedBossNamespacesSet();
        Set<String> preservedDims = DmzScalingConfig.getPreservedBossDimensionsSet();

        int removed = 0;
        Iterator<Map.Entry<ResourceLocation, JsonElement>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, JsonElement> entry = it.next();
            JsonElement elem = entry.getValue();
            if (elem == null || !elem.isJsonObject()) {
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            List<String> dims = extractDimensionList(obj);
            if (keepPreservedDims && hasAnyPreservedDimension(dims, preservedDims)) {
                continue;
            }
            if (hasAllowedMinibossEntity(obj, allowedNamespaces)) {
                continue;
            }
            it.remove();
            removed++;
        }
        if (removed > 0) {
            DmzScalingMod.LOGGER.info("[DMZ Scaling] Filtered {} non-DMZ entries from Apotheosis MinibossRegistry.", removed);
        }
    }

    private static boolean hasAllowedMinibossEntity(JsonObject obj, Set<String> allowedNamespaces) {
        if (obj.has("entities") && obj.get("entities").isJsonArray()) {
            for (JsonElement e : obj.getAsJsonArray("entities")) {
                if (e != null && e.isJsonPrimitive() && isAllowedBossEntity(e.getAsString(), allowedNamespaces)) {
                    return true;
                }
            }
        }
        if (obj.has("entity") && obj.get("entity").isJsonPrimitive()) {
            return isAllowedBossEntity(obj.get("entity").getAsString(), allowedNamespaces);
        }
        return false;
    }

    public enum Decision {
        KEEP_DMZ,
        KEEP_TWILIGHT,
        REMOVE
    }

    public static Decision classifyApotheosisBoss(
            String entityId,
            boolean hasTwilightDimension,
            boolean restrictToDmz,
            boolean keepTwilight
    ) {
        return classifyApotheosisBoss(
                entityId,
                hasTwilightDimension,
                restrictToDmz,
                keepTwilight,
                DmzScalingConfig.getAllowedBossNamespacesSet()
        );
    }

    public static Decision classifyApotheosisBoss(
            String entityId,
            boolean hasPreservedDimension,
            boolean restrictToDmz,
            boolean keepPreservedDims,
            Set<String> allowedNamespaces
    ) {
        if (isAllowedBossEntity(entityId, allowedNamespaces)) {
            return Decision.KEEP_DMZ;
        }
        if (!restrictToDmz) {
            return Decision.KEEP_DMZ;
        }
        if (keepPreservedDims && hasPreservedDimension) {
            return Decision.KEEP_TWILIGHT;
        }
        return Decision.REMOVE;
    }

    public static boolean isAllowedBossEntity(String entityId, Set<String> allowedNamespaces) {
        if (entityId == null || entityId.isEmpty()) {
            return false;
        }
        int colon = entityId.indexOf(':');
        if (colon <= 0) {
            return false;
        }
        String ns = entityId.substring(0, colon).toLowerCase(Locale.ROOT);
        if (allowedNamespaces == null || allowedNamespaces.isEmpty()) {
            return "dragonminez".equals(ns) || "dmzsparking".equals(ns) || "dmzultra".equals(ns) || "dmzrevamp".equals(ns);
        }
        return allowedNamespaces.contains(ns);
    }

    public static List<String> extractDimensionList(JsonObject obj) {
        if (obj == null || !obj.has("dimensions") || !obj.get("dimensions").isJsonArray()) {
            return Collections.emptyList();
        }
        JsonArray arr = obj.getAsJsonArray("dimensions");
        List<String> dims = new ArrayList<>(arr.size());
        for (JsonElement e : arr) {
            if (e != null && e.isJsonPrimitive()) {
                dims.add(e.getAsString().toLowerCase(Locale.ROOT));
            }
        }
        return dims;
    }

    private static boolean hasAnyPreservedDimension(List<String> dims, Set<String> preservedDimensions) {
        if (dims == null || dims.isEmpty()) {
            return false;
        }
        Set<String> target = (preservedDimensions != null && !preservedDimensions.isEmpty())
                ? preservedDimensions
                : Set.of(TWILIGHT_FOREST_DIM);
        for (String d : dims) {
            if (target.contains(d.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldBlockApotheosisMiniboss(String entityId, String dimensionId) {
        if (!DmzScalingConfig.isDisableVanillaMinibosses()) {
            return false;
        }
        if (isAllowedBossEntity(entityId, DmzScalingConfig.getAllowedBossNamespacesSet())) {
            return false;
        }
        if (DmzScalingConfig.isKeepTwilightForestBosses() && dimensionId != null) {
            Set<String> preserved = DmzScalingConfig.getPreservedBossDimensionsSet();
            if (preserved.contains(dimensionId.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // 2. Entity Tier Classification & Party Aggregation
    // -------------------------------------------------------------------------

    public static ScalingTier classifyEntityId(
            String entityId,
            boolean isEnemyInstance
    ) {
        if (entityId == null || entityId.isEmpty()) {
            return ScalingTier.NONE;
        }
        if (DmzScalingConfig.isBlacklistedEntity(entityId)) {
            return ScalingTier.NONE;
        }
        if (DmzScalingConfig.isBossScalingEnabled() && DmzScalingConfig.isBossEntityId(entityId)) {
            return ScalingTier.VANILLA_BOSS;
        }
        if (DmzScalingConfig.isMinibossScalingEnabled() && DmzScalingConfig.isMinibossEntityId(entityId)) {
            return ScalingTier.VANILLA_MINIBOSS;
        }
        int colon = entityId.indexOf(':');
        String ns = (colon > 0) ? entityId.substring(0, colon) : "minecraft";
        if (DmzScalingConfig.isMobScalingEnabled() && isEnemyInstance && DmzScalingConfig.isAllowedMobNamespace(ns)) {
            return ScalingTier.VANILLA_MOB;
        }
        return ScalingTier.NONE;
    }

    /**
     * Combines nearby players' DMZ Base Power according to partyScalingMode (STRONGEST, AVERAGE, NEAREST).
     * The first element in partyPowers is assumed to be the nearest player.
     */
    public static PlayerBasePower aggregatePartyPower(List<PlayerBasePower> partyPowers, String mode) {
        if (partyPowers == null || partyPowers.isEmpty()) {
            return PlayerBasePower.VANILLA_DEFAULT;
        }
        if (partyPowers.size() == 1) {
            return partyPowers.get(0);
        }
        String norm = (mode != null) ? mode.trim().toUpperCase(Locale.ROOT) : "STRONGEST";
        if ("NEAREST".equals(norm)) {
            return partyPowers.get(0);
        }
        if ("AVERAGE".equals(norm)) {
            long sumLvl = 0;
            double sumHp = 0.0;
            double sumOff = 0.0;
            double sumDiffHp = 0.0;
            double sumDiffDmg = 0.0;
            boolean anyChosen = false;
            String firstLabel = null;
            boolean sameLabel = true;
            for (PlayerBasePower p : partyPowers) {
                sumLvl += Math.max(1, p.dmzLevel());
                sumHp += Math.max(20.0, p.baseMaxHp());
                sumOff += Math.max(4.0, p.baseOffense());
                DifficultyScale d = p.safeDifficulty();
                if (d.chosen()) {
                    anyChosen = true;
                }
                sumDiffHp += d.chosen() ? sanitizePositive(d.hpMultiplier(), 1.0) : 1.0;
                sumDiffDmg += d.chosen() ? sanitizePositive(d.damageMultiplier(), 1.0) : 1.0;
                if (firstLabel == null) {
                    firstLabel = d.label();
                } else if (!firstLabel.equals(d.label())) {
                    sameLabel = false;
                }
            }
            int n = partyPowers.size();
            DifficultyScale avgDiff = anyChosen
                    ? new DifficultyScale(true, sameLabel ? firstLabel : "Party Avg", sumDiffHp / n, sumDiffDmg / n)
                    : DifficultyScale.UNSELECTED;
            return new PlayerBasePower((int) Math.round((double) sumLvl / n), sumHp / n, sumOff / n, avgDiff);
        }
        // Default: STRONGEST
        PlayerBasePower best = partyPowers.get(0);
        double bestScore = best.baseOffense() * 100.0 + best.baseMaxHp() + best.dmzLevel();
        DifficultyScale hardestDiff = best.safeDifficulty();
        double hardestDiffScore = hardestDiff.chosen()
                ? sanitizePositive(hardestDiff.hpMultiplier(), 1.0) * sanitizePositive(hardestDiff.damageMultiplier(), 1.0)
                : -1.0;
        for (int i = 1; i < partyPowers.size(); i++) {
            PlayerBasePower cand = partyPowers.get(i);
            double score = cand.baseOffense() * 100.0 + cand.baseMaxHp() + cand.dmzLevel();
            if (score > bestScore) {
                bestScore = score;
                best = cand;
            }
            DifficultyScale cd = cand.safeDifficulty();
            if (cd.chosen()) {
                double dScore = sanitizePositive(cd.hpMultiplier(), 1.0) * sanitizePositive(cd.damageMultiplier(), 1.0);
                if (!hardestDiff.chosen() || dScore > hardestDiffScore) {
                    hardestDiff = cd;
                    hardestDiffScore = dScore;
                }
            }
        }
        return new PlayerBasePower(best.dmzLevel(), best.baseMaxHp(), best.baseOffense(), hardestDiff);
    }

    public static ComputedScaling applyPartyHpBonus(
            ComputedScaling base,
            int nearbyPartyCount,
            double bonusHpPerExtraPlayer,
            double maxPartyHpMultiplier,
            double tierMaxHpMultiplier
    ) {
        if (base == null || nearbyPartyCount <= 1 || bonusHpPerExtraPlayer <= 0.0) {
            return base;
        }
        double partyFactor = clamp(1.0 + (nearbyPartyCount - 1) * bonusHpPerExtraPlayer, 1.0, Math.max(1.0, maxPartyHpMultiplier));
        double boostedHpMult = clamp(base.hpMultiplier() * partyFactor, base.hpMultiplier(), Math.max(base.hpMultiplier(), tierMaxHpMultiplier * partyFactor));
        return new ComputedScaling(
                base.tier(),
                boostedHpMult,
                base.damageMultiplier(),
                base.bonusArmor(),
                base.bonusToughness()
        );
    }

    // -------------------------------------------------------------------------
    // 3. DMZ Overhaul Detection, Power Release Normalization & Scaling Math
    // -------------------------------------------------------------------------

    public static boolean isDmzRevampLoaded() {
        return isModLoadedSafe(DMZ_OVERHAUL_MOD_ID);
    }

    public static boolean isDmzSparkingLoaded() {
        return isModLoadedSafe(DMZ_SPARKING_MOD_ID);
    }

    public static boolean isDmzUltraLoaded() {
        return isModLoadedSafe(DMZ_ULTRA_MOD_ID);
    }

    public static boolean isDmzNoeaLoaded() {
        return isModLoadedSafe("noeabosses");
    }

    private static boolean isModLoadedSafe(String modId) {
        try {
            ModList list = ModList.get();
            return list != null && list.isLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean shouldIgnoreStrikeAsSpeed(boolean revampLoaded) {
        return revampLoaded && DmzScalingConfig.isAutoDetectDmzOverhaul();
    }

    public static boolean isEffectiveOverhaulUncappedMode(boolean revampLoaded) {
        return revampLoaded
                && DmzScalingConfig.isAutoDetectDmzOverhaul()
                && DmzScalingConfig.isUncappedBossScalingWithOverhaul();
    }

    public static boolean isEffectiveUncappedBossMode(boolean revampLoaded, boolean sparkingLoaded, boolean ultraLoaded) {
        return isEffectiveUncappedBossMode(revampLoaded, sparkingLoaded, ultraLoaded, isDmzNoeaLoaded());
    }

    public static boolean isEffectiveUncappedBossMode(boolean revampLoaded, boolean sparkingLoaded, boolean ultraLoaded, boolean noeaLoaded) {
        if (isEffectiveOverhaulUncappedMode(revampLoaded)) {
            return true;
        }
        if (sparkingLoaded
                && DmzScalingConfig.isAutoDetectDmzSparking()
                && DmzScalingConfig.isUncappedBossScalingWithSparking()) {
            return true;
        }
        if (ultraLoaded
                && DmzScalingConfig.isAutoDetectDmzUltra()
                && DmzScalingConfig.isUncappedBossScalingWithUltra()) {
            return true;
        }
        return noeaLoaded
                && DmzScalingConfig.isAutoDetectDmzNoea()
                && DmzScalingConfig.isUncappedBossScalingWithNoea();
    }

    public static boolean isEffectiveUncappedBossMode() {
        return isEffectiveUncappedBossMode(isDmzRevampLoaded(), isDmzSparkingLoaded(), isDmzUltraLoaded(), isDmzNoeaLoaded());
    }

    /**
     * Normalizes a DMZ StatsData damage reading (which DMZ multiplies by powerRelease / 100.0)
     * back to 100% untransformed BASE release, preserving the unscaled base attribute component
     * (1.0 for MELEE_DAMAGE, 0.0 for KI_DAMAGE / Strike).
     */
    public static double normalizeForPowerRelease(double rawDamage, int powerReleasePercent, double unscaledBaseAttr) {
        if (!Double.isFinite(rawDamage) || rawDamage <= 0.0) {
            return 0.0;
        }
        if (powerReleasePercent <= 0 || powerReleasePercent == 100) {
            return rawDamage;
        }
        double base = Math.max(0.0, unscaledBaseAttr);
        if (rawDamage <= base) {
            return rawDamage;
        }
        double releaseRatio = powerReleasePercent / 100.0;
        return base + ((rawDamage - base) / releaseRatio);
    }

    /**
     * Resolves untransformed 100%-release base damage safely even when the player's
     * current Power Release is 0% (powered down / resting).
     * - When powerRelease > 0: normalizes the form-free reading (rawNoForms) back to 100% release.
     * - Also evaluates maxWithForms (which DMZ always computes at 100% release) stripped of active
     *   multipliers so 0% Power Release or Overhaul getMaxKiDamage() hooks never collapse Offense to 4.0.
     */
    public static double resolveBaseDamageAtFullRelease(
            double rawNoForms,
            double maxWithForms,
            double totalMultiplier,
            int powerReleasePercent,
            double unscaledBaseAttr
    ) {
        double base = Math.max(0.0, unscaledBaseAttr);
        double fromRelease = (powerReleasePercent > 0)
                ? normalizeForPowerRelease(rawNoForms, powerReleasePercent, base)
                : 0.0;
        double safeMult = (Double.isFinite(totalMultiplier) && totalMultiplier > 1.0) ? totalMultiplier : 1.0;
        double fromMax = (Double.isFinite(maxWithForms) && maxWithForms > base)
                ? base + ((maxWithForms - base) / safeMult)
                : Math.max(0.0, Double.isFinite(maxWithForms) ? maxWithForms : 0.0);
        if (powerReleasePercent <= 0) {
            return fromMax;
        }
        return Math.max(fromRelease, fromMax);
    }

    /**
     * Computes untransformed BASE offense at 100% Power Release.
     * When DMZ: OVERHAUL (dmzrevamp) is active, ignores rawStrike because Overhaul repurposes
     * getStrikeDamageNoForms() into Speed (SPD).
     */
    public static double computeBaseOffense(
            double rawMelee,
            double rawStrike,
            double rawKi,
            int powerReleasePercent,
            boolean ignoreStrikeAsSpeed
    ) {
        double normMelee = normalizeForPowerRelease(rawMelee, powerReleasePercent, 1.0);
        double normKi = normalizeForPowerRelease(rawKi, powerReleasePercent, 0.0);
        double best = Math.max(normMelee, normKi);
        if (!ignoreStrikeAsSpeed) {
            double normStrike = normalizeForPowerRelease(rawStrike, powerReleasePercent, 0.0);
            best = Math.max(best, normStrike);
        }
        return Math.max(4.0, best);
    }

    /**
     * Classifies a player's DragonMine Z StatsData readiness on the server.
     * In a brand-new world, DragonMine Z only sets isDataLoaded=true on disk load or clone/respawn,
     * never on CreateCharacterC2S; therefore a newly created character is recognized via
     * hasCreatedCharacter, difficultyChosen, or progressed level/maxHealth.
     */
    public static PlayerDataState classifyPlayerDataState(
            boolean dataLoaded,
            boolean hasCreatedCharacter,
            boolean difficultyChosen,
            int level,
            float maxHealth
    ) {
        if (dataLoaded) {
            return PlayerDataState.LOADED;
        }
        if (hasCreatedCharacter || difficultyChosen || level > 1 || maxHealth > 20.0f) {
            return PlayerDataState.NEW_WORLD_CHARACTER;
        }
        return PlayerDataState.NOT_CREATED;
    }

    public static String normalizeDualDifficultyMode(String rawMode) {
        if (rawMode == null || rawMode.isBlank()) {
            return "HIGHEST";
        }
        String norm = rawMode.trim().toUpperCase(Locale.ROOT);
        return switch (norm) {
            case "HIGHEST", "STACK", "STORY_ONLY", "ULTRA_ONLY" -> norm;
            default -> "HIGHEST";
        };
    }

    /**
     * Evaluates both difficulty layers independently (DMZ / OVERHAUL Story + DMZ Ultra Beyond Hard)
     * plus optional Overhaul Prestige difficulty multiplier according to dualDifficultyMode
     * (HIGHEST, STACK, STORY_ONLY, ULTRA_ONLY).
     */
    public static DifficultyBreakdown evaluateDualDifficulty(
            boolean storyChosen,
            String storyName,
            double storyHpMult,
            double storyDmgMult,
            double hardHpMult,
            double hardDmgMult,
            boolean ultraChosen,
            String ultraTierId,
            double ultraTierHpMult,
            double ultraTierDmgMult,
            String dualModeRaw,
            double prestigeMultiplier
    ) {
        String mode = normalizeDualDifficultyMode(dualModeRaw);
        double sHp = storyChosen ? sanitizePositive(storyHpMult, 1.0) : 1.0;
        double sDmg = storyChosen ? sanitizePositive(storyDmgMult, 1.0) : 1.0;
        String storyLabel = storyChosen ? formatDifficultyName(storyName) : "Not Selected";

        double hHp = sanitizePositive(hardHpMult, 2.0);
        double hDmg = sanitizePositive(hardDmgMult, 1.5);
        double uRawHp = ultraChosen ? sanitizePositive(ultraTierHpMult, 1.0) : 1.0;
        double uRawDmg = ultraChosen ? sanitizePositive(ultraTierDmgMult, 1.0) : 1.0;
        double uEffHp = ultraChosen ? hHp * uRawHp : 1.0;
        double uEffDmg = ultraChosen ? hDmg * uRawDmg : 1.0;
        String ultraLabel = ultraChosen ? formatDifficultyName(ultraTierId) : "Standard";

        double pMult = (Double.isFinite(prestigeMultiplier) && prestigeMultiplier > 1.0) ? prestigeMultiplier : 1.0;

        boolean chosen = false;
        String label = DifficultyScale.UNSELECTED.label();
        double finalHp = 1.0;
        double finalDmg = 1.0;

        switch (mode) {
            case "STORY_ONLY" -> {
                if (storyChosen) {
                    chosen = true;
                    label = storyLabel;
                    finalHp = sHp;
                    finalDmg = sDmg;
                }
            }
            case "ULTRA_ONLY" -> {
                if (ultraChosen) {
                    chosen = true;
                    label = ultraLabel + " (DMZ Ultra)";
                    finalHp = uEffHp;
                    finalDmg = uEffDmg;
                }
            }
            case "STACK" -> {
                if (storyChosen && ultraChosen) {
                    chosen = true;
                    label = storyLabel + " + " + ultraLabel;
                    finalHp = sHp * uRawHp;
                    finalDmg = sDmg * uRawDmg;
                } else if (storyChosen) {
                    chosen = true;
                    label = storyLabel;
                    finalHp = sHp;
                    finalDmg = sDmg;
                } else if (ultraChosen) {
                    chosen = true;
                    label = ultraLabel + " (DMZ Ultra)";
                    finalHp = uEffHp;
                    finalDmg = uEffDmg;
                }
            }
            default -> { // HIGHEST
                if (storyChosen && ultraChosen) {
                    chosen = true;
                    finalHp = Math.max(sHp, uEffHp);
                    finalDmg = Math.max(sDmg, uEffDmg);
                    if (finalHp > sHp + 1.0e-6 || finalDmg > sDmg + 1.0e-6) {
                        label = "HARD".equalsIgnoreCase(storyName)
                                ? ultraLabel + " (DMZ Ultra)"
                                : storyLabel + " · " + ultraLabel;
                    } else {
                        label = storyLabel;
                    }
                } else if (storyChosen) {
                    chosen = true;
                    label = storyLabel;
                    finalHp = sHp;
                    finalDmg = sDmg;
                } else if (ultraChosen) {
                    chosen = true;
                    label = ultraLabel + " (DMZ Ultra)";
                    finalHp = uEffHp;
                    finalDmg = uEffDmg;
                }
            }
        }

        if (pMult > 1.0) {
            if (chosen) {
                finalHp *= pMult;
                finalDmg *= pMult;
                label = label + String.format(Locale.ROOT, " (Prestige x%.2f)", pMult);
            } else {
                chosen = true;
                finalHp = pMult;
                finalDmg = pMult;
                label = String.format(Locale.ROOT, "Prestige x%.2f", pMult);
            }
        }

        DifficultyScale effective = chosen
                ? new DifficultyScale(true, label, finalHp, finalDmg)
                : DifficultyScale.UNSELECTED;

        return new DifficultyBreakdown(
                storyChosen,
                storyLabel,
                sHp,
                sDmg,
                ultraChosen,
                ultraLabel,
                uRawHp,
                uRawDmg,
                uEffHp,
                uEffDmg,
                pMult,
                mode,
                effective
        );
    }

    /**
     * Combines DragonMine Z / DMZ: OVERHAUL story difficulty (Easy, Normal, Hard, Nightmare, You Must DIE)
     * with DMZ Ultra's optional Beyond Hard tier (Very Hard, Extreme, Legendary, Ultra Instinct)
     * using the configured dualDifficultyMode.
     */
    public static DifficultyScale combineStoryAndUltraDifficulty(
            boolean difficultyChosen,
            String storyName,
            double storyHpMult,
            double storyDmgMult,
            boolean storyAtLeastHard,
            double hardHpMult,
            double hardDmgMult,
            boolean ultraTierAbove,
            String ultraTierId,
            double ultraTierHpMult,
            double ultraTierDmgMult
    ) {
        return evaluateDualDifficulty(
                difficultyChosen,
                storyName,
                storyHpMult,
                storyDmgMult,
                hardHpMult,
                hardDmgMult,
                ultraTierAbove,
                ultraTierId,
                ultraTierHpMult,
                ultraTierDmgMult,
                DmzScalingConfig.getDualDifficultyMode(),
                1.0
        ).safeEffective();
    }

    public static String formatDifficultyName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Normal";
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("YOU_MUST_DIE".equals(norm)) {
            return "You Must DIE";
        }
        String[] parts = norm.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) {
                sb.append(p.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.length() > 0 ? sb.toString() : "Normal";
    }

    private static double sanitizePositive(double value, double fallback) {
        return (Double.isFinite(value) && value > 0.0) ? value : fallback;
    }

    public static ComputedScaling computeVanillaMobScaling(PlayerBasePower power) {
        int lvl = Math.max(1, power.dmzLevel());
        double baseHp = DmzScalingConfig.getMobBaseHpMult();
        double maxHp = Math.max(baseHp, DmzScalingConfig.getMobMaxHpMult());
        double hardMaxHp = Math.max(maxHp, DmzScalingConfig.getMobHardMaxHpMult());
        double hpMult = clamp(baseHp + (lvl - 1) * DmzScalingConfig.getMobHpPerLevel(), baseHp, maxHp);

        double baseDmg = DmzScalingConfig.getMobBaseDmgMult();
        double maxDmg = Math.max(baseDmg, DmzScalingConfig.getMobMaxDmgMult());
        double hardMaxDmg = Math.max(maxDmg, DmzScalingConfig.getMobHardMaxDmgMult());
        double dmgMult = clamp(baseDmg + (lvl - 1) * DmzScalingConfig.getMobDmgPerLevel(), baseDmg, maxDmg);

        DifficultyScale diff = power.safeDifficulty();
        if (DmzScalingConfig.isEnableDifficultyScaling()
                && DmzScalingConfig.isDifficultyAffectsNormalMobs()
                && diff.chosen()) {
            double mobDiffWeight = clamp(DmzScalingConfig.getMobDifficultyScaleFactor(), 0.0, 1.0);
            double rawDiffHp = sanitizePositive(diff.hpMultiplier(), 1.0);
            double rawDiffDmg = sanitizePositive(diff.damageMultiplier(), 1.0);
            double dHp = Math.max(0.5, 1.0 + (rawDiffHp - 1.0) * mobDiffWeight);
            double dDmg = Math.max(0.5, 1.0 + (rawDiffDmg - 1.0) * mobDiffWeight);
            hpMult = clamp(hpMult * dHp, 1.0, hardMaxHp);
            dmgMult = clamp(dmgMult * dDmg, 1.0, hardMaxDmg);
        }

        double armorProgress = clamp((lvl - 1) / 350.0, 0.0, 1.0);
        double bonusArmor = DmzScalingConfig.getMobMaxBonusArmor() * armorProgress;

        return new ComputedScaling(ScalingTier.VANILLA_MOB, hpMult, dmgMult, bonusArmor, 0.0);
    }

    public static ComputedScaling computeVanillaMinibossScaling(double vanillaBaseHp, PlayerBasePower power) {
        return computeVanillaMinibossScaling(vanillaBaseHp, power, isEffectiveUncappedBossMode());
    }

    public static ComputedScaling computeVanillaMinibossScaling(
            double vanillaBaseHp,
            PlayerBasePower power,
            boolean uncappedOverhaul
    ) {
        double safeVanillaHp = Math.max(1.0, vanillaBaseHp);
        double safeCeilHpMult = Math.max(1.0, SAFE_MAX_ENTITY_HP / safeVanillaHp);
        double minHpMult = DmzScalingConfig.getMinibossMinHpMult();
        double maxHpMult = uncappedOverhaul
                ? Math.max(minHpMult, safeCeilHpMult)
                : Math.max(minHpMult, DmzScalingConfig.getMinibossMaxHpMult());
        double desiredHp = Math.max(
                safeVanillaHp * minHpMult,
                Math.max(4.0, power.baseOffense()) * DmzScalingConfig.getMinibossTargetBaseHits()
        );
        double hpMult = clamp(desiredHp / safeVanillaHp, minHpMult, maxHpMult);

        double minDmg = DmzScalingConfig.getMinibossMinDmgMult();
        double maxDmg = uncappedOverhaul
                ? Math.max(minDmg, SAFE_MAX_DMG_MULTIPLIER)
                : Math.max(minDmg, DmzScalingConfig.getMinibossMaxDmgMult());
        double hpRatio = Math.max(1.0, power.baseMaxHp() / 20.0);
        double dmgMult = clamp(minDmg + (Math.pow(hpRatio, 0.58) - 1.0) * 1.15, minDmg, maxDmg);

        DifficultyScale diff = power.safeDifficulty();
        if (DmzScalingConfig.isEnableDifficultyScaling() && diff.chosen()) {
            double dHp = sanitizePositive(diff.hpMultiplier(), 1.0);
            double dDmg = sanitizePositive(diff.damageMultiplier(), 1.0);
            double effMaxHp = uncappedOverhaul
                    ? safeCeilHpMult
                    : Math.min(safeCeilHpMult, maxHpMult * Math.max(1.0, dHp));
            double effMaxDmg = uncappedOverhaul
                    ? SAFE_MAX_DMG_MULTIPLIER
                    : Math.min(SAFE_MAX_DMG_MULTIPLIER, maxDmg * Math.max(1.0, dDmg));
            hpMult = clamp(hpMult * dHp, 1.0, Math.max(1.0, effMaxHp));
            dmgMult = clamp(dmgMult * dDmg, 1.0, Math.max(1.0, effMaxDmg));
        }

        return new ComputedScaling(
                ScalingTier.VANILLA_MINIBOSS,
                hpMult,
                dmgMult,
                DmzScalingConfig.getMinibossBonusArmor(),
                DmzScalingConfig.getMinibossBonusToughness()
        );
    }

    public static ComputedScaling computeVanillaBossScaling(double vanillaBaseHp, PlayerBasePower power) {
        return computeVanillaBossScaling(vanillaBaseHp, power, isEffectiveUncappedBossMode());
    }

    public static ComputedScaling computeVanillaBossScaling(
            double vanillaBaseHp,
            PlayerBasePower power,
            boolean uncappedOverhaul
    ) {
        double safeVanillaHp = Math.max(1.0, vanillaBaseHp);
        double safeCeilHpMult = Math.max(1.0, SAFE_MAX_ENTITY_HP / safeVanillaHp);
        double minHpMult = DmzScalingConfig.getBossMinHpMult();
        double maxHpMult = uncappedOverhaul
                ? Math.max(minHpMult, safeCeilHpMult)
                : Math.max(minHpMult, DmzScalingConfig.getBossMaxHpMult());
        double desiredHp = Math.max(
                safeVanillaHp * minHpMult,
                Math.max(4.0, power.baseOffense()) * DmzScalingConfig.getBossTargetBaseHits()
        );
        double hpMult = clamp(desiredHp / safeVanillaHp, minHpMult, maxHpMult);

        double minDmg = DmzScalingConfig.getBossMinDmgMult();
        double maxDmg = uncappedOverhaul
                ? Math.max(minDmg, SAFE_MAX_DMG_MULTIPLIER)
                : Math.max(minDmg, DmzScalingConfig.getBossMaxDmgMult());
        double hpRatio = Math.max(1.0, power.baseMaxHp() / 20.0);
        double dmgMult = clamp(minDmg + (Math.pow(hpRatio, 0.70) - 1.0) * 1.35, minDmg, maxDmg);

        DifficultyScale diff = power.safeDifficulty();
        if (DmzScalingConfig.isEnableDifficultyScaling() && diff.chosen()) {
            double dHp = sanitizePositive(diff.hpMultiplier(), 1.0);
            double dDmg = sanitizePositive(diff.damageMultiplier(), 1.0);
            double effMaxHp = uncappedOverhaul
                    ? safeCeilHpMult
                    : Math.min(safeCeilHpMult, maxHpMult * Math.max(1.0, dHp));
            double effMaxDmg = uncappedOverhaul
                    ? SAFE_MAX_DMG_MULTIPLIER
                    : Math.min(SAFE_MAX_DMG_MULTIPLIER, maxDmg * Math.max(1.0, dDmg));
            hpMult = clamp(hpMult * dHp, 1.0, Math.max(1.0, effMaxHp));
            dmgMult = clamp(dmgMult * dDmg, 1.0, Math.max(1.0, effMaxDmg));
        }

        return new ComputedScaling(
                ScalingTier.VANILLA_BOSS,
                hpMult,
                dmgMult,
                DmzScalingConfig.getBossBonusArmor(),
                DmzScalingConfig.getBossBonusToughness()
        );
    }

    /**
     * Stage 1 (LivingHurtEvent @ HIGHEST — BEFORE DragonMineZ DEF/Blocking/Parry):
     * Scales raw outgoing damage when vanilla did not already apply generic.attack_damage.
     */
    public static float computePreDefenseScaledDamage(
            float rawDamage,
            double damageMultiplier,
            boolean alreadyScaledByAttackAttribute
    ) {
        if (rawDamage <= 0.0f || alreadyScaledByAttackAttribute) {
            return rawDamage;
        }
        return (float) (rawDamage * Math.max(1.0, damageMultiplier));
    }

    /**
     * Stage 2 (LivingDamageEvent @ HIGH — AFTER DragonMineZ DEF & Armor):
     * Enforces the per-hit or DoT soft cap as a fraction of the victim player's Max HP,
     * while never nerfing damage below the unscaled vanilla rawDamage floor.
     */
    public static float applyPostDefenseSoftCap(
            float postDefenseDamage,
            float unscaledFloor,
            float victimMaxHp,
            double maxHitPercentOfVictimHp
    ) {
        if (postDefenseDamage <= 0.0f || maxHitPercentOfVictimHp <= 0.0 || victimMaxHp <= 0.0f) {
            return postDefenseDamage;
        }
        double softCap = victimMaxHp * maxHitPercentOfVictimHp;
        if (postDefenseDamage > softCap) {
            return (float) Math.max(Math.min(postDefenseDamage, unscaledFloor), softCap);
        }
        return postDefenseDamage;
    }

    /**
     * Combined helper for single-step unit evaluation & backward compatibility.
     */
    public static float computeScaledHitDamage(
            float rawDamage,
            double damageMultiplier,
            boolean alreadyScaledByAttackAttribute,
            float victimMaxHp,
            double maxHitPercentOfVictimHp
    ) {
        float preDef = computePreDefenseScaledDamage(rawDamage, damageMultiplier, alreadyScaledByAttackAttribute);
        float unscaledFloor = alreadyScaledByAttackAttribute
                ? (float) (rawDamage / Math.max(1.0, damageMultiplier))
                : rawDamage;
        return applyPostDefenseSoftCap(preDef, unscaledFloor, victimMaxHp, maxHitPercentOfVictimHp);
    }

    public static boolean isContinuousDotDamage(DamageSource source, Entity directEntity) {
        if (directEntity instanceof AreaEffectCloud) {
            return true;
        }
        if (source == null) {
            return false;
        }
        return isContinuousDotMsgId(source.m_19385_());
    }

    public static boolean isContinuousDotMsgId(String msgId) {
        if (msgId == null || msgId.isEmpty()) {
            return false;
        }
        // Vanilla continuous / DoT damage types
        return "dragonBreath".equalsIgnoreCase(msgId)
                || "dragon_breath".equalsIgnoreCase(msgId)
                || "wither".equalsIgnoreCase(msgId)
                || "onFire".equalsIgnoreCase(msgId)
                || "inFire".equalsIgnoreCase(msgId)
                || "lava".equalsIgnoreCase(msgId)
                || "hotFloor".equalsIgnoreCase(msgId)
                || "cramming".equalsIgnoreCase(msgId)
                // Ice and Fire continuous dragon breath damage types
                || "dragon_fire".equalsIgnoreCase(msgId)
                || "dragon_ice".equalsIgnoreCase(msgId)
                || "dragon_lightning".equalsIgnoreCase(msgId)
                // Twilight Forest continuous breath / acid / ghast tear damage types (camelCase & snake_case)
                || "twilightforest.hydraFire".equalsIgnoreCase(msgId)
                || "twilightforest.chillingBreath".equalsIgnoreCase(msgId)
                || "twilightforest.ghastTear".equalsIgnoreCase(msgId)
                || "twilightforest.acid_rain".equalsIgnoreCase(msgId)
                || "hydra_fire".equalsIgnoreCase(msgId)
                || "chilling_breath".equalsIgnoreCase(msgId)
                || "ghast_tear".equalsIgnoreCase(msgId)
                || "acid_rain".equalsIgnoreCase(msgId)
                // Vanilla / Cataclysm / modded continuous breath, frost, laser & burn DoT
                || "freeze".equalsIgnoreCase(msgId)
                || "sonic_boom".equalsIgnoreCase(msgId)
                || "cataclysm.abyssal_burn".equalsIgnoreCase(msgId)
                || "cataclysm.deathlaser".equalsIgnoreCase(msgId)
                || "cataclysm.laser".equalsIgnoreCase(msgId)
                // Alex's Caves continuous beam / acid / radiation damage types
                || "tremorzilla_beam".equalsIgnoreCase(msgId)
                || "acid".equalsIgnoreCase(msgId)
                || "radiation".equalsIgnoreCase(msgId)
                // Iron's Spellbooks continuous AoE pool / field damage types
                || "dragon_breath_pool".equalsIgnoreCase(msgId)
                || "fire_field".equalsIgnoreCase(msgId)
                || "poison_cloud".equalsIgnoreCase(msgId);
    }

    /**
     * Computes the bonus End Crystal heal amount applied every 10 ticks (0.5s) on top of vanilla's +1.0F heal.
     */
    public static float computeBonusCrystalHealPer10Ticks(
            double hpMultiplier,
            float dragonMaxHp,
            double scaleFactor,
            double maxPercentPerSecond
    ) {
        if (hpMultiplier <= 1.01 || dragonMaxHp <= 0.0f || scaleFactor <= 0.0) {
            return 0.0f;
        }
        // Vanilla heals 1.0 HP every 10 ticks (2.0 HP/s). Bonus per 10 ticks:
        double desiredBonus = (hpMultiplier - 1.0) * 1.0 * scaleFactor;
        // Max total per 10 ticks = 0.5 * maxPercentPerSecond * dragonMaxHp
        double maxTotalPer10Ticks = Math.max(1.0, dragonMaxHp * Math.max(0.0005, maxPercentPerSecond) * 0.5);
        double cappedBonus = Math.max(0.0, Math.min(desiredBonus, maxTotalPer10Ticks - 1.0));
        return (float) cappedBonus;
    }

    /**
     * Computes the scaled Wither passive heal amount (triggered when vanilla heals 1.0F every 20 ticks = 1s).
     */
    public static float computeScaledWitherPassiveHeal(
            float vanillaHealAmount,
            double hpMultiplier,
            float witherMaxHp,
            double scaleFactor,
            double maxPercentPerSecond
    ) {
        if (vanillaHealAmount <= 0.0f || hpMultiplier <= 1.01 || witherMaxHp <= 0.0f || scaleFactor <= 0.0) {
            return vanillaHealAmount;
        }
        double desired = vanillaHealAmount * (1.0 + (hpMultiplier - 1.0) * scaleFactor);
        double maxPerSec = Math.max(vanillaHealAmount, witherMaxHp * Math.max(0.0005, maxPercentPerSecond));
        return (float) Math.min(desired, maxPerSec);
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static String formatCompact(double value) {
        if (!Double.isFinite(value) || value <= 0.0) {
            return "0";
        }
        if (value >= 1_000_000_000.0) {
            return trimZeros(String.format(Locale.ROOT, "%.2f", value / 1_000_000_000.0)) + "B";
        }
        if (value >= 1_000_000.0) {
            return trimZeros(String.format(Locale.ROOT, "%.2f", value / 1_000_000.0)) + "M";
        }
        if (value >= 1_000.0) {
            double k = value / 1_000.0;
            return (k >= 100.0)
                    ? Math.round(k) + "K"
                    : trimZeros(String.format(Locale.ROOT, "%.1f", k)) + "K";
        }
        return String.valueOf(Math.round(value));
    }

    private static String trimZeros(String raw) {
        if (!raw.contains(".")) return raw;
        int end = raw.length();
        while (end > 0 && raw.charAt(end - 1) == '0') end--;
        if (end > 0 && raw.charAt(end - 1) == '.') end--;
        return raw.substring(0, end);
    }
}
