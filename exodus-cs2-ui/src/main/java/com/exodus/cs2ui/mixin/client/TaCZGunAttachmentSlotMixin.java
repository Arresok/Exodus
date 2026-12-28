package com.exodus.cs2ui.mixin.client;

import com.tacz.guns.client.gui.components.refit.GunAttachmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GunAttachmentSlot.class, remap = false)
public abstract class TaCZGunAttachmentSlotMixin {
    @Redirect(
            method = {"renderWidget", "getAttachmentItem", "isAllow"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack exodus$getSelectedForAttachmentSlot(Inventory inv, int slot) {
        return slot == inv.selected ? inv.getSelected() : inv.getItem(slot);
    }
}
