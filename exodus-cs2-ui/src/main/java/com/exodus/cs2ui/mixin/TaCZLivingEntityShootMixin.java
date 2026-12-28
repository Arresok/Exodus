package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.LoadoutManager;
import com.tacz.guns.entity.shooter.LivingEntityShoot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityShoot.class, remap = false)
public abstract class TaCZLivingEntityShootMixin {
    @Shadow
    @Final
    private LivingEntity shooter;

    @Redirect(
            method = "consumeAmmoFromPlayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;getCapability(Lnet/neoforged/neoforge/capabilities/EntityCapability;Ljava/lang/Object;)Ljava/lang/Object;"
            )
    )
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object exodus$wrapItemHandler(LivingEntity entity, EntityCapability<?, ?> cap, Object ctx) {
        Object res = entity.getCapability((EntityCapability) cap, ctx);
        if (cap == Capabilities.ItemHandler.ENTITY) {
            return LoadoutManager.wrapEntityItemHandler(entity, (IItemHandler) res);
        }
        return res;
    }

    @Inject(method = "consumeAmmoFromPlayer", at = @At("RETURN"))
    private void exodus$afterConsumeAmmo(int neededAmount, ItemStack gunStack, boolean needCheckAmmo, CallbackInfo ci) {
        if (this.shooter instanceof ServerPlayer sp) {
            LoadoutManager.onAmmoConsumed(sp);
        }
    }
}
