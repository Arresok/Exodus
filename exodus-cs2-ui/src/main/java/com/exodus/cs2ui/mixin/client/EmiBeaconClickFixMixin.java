package com.exodus.cs2ui.mixin.client;

import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.registry.EmiStackProviders;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fixes JEED's EMIPlugin$ScreenExtension intercepting left-clicks on BeaconScreen
 * effect buttons by always passing CallReason.RECIPE_KEY with clickable=true.
 * Tooltips and [R]/[U] lookups (notClick == true) remain intact.
 */
@Mixin(value = EmiStackProviders.class, remap = false)
public abstract class EmiBeaconClickFixMixin {
    @Inject(method = "getStackAt", at = @At("HEAD"), cancellable = true)
    private static void exodus$skipBeaconClick(
            Screen screen,
            int x,
            int y,
            boolean notClick,
            CallbackInfoReturnable<EmiStackInteraction> cir
    ) {
        if (!notClick && screen instanceof BeaconScreen) {
            cir.setReturnValue(EmiStackInteraction.EMPTY);
        }
    }
}
