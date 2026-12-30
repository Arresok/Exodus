package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.DrillEnchantSupport;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.swedz.extended_industrialization.item.ElectricToolItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ElectricToolItem.class, remap = false)
public abstract class ElectricDrillEnchantMixin {
    @Shadow
    @Final
    private ElectricToolItem.Type toolType;

    @Unique
    private boolean exodus$isEnchantableTool() {
        return this.toolType == ElectricToolItem.Type.DRILL
                || this.toolType == ElectricToolItem.Type.ULTIMATE
                || this.toolType == ElectricToolItem.Type.CHAINSAW;
    }

    @Inject(method = "isEnchantable", at = @At("HEAD"), cancellable = true)
    private void exodus$allowDrillEnchanting(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (this.exodus$isEnchantableTool()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getAllEnchantments", at = @At("RETURN"), cancellable = true)
    private void exodus$preserveHigherStoredEnchantments(
            ItemStack stack,
            HolderLookup.RegistryLookup<Enchantment> lookup,
            CallbackInfoReturnable<ItemEnchantments> cir
    ) {
        if (!this.exodus$isEnchantableTool()) {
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
        if (!cir.getReturnValue() && this.exodus$isEnchantableTool() && stack.isEnchanted()) {
            cir.setReturnValue(true);
        }
    }
}
