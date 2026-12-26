package com.dmzscaling.mixin;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Conditionally enables optional Mixins:
 * - Apotheosis mixins load only when Apotheosis is on the classpath.
 * - Client UI mixins (ConfigMenuScreenMixin, SparkingConfigPageMixin) load ONLY on Dist.CLIENT
 *   and only when their target class exists on the classpath.
 */
public final class DmzScalingMixinPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (targetClassName == null || targetClassName.isEmpty()) {
            return false;
        }
        if (mixinClassName != null && (mixinClassName.endsWith("ConfigMenuScreenMixin")
                || mixinClassName.endsWith("SparkingConfigPageMixin"))) {
            try {
                if (FMLEnvironment.dist != Dist.CLIENT) {
                    return false;
                }
            } catch (Throwable ignored) {
                return false;
            }
        }
        String resourcePath = targetClassName.replace('.', '/') + ".class";
        return DmzScalingMixinPlugin.class.getClassLoader().getResource(resourcePath) != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
