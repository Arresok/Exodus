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
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ElectricToolItem.class, remap = false)
public abstract class ElectricDrillEnchantMixin {
    @Shadow
    @Final
    private ElectricToolItem.Type toolType;

    @Shadow
    @Final
    private boolean quantum;

    @Unique
    private static final long EXODUS_DRILL_DIVISOR = 5L;

    @Unique
    private static final long EXODUS_DRILL_MIN_ENERGY = 409L;

    @Unique
    private boolean exodus$isEnchantableTool() {
        return this.toolType == ElectricToolItem.Type.DRILL
                || this.toolType == ElectricToolItem.Type.ULTIMATE
                || this.toolType == ElectricToolItem.Type.CHAINSAW;
    }

    @ModifyArg(
            method = "mineBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/swedz/extended_industrialization/item/ElectricToolItem;tryUseEnergy(Lnet/minecraft/world/item/ItemStack;J)Z"
            ),
            index = 1
    )
    private long exodus$reduceDrillMineEnergy(long amount) {
        if (this.toolType == ElectricToolItem.Type.DRILL) {
            return Math.max(1L, amount / EXODUS_DRILL_DIVISOR);
        }
        return amount;
    }

    @ModifyArg(
            method = "hurtEnemy",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/swedz/extended_industrialization/item/ElectricToolItem;tryUseEnergy(Lnet/minecraft/world/item/ItemStack;J)Z"
            ),
            index = 1
    )
    private long exodus$reduceDrillHitEnergy(long amount) {
        if (this.toolType == ElectricToolItem.Type.DRILL) {
            return Math.max(1L, amount / EXODUS_DRILL_DIVISOR);
        }
        return amount;
    }

    @Inject(method = "hasEnergy", at = @At("HEAD"), cancellable = true)
    private void exodus$lowerDrillMinEnergy(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (this.toolType == ElectricToolItem.Type.DRILL) {
            if (this.quantum) {
                cir.setReturnValue(true);
            } else {
                ElectricToolItem self = (ElectricToolItem) (Object) this;
                cir.setReturnValue(self.getStoredEnergy(stack) >= EXODUS_DRILL_MIN_ENERGY);
            }
        }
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
