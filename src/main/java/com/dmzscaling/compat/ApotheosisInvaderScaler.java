package com.dmzscaling.compat;

import com.dmzscaling.DmzScalingHelpers;
import com.dmzscaling.config.DmzScalingConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Locale;
import java.util.UUID;

/**
 * Apotheosis 2.0 dynamic invader scaler:
 * Scales Apotheosis world invaders ("apoth.boss") smoothly by player progression, difficulty,
 * and Apotheosis rarity (Common -> Ancient) without removing or replacing Apotheosis gear/affixes.
 */
public final class ApotheosisInvaderScaler {

    private static final UUID APOTH_DMZ_HP_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c20001");
    private static final UUID APOTH_DMZ_DMG_ID = UUID.fromString("91d4a7c2-4f10-4b28-9c12-1048a0c20002");
    public static final String TAG_APOTH_SCALED = "dmzscaling.apoth_scaled";

    private ApotheosisInvaderScaler() {
    }

    public static double rarityWeightFor(String rarityId) {
        if (rarityId == null || rarityId.isBlank()) {
            return 1.0;
        }
        String r = rarityId.trim().toLowerCase(Locale.ROOT);
        if (r.contains("ancient")) return 2.80;
        if (r.contains("mythic")) return 2.10;
        if (r.contains("epic")) return 1.65;
        if (r.contains("rare")) return 1.35;
        if (r.contains("uncommon")) return 1.15;
        return 1.0;
    }

    public static DmzScalingHelpers.ComputedScaling computeInvaderScaling(
            double currentBaseHp,
            DmzScalingHelpers.PlayerBasePower power,
            String rarityId,
            boolean uncappedMode
    ) {
        double safeHp = Math.max(20.0, currentBaseHp);
        DmzScalingHelpers.PlayerBasePower p = (power != null) ? power : DmzScalingHelpers.PlayerBasePower.VANILLA_DEFAULT;
        double rarityWeight = rarityWeightFor(rarityId);
        // Calibrate around a fun mini-boss fight (~14 hits * rarity weight)
        double targetHits = 14.0 * rarityWeight;
        double desiredHp = Math.max(safeHp, Math.max(4.0, p.baseOffense()) * targetHits);
        double maxHpMult = uncappedMode
                ? Math.max(1.0, DmzScalingHelpers.SAFE_MAX_ENTITY_HP / safeHp)
                : Math.max(10.0, DmzScalingConfig.getMinibossMaxHpMult() * rarityWeight);
        double hpMult = DmzScalingHelpers.clamp(desiredHp / safeHp, 1.0, maxHpMult);

        double hpRatio = Math.max(1.0, p.baseMaxHp() / 20.0);
        double maxDmgMult = uncappedMode ? DmzScalingHelpers.SAFE_MAX_DMG_MULTIPLIER : DmzScalingConfig.getMinibossMaxDmgMult();
        double dmgMult = DmzScalingHelpers.clamp(1.0 + (Math.pow(hpRatio, 0.55) - 1.0) * 0.95 * Math.sqrt(rarityWeight), 1.0, maxDmgMult);

        DmzScalingHelpers.DifficultyScale diff = p.safeDifficulty();
        if (DmzScalingConfig.isEnableDifficultyScaling() && diff.chosen()) {
            double dHp = (Double.isFinite(diff.hpMultiplier()) && diff.hpMultiplier() > 0.0) ? diff.hpMultiplier() : 1.0;
            double dDmg = (Double.isFinite(diff.damageMultiplier()) && diff.damageMultiplier() > 0.0) ? diff.damageMultiplier() : 1.0;
            hpMult = DmzScalingHelpers.clamp(hpMult * dHp, 1.0, Math.max(1.0, DmzScalingHelpers.SAFE_MAX_ENTITY_HP / safeHp));
            dmgMult = DmzScalingHelpers.clamp(dmgMult * dDmg, 1.0, DmzScalingHelpers.SAFE_MAX_DMG_MULTIPLIER);
        }

        return new DmzScalingHelpers.ComputedScaling(
                DmzScalingHelpers.ScalingTier.VANILLA_MINIBOSS,
                hpMult,
                dmgMult,
                0.0,
                0.0
        );
    }

    public static void scaleApotheosisInvader(
            LivingEntity invader,
            DmzScalingHelpers.PlayerBasePower power,
            boolean uncappedMode
    ) {
        if (invader == null || !DmzScalingConfig.isScaleApotheosisInvaders()) {
            return;
        }
        CompoundTag pdata = invader.getPersistentData();
        if (pdata.m_128471_(TAG_APOTH_SCALED)) {
            return;
        }
        String rarity = pdata.m_128461_("apoth.rarity");
        double curMaxHp = Math.max(20.0, invader.m_21233_());
        DmzScalingHelpers.ComputedScaling scaling = computeInvaderScaling(curMaxHp, power, rarity, uncappedMode);

        AttributeInstance maxHpAttr = invader.m_21051_(Attributes.f_22276_);
        if (maxHpAttr != null && scaling.hpMultiplier() > 1.05) {
            replaceMod(maxHpAttr, APOTH_DMZ_HP_ID, "dmzscaling_apoth_hp", scaling.hpMultiplier() - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL);
            invader.m_21153_(invader.m_21233_());
        }
        AttributeInstance atkAttr = invader.m_21051_(Attributes.f_22281_);
        if (atkAttr != null && scaling.damageMultiplier() > 1.05) {
            replaceMod(atkAttr, APOTH_DMZ_DMG_ID, "dmzscaling_apoth_dmg", scaling.damageMultiplier() - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        pdata.m_128379_(TAG_APOTH_SCALED, true);
        pdata.m_128347_("dmzscaling.hp_mult", scaling.hpMultiplier());
        pdata.m_128347_("dmzscaling.dmg_mult", scaling.damageMultiplier());
    }

    private static void replaceMod(AttributeInstance inst, UUID id, String name, double amount, AttributeModifier.Operation op) {
        if (inst.m_22111_(id) != null) {
            inst.m_22120_(id);
        }
        inst.m_22125_(new AttributeModifier(id, name, amount, op));
    }
}
