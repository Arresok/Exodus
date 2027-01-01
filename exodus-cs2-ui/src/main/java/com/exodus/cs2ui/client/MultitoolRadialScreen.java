package com.exodus.cs2ui.client;

import com.exodus.cs2ui.ModDataComponents;
import com.exodus.cs2ui.ModNetworking;
import com.exodus.cs2ui.multitool.MultitoolConfig;
import com.exodus.cs2ui.multitool.MultitoolItem;
import com.exodus.cs2ui.multitool.MultitoolTier;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

public final class MultitoolRadialScreen extends Screen {
    private static final float INNER_RADIUS = 38.0f;
    private static final float OUTER_RADIUS = 104.0f;
    private static final float DEADZONE_RADIUS = 28.0f;

    private enum SliceKind {
        PRESET,
        TOGGLE_TREE,
        TOGGLE_SILK,
        OPEN_SETTINGS
    }

    private record RadialSlice(
            SliceKind kind,
            MultitoolConfig.AreaPreset preset,
            String label,
            String subLabel,
            int accentColor,
            boolean active
    ) {}

    private final ItemStack stack;
    private final MultitoolTier tier;
    private final KeyMapping holdKey;
    private final List<RadialSlice> slices = new ArrayList<>();
    private MultitoolConfig currentConfig;
    private int hoveredIndex = -1;
    private boolean releasedHandled = false;
    private int openTicks = 0;

    public MultitoolRadialScreen(ItemStack stack, KeyMapping holdKey) {
        super(Component.translatable("screen.exodus_cs2_ui.multitool.radial_title"));
        this.stack = stack;
        MultitoolItem tool = (MultitoolItem) stack.getItem();
        this.tier = tool.getMultitoolTier();
        this.currentConfig = tool.getConfig(stack);
        this.holdKey = holdKey;
        rebuildSlices();
    }

