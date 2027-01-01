package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.RybnadzorHandler;
import insane96mcp.enhancedai.module.mobs.fisher.EAIFishingHook;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = EAIFishingHook.class, remap = false)
public abstract class EAIFishingHookRybnadzorMixin {
    @Shadow
    private Entity hookedIn;

    @ModifyVariable(method = "retrieve", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean exodus$preventRybnadzorSteal(boolean reelItem) {
        if (reelItem && this.hookedIn instanceof ServerPlayer sp && RybnadzorHandler.hasRybnadzor(sp)) {
            RybnadzorHandler.notifyProtected(sp);
            return false;
        }
        return reelItem;
    }
}
