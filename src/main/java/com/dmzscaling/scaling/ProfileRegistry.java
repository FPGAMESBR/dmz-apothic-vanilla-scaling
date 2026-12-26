package com.dmzscaling.scaling;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Loads optional datapack entity & dimension profiles from data/<namespace>/dmzscaling_profiles/*.json
 * and provides default Saga Band assignments for vanilla & supported modded bosses.
 */
public final class ProfileRegistry extends SimpleJsonResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().create();

    private static volatile Map<String, EntityProfile> entityProfiles = Collections.emptyMap();
    private static volatile Map<String, Double> datapackDimHpMults = Collections.emptyMap();
    private static volatile Map<String, Double> datapackDimDmgMults = Collections.emptyMap();

    public ProfileRegistry() {
        super(GSON, "dmzscaling_profiles");
    }

    @Override
    protected void m_5787_(Map<ResourceLocation, JsonElement> entries, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, JsonObject> objects = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : entries.entrySet()) {
            if (e.getKey() != null && e.getValue() != null && e.getValue().isJsonObject()) {
                objects.put(e.getKey().toString(), e.getValue().getAsJsonObject());
            }
        }
        clearAndLoadFromJsonMap(objects);
        DmzScalingMod.LOGGER.info(
                "[DMZ Scaling] Loaded {} entity profile(s) and {} dimension override(s) from dmzscaling_profiles.",
                entityProfiles.size(),
                Math.max(datapackDimHpMults.size(), datapackDimDmgMults.size())
        );
    }

    public static void clearAndLoadFromJsonMap(Map<String, JsonObject> files) {
        if (files == null || files.isEmpty()) {
            entityProfiles = Collections.emptyMap();
            datapackDimHpMults = Collections.emptyMap();
            datapackDimDmgMults = Collections.emptyMap();
            return;
        }
        Map<String, EntityProfile> loadedEntities = new HashMap<>();
        Map<String, Double> dimHp = new HashMap<>();
        Map<String, Double> dimDmg = new HashMap<>();

        for (JsonObject obj : files.values()) {
            if (obj == null) continue;
            if (obj.has("entity") && obj.get("entity").isJsonPrimitive()) {
                String id = obj.get("entity").getAsString().trim().toLowerCase(Locale.ROOT);
                if (!id.isEmpty()) {
                    DmzScalingHelpers.ScalingTier tier = parseTier(getString(obj, "tier"));
                    SagaBand band = SagaBand.parse(getString(obj, "sagaBand")).orElse(null);
                    double hpMult = clampMult(getDouble(obj, "hpMultiplier", 1.0));
                    double dmgMult = clampMult(getDouble(obj, "damageMultiplier", 1.0));
                    Boolean flightSeal = obj.has("flightSeal") && obj.get("flightSeal").isJsonPrimitive()
                            ? obj.get("flightSeal").getAsBoolean()
                            : null;
                    Boolean kiSuppress = obj.has("kiSuppressionDomain") && obj.get("kiSuppressionDomain").isJsonPrimitive()
                            ? obj.get("kiSuppressionDomain").getAsBoolean()
                            : null;
                    double tpMult = clampMult(getDouble(obj, "tpMultiplier", 1.0));
                    loadedEntities.put(id, new EntityProfile(id, tier, band, hpMult, dmgMult, flightSeal, kiSuppress, tpMult));
                }
            }
            if (obj.has("dimensionOverrides") && obj.get("dimensionOverrides").isJsonObject()) {
                JsonObject dims = obj.getAsJsonObject("dimensionOverrides");
                for (Map.Entry<String, JsonElement> dimEntry : dims.entrySet()) {
                    if (dimEntry.getValue() == null || !dimEntry.getValue().isJsonObject()) continue;
                    String dimKey = dimEntry.getKey().trim().toLowerCase(Locale.ROOT);
                    JsonObject dObj = dimEntry.getValue().getAsJsonObject();
                    if (dObj.has("hpMultiplier")) {
                        dimHp.put(dimKey, clampMult(getDouble(dObj, "hpMultiplier", 1.0)));
                    }
                    if (dObj.has("damageMultiplier")) {
                        dimDmg.put(dimKey, clampMult(getDouble(dObj, "damageMultiplier", 1.0)));
                    }
                }
            }
        }

        entityProfiles = Collections.unmodifiableMap(loadedEntities);
        datapackDimHpMults = Collections.unmodifiableMap(dimHp);
        datapackDimDmgMults = Collections.unmodifiableMap(dimDmg);
    }

    public static Optional<EntityProfile> getEntityProfile(String entityId) {
        if (entityId == null || entityId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(entityProfiles.get(entityId.toLowerCase(Locale.ROOT)));
    }

    public static double getDimensionHpMultiplier(String dimensionId) {
        if (dimensionId == null || dimensionId.isEmpty()) {
            return 1.0;
        }
        String key = dimensionId.toLowerCase(Locale.ROOT);
        Double fromDp = datapackDimHpMults.get(key);
        if (fromDp != null) {
            return fromDp;
        }
        return DmzScalingConfig.getDimensionHpMultipliersMap().getOrDefault(key, 1.0);
    }

    public static double getDimensionDamageMultiplier(String dimensionId) {
        if (dimensionId == null || dimensionId.isEmpty()) {
            return 1.0;
        }
        String key = dimensionId.toLowerCase(Locale.ROOT);
        Double fromDp = datapackDimDmgMults.get(key);
        if (fromDp != null) {
            return fromDp;
        }
        return DmzScalingConfig.getDimensionDamageMultipliersMap().getOrDefault(key, 1.0);
    }

    public static SagaBand resolveDefaultBandFor(String entityId, DmzScalingHelpers.ScalingTier tier) {
        Optional<EntityProfile> prof = getEntityProfile(entityId);
        if (prof.isPresent() && prof.get().sagaBand() != null) {
            return prof.get().sagaBand();
        }
        if (entityId == null) {
            return SagaBand.MID_SAGA;
        }
        String id = entityId.toLowerCase(Locale.ROOT);

        // FINAL_SAGA_START: Ender Dragon + top-tier endgame modded bosses
        if (id.equals("minecraft:ender_dragon")
                || id.equals("irons_spellbooks:dead_king")
                || id.equals("alexscaves:luxtructosaurus")
                || id.equals("iceandfire:fire_dragon")
                || id.equals("iceandfire:ice_dragon")
                || id.equals("iceandfire:lightning_dragon")
                || id.startsWith("born_in_chaos_v1:lord_pumpkinhead")
                || id.equals("cataclysm:ignis")
                || id.equals("cataclysm:the_leviathan")
                || id.equals("cataclysm:ancient_remnant")
                || id.equals("cataclysm:maledictus")
                || id.equals("cataclysm:scylla")
                || id.equals("cataclysm:ender_guardian")) {
            return SagaBand.FINAL_SAGA_START;
        }

        // PENULTIMATE_SAGA_MID: Warden + high-tier modded bosses
        if (id.equals("minecraft:warden")
                || id.equals("alexscaves:tremorzilla")
                || id.equals("alexscaves:gum_worm")
                || id.equals("twilightforest:hydra")
                || id.equals("twilightforest:snow_queen")
                || id.equals("twilightforest:ur_ghast")
                || id.equals("cataclysm:netherite_monstrosity")
                || id.equals("cataclysm:the_harbinger")) {
            return SagaBand.PENULTIMATE_SAGA_MID;
        }

        // PENULTIMATE_SAGA_START: Wither + mid-late modded bosses
        if (id.equals("minecraft:wither")
                || id.equals("irons_spellbooks:fire_boss")
                || id.equals("born_in_chaos_v1:krampus")
                || id.equals("alexscaves:forsaken")
                || id.equals("alexscaves:hullbreaker")
                || id.equals("twilightforest:alpha_yeti")
                || id.equals("twilightforest:knight_phantom")
                || id.equals("twilightforest:minoshroom")) {
            return SagaBand.PENULTIMATE_SAGA_START;
        }

        // EARLY_SAGA: Early vanilla/modded mini-bosses
        if (id.equals("minecraft:ravager")
                || id.equals("minecraft:evoker")
                || id.equals("minecraft:piglin_brute")
                || id.equals("iceandfire:cyclops")
                || id.equals("iceandfire:gorgon")) {
            return SagaBand.EARLY_SAGA;
        }

        // MID_SAGA: Elder Guardian & standard mini-bosses / early bosses
        if (tier == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS
                || id.equals("minecraft:elder_guardian")
                || id.equals("twilightforest:naga")
                || id.equals("twilightforest:lich")) {
            return SagaBand.MID_SAGA;
        }

        // Fallback for auto-detected #forge:bosses or custom bosses
        return SagaBand.parse(DmzScalingConfig.getAutoDetectedBossDefaultBand())
                .orElse(SagaBand.PENULTIMATE_SAGA_START);
    }

    private static DmzScalingHelpers.ScalingTier parseTier(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return DmzScalingHelpers.ScalingTier.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String getString(JsonObject obj, String key) {
        return (obj.has(key) && obj.get(key).isJsonPrimitive()) ? obj.get(key).getAsString() : null;
    }

    private static double getDouble(JsonObject obj, String key, double fallback) {
        try {
            return (obj.has(key) && obj.get(key).isJsonPrimitive()) ? obj.get(key).getAsDouble() : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static double clampMult(double v) {
        return (Double.isFinite(v) && v > 0.0) ? Math.max(0.1, Math.min(50.0, v)) : 1.0;
    }
}
