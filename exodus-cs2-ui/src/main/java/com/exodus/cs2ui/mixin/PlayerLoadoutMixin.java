package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.LoadoutHolder;
import com.exodus.cs2ui.LoadoutManager;
import com.exodus.cs2ui.LoadoutState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerLoadoutMixin implements LoadoutHolder {
    @Unique
    private LoadoutState exodus$loadout;

    @Override
    public LoadoutState exodus$getLoadout() {
        if (this.exodus$loadout == null) {
            this.exodus$loadout = new LoadoutState();
        }
        return this.exodus$loadout;
    }

    @Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
    private void exodus$setItemSlot(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
        if (slot != EquipmentSlot.MAINHAND) return;
        LoadoutState state = this.exodus$getLoadout();
        int active = state.getActiveSlot();
        if (active < 0) return;

        if (stack.isEmpty()) {
            state.setSlot(active, ItemStack.EMPTY);
            if ((Object) this instanceof ServerPlayer sp) {
                LoadoutManager.saveToNbt(sp);
                LoadoutManager.syncToClient(sp);
            }
            ci.cancel();
        } else if (LoadoutManager.isValidForSlot(active, stack)) {
            state.setSlot(active, stack);
            if ((Object) this instanceof ServerPlayer sp) {
                LoadoutManager.saveToNbt(sp);
                LoadoutManager.syncToClient(sp);
            }
            ci.cancel();
        }
    }
}
