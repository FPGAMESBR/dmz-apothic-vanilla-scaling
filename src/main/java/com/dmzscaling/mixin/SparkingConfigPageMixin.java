package com.dmzscaling.mixin;

import com.dmzscaling.client.DmzConfigMenuBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only conditional Mixin (loaded ONLY when DMZ: Sparking is installed on client)
 * appending the same essential visual & OP-filtered gameplay toggles into Sparking's DragonMineZPage.
 */
@Mixin(targets = "com.yami.dmzsparking.client.menu.frame.DragonMineZPage", remap = false)
public abstract class SparkingConfigPageMixin {

    @Inject(method = "initPage()V", at = @At("TAIL"), remap = false)
    private void dmzscaling$appendSparkingConfigOptions(CallbackInfo ci) {
        DmzConfigMenuBridge.populateSparkingConfigPage(this);
    }
}
