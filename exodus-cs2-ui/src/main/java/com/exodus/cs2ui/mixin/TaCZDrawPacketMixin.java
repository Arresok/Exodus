package com.exodus.cs2ui.mixin;

import com.tacz.guns.network.message.ClientMessagePlayerDrawGun;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ClientMessagePlayerDrawGun.class, remap = false)
public abstract class TaCZDrawPacketMixin {
    @Redirect(
            method = "lambda$handle$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private static ItemStack exodus$getSelectedForDraw(Inventory inv, int slot) {
        return slot == inv.selected ? inv.getSelected() : inv.getItem(slot);
    }
}
