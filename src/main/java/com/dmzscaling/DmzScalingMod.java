package com.dmzscaling;

import com.dmzscaling.client.DmzScalingClientEvents;
import com.dmzscaling.combat.BossCombatManager;
import com.dmzscaling.commands.DmzScalingCommands;
import com.dmzscaling.config.DmzScalingClientConfig;
import com.dmzscaling.config.DmzScalingConfig;
import com.dmzscaling.network.BossNotifyS2C;
import com.dmzscaling.network.DmzScalingNetwork;
import com.dmzscaling.scaling.ProfileRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DmzScalingMod.MOD_ID)
public final class DmzScalingMod {
    public static final String MOD_ID = "dmzscaling";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public DmzScalingMod() {
        ModLoadingContext.get().registerConfig(
                ModConfig.Type.COMMON,
                DmzScalingConfig.SPEC,
                "dmz_apothic_vanilla_scaling-common.toml"
        );
        ModLoadingContext.get().registerConfig(
                ModConfig.Type.CLIENT,
                DmzScalingClientConfig.SPEC,
                "dmz_apothic_vanilla_scaling-client.toml"
        );

        DmzScalingNetwork.register();

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(DmzScalingMod::onConfigLoad);
        modBus.addListener(DmzScalingMod::onConfigReload);

        MinecraftForge.EVENT_BUS.register(VanillaScalingEvents.class);
        MinecraftForge.EVENT_BUS.register(DmzScalingCommands.class);
        MinecraftForge.EVENT_BUS.addListener(DmzScalingMod::onAddReloadListeners);

        BossCombatManager.setPhaseNotifier((level, boss, phaseTitle) -> {
            String bossName = boss.m_5446_().getString();
            BossNotifyS2C packet = new BossNotifyS2C(
                    BossNotifyS2C.NotifyType.PHASE_TRANSITION,
                    bossName,
                    phaseTitle,
                    "",
                    ""
            );
            double rSq = 96.0 * 96.0;
            for (ServerPlayer sp : level.m_6907_()) {
                if (sp.m_6084_() && sp.m_20280_(boss) <= rSq) {
                    DmzScalingNetwork.sendBossNotify(sp, packet);
                }
            }
        });

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DmzScalingClientEvents.registerClient(modBus));

        LOGGER.info("[DMZ Apothic & Vanilla Scaling v2.0.0] Loaded live QuestRegistry Saga progression, First-Kill DMZ Ki Flight Seals, anti-carry contribution & TP rewards, Vanilla boss combat overhaul, DMZ/Sparking HUD & Config Menu integration, Apotheosis 2.0, and Overhaul/Sparking/Ultra/Noea compat.");
    }

    private static void onConfigLoad(final ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == DmzScalingConfig.SPEC) {
            DmzScalingConfig.bakeCaches();
        }
    }

    private static void onConfigReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == DmzScalingConfig.SPEC) {
            DmzScalingConfig.bakeCaches();
        }
    }

    private static void onAddReloadListeners(final AddReloadListenerEvent event) {
        event.addListener(new ProfileRegistry());
    }
}
