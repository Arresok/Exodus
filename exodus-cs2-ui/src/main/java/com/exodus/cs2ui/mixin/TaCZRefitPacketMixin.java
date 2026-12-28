package com.exodus.cs2ui.mixin;

import com.tacz.guns.network.message.ClientMessageRefitGun;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ClientMessageRefitGun.class, remap = false)
public abstract class TaCZRefitPacketMixin {
    @Redirect(
            method = "lambda$handle$3",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;",
                    ordinal = 1
            )
    )
    private static ItemStack exodus$getSelectedForRefit(Inventory inv, int slot) {
        return slot == inv.selected ? inv.getSelected() : inv.getItem(slot);
    }
}
