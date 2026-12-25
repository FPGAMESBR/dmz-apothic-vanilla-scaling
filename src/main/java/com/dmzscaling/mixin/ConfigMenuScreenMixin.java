package com.dmzscaling.mixin;

import com.dmzscaling.client.DmzConfigMenuBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only Mixin appending essential DMZ Scaling visual & OP-filtered gameplay toggles
 * directly inside DragonMine Z's ConfigMenuScreen.
 */
@Mixin(targets = "com.dragonminez.client.gui.character.ConfigMenuScreen", remap = false)
public abstract class ConfigMenuScreenMixin {

    @Inject(method = "initializeConfigOptions()V", at = @At("TAIL"), remap = false)
    private void dmzscaling$appendConfigOptions(CallbackInfo ci) {
        DmzConfigMenuBridge.populateDmzConfigMenu(this);
    }
}
