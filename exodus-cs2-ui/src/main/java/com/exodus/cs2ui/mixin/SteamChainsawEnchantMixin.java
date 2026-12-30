package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.DrillEnchantSupport;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.swedz.extended_industrialization.item.SteamChainsawItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SteamChainsawItem.class, remap = false)
public abstract class SteamChainsawEnchantMixin {
    @Inject(method = "getAllEnchantments", at = @At("RETURN"), cancellable = true)
    private void exodus$mergeStoredEnchantments(
            ItemStack stack,
            HolderLookup.RegistryLookup<Enchantment> lookup,
            CallbackInfoReturnable<ItemEnchantments> cir
    ) {
        ItemEnchantments current = cir.getReturnValue();
        ItemEnchantments merged = DrillEnchantSupport.mergeStoredEnchantments(stack, current);
        if (merged != current) {
            cir.setReturnValue(merged);
        }
    }

    @Inject(method = "isFoil", at = @At("RETURN"), cancellable = true)
    private void exodus$chainsawEnchantFoil(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && stack.isEnchanted()) {
            cir.setReturnValue(true);
        }
    }
}
