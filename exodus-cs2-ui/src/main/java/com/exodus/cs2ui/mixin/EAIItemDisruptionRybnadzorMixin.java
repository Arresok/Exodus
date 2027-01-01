package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.RybnadzorHandler;
import insane96mcp.enhancedai.module.mobs.ItemDisruption;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemDisruption.class, remap = false)
public abstract class EAIItemDisruptionRybnadzorMixin {
    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void exodus$preventRybnadzorDisruption(LivingDamageEvent.Pre event, CallbackInfo ci) {
        if (event.getEntity() instanceof ServerPlayer sp && RybnadzorHandler.hasRybnadzor(sp)) {
            ci.cancel();
            RybnadzorHandler.notifyProtected(sp);
        }
    }
}
