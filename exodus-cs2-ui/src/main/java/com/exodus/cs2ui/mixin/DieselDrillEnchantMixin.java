package com.exodus.cs2ui.mixin;

import aztech.modern_industrialization.MIItem;
import aztech.modern_industrialization.items.diesel_tools.DieselToolItem;
import com.exodus.cs2ui.DrillEnchantSupport;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DieselToolItem.class, remap = false)
public abstract class DieselDrillEnchantMixin {
    @Unique
    private boolean exodus$isEnchantableDieselTool() {
        return (Object) this == MIItem.DIESEL_MINING_DRILL.asItem()
                || (Object) this == MIItem.DIESEL_CHAINSAW.asItem();
    }

    @Inject(method = "isEnchantable", at = @At("HEAD"), cancellable = true)
    private void exodus$allowDieselDrillEnchanting(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (this.exodus$isEnchantableDieselTool()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getAllEnchantments", at = @At("RETURN"), cancellable = true)
    private void exodus$mergeStoredEnchantments(
            ItemStack stack,
            HolderLookup.RegistryLookup<Enchantment> lookup,
            CallbackInfoReturnable<ItemEnchantments> cir
    ) {
        if (!this.exodus$isEnchantableDieselTool()) {
            return;
        }
        ItemEnchantments current = cir.getReturnValue();
        ItemEnchantments merged = DrillEnchantSupport.mergeStoredEnchantments(stack, current);
        if (merged != current) {
            cir.setReturnValue(merged);
        }
    }

    @Inject(method = "isFoil", at = @At("RETURN"), cancellable = true)
    private void exodus$drillEnchantFoil(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && this.exodus$isEnchantableDieselTool() && stack.isEnchanted()) {
            cir.setReturnValue(true);
        }
    }
}
