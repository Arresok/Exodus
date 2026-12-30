package com.exodus.cs2ui.mixin;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.helpers.ICraftingGridMenu;
import appeng.helpers.InventoryAction;
import appeng.menu.slot.CraftingTermSlot;
import appeng.util.Platform;
import appeng.util.inv.CarriedItemInventory;
import appeng.util.inv.PlayerInternalInventory;
import appeng.util.prioritylist.IPartitionList;
import com.exodus.cs2ui.AE2EmiFillHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = CraftingTermSlot.class, remap = false)
public abstract class AE2CraftingTermSlotMixin {
    @Shadow
    @Final
    private ICraftingGridMenu menu;

    @Shadow
    @Final
    private MEStorage storage;

    @Shadow
    protected abstract ItemStack craftItem(Player p, MEStorage storage, KeyCounter all);

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void exodus$capBatchCraftOnDoClick(InventoryAction action, Player who, CallbackInfo ci) {
        CraftingTermSlot self = (CraftingTermSlot) (Object) this;
        if (who.level().isClientSide() || self.getItem().isEmpty()) return;

        int cap = AE2EmiFillHandler.getCap(this.menu, self.getItem());
        if (cap <= 0) return;

        if (action == InventoryAction.CRAFT_SHIFT || action == InventoryAction.CRAFT_STACK) {
            if (action == InventoryAction.CRAFT_STACK && !(this.menu instanceof AbstractContainerMenu)) {
                return;
            }
            InternalInventory target = (action == InventoryAction.CRAFT_SHIFT)
                    ? new PlayerInternalInventory(who.getInventory())
                    : new CarriedItemInventory((AbstractContainerMenu) this.menu);
            ItemStack template = self.getItem().copy();
            int perClickMax = Math.max(1, (int) Math.floor((double) template.getMaxStackSize() / (double) template.getCount()));
            int howMany = Math.min(perClickMax, cap);

            for (int x = 0; x < howMany; x++) {
                if (!ItemStack.isSameItemSameComponents(template, self.getItem())) {
                    break;
                }
                if (!target.simulateAdd(template).isEmpty()) {
                    break;
                }
                boolean suppress = (cap - x <= 1);
                AE2EmiFillHandler.SUPPRESS_REFILL.set(suppress);
                ItemStack crafted;
                try {
                    crafted = this.craftItem(who, this.storage, this.storage.getAvailableStacks());
                } finally {
                    AE2EmiFillHandler.SUPPRESS_REFILL.set(Boolean.FALSE);
                }
                if (crafted.isEmpty()) {
                    break;
                }
                ItemStack leftover = target.addItems(crafted);
                AE2EmiFillHandler.consumeCap(this.menu, 1);
                if (!leftover.isEmpty()) {
                    Platform.spawnDrops(who.level(), who.blockPosition(), List.of(leftover));
                    break;
                }
            }
            ci.cancel();
        } else if (action == InventoryAction.CRAFT_ITEM) {
            if (cap == 1) {
                AE2EmiFillHandler.SUPPRESS_REFILL.set(Boolean.TRUE);
            }
        } else if (action == InventoryAction.CRAFT_ALL) {
            AE2EmiFillHandler.clearCap(this.menu);
        }
    }

    @Inject(method = "doClick", at = @At("RETURN"))
    private void exodus$afterDoClick(InventoryAction action, Player who, CallbackInfo ci) {
        AE2EmiFillHandler.SUPPRESS_REFILL.set(Boolean.FALSE);
        if (action == InventoryAction.CRAFT_ITEM && !who.level().isClientSide()) {
            AE2EmiFillHandler.consumeCap(this.menu, 1);
        }
    }

    @Inject(method = "extractItemsByRecipe", at = @At("HEAD"), cancellable = true)
    private static void exodus$suppressRefillOnLastCraft(
            IEnergySource energySrc,
            IActionSource mySrc,
            MEStorage storage,
            Level level,
            Recipe<CraftingInput> r,
            ItemStack output,
            int gridWidth,
            int gridHeight,
            List<ItemStack> craftInv,
            ItemStack input,
            int x,
            KeyCounter all,
            IPartitionList filter,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        if (Boolean.TRUE.equals(AE2EmiFillHandler.SUPPRESS_REFILL.get())) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
