package com.exodus.cs2ui.mixin.client;

import com.exodus.cs2ui.LoadoutManager;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientAmmoCount.class, remap = false)
public abstract class TaCZClientAmmoCountMixin {
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private static void exodus$addAmmoContainerCount(LocalPlayer player, ItemStack gunStack, IGun igun, CallbackInfoReturnable<Integer> cir) {
        if (player == null || gunStack == null || igun == null) return;
        int cur = cir.getReturnValueI();
        if (cur >= ClientAmmoCount.MAX_DISPLAY_COUNT) return;
        if (!IGunOperator.fromLivingEntity(player).needCheckAmmo()) return;
        if (igun.useDummyAmmo(gunStack)) return;

        int extra = LoadoutManager.countMatchingAmmo(player, gunStack);
        if (extra > 0) {
            cir.setReturnValue(Math.min(ClientAmmoCount.MAX_DISPLAY_COUNT, cur + extra));
        }
    }
}
