package com.exodus.cs2ui.client;

import com.exodus.cs2ui.ModDataComponents;
import com.exodus.cs2ui.ModNetworking;
import com.exodus.cs2ui.multitool.MultitoolConfig;
import com.exodus.cs2ui.multitool.MultitoolItem;
import com.exodus.cs2ui.multitool.MultitoolTier;
import com.exodus.cs2ui.multitool.MultitoolTrashFilter;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class MultitoolConfigScreen extends Screen {
    private static final int PANEL_W = 340;
    private static final int PANEL_H = 316;

    private final ItemStack stack;
    private final MultitoolTier tier;
    private MultitoolConfig config;

    private final List<ClickZone> zones = new ArrayList<>();

    private record ClickZone(int x, int y, int w, int h, Runnable action, boolean enabled, String label, int bg, int border, int textColor) {
        boolean contains(double mx, double my) {
            return enabled && mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public MultitoolConfigScreen(ItemStack stack) {
        super(Component.translatable("screen.exodus_cs2_ui.multitool.config_title"));
        this.stack = stack;
        MultitoolItem tool = (MultitoolItem) stack.getItem();
        this.tier = tool.getMultitoolTier();
        this.config = tool.getConfig(stack);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0x8806090F);
    }

    private void updateConfig(MultitoolConfig next) {
        MultitoolConfig clamped = next.clampedFor(tier);
        if (clamped.equals(this.config)) {
            return;
        }
        this.config = clamped;
        stack.set(ModDataComponents.MULTITOOL_CONFIG.get(), clamped);
        PacketDistributor.sendToServer(new ModNetworking.C2SUpdateMultitoolConfigPayload(clamped));
        playClick();
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f));
    }

    private void buildLayout() {
        zones.clear();
        int px = (this.width - PANEL_W) / 2;
        int py = (this.height - PANEL_H) / 2;
        int innerW = PANEL_W - 24;

        // Section 1: Presets row
        MultitoolConfig.AreaPreset[] presets = MultitoolConfig.AreaPreset.values();
        int gap = 3;
        int btnW = (innerW - gap * (presets.length - 1)) / presets.length;
        int rowY = py + 52;
        for (int i = 0; i < presets.length; i++) {
            MultitoolConfig.AreaPreset preset = presets[i];
            boolean unlocked = preset.fitsTier(tier);
            boolean active = unlocked && preset.matches(config);
            int bx = px + 12 + i * (btnW + gap);
            int bg = active ? 0xFF1D4D61 : (unlocked ? 0xFF18212C : 0xFF0E131A);
            int border = active ? 0xFF4AE8E0 : (unlocked ? 0xFF334155 : 0xFF1E293B);
            int txt = active ? 0xFFFFFFFF : (unlocked ? 0xFFCBD5E1 : 0xFF475569);
            zones.add(new ClickZone(bx, rowY, btnW, 16, () -> updateConfig(config.withPreset(preset)), unlocked, preset.label, bg, border, txt));
        }

        // Steppers (Width / Height / Depth) + inline Alignment toggle
        int stepY = py + 74;
        addStepper(px + 12, stepY, 74, config.width(), 1, tier.getMaxWidth(),
                v -> updateConfig(config.withArea(v, config.height(), config.depth())));
        addStepper(px + 92, stepY, 74, config.height(), 1, tier.getMaxHeight(),
                v -> updateConfig(config.withArea(config.width(), v, config.depth())));
        addStepper(px + 172, stepY, 74, config.depth(), 1, tier.getMaxDepth(),
                v -> updateConfig(config.withArea(config.width(), config.height(), v)));

        String alignShort = Component.translatable(config.bottomAligned()
                ? "tooltip.exodus_cs2_ui.multitool.align_bottom"
                : "tooltip.exodus_cs2_ui.multitool.align_center").getString();
        zones.add(new ClickZone(px + 252, stepY + 10, 76, 16,
                () -> updateConfig(config.withBottomAligned(!config.bottomAligned())),
                true, alignShort, 0xFF18212C, 0xFF334155, 0xFFE2E8F0));

        // Section 2: Mining Modes (Silk Touch / Direct Pickup / Auto-Smelt)
        int modeY = py + 120;
        int thirdW = (innerW - 8) / 3;

        boolean silkOn = config.silkTouchEnabled();
        zones.add(new ClickZone(px + 12, modeY, thirdW, 19,
                () -> updateConfig(config.withSilkTouchEnabled(!silkOn)),
                true,
                Component.translatable("screen.exodus_cs2_ui.multitool.cfg_silk").getString() + ": " + onOff(silkOn),
                silkOn ? 0xFF3B1F4E : 0xFF18212C,
                silkOn ? 0xFFC084FC : 0xFF334155,
                silkOn ? 0xFFF3E8FF : 0xFFCBD5E1));

        boolean pickupOn = config.directPickupEnabled();
        zones.add(new ClickZone(px + 12 + thirdW + 4, modeY, thirdW, 19,
                () -> updateConfig(config.withDirectPickupEnabled(!pickupOn)),
                true,
                Component.translatable("screen.exodus_cs2_ui.multitool.cfg_pickup").getString() + ": " + onOff(pickupOn),
                pickupOn ? 0xFF12364A : 0xFF18212C,
                pickupOn ? 0xFF38BDF8 : 0xFF334155,
                pickupOn ? 0xFFE0F2FE : 0xFFCBD5E1));

        boolean isNetherite = tier == MultitoolTier.NETHERITE;
        boolean smeltOn = isNetherite && config.autoSmeltEnabled() && !silkOn;
        String smeltLabel = isNetherite
                ? Component.translatable("screen.exodus_cs2_ui.multitool.cfg_smelt").getString() + ": " + onOff(smeltOn)
                : Component.translatable("screen.exodus_cs2_ui.multitool.cfg_smelt_locked").getString();
        zones.add(new ClickZone(px + 12 + (thirdW + 4) * 2, modeY, thirdW, 19,
                () -> updateConfig(config.withAutoSmeltEnabled(!config.autoSmeltEnabled())),
                isNetherite,
                smeltLabel,
                isNetherite ? (smeltOn ? 0xFF4A2511 : 0xFF18212C) : 0xFF0E131A,
                isNetherite ? (smeltOn ? 0xFFFB923C : 0xFF334155) : 0xFF1E293B,
                isNetherite ? (smeltOn ? 0xFFFFEDD5 : 0xFFCBD5E1) : 0xFF475569));

        // Section 3: Treecapitator
        int tRow1 = py + 160;
        int tRow2 = py + 183;
        boolean tOn = config.treecapitatorEnabled();
        zones.add(new ClickZone(px + 12, tRow1, thirdW, 18,
                () -> updateConfig(config.withTreecapitatorEnabled(!tOn)),
                true,
                Component.translatable("screen.exodus_cs2_ui.multitool.cfg_tree").getString() + ": " + onOff(tOn),
                tOn ? 0xFF153B27 : 0xFF3B1919,
                tOn ? 0xFF4ADE80 : 0xFFF87171,
                tOn ? 0xFFDCFCE7 : 0xFFFEE2E2));

        boolean lOn = config.breakLeaves();
        zones.add(new ClickZone(px + 12 + thirdW + 4, tRow1, thirdW, 18,
                () -> updateConfig(config.withBreakLeaves(!lOn)),
                tOn,
                Component.translatable("screen.exodus_cs2_ui.multitool.cfg_leaves").getString() + ": " + onOff(lOn),
                tOn ? (lOn ? 0xFF153B27 : 0xFF18212C) : 0xFF0E131A,
                tOn ? (lOn ? 0xFF4ADE80 : 0xFF334155) : 0xFF1E293B,
                tOn ? 0xFFE2E8F0 : 0xFF475569));

        boolean whole = config.chopWholeTree();
        zones.add(new ClickZone(px + 12 + (thirdW + 4) * 2, tRow1, thirdW, 18,
                () -> updateConfig(config.withChopWholeTree(!whole)),
                tOn,
                Component.translatable(whole
                        ? "tooltip.exodus_cs2_ui.multitool.mode_whole"
                        : "tooltip.exodus_cs2_ui.multitool.mode_above").getString(),
                tOn ? 0xFF18212C : 0xFF0E131A,
                tOn ? 0xFFFBBF24 : 0xFF1E293B,
                tOn ? 0xFFFEF3C7 : 0xFF475569));

        boolean replant = config.autoReplant();
        zones.add(new ClickZone(px + 12, tRow2, 132, 18,
                () -> updateConfig(config.withAutoReplant(!replant)),
                tOn,
                Component.translatable("screen.exodus_cs2_ui.multitool.cfg_replant").getString() + ": " + onOff(replant),
                tOn ? (replant ? 0xFF153B27 : 0xFF18212C) : 0xFF0E131A,
                tOn ? (replant ? 0xFF4ADE80 : 0xFF334155) : 0xFF1E293B,
                tOn ? 0xFFE2E8F0 : 0xFF475569));

        int minLogs = 16;
        int maxLogs = tier.getMaxTreeLogs();
        boolean canDec = tOn && config.maxLogs() > minLogs;
        boolean canInc = tOn && config.maxLogs() < maxLogs;
        zones.add(new ClickZone(px + 220, tRow2, 20, 18,
                () -> updateConfig(config.withMaxLogs(Math.max(minLogs, config.maxLogs() - 16))),
                canDec, "−", canDec ? 0xFF1E293B : 0xFF0E131A, canDec ? 0xFF475569 : 0xFF1E293B, canDec ? 0xFFFFFFFF : 0xFF475569));
        zones.add(new ClickZone(px + 308, tRow2, 20, 18,
                () -> updateConfig(config.withMaxLogs(Math.min(maxLogs, config.maxLogs() + 16))),
                canInc, "+", canInc ? 0xFF1E293B : 0xFF0E131A, canInc ? 0xFF475569 : 0xFF1E293B, canInc ? 0xFFFFFFFF : 0xFF475569));

        // Section 4: Auto-Void Trash Filter
        boolean trashOn = config.trashFilterEnabled();
        zones.add(new ClickZone(px + PANEL_W - 12 - 96, py + 214, 96, 15,
                () -> updateConfig(config.withTrashFilterEnabled(!trashOn)),
                true,
                Component.translatable("screen.exodus_cs2_ui.multitool.cfg_trash").getString() + ": " + onOff(trashOn),
                trashOn ? 0xFF451A1A : 0xFF18212C,
                trashOn ? 0xFFF87171 : 0xFF334155,
                trashOn ? 0xFFFEE2E2 : 0xFFCBD5E1));

        MultitoolTrashFilter.Category[] cats = MultitoolTrashFilter.Category.values();
        int cols = 4;
        int cellGap = 4;
        int cellW = (innerW - cellGap * (cols - 1)) / cols;
        int trashY = py + 234;
        for (int i = 0; i < cats.length; i++) {
            MultitoolTrashFilter.Category cat = cats[i];
            int col = i % cols;
            int row = i / cols;
            int bx = px + 12 + col * (cellW + cellGap);
            int by = trashY + row * 21;
            boolean active = cat.isEnabled(config.trashMask());
            int bg = trashOn ? (active ? 0xFF4A1D1D : 0xFF18212C) : 0xFF0E131A;
            int border = trashOn ? (active ? 0xFFFB7185 : 0xFF334155) : 0xFF1E293B;
            int txt = trashOn ? (active ? 0xFFFFE4E6 : 0xFF94A3B8) : 0xFF475569;
            zones.add(new ClickZone(bx, by, cellW, 18,
                    () -> updateConfig(config.toggleTrashBit(cat.bit)),
                    trashOn,
                    Component.translatable(cat.langKey).getString(),
                    bg, border, txt));
        }

        // Done button
        zones.add(new ClickZone(px + (PANEL_W - 110) / 2, py + PANEL_H - 27, 110, 19,
                this::onClose, true,
                Component.translatable("gui.done").getString(),
                0xFF1E3A5F, 0xFF60A5FA, 0xFFFFFFFF));
    }

    private void addStepper(int x, int y, int width, int value, int min, int max, java.util.function.IntConsumer setter) {
        boolean canDec = value > min;
        boolean canInc = value < max;
        int btn = 16;
        zones.add(new ClickZone(x, y + 10, btn, 16, () -> setter.accept(value - 1),
                canDec, "−", canDec ? 0xFF1E293B : 0xFF0E131A, canDec ? 0xFF475569 : 0xFF1E293B, canDec ? 0xFFFFFFFF : 0xFF475569));
        zones.add(new ClickZone(x + width - btn, y + 10, btn, 16, () -> setter.accept(value + 1),
                canInc, "+", canInc ? 0xFF1E293B : 0xFF0E131A, canInc ? 0xFF475569 : 0xFF1E293B, canInc ? 0xFFFFFFFF : 0xFF475569));
    }

    private static String onOff(boolean value) {
        return Component.translatable(value
                ? "tooltip.exodus_cs2_ui.multitool.on"
                : "tooltip.exodus_cs2_ui.multitool.off").getString();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            buildLayout();
            for (ClickZone zone : zones) {
                if (zone.contains(mouseX, mouseY)) {
                    zone.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE || MultitoolClientHandler.KEY_MULTITOOL_SETTINGS.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        buildLayout();

        int px = (this.width - PANEL_W) / 2;
        int py = (this.height - PANEL_H) / 2;

        // Outer frame & top accent
        g.fill(px - 1, py - 1, px + PANEL_W + 1, py + PANEL_H + 1, 0xFF334155);
        g.fill(px, py, px + PANEL_W, py + PANEL_H, 0xF00D1219);
        g.fill(px, py, px + PANEL_W, py + 2, 0xFF000000 | (tier.getAccentColor() & 0x00FFFFFF));

        // Header
        g.renderItem(stack, px + 12, py + 9);
        g.drawString(this.font, stack.getHoverName(), px + 34, py + 9, 0xFFFFFFFF, false);
        String limitText = Component.translatable(
                "screen.exodus_cs2_ui.multitool.limits",
                tier.maxAreaLabel(),
                tier.getMaxTreeLogs()
        ).getString();
        g.drawString(this.font, limitText, px + 34, py + 20, 0xFF94A3B8, false);
        g.fill(px + 12, py + 33, px + PANEL_W - 12, py + 34, 0xFF1F2937);

        // Section 1: Mining Area
        g.drawString(this.font, Component.translatable("screen.exodus_cs2_ui.multitool.section_area"), px + 12, py + 40, 0xFF4AE8E0, false);
        drawStepperLabel(g, px + 12, py + 74, 74, Component.translatable("screen.exodus_cs2_ui.multitool.width").getString(),
                config.width() + "/" + tier.getMaxWidth());
        drawStepperLabel(g, px + 92, py + 74, 74, Component.translatable("screen.exodus_cs2_ui.multitool.height").getString(),
                config.height() + "/" + tier.getMaxHeight());
        drawStepperLabel(g, px + 172, py + 74, 74, Component.translatable("screen.exodus_cs2_ui.multitool.depth").getString(),
                config.depth() + "/" + tier.getMaxDepth());
        g.drawCenteredString(this.font, Component.translatable("screen.exodus_cs2_ui.multitool.align").getString(), px + 290, py + 74, 0xFF94A3B8);

        // Section 2: Mining Modes
        g.fill(px + 12, py + 104, px + PANEL_W - 12, py + 105, 0xFF1F2937);
        g.drawString(this.font, Component.translatable("screen.exodus_cs2_ui.multitool.section_modes"), px + 12, py + 109, 0xFFC084FC, false);

        // Section 3: Treecapitator
        g.fill(px + 12, py + 144, px + PANEL_W - 12, py + 145, 0xFF1F2937);
        g.drawString(this.font, Component.translatable("screen.exodus_cs2_ui.multitool.section_tree"), px + 12, py + 149, 0xFF4ADE80, false);
        g.drawString(this.font, Component.translatable("screen.exodus_cs2_ui.multitool.cfg_max_logs_short"), px + 154, py + 188,
                config.treecapitatorEnabled() ? 0xFFCBD5E1 : 0xFF475569, false);
        g.fill(px + 242, py + 183, px + 306, py + 201, 0xFF111827);
        g.drawCenteredString(this.font, config.maxLogs() + "/" + tier.getMaxTreeLogs(), px + 274, py + 188,
                config.treecapitatorEnabled() ? 0xFFFFFFFF : 0xFF475569);

        // Section 4: Auto-Void Trash Filter
        g.fill(px + 12, py + 208, px + PANEL_W - 12, py + 209, 0xFF1F2937);
        g.drawString(this.font, Component.translatable("screen.exodus_cs2_ui.multitool.section_trash"), px + 12, py + 217, 0xFFF87171, false);

        // Draw interactive zones
        for (ClickZone z : zones) {
            boolean hovered = z.contains(mouseX, mouseY);
            int bg = hovered ? brighten(z.bg) : z.bg;
            int border = hovered ? 0xFFFFFFFF : z.border;
            g.fill(z.x, z.y, z.x + z.w, z.y + z.h, border);
            g.fill(z.x + 1, z.y + 1, z.x + z.w - 1, z.y + z.h - 1, bg);
            g.drawCenteredString(this.font, z.label, z.x + z.w / 2, z.y + (z.h - 8) / 2, z.textColor);
        }
    }

    private void drawStepperLabel(GuiGraphics g, int x, int y, int width, String title, String value) {
        g.drawCenteredString(this.font, title, x + width / 2, y, 0xFF94A3B8);
        g.fill(x + 17, y + 10, x + width - 17, y + 26, 0xFF111827);
        g.drawCenteredString(this.font, value, x + width / 2, y + 14, 0xFFFFFFFF);
    }

    private static int brighten(int argb) {
        int a = argb & 0xFF000000;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 22);
        int g = Math.min(255, ((argb >>> 8) & 0xFF) + 22);
        int b = Math.min(255, (argb & 0xFF) + 22);
        return a | (r << 16) | (g << 8) | b;
    }
}
