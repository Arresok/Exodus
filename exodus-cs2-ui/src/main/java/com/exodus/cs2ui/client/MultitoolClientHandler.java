package com.exodus.cs2ui.client;

import com.exodus.cs2ui.multitool.MultitoolAreaCalculator;
import com.exodus.cs2ui.multitool.MultitoolConfig;
import com.exodus.cs2ui.multitool.MultitoolItem;
import com.exodus.cs2ui.multitool.MultitoolTier;
import com.exodus.cs2ui.multitool.TreecapitatorEngine;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

public final class MultitoolClientHandler {
    public static final KeyMapping KEY_MULTITOOL_RADIAL = new KeyMapping(
            "key.exodus_cs2.multitool_radial",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_Y,
            "key.categories.exodus_multitool"
    );
    public static final KeyMapping KEY_MULTITOOL_SETTINGS = new KeyMapping(
            "key.exodus_cs2.multitool_settings",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_U,
            "key.categories.exodus_multitool"
    );

    private static BlockPos cachedTreeOrigin = null;
    private static MultitoolConfig cachedTreeConfig = null;
    private static long cachedTreeTick = Long.MIN_VALUE;
    private static TreecapitatorEngine.TreeScanResult cachedTreeResult = TreecapitatorEngine.TreeScanResult.EMPTY;

    private MultitoolClientHandler() {}

