package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.LoadoutManager;
import com.exodus.cs2ui.LoadoutState;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class InventoryLoadoutMixin {
    @Shadow
    @Final
    public Player player;

    @Shadow
    public int selected;

    @Inject(method = "getSelected", at = @At("HEAD"), cancellable = true)
    private void exodus$getSelected(CallbackInfoReturnable<ItemStack> cir) {
        if (this.player == null) return;
        ItemStack active = LoadoutManager.getState(this.player).getActiveStack();
        if (!active.isEmpty()) {
            cir.setReturnValue(active);
        }
    }

    @Inject(method = "removeFromSelected", at = @At("HEAD"), cancellable = true)
    private void exodus$removeFromSelected(boolean removeStack, CallbackInfoReturnable<ItemStack> cir) {
        if (this.player == null) return;
        if (LoadoutManager.getState(this.player).hasActiveWeapon()) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "swapPaint", at = @At("HEAD"))
    private void exodus$onSwapPaint(double direction, CallbackInfo ci) {
        if (this.player == null) return;
        LoadoutState state = LoadoutManager.getState(this.player);
        if (state.hasActiveWeapon()) {
            state.setActiveSlot(-1);
            if (this.player.level().isClientSide()) {
                Runnable cb = LoadoutManager.clientAutoHolsterCallback;
                if (cb != null) cb.run();
            }
        }
    }

    @Inject(method = "pickSlot", at = @At("HEAD"))
    private void exodus$onPickSlot(int index, CallbackInfo ci) {
        if (this.player == null) return;
        LoadoutState state = LoadoutManager.getState(this.player);
        if (state.hasActiveWeapon()) {
            state.setActiveSlot(-1);
            if (this.player.level().isClientSide()) {
                Runnable cb = LoadoutManager.clientAutoHolsterCallback;
                if (cb != null) cb.run();
            }
        }
    }
}
