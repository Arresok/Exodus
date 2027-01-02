package com.exodus.cs2ui.mixin.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@Mixin(targets = "net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconPowerButton")
public abstract class BeaconPowerButtonMixin {
    @Shadow
    @Final
    private boolean isPrimary;

    @Shadow
    private Holder<MobEffect> effect;

    @Unique
    private static Field exodus$outerField;
    @Unique
    private static Field exodus$primaryField;
    @Unique
    private static Method exodus$setSelectedMethod;
    @Unique
    private static boolean exodus$reflectReady = false;

    @Unique
    private void exodus$ensureReflect() {
        if (exodus$reflectReady) return;
        exodus$reflectReady = true;
        try {
            Class<?> btnCls = Class.forName("net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconPowerButton");
            exodus$outerField = btnCls.getDeclaredField("this$0");
            exodus$outerField.setAccessible(true);
            exodus$primaryField = BeaconScreen.class.getDeclaredField("primary");
            exodus$primaryField.setAccessible(true);
            Class<?> baseCls = Class.forName("net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconScreenButton");
            exodus$setSelectedMethod = baseCls.getDeclaredMethod("setSelected", boolean.class);
            exodus$setSelectedMethod.setAccessible(true);
        } catch (Throwable ignored) {
            exodus$outerField = null;
            exodus$primaryField = null;
            exodus$setSelectedMethod = null;
        }
    }

    @Inject(method = "updateStatus", at = @At("TAIL"))
    private void exodus$disableDuplicatePrimaryInSecondaryPanel(int levels, CallbackInfo ci) {
        if (this.isPrimary || this.getClass().getName().endsWith("BeaconUpgradePowerButton")) {
            return;
        }
        exodus$ensureReflect();
        if (exodus$outerField == null || exodus$primaryField == null || exodus$setSelectedMethod == null) {
            return;
        }
        try {
            Object screen = exodus$outerField.get(this);
            Object primary = exodus$primaryField.get(screen);
            if (this.effect != null && this.effect.equals(primary)) {
                ((AbstractWidget) (Object) this).active = false;
                exodus$setSelectedMethod.invoke(this, false);
            }
        } catch (Throwable ignored) {}
    }

    @Inject(method = "createEffectDescription", at = @At("RETURN"), cancellable = true)
    private void exodus$describeGentleSaturation(
            Holder<MobEffect> eff,
            CallbackInfoReturnable<MutableComponent> cir
    ) {
        if (MobEffects.SATURATION.equals(eff)) {
            boolean isUpgrade = this.getClass().getName().endsWith("BeaconUpgradePowerButton");
            cir.setReturnValue(Component.translatable(eff.value().getDescriptionId())
                    .append(isUpgrade ? " II (+2 ед./12с)" : " (+1 ед./12с)"));
        }
    }
}
