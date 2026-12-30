package com.exodus.cs2ui.mixin;

import appeng.helpers.ICraftingGridMenu;
import appeng.menu.me.items.CraftingTermMenu;
import com.exodus.cs2ui.AE2EmiFillHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingTermMenu.class, remap = false)
public abstract class AE2CraftingTermMenuMixin {
    @Inject(method = "clearCraftingGrid", at = @At("HEAD"))
    private void exodus$clearCraftCapOnGridClear(CallbackInfo ci) {
        AE2EmiFillHandler.clearCap((ICraftingGridMenu) (Object) this);
    }
}
