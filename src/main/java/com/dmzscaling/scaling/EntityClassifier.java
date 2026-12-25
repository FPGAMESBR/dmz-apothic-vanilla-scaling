package com.dmzscaling.scaling;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.compat.NoeaCompatBridge;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Classifies entities into NONE, VANILLA_MOB, VANILLA_MINIBOSS, or VANILLA_BOSS
 * supporting blacklists, pet/companion protection, datapack profiles, explicit presets,
 * and universal #forge:bosses / #c:bosses auto-detection.
 */
public final class EntityClassifier {

    private static volatile TagKey<EntityType<?>> forgeBossesTag;
    private static volatile TagKey<EntityType<?>> commonBossesTag;

    private static final Set<String> EXCLUDED_AUTO_BOSS_NAMESPACES = Set.of(
            "dragonminez",
            "dmzsparking",
            "dmzultra",
            "dmzrevamp",
            "noeabosses"
    );

    private EntityClassifier() {
    }

    public static boolean isTamedOwnedOrCompanion(LivingEntity living) {
        if (living == null || !DmzScalingConfig.isSkipTamedAndOwnedEntities()) {
            return false;
        }
        if (living instanceof TamableAnimal tamable && tamable.m_21824_()) {
            return true;
        }
        if (living instanceof OwnableEntity ownable && ownable.m_21805_() != null) {
            return true;
        }
        return NoeaCompatBridge.isNoeaCompanion(living);
    }

    public static boolean hasBossTag(LivingEntity living) {
        if (living == null) {
            return false;
        }
        TagKey<EntityType<?>> forgeTag = forgeBossesTag;
        if (forgeTag == null) {
            forgeTag = TagKey.m_203882_(Registries.f_256939_, new ResourceLocation("forge", "bosses"));
            forgeBossesTag = forgeTag;
        }
        TagKey<EntityType<?>> commonTag = commonBossesTag;
        if (commonTag == null) {
            commonTag = TagKey.m_203882_(Registries.f_256939_, new ResourceLocation("c", "bosses"));
            commonBossesTag = commonTag;
        }
        EntityType<?> type = living.m_6095_();
        return type.m_204039_(forgeTag) || type.m_204039_(commonTag);
    }

    public static DmzScalingHelpers.ScalingTier classifyLiving(LivingEntity living, String entityId) {
        if (living == null || entityId == null || entityId.isEmpty()) {
            return DmzScalingHelpers.ScalingTier.NONE;
        }
        if (living.getPersistentData().m_128471_("dmzscaling.combat_escort")) {
            return DmzScalingHelpers.ScalingTier.NONE;
        }
        return classify(entityId, living instanceof Enemy, hasBossTag(living), isTamedOwnedOrCompanion(living));
    }

    /**
     * Pure-Java classification method tested standalone without booting Minecraft.
     */
    public static DmzScalingHelpers.ScalingTier classify(
            String entityId,
            boolean isEnemy,
            boolean hasForgeBossTag,
            boolean isTamedOrOwnedOrCompanion
    ) {
        if (entityId == null || entityId.isEmpty() || isTamedOrOwnedOrCompanion) {
            return DmzScalingHelpers.ScalingTier.NONE;
        }
        String lower = entityId.toLowerCase(Locale.ROOT);
        if (DmzScalingConfig.isBlacklistedEntity(lower)) {
            return DmzScalingHelpers.ScalingTier.NONE;
        }

        // Datapack profile explicit tier override
        Optional<EntityProfile> prof = ProfileRegistry.getEntityProfile(lower);
        if (prof.isPresent() && prof.get().tier() != null) {
            DmzScalingHelpers.ScalingTier t = prof.get().tier();
            if (t == DmzScalingHelpers.ScalingTier.NONE) {
                return DmzScalingHelpers.ScalingTier.NONE;
            }
            if (t == DmzScalingHelpers.ScalingTier.VANILLA_BOSS && DmzScalingConfig.isBossScalingEnabled()) {
                return t;
            }
            if (t == DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS && DmzScalingConfig.isMinibossScalingEnabled()) {
                return t;
            }
            if (t == DmzScalingHelpers.ScalingTier.VANILLA_MOB && DmzScalingConfig.isMobScalingEnabled()) {
                return t;
            }
        }

        if (DmzScalingConfig.isBossScalingEnabled() && DmzScalingConfig.isBossEntityId(lower)) {
            return DmzScalingHelpers.ScalingTier.VANILLA_BOSS;
        }
        if (DmzScalingConfig.isMinibossScalingEnabled() && DmzScalingConfig.isMinibossEntityId(lower)) {
            return DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS;
        }

        int colon = lower.indexOf(':');
        String ns = (colon > 0) ? lower.substring(0, colon) : "minecraft";

        // Universal #forge:bosses / #c:bosses auto-detection (excluding DMZ/addons & disabled Cataclysm)
        if (hasForgeBossTag
                && DmzScalingConfig.isBossScalingEnabled()
                && DmzScalingConfig.isAutoDetectForgeBossTag()
                && !EXCLUDED_AUTO_BOSS_NAMESPACES.contains(ns)) {
            if (!"cataclysm".equals(ns) || DmzScalingConfig.isEnableCataclysmBossScaling()) {
                return DmzScalingHelpers.ScalingTier.VANILLA_BOSS;
            }
            return DmzScalingHelpers.ScalingTier.NONE;
        }

        if (DmzScalingConfig.isMobScalingEnabled() && isEnemy && DmzScalingConfig.isAllowedMobNamespace(ns)) {
            return DmzScalingHelpers.ScalingTier.VANILLA_MOB;
        }
        return DmzScalingHelpers.ScalingTier.NONE;
    }
}
