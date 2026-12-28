package com.exodus.cs2ui.mixin;

import com.tacz.guns.network.message.ClientMessageInstallVirtualAttachment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ClientMessageInstallVirtualAttachment.class, remap = false)
public abstract class TaCZInstallVirtualAttachmentPacketMixin {
    @Redirect(
            method = "lambda$handle$1",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private static ItemStack exodus$getSelectedForVirtualAttachment(Inventory inv, int slot) {
        return slot == inv.selected ? inv.getSelected() : inv.getItem(slot);
    }
}
