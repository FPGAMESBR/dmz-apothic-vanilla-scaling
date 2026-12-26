package com.dmzscaling.compat;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.DmzScalingMod;
import com.dmzscaling.config.DmzScalingConfig;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Iterator;
import java.util.Map;

/**
 * Apotheosis 2.0 BossRegistry filter:
 * - Conditionally prunes bundled dmz_sparking/* JSON definitions whenever dmzsparking is NOT loaded
 *   or disabled in config (guaranteeing zero missing-entity errors).
 * - Delegates core DMZ/preserved-dimension/empty-dimension filtering to DmzScalingHelpers.
 */
public final class ApotheosisFilter {

    private ApotheosisFilter() {
    }

    public static void filterBossRegistry(Map<ResourceLocation, JsonElement> map) {
        if (map == null || map.isEmpty()) {
            return;
        }
        pruneSparkingEntries(map, DmzScalingHelpers.isDmzSparkingLoaded(), DmzScalingConfig.isEnableExtraDmzSparkingBosses());
        DmzScalingHelpers.filterBossRegistryMap(map);
    }

    public static int pruneSparkingEntries(
            Map<ResourceLocation, JsonElement> map,
            boolean sparkingLoaded,
            boolean enableExtraSparking
    ) {
        if (map == null || map.isEmpty() || (sparkingLoaded && enableExtraSparking)) {
            return 0;
        }
        int pruned = 0;
        Iterator<Map.Entry<ResourceLocation, JsonElement>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            ResourceLocation key = it.next().getKey();
            if (key != null && key.m_135815_().startsWith("dmz_sparking/")) {
                it.remove();
                pruned++;
            }
        }
        if (pruned > 0) {
            DmzScalingMod.LOGGER.info(
                    "[DMZ Scaling] Pruned {} conditional DMZ: Sparking Apotheosis boss definitions (dmzsparking loaded={}, enabled={}).",
                    pruned, sparkingLoaded, enableExtraSparking
            );
        }
        return pruned;
    }
}
