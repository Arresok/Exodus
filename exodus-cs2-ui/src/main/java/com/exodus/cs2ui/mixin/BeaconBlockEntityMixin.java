package com.exodus.cs2ui.mixin;

import com.exodus.cs2ui.BeaconShieldManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Objects;

@Mixin(BeaconBlockEntity.class)
public abstract class BeaconBlockEntityMixin extends BlockEntity {
    @Shadow
    int levels;

    @Shadow
    List<?> beamSections;

    protected BeaconBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "filterEffect", at = @At("HEAD"), cancellable = true)
    private static void exodus$allowCustomBeaconEffects(
            Holder<MobEffect> effect,
            CallbackInfoReturnable<Holder<MobEffect>> cir
    ) {
        if (effect != null && (MobEffects.NIGHT_VISION.equals(effect)
                || MobEffects.FIRE_RESISTANCE.equals(effect)
                || MobEffects.SATURATION.equals(effect))) {
            cir.setReturnValue(effect);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private static void exodus$updateShieldRegistry(
            Level level,
            BlockPos pos,
            BlockState state,
            BeaconBlockEntity be,
            CallbackInfo ci
    ) {
        if (level == null || level.isClientSide) return;
        BeaconBlockEntityMixin self = (BeaconBlockEntityMixin) (Object) be;
        if (self.levels >= 4 && self.beamSections != null && !self.beamSections.isEmpty()) {
            if ((level.getGameTime() % 20L) == 0L || !BeaconShieldManager.isProtected(level, pos.getX() + 0.5, pos.getZ() + 0.5)) {
                BeaconShieldManager.heartbeat(level, pos);
            }
        } else {
            BeaconShieldManager.remove(level, pos);
        }
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void exodus$removeShieldOnBreak(CallbackInfo ci) {
        if (this.level != null && !this.level.isClientSide) {
            BeaconShieldManager.remove(this.level, this.worldPosition);
        }
    }

    @Inject(method = "applyEffects", at = @At("HEAD"), cancellable = true)
    private static void exodus$applyEnhancedEffects(
            Level level,
            BlockPos pos,
            int levels,
            Holder<MobEffect> primary,
            Holder<MobEffect> secondary,
            CallbackInfo ci
    ) {
        ci.cancel();
        if (level.isClientSide || primary == null) {
            return;
        }

        double radius = levels * 10 + 10;
        int primaryAmp = (levels >= 4 && Objects.equals(primary, secondary)) ? 1 : 0;
        int duration = (9 + levels * 2) * 20;

        AABB box = new AABB(pos).inflate(radius).expandTowards(0.0, level.getHeight(), 0.0);
        List<Player> players = level.getEntitiesOfClass(Player.class, box);
        if (players.isEmpty()) {
            return;
        }

        boolean feedPulse = ((level.getGameTime() / 80L) % 3L) == 0L;
        for (Player player : players) {
            exodus$applyOneEffect(player, primary, duration, primaryAmp, feedPulse);
        }

        if (levels >= 4 && secondary != null && !Objects.equals(primary, secondary)) {
            for (Player player : players) {
                exodus$applyOneEffect(player, secondary, duration, 0, feedPulse);
            }
        }
    }

    @Unique
    private static void exodus$applyOneEffect(
            Player player,
            Holder<MobEffect> effect,
            int duration,
            int amp,
            boolean feedPulse
    ) {
        if (MobEffects.SATURATION.equals(effect)) {
            // Gentle hunger maintenance: +1 (or +2 at II) food every ~12s instead of instant-heal spam
            if (feedPulse) {
                FoodData food = player.getFoodData();
                if (food.needsFood() || food.getSaturationLevel() < 4.0f) {
                    food.eat(amp > 0 ? 2 : 1, 0.5f);
                }
            }
            return;
        }
        int effDuration = MobEffects.NIGHT_VISION.equals(effect) ? Math.max(duration, 320) : duration;
        player.addEffect(new MobEffectInstance(effect, effDuration, amp, true, true));
    }
}
