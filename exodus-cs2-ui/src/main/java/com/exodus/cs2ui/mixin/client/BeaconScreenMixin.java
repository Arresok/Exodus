package com.exodus.cs2ui.mixin.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.BeaconMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Constructor;
import java.util.Iterator;
import java.util.List;

@Mixin(BeaconScreen.class)
public abstract class BeaconScreenMixin extends AbstractContainerScreen<BeaconMenu> {
    @Shadow
    @Final
    private List<Object> beaconButtons;

    @Shadow
    Holder<MobEffect> primary;

    @Shadow
    Holder<MobEffect> secondary;

    @Shadow
    void updateButtons() {}

    @Unique
    private static Constructor<?> exodus$powerBtnCtor;
    @Unique
    private static Constructor<?> exodus$upgradeBtnCtor;
    @Unique
    private static Class<?> exodus$powerBtnClass;
    @Unique
    private static boolean exodus$ctorsResolved = false;

    protected BeaconScreenMixin(BeaconMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Unique
    private static void exodus$resolveConstructors() {
        if (exodus$ctorsResolved) return;
        exodus$ctorsResolved = true;
        try {
            exodus$powerBtnClass = Class.forName("net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconPowerButton");
            exodus$powerBtnCtor = exodus$powerBtnClass.getDeclaredConstructor(
                    BeaconScreen.class, int.class, int.class, Holder.class, boolean.class, int.class);
            exodus$powerBtnCtor.setAccessible(true);

            Class<?> upgradeCls = Class.forName("net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconUpgradePowerButton");
            exodus$upgradeBtnCtor = upgradeCls.getDeclaredConstructor(
                    BeaconScreen.class, int.class, int.class, Holder.class);
            exodus$upgradeBtnCtor.setAccessible(true);
        } catch (Throwable ignored) {
            exodus$powerBtnClass = null;
            exodus$powerBtnCtor = null;
            exodus$upgradeBtnCtor = null;
        }
    }

    @Unique
    private void exodus$addPowerBtn(int x, int y, Holder<MobEffect> effect, boolean isPrimary, int tier) {
        try {
            Object btn = exodus$powerBtnCtor.newInstance(this, x, y, effect, isPrimary, tier);
            if (btn instanceof AbstractWidget w) {
                w.active = false;
                this.addRenderableWidget(w);
                this.beaconButtons.add(btn);
            }
        } catch (Throwable ignored) {}
    }

    @Unique
    private void exodus$addUpgradeBtn(int x, int y, Holder<MobEffect> effect) {
        try {
            Object btn = exodus$upgradeBtnCtor.newInstance(this, x, y, effect);
            if (btn instanceof AbstractWidget w) {
                w.active = false;
                this.addRenderableWidget(w);
                this.beaconButtons.add(btn);
            }
        } catch (Throwable ignored) {}
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void exodus$rebuildBeaconButtons(CallbackInfo ci) {
        exodus$resolveConstructors();
        if (exodus$powerBtnClass == null || exodus$powerBtnCtor == null || exodus$upgradeBtnCtor == null) {
            return;
        }

        // Remove vanilla power buttons while keeping Confirm and Cancel buttons
        Iterator<Object> it = this.beaconButtons.iterator();
        while (it.hasNext()) {
            Object b = it.next();
            if (exodus$powerBtnClass.isInstance(b)) {
                if (b instanceof AbstractWidget w) {
                    this.removeWidget(w);
                }
                it.remove();
            }
        }

        int lp = this.leftPos;
        int tp = this.topPos;

        // Left panel: Primary effects (expanded with Night Vision, Fire Resistance, Gentle Saturation)
        exodus$addPowerBtn(lp + 41, tp + 22, MobEffects.MOVEMENT_SPEED, true, 0);
        exodus$addPowerBtn(lp + 65, tp + 22, MobEffects.DIG_SPEED, true, 0);
        exodus$addPowerBtn(lp + 89, tp + 22, MobEffects.NIGHT_VISION, true, 0);

        exodus$addPowerBtn(lp + 41, tp + 47, MobEffects.DAMAGE_RESISTANCE, true, 1);
        exodus$addPowerBtn(lp + 65, tp + 47, MobEffects.JUMP, true, 1);
        exodus$addPowerBtn(lp + 89, tp + 47, MobEffects.FIRE_RESISTANCE, true, 1);

        exodus$addPowerBtn(lp + 53, tp + 72, MobEffects.DAMAGE_BOOST, true, 2);
        exodus$addPowerBtn(lp + 77, tp + 72, MobEffects.SATURATION, true, 2);

        // Right panel: Level-4 secondary effects (upgrade primary to II OR pick any second primary!)
        Holder<MobEffect> upgInit = this.primary != null ? this.primary : MobEffects.MOVEMENT_SPEED;
        exodus$addUpgradeBtn(lp + 121, tp + 23, upgInit);
        exodus$addPowerBtn(lp + 145, tp + 23, MobEffects.REGENERATION, false, 3);
        exodus$addPowerBtn(lp + 169, tp + 23, MobEffects.MOVEMENT_SPEED, false, 3);
        exodus$addPowerBtn(lp + 193, tp + 23, MobEffects.DIG_SPEED, false, 3);

        exodus$addPowerBtn(lp + 121, tp + 47, MobEffects.DAMAGE_RESISTANCE, false, 3);
        exodus$addPowerBtn(lp + 145, tp + 47, MobEffects.JUMP, false, 3);
        exodus$addPowerBtn(lp + 169, tp + 47, MobEffects.DAMAGE_BOOST, false, 3);
        exodus$addPowerBtn(lp + 193, tp + 47, MobEffects.NIGHT_VISION, false, 3);

        exodus$addPowerBtn(lp + 121, tp + 71, MobEffects.FIRE_RESISTANCE, false, 3);
        exodus$addPowerBtn(lp + 145, tp + 71, MobEffects.SATURATION, false, 3);

        this.updateButtons();
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void exodus$renderRightPanelAndShieldBadge(GuiGraphics g, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        // Cover baked right-panel level-4 pyramid icon so our 4x3 grid sits cleanly
        g.fill(this.leftPos + 118, this.topPos + 19, this.leftPos + 219, this.topPos + 97, 0xFF212121);

        int bx = this.leftPos + 169;
        int by = this.topPos + 71;
        int bw = 46;
        int bh = 22;
        boolean shieldOn = this.menu.getLevels() >= 4;
        int bg = shieldOn ? 0xFF103828 : 0xFF2B2B2B;
        int border = shieldOn ? 0xFF34D399 : 0xFF555555;
        int textCol = shieldOn ? 0xFF6EE7B7 : 0xFF9CA3AF;

        g.fill(bx, by, bx + bw, by + bh, bg);
        g.fill(bx, by, bx + bw, by + 1, border);
        g.fill(bx, by + bh - 1, bx + bw, by + bh, border);
        g.fill(bx, by, bx + 1, by + bh, border);
        g.fill(bx + bw - 1, by, bx + bw, by + bh, border);

        String label = shieldOn ? "🛡 ЩИТ" : "Щит Ур.4";
        int tw = this.font.width(label);
        g.drawString(this.font, label, bx + (bw - tw) / 2, by + 7, textCol, false);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void exodus$renderShieldTooltip(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int bx = this.leftPos + 169;
        int by = this.topPos + 71;
        if (mouseX >= bx && mouseX < bx + 46 && mouseY >= by && mouseY < by + 22) {
            boolean shieldOn = this.menu.getLevels() >= 4;
            List<Component> tip = List.of(
                    Component.literal(shieldOn ? "Щит от Коллапса: АКТИВЕН" : "Щит от Коллапса (нужен Ур. 4)")
                            .withStyle(shieldOn ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                    Component.literal("Радиус защиты: 50 блоков (101×101)").withStyle(ChatFormatting.GRAY),
                    Component.literal("Блокирует метеориты, обвалы, молнии,").withStyle(ChatFormatting.GRAY),
                    Component.literal("бурю и порчу урожая.").withStyle(ChatFormatting.GRAY)
            );
            g.renderComponentTooltip(this.font, tip, mouseX, mouseY);
        }
    }
}
