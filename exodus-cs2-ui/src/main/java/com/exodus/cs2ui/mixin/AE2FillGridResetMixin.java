package com.exodus.cs2ui.mixin;

import appeng.core.network.serverbound.FillCraftingGridFromRecipePacket;
import appeng.helpers.ICraftingGridMenu;
import com.exodus.cs2ui.AE2EmiFillHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FillCraftingGridFromRecipePacket.class, remap = false)
public abstract class AE2FillGridResetMixin {
    @Inject(method = "handleOnServer", at = @At("HEAD"))
    private void exodus$clearCraftCapOnNormalFill(ServerPlayer player, CallbackInfo ci) {
        if (player.containerMenu instanceof ICraftingGridMenu menu) {
            AE2EmiFillHandler.clearCap(menu);
        }
    }
}