    private void rebuildSlices() {
        slices.clear();
        for (MultitoolConfig.AreaPreset preset : tier.unlockedPresets()) {
            boolean active = preset.matches(currentConfig);
            slices.add(new RadialSlice(
                    SliceKind.PRESET,
                    preset,
                    preset.label,
                    active ? Component.translatable("screen.exodus_cs2_ui.multitool.active_short").getString() : "",
                    tier.getAccentColor(),
                    active
            ));
        }
        boolean treeOn = currentConfig.treecapitatorEnabled();
        slices.add(new RadialSlice(
                SliceKind.TOGGLE_TREE,
                null,
                Component.translatable("screen.exodus_cs2_ui.multitool.radial_tree").getString(),
                Component.translatable(treeOn
                        ? "tooltip.exodus_cs2_ui.multitool.on"
                        : "tooltip.exodus_cs2_ui.multitool.off").getString(),
                treeOn ? 0xFF4ADE80 : 0xFFF87171,
                treeOn
        ));
        boolean silkOn = currentConfig.silkTouchEnabled();
        slices.add(new RadialSlice(
                SliceKind.TOGGLE_SILK,
                null,
                Component.translatable("screen.exodus_cs2_ui.multitool.radial_silk").getString(),
                Component.translatable(silkOn
                        ? "tooltip.exodus_cs2_ui.multitool.on"
                        : "tooltip.exodus_cs2_ui.multitool.off").getString(),
                silkOn ? 0xFFC084FC : 0xFF64748B,
                silkOn
        ));
        slices.add(new RadialSlice(
                SliceKind.OPEN_SETTINGS,
                null,
                Component.translatable("screen.exodus_cs2_ui.multitool.radial_settings").getString(),
                "[" + ExodusCS2Client.shortKey(MultitoolClientHandler.KEY_MULTITOOL_SETTINGS) + "]",
                0xFFFBBF24,
                false
        ));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0x6606090F);
    }

    @Override
    public void tick() {
        super.tick();
        openTicks++;
        if (releasedHandled || openTicks < 2) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null || holdKey == null) {
            return;
        }
        long window = mc.getWindow().getWindow();
        InputConstants.Key key = holdKey.getKey();
        boolean down;
        if (key.getType() == InputConstants.Type.MOUSE) {
            int btn = key.getValue();
            down = (btn == 0 && mc.mouseHandler.isLeftPressed())
                    || (btn == 1 && mc.mouseHandler.isRightPressed())
                    || (btn == 2 && mc.mouseHandler.isMiddlePressed());
        } else if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() != InputConstants.UNKNOWN.getValue()) {
            down = InputConstants.isKeyDown(window, key.getValue());
        } else {
            down = holdKey.isDown();
        }
        if (!down) {
            releasedHandled = true;
            applyHoveredAndClose();
        }
    }

    private void updateHover(double mouseX, double mouseY) {
        float cx = this.width / 2.0f;
        float cy = this.height / 2.0f;
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.hypot(dx, dy);
        if (dist < DEADZONE_RADIUS || slices.isEmpty()) {
            hoveredIndex = -1;
            return;
        }
        double angle = Math.atan2(dy, dx) + Math.PI / 2.0; // 0 = top
        if (angle < 0) {
            angle += Math.PI * 2.0;
        }
        double step = (Math.PI * 2.0) / slices.size();
        int idx = (int) Math.floor(((angle + step / 2.0) % (Math.PI * 2.0)) / step);
        if (idx >= 0 && idx < slices.size()) {
            hoveredIndex = idx;
        }
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        updateHover(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (slices.isEmpty()) {
            return false;
        }
        int delta = scrollY > 0 ? -1 : 1;
        if (hoveredIndex < 0) {
            hoveredIndex = 0;
        } else {
            hoveredIndex = (hoveredIndex + delta + slices.size()) % slices.size();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            releasedHandled = true;
            this.onClose();
            return true;
        }
        if (button == 0) {
            updateHover(mouseX, mouseY);
            releasedHandled = true;
            applyHoveredAndClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            releasedHandled = true;
            this.onClose();
            return true;
        }
        if (MultitoolClientHandler.KEY_MULTITOOL_SETTINGS.matches(keyCode, scanCode)) {
            releasedHandled = true;
            openConfigScreen();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void applyHoveredAndClose() {
        if (hoveredIndex < 0 || hoveredIndex >= slices.size()) {
            this.onClose();
            return;
        }
        RadialSlice slice = slices.get(hoveredIndex);
        switch (slice.kind) {
            case PRESET -> {
                MultitoolConfig updated = currentConfig.withPreset(slice.preset).clampedFor(tier);
                sendConfigUpdate(updated);
                this.onClose();
            }
            case TOGGLE_TREE -> {
                MultitoolConfig updated = currentConfig.withTreecapitatorEnabled(!currentConfig.treecapitatorEnabled()).clampedFor(tier);
                sendConfigUpdate(updated);
                this.onClose();
            }
            case TOGGLE_SILK -> {
                MultitoolConfig updated = currentConfig.withSilkTouchEnabled(!currentConfig.silkTouchEnabled()).clampedFor(tier);
                sendConfigUpdate(updated);
                this.onClose();
            }
            case OPEN_SETTINGS -> openConfigScreen();
        }
    }

    private void openConfigScreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new MultitoolConfigScreen(stack));
    }

    private void sendConfigUpdate(MultitoolConfig updated) {
        this.currentConfig = updated;
        stack.set(ModDataComponents.MULTITOOL_CONFIG.get(), updated);
        PacketDistributor.sendToServer(new ModNetworking.C2SUpdateMultitoolConfigPayload(updated));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (openTicks == 0) {
            updateHover(mouseX, mouseY);
        }
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        float cx = this.width / 2.0f;
        float cy = this.height / 2.0f;
        int count = slices.size();
        float step = (float) (Math.PI * 2.0 / count);
        float gap = 0.035f;

        Matrix4f mat = guiGraphics.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        // Draw each radial sector
        for (int i = 0; i < count; i++) {
            RadialSlice slice = slices.get(i);
            boolean hovered = (i == hoveredIndex);
            float startAngle = (float) (-Math.PI / 2.0 + i * step - step / 2.0 + gap / 2.0);
            float endAngle = (float) (-Math.PI / 2.0 + i * step + step / 2.0 - gap / 2.0);
            float outer = hovered ? OUTER_RADIUS + 7.0f : OUTER_RADIUS;

            int baseColor;
            if (hovered) {
                baseColor = 0xD91F2937;
            } else if (slice.active) {
                baseColor = 0xCC182534;
            } else {
                baseColor = 0xB80F141D;
            }
            drawArcSector(mat, cx, cy, INNER_RADIUS, outer, startAngle, endAngle, baseColor);

            // Accent ring strip on outer edge
            int accentAlpha = hovered ? 0xFF : (slice.active ? 0xDD : 0x66);
            int accent = (accentAlpha << 24) | (slice.accentColor & 0x00FFFFFF);
            drawArcSector(mat, cx, cy, outer - 4.0f, outer, startAngle, endAngle, accent);
        }

        // Center hub circle
        drawArcSector(mat, cx, cy, 0.0f, INNER_RADIUS - 3.0f, 0.0f, (float) (Math.PI * 2.0), 0xDC0B1017);
        int hubRing = 0xAA000000 | (tier.getAccentColor() & 0x00FFFFFF);
        drawArcSector(mat, cx, cy, INNER_RADIUS - 4.5f, INNER_RADIUS - 3.0f, 0.0f, (float) (Math.PI * 2.0), hubRing);

        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();

        // Draw labels on each sector
        for (int i = 0; i < count; i++) {
            RadialSlice slice = slices.get(i);
            boolean hovered = (i == hoveredIndex);
            float midAngle = (float) (-Math.PI / 2.0 + i * step);
            float labelR = (INNER_RADIUS + (hovered ? OUTER_RADIUS + 4.0f : OUTER_RADIUS)) * 0.5f;
            int lx = Math.round(cx + (float) Math.cos(midAngle) * labelR);
            int ly = Math.round(cy + (float) Math.sin(midAngle) * labelR);

            int textColor = hovered ? 0xFFFFFFFF : (slice.active ? (0xFF000000 | (slice.accentColor & 0x00FFFFFF)) : 0xFFD1D5DB);
            if (slice.subLabel != null && !slice.subLabel.isEmpty()) {
                guiGraphics.drawCenteredString(this.font, slice.label, lx, ly - 8, textColor);
                int subColor = (slice.kind == SliceKind.TOGGLE_TREE || slice.kind == SliceKind.TOGGLE_SILK)
                        ? (0xFF000000 | (slice.accentColor & 0x00FFFFFF))
                        : 0xFF9CA3AF;
                guiGraphics.drawCenteredString(this.font, slice.subLabel, lx, ly + 2, subColor);
            } else {
                guiGraphics.drawCenteredString(this.font, slice.label, lx, ly - 4, textColor);
            }
        }

        // Center hub icon + active info
        guiGraphics.renderItem(stack, Math.round(cx) - 8, Math.round(cy) - 18);
        guiGraphics.drawCenteredString(this.font, currentConfig.areaLabel(), Math.round(cx), Math.round(cy) + 2, 0xFF4AE8E0);
        String hint = hoveredIndex >= 0
                ? Component.translatable("screen.exodus_cs2_ui.multitool.radial_hint_apply").getString()
                : Component.translatable("screen.exodus_cs2_ui.multitool.radial_hint_cancel").getString();
        guiGraphics.drawCenteredString(this.font, hint, Math.round(cx), Math.round(cy + OUTER_RADIUS + 20), 0xFF94A3B8);
    }

    private static void drawArcSector(
            Matrix4f mat,
            float cx,
            float cy,
            float innerR,
            float outerR,
            float startAngle,
            float endAngle,
            int color
    ) {
        int a = (color >>> 24) & 0xFF;
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;
        int segments = Math.max(6, (int) Math.ceil((endAngle - startAngle) * 14.0f));

        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= segments; i++) {
            float t = (float) i / segments;
            float angle = startAngle + (endAngle - startAngle) * t;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            builder.addVertex(mat, cx + cos * outerR, cy + sin * outerR, 0.0f).setColor(r, g, b, a);
            builder.addVertex(mat, cx + cos * innerR, cy + sin * innerR, 0.0f).setColor(r, g, b, a);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }
}