    public static void init(IEventBus modBus) {
        MultitoolItem.clientOpenSettingsCallback = stack -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && stack.getItem() instanceof MultitoolItem) {
                mc.setScreen(new MultitoolConfigScreen(stack));
            }
        };
        modBus.addListener(MultitoolClientHandler::onRegisterKeys);
        NeoForge.EVENT_BUS.addListener(MultitoolClientHandler::onClientTick);
        NeoForge.EVENT_BUS.addListener(MultitoolClientHandler::onRenderBlockHighlight);
        NeoForge.EVENT_BUS.addListener(MultitoolClientHandler::onRenderHud);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_MULTITOOL_RADIAL);
        event.register(KEY_MULTITOOL_SETTINGS);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            while (KEY_MULTITOOL_SETTINGS.consumeClick()) {}
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof MultitoolItem)) {
            while (KEY_MULTITOOL_SETTINGS.consumeClick()) {}
            return;
        }

        if (KEY_MULTITOOL_SETTINGS.consumeClick()) {
            mc.setScreen(new MultitoolConfigScreen(stack));
            return;
        }
        if (KEY_MULTITOOL_RADIAL.isDown()) {
            mc.setScreen(new MultitoolRadialScreen(stack, KEY_MULTITOOL_RADIAL));
        }
    }

    private static void onRenderBlockHighlight(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof MultitoolItem tool)) {
            return;
        }
        if ((!mc.player.isCreative() && MultitoolItem.isBroken(stack)) || mc.player.isShiftKeyDown()) {
            return;
        }

        BlockHitResult hit = event.getTarget();
        BlockPos origin = hit.getBlockPos();
        Direction face = hit.getDirection();
        Level level = mc.level;
        BlockState originState = level.getBlockState(origin);
        MultitoolConfig cfg = tool.getConfig(stack);

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        VertexConsumer consumer = event.getMultiBufferSource().getBuffer(RenderType.lines());

        // Preview 1: Treecapitator log outline (emerald)
        if (cfg.treecapitatorEnabled() && originState.is(BlockTags.LOGS)) {
            long bucket = level.getGameTime() / 5L;
            if (!origin.equals(cachedTreeOrigin) || !cfg.equals(cachedTreeConfig) || bucket != cachedTreeTick) {
                cachedTreeOrigin = origin.immutable();
                cachedTreeConfig = cfg;
                cachedTreeTick = bucket;
                cachedTreeResult = TreecapitatorEngine.scanTree(level, origin, originState, cfg, false);
            }
            if (cachedTreeResult.isValidTree()) {
                for (BlockPos logPos : cachedTreeResult.logs()) {
                    drawBox(poseStack, consumer, logPos, camPos, 0.29f, 0.87f, 0.50f, 0.78f);
                }
                return;
            }
        }

        // Preview 2: AoE mining box outline (tier accent tint)
        if (!cfg.isSingleBlock()) {
            int accent = tool.getMultitoolTier().getAccentColor();
            float r = ((accent >>> 16) & 0xFF) / 255.0f;
            float g = ((accent >>> 8) & 0xFF) / 255.0f;
            float b = (accent & 0xFF) / 255.0f;

            List<BlockPos> targets = MultitoolAreaCalculator.computeArea(
                    origin, face, mc.player.getDirection(), mc.player.blockPosition().getY(), cfg, false
            );
            for (BlockPos pos : targets) {
                if (pos.equals(origin)) {
                    drawBox(poseStack, consumer, pos, camPos, r, g, b, 0.95f);
                    continue;
                }
                BlockState targetState = level.getBlockState(pos);
                if (MultitoolAreaCalculator.canAoEMine(level, stack, origin, originState, pos, targetState)) {
                    drawBox(poseStack, consumer, pos, camPos, r, g, b, 0.58f);
                }
            }
        }
    }

    private static void drawBox(
            PoseStack poseStack,
            VertexConsumer consumer,
            BlockPos pos,
            Vec3 camPos,
            float r,
            float g,
            float b,
            float a
    ) {
        double eps = 0.002;
        double minX = pos.getX() - camPos.x - eps;
        double minY = pos.getY() - camPos.y - eps;
        double minZ = pos.getZ() - camPos.z - eps;
        double maxX = minX + 1.0 + eps * 2.0;
        double maxY = minY + 1.0 + eps * 2.0;
        double maxZ = minZ + 1.0 + eps * 2.0;
        LevelRenderer.renderLineBox(poseStack, consumer, minX, minY, minZ, maxX, maxY, maxZ, r, g, b, a);
    }

    private static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof MultitoolItem tool)) {
            return;
        }

        GuiGraphics g = event.getGuiGraphics();
        MultitoolConfig cfg = tool.getConfig(stack);
        boolean broken = !mc.player.isCreative() && MultitoolItem.isBroken(stack);
        boolean sneaking = mc.player.isShiftKeyDown();

        String areaText;
        int areaColor;
        if (broken) {
            areaText = Component.translatable("hud.exodus_cs2_ui.multitool.broken").getString();
            areaColor = 0xFFF87171;
        } else if (sneaking) {
            areaText = "1×1 [Shift]";
            areaColor = 0xFFFBBF24;
        } else {
            areaText = cfg.areaLabel();
            areaColor = 0xFF000000 | (tool.getMultitoolTier().getAccentColor() & 0x00FFFFFF);
        }

        boolean treeOn = cfg.treecapitatorEnabled() && !sneaking && !broken;
        String treeText = Component.translatable("hud.exodus_cs2_ui.multitool.tree").getString()
                + ": " + Component.translatable(cfg.treecapitatorEnabled()
                ? "tooltip.exodus_cs2_ui.multitool.on"
                : "tooltip.exodus_cs2_ui.multitool.off").getString();
        int treeColor = treeOn ? 0xFF4ADE80 : 0xFF64748B;

        String line1Left = areaText + "  ";
        StringBuilder badges = new StringBuilder();
        if (cfg.silkTouchEnabled()) {
            badges.append(" ").append(Component.translatable("hud.exodus_cs2_ui.multitool.silk").getString());
        } else if (tool.getMultitoolTier() == MultitoolTier.NETHERITE && cfg.autoSmeltEnabled()) {
            badges.append(" ").append(Component.translatable("hud.exodus_cs2_ui.multitool.smelt").getString());
        }
        if (cfg.directPickupEnabled()) {
            badges.append(" ").append(Component.translatable("hud.exodus_cs2_ui.multitool.pickup").getString());
        }
        if (cfg.trashFilterEnabled() && cfg.trashMask() != 0) {
            badges.append(" ").append(Component.translatable("hud.exodus_cs2_ui.multitool.trash").getString());
        }
        String badgeStr = badges.toString();

        String line2 = "[" + ExodusCS2Client.shortKey(KEY_MULTITOOL_RADIAL) + "] "
                + Component.translatable("hud.exodus_cs2_ui.multitool.menu").getString()
                + "  [" + ExodusCS2Client.shortKey(KEY_MULTITOOL_SETTINGS) + "] "
                + Component.translatable("hud.exodus_cs2_ui.multitool.settings").getString();

        int w1 = mc.font.width(line1Left) + mc.font.width(treeText) + mc.font.width(badgeStr);
        int w2 = mc.font.width(line2);
        int boxW = Math.max(w1, w2) + 12;
        int boxH = 26;

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        int x = sw / 2 + 98;
        if (x + boxW > sw - 4) {
            x = sw - boxW - 4;
        }
        int y = sh - boxH - 4;

        g.fill(x - 1, y - 1, x + boxW + 1, y + boxH + 1, 0x99334155);
        g.fill(x, y, x + boxW, y + boxH, 0xBB0D1219);
        int cx = x + 6;
        g.drawString(mc.font, line1Left, cx, y + 4, areaColor, true);
        cx += mc.font.width(line1Left);
        g.drawString(mc.font, treeText, cx, y + 4, treeColor, true);
        cx += mc.font.width(treeText);
        if (cfg.silkTouchEnabled()) {
            String b = " " + Component.translatable("hud.exodus_cs2_ui.multitool.silk").getString();
            g.drawString(mc.font, b, cx, y + 4, 0xFFC084FC, true);
            cx += mc.font.width(b);
        } else if (tool.getMultitoolTier() == MultitoolTier.NETHERITE && cfg.autoSmeltEnabled()) {
            String b = " " + Component.translatable("hud.exodus_cs2_ui.multitool.smelt").getString();
            g.drawString(mc.font, b, cx, y + 4, 0xFFFB923C, true);
            cx += mc.font.width(b);
        }
        if (cfg.directPickupEnabled()) {
            String b = " " + Component.translatable("hud.exodus_cs2_ui.multitool.pickup").getString();
            g.drawString(mc.font, b, cx, y + 4, 0xFF38BDF8, true);
            cx += mc.font.width(b);
        }
        if (cfg.trashFilterEnabled() && cfg.trashMask() != 0) {
            String b = " " + Component.translatable("hud.exodus_cs2_ui.multitool.trash").getString();
            g.drawString(mc.font, b, cx, y + 4, 0xFFF87171, true);
        }
        g.drawString(mc.font, line2, x + 6, y + 14, 0xFF94A3B8, false);
    }
}
