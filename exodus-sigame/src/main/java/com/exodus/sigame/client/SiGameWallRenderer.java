package com.exodus.sigame.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class SiGameWallRenderer {
    private static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;
    private static final double MAX_RENDER_DIST_SQ = 96.0 * 96.0;
    private static final double MAX_PLAQUE_DIST_SQ = 48.0 * 48.0;
    private static final double MAX_EMPTY_SEAT_DIST_SQ = 12.0 * 12.0;

    // Winter TV-Studio Palette (high-contrast for readability under shaders & distance)
    private static final int C_BG_DARK = 0xFF050C16;
    private static final int C_BG_GRAD = 0xFF081424;
    private static final int C_PANEL = 0xFA071220;
    private static final int C_CELL_OPEN = 0xFF102C50;
    private static final int C_CELL_USED = 0x880B1829;
    private static final int C_BORDER_ICE = 0xFF38BDF8;
    private static final int C_BORDER_SOFT = 0x884DA6FF;
    private static final int C_GOLD = 0xFFFFDF5D;
    private static final int C_GREEN = 0xFF4ADE80;
    private static final int C_RED = 0xFFEF4444;
    private static final int C_TEXT = 0xFFFFFFFF;
    private static final int C_MUTED = 0xFFB0C0D4;
    private static final int[] BOT_COLORS = {0xFF38BDF8, 0xFFA78BFA, 0xFF34D399, 0xFFFB923C, 0xFFF472B6, 0xFFFACC15};

    private static final int MAX_WRAP_CACHE = 128;
    private static final Map<String, ItemStack> ITEM_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<FormattedCharSequence>> WRAP_CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<FormattedCharSequence>> eldest) {
            return size() > MAX_WRAP_CACHE;
        }
    };

    private SiGameWallRenderer() {}

    public static void clearRenderCaches() {
        synchronized (WRAP_CACHE) {
            WRAP_CACHE.clear();
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        SiGameClientState.ArenaView arena = SiGameClientState.arena;
        if (arena == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!mc.level.dimension().location().toString().equals(arena.dim())) return;

        Vec3 cam = event.getCamera().getPosition();
        boolean wallInRange = false;
        if (arena.configured()) {
            double cx = (arena.x1() + arena.x2() + 1) * 0.5;
            double cy = (arena.y1() + arena.y2() + 1) * 0.5;
            double cz = (arena.z1() + arena.z2() + 1) * 0.5;
            wallInRange = cam.distanceToSqr(cx, cy, cz) <= MAX_RENDER_DIST_SQ;
        }
        boolean tryPlaques = SiGameClientState.showPodiumPlaques;
        if (!wallInRange && !tryPlaques) return;

        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Font font = mc.font;
        long nowMs = System.currentTimeMillis();
        boolean drewAnything = false;

        if (wallInRange) {
            renderMainWall(mc, buffers, font, ps, cam, arena, nowMs);
            drewAnything = true;
        }

        if (tryPlaques) {
            drewAnything |= renderPodiumPlaques(mc, buffers, font, ps, cam, arena, nowMs);
        }

        if (drewAnything) {
            buffers.endBatch();
        }
    }

    private static void renderMainWall(Minecraft mc, MultiBufferSource buffers, Font font, PoseStack ps,
                                       Vec3 cam, SiGameClientState.ArenaView arena, long nowMs) {
        float worldW;
        float worldH = (arena.y2() - arena.y1() + 1);
        float originX, originY = arena.y2() + 1.0f, originZ;
        float rotY;
        float eps = 0.055f;

        switch (arena.facing()) {
            case "north" -> {
                worldW = (arena.x2() - arena.x1() + 1);
                originX = arena.x2() + 1.0f;
                originZ = arena.z1() - eps;
                rotY = 180.0f;
            }
            case "east" -> {
                worldW = (arena.z2() - arena.z1() + 1);
                originX = arena.x2() + 1.0f + eps;
                originZ = arena.z2() + 1.0f;
                rotY = 90.0f;
            }
            case "west" -> {
                worldW = (arena.z2() - arena.z1() + 1);
                originX = arena.x1() - eps;
                originZ = arena.z1();
                rotY = -90.0f;
            }
            default -> { // south
                worldW = (arena.x2() - arena.x1() + 1);
                originX = arena.x1();
                originZ = arena.z2() + 1.0f + eps;
                rotY = 0.0f;
            }
        }

        if (worldW < 1.0f || worldH < 1.0f) return;

        final float canvasW = 960.0f;
        final float scale = worldW / canvasW;
        final float canvasH = Math.max(220.0f, worldH / scale);

        ps.pushPose();
        ps.translate(originX - cam.x, originY - cam.y, originZ - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(rotY));
        ps.scale(scale, -scale, scale);

        Matrix4f bgMat = ps.last().pose();
        fillRect(buffers, bgMat, 0, 0, canvasW, canvasH, 0.0f, C_BG_DARK);
        fillRect(buffers, bgMat, 6, 6, canvasW - 12, canvasH - 12, 0.35f, C_BG_GRAD);
        drawSnowOverlay(buffers, bgMat, canvasW, canvasH, nowMs);
        drawBorder(buffers, bgMat, 0, 0, canvasW, canvasH, 1.8f, 5.0f, C_BORDER_ICE);

        float stripH = Math.min(152.0f, Math.max(106.0f, canvasH * 0.29f));
        renderWebcamStrip(mc, buffers, font, ps, 16, 14, canvasW - 32, stripH - 14, nowMs);

        float stageY = stripH + 10;
        float stageH = canvasH - stageY - 16;
        Matrix4f stMat = ps.last().pose();
        fillRect(buffers, stMat, 16, stageY, canvasW - 32, stageH, 0.7f, C_PANEL);
        drawBorder(buffers, stMat, 16, stageY, canvasW - 32, stageH, 1.8f, 2.0f, C_BORDER_SOFT);

        String phase = SiGameClientState.phase;
        switch (phase) {
            case "IDLE" -> renderIdleStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
            case "BOARD" -> renderBoardStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
            case "CAT_ASSIGN" -> renderCatStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
            case "AUCTION_BID" -> renderAuctionStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH, nowMs);
            case "QUESTION_READING", "QUESTION_OPEN", "ANSWER_WAIT", "FINAL_QUESTION" ->
                    renderQuestionStage(mc, buffers, font, ps, 16, stageY, canvasW - 32, stageH, nowMs);
            case "ANSWER_REVEAL" ->
                    renderRevealStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH, nowMs);
            case "FINAL_THEMES" ->
                    renderFinalThemesStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
            case "FINAL_WAGERS" ->
                    renderFinalWagersStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
            case "FINAL_REVIEW" ->
                    renderFinalReviewStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
            case "PODIUM" ->
                    renderPodiumStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH, nowMs);
            default -> renderIdleStage(buffers, font, ps, 16, stageY, canvasW - 32, stageH);
        }

        ps.popPose();
    }

    private static boolean renderPodiumPlaques(Minecraft mc, MultiBufferSource buffers, Font font, PoseStack ps,
                                               Vec3 cam, SiGameClientState.ArenaView arena, long nowMs) {
        int[][] seatCoords = SiGameClientState.parsedSeatCoords;
        if (seatCoords == null) return false;
        boolean drew = false;
        boolean pulse = ((nowMs / 240L) % 2L) == 0L;
        String phase = SiGameClientState.phase;
        int activeBuzz = SiGameClientState.activeBuzzerSlot;
        int turnSlot = switch (phase) {
            case "BOARD", "CAT_ASSIGN" -> SiGameClientState.pickerSlot;
            case "AUCTION_BID" -> SiGameClientState.auctionTurnSlot;
            case "FINAL_THEMES" -> SiGameClientState.finalElimTurnSlot;
            default -> -1;
        };

        for (int i = 0; i < 6 && i < seatCoords.length; i++) {
            int[] xyz = seatCoords[i];
            if (xyz == null) continue;

            double px = xyz[0] + 0.5;
            double py = xyz[1] + 2.35;
            double pz = xyz[2] + 0.5;
            double distSq = cam.distanceToSqr(px, py, pz);
            if (distSq > MAX_PLAQUE_DIST_SQ) continue;

            SiGameClientState.SlotView s = SiGameClientState.slots[i];
            if (!s.occupied() && distSq > MAX_EMPTY_SEAT_DIST_SQ) continue;
            drew = true;

            // Gentle Y-axis billboard facing camera so plaques stay crisp from any angle
            float yawDeg = (float) Math.toDegrees(Math.atan2(cam.x - px, cam.z - pz));

            ps.pushPose();
            ps.translate(px - cam.x, py - cam.y, pz - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(yawDeg));
            float worldScale = 0.014f;
            ps.scale(-worldScale, -worldScale, worldScale);

            Matrix4f mat = ps.last().pose();
            if (!s.occupied()) {
                float pw = 128f, ph = 30f;
                fillRect(buffers, mat, -pw / 2, -ph / 2, pw, ph, 0.0f, 0xBB071424);
                drawBorder(buffers, mat, -pw / 2, -ph / 2, pw, ph, 0.4f, 1.5f, 0x8838BDF8);
                drawCenteredText(font, buffers, ps, "❄ Трибуна #" + (i + 1), 0, -10, 0.9f, C_BORDER_ICE);
                drawCenteredText(font, buffers, ps, "ПКМ — Сесть", 0, 2, 0.85f, C_MUTED);
            } else {
                boolean isBuzz = (i == activeBuzz);
                boolean isTalk = !s.bot() && (s.speaking() || WebcamBridge.isPlayerTalkingClient(s.uuid()));
                boolean isTurn = (i == turnSlot);
                boolean isReady = ("FINAL_WAGERS".equals(phase) && s.wagerReady())
                        || ("FINAL_QUESTION".equals(phase) && s.answerSubmitted());

                int borderCol = C_BORDER_SOFT;
                String pill = "";
                int pillCol = C_TEXT;
                int pillBg = 0x00000000;

                if (isBuzz) {
                    borderCol = pulse ? C_GOLD : 0xFFFFE57A;
                    pill = "⚡ ОТВЕЧАЕТ!";
                    pillBg = 0xE6D97706;
                } else if (s.locked()) {
                    borderCol = C_RED;
                    pill = "✗ БЛОК";
                    pillBg = 0xCC991B1B;
                } else if (isTalk) {
                    borderCol = C_GREEN;
                    pill = "🎙 ГОВОРИТ";
                    pillBg = 0xCC16A34A;
                } else if (isTurn) {
                    borderCol = C_BORDER_ICE;
                    pill = "★ ВЫБИРАЕТ";
                    pillBg = 0xCC0E4F78;
                } else if (isReady) {
                    borderCol = C_GREEN;
                    pill = "✓ ГОТОВ";
                    pillBg = 0xCC14532D;
                }

                float pw = 132f;
                float ph = pill.isEmpty() ? 38f : 50f;
                fillRect(buffers, mat, -pw / 2, -ph / 2, pw, ph, 0.0f, 0xDD071424);
                drawBorder(buffers, mat, -pw / 2, -ph / 2, pw, ph, 0.4f, isBuzz ? 2.6f : 1.8f, borderCol);

                float topY = -ph / 2 + 5;
                drawCenteredText(font, buffers, ps, "#" + (i + 1) + " " + trim(s.name(), 12), 0, topY, 0.95f, C_TEXT);
                drawCenteredText(font, buffers, ps, String.valueOf(s.score()), 0, topY + 13, 1.35f, s.score() >= 0 ? C_GOLD : C_RED);

                if (!pill.isEmpty()) {
                    fillRect(buffers, mat, -pw / 2 + 6, ph / 2 - 14, pw - 12, 11, 0.5f, pillBg);
                    drawCenteredText(font, buffers, ps, pill, 0, ph / 2 - 12.2f, 0.8f, pillCol);
                }
            }

            ps.popPose();
        }
        return drew;
    }

    private static void renderWebcamStrip(Minecraft mc, MultiBufferSource buffers, Font font, PoseStack ps,
                                          float x, float y, float w, float h, long nowMs) {
        Matrix4f mat = ps.last().pose();
        SiGameClientState.SlotView[] slots = SiGameClientState.slots;
        int maxOccIdx = -1;
        for (int i = 0; i < 6; i++) {
            if (slots[i].occupied()) maxOccIdx = i;
        }
        int count = Math.max(4, maxOccIdx + 1);
        float gap = 10.0f;
        float cardW = (w - gap * (count - 1)) / count;
        int activeBuzz = SiGameClientState.activeBuzzerSlot;
        int picker = SiGameClientState.pickerSlot;
        boolean pulse = ((nowMs / 220L) % 2L) == 0L;

        for (int i = 0; i < count; i++) {
            SiGameClientState.SlotView s = slots[i];
            float cx = x + i * (cardW + gap);
            boolean isBuzzer = (i == activeBuzz);
            boolean isTalking = s.occupied() && !s.bot() && (s.speaking() || WebcamBridge.isPlayerTalkingClient(s.uuid()));

            int cardBg = s.occupied() ? 0xFF0A192D : 0x66091423;
            fillRect(buffers, mat, cx, y, cardW, h, 0.7f, cardBg);

            int borderCol = 0x55334D6E;
            float borderW = 2.0f;
            if (isBuzzer) {
                borderCol = pulse ? C_GOLD : 0xFFFFE57A;
                borderW = 4.5f;
            } else if (isTalking) {
                borderCol = C_GREEN;
                borderW = 4.0f;
            } else if (s.occupied() && s.locked()) {
                borderCol = C_RED;
                borderW = 3.0f;
            } else if (s.occupied() && i == picker && "BOARD".equals(SiGameClientState.phase)) {
                borderCol = C_BORDER_ICE;
                borderW = 3.0f;
            }

            float footerH = 26.0f;
            float mediaH = Math.max(24.0f, h - footerH - 4.0f);
            float mediaX = cx + 4.0f;
            float mediaY = y + 4.0f;
            float mediaW = cardW - 8.0f;

            if (s.occupied()) {
                ResourceLocation camTex = s.bot() ? null : WebcamBridge.getWebcamTexture(s.uuid());
                if (camTex != null) {
                    // Matte dark frame + exact aspect-ratio contain fit (no vertical squishing!)
                    fillRect(buffers, mat, mediaX, mediaY, mediaW, mediaH, 0.95f, 0xFF040B14);
                    float aspect = WebcamBridge.getTextureAspectRatio(camTex);
                    float drawW = mediaW;
                    float drawH = drawW / aspect;
                    if (drawH > mediaH) {
                        drawH = mediaH;
                        drawW = drawH * aspect;
                    }
                    float drawX = mediaX + (mediaW - drawW) * 0.5f;
                    float drawY = mediaY + (mediaH - drawH) * 0.5f;
                    drawTexturedRect(buffers, mat, camTex, drawX, drawY, drawW, drawH, 1.15f, 0, 0, 1, 1, 0xFFFFFFFF);
                    fillRect(buffers, mat, drawX + 4, drawY + 4, 8, 8, 1.9f, 0xFFEF4444);
                } else if (!s.bot() && s.uuid() != null && mc.getConnection() != null) {
                    PlayerInfo info = mc.getConnection().getPlayerInfo(s.uuid());
                    if (info != null) {
                        ResourceLocation skin = info.getSkin().texture();
                        float faceSize = Math.min(mediaW, mediaH) - 4.0f;
                        float fx = mediaX + (mediaW - faceSize) * 0.5f;
                        float fy = mediaY + (mediaH - faceSize) * 0.5f;
                        drawTexturedRect(buffers, mat, skin, fx, fy, faceSize, faceSize, 1.15f,
                                8f / 64f, 8f / 64f, 16f / 64f, 16f / 64f, 0xFFFFFFFF);
                        drawTexturedRect(buffers, mat, skin, fx - 1, fy - 1, faceSize + 2, faceSize + 2, 1.35f,
                                40f / 64f, 8f / 64f, 48f / 64f, 16f / 64f, 0xFFFFFFFF);
                    } else {
                        drawBotBadge(buffers, font, ps, mediaX, mediaY, mediaW, mediaH, s.name(), i);
                    }
                } else {
                    drawBotBadge(buffers, font, ps, mediaX, mediaY, mediaW, mediaH, s.name(), i);
                }

                if (s.locked()) {
                    fillRect(buffers, mat, mediaX, mediaY, mediaW, mediaH, 1.6f, 0x66AA1111);
                }
                if (isTalking) {
                    fillRect(buffers, mat, mediaX + mediaW - 22, mediaY + 4, 18, 12, 2.0f, 0xCC16A34A);
                    drawCenteredText(font, buffers, ps, "MIC", mediaX + mediaW - 13, mediaY + 6.5f, 0.75f, 0xFFFFFFFF);
                }
                if (isBuzzer) {
                    fillRect(buffers, mat, mediaX, mediaY + mediaH - 15, mediaW, 15, 2.0f, 0xE6D97706);
                    drawCenteredText(font, buffers, ps, "ОТВЕЧАЕТ!", mediaX + mediaW * 0.5f, mediaY + mediaH - 12.0f, 0.9f, 0xFFFFFFFF);
                }
            } else {
                drawCenteredText(font, buffers, ps, "СЛОТ " + (i + 1), mediaX + mediaW * 0.5f, mediaY + mediaH * 0.5f - 5, 1.0f, 0x6664748B);
            }

            fillRect(buffers, mat, cx, y + h - footerH, cardW, footerH, 1.15f, s.occupied() ? 0xFF071324 : 0x5506101D);
            if (s.occupied()) {
                String disp = trim(s.name(), 12);
                drawCenteredText(font, buffers, ps, disp, cx + cardW * 0.5f, y + h - footerH + 3.0f, 1.05f, C_TEXT);
                String sc = String.valueOf(s.score());
                int scCol = s.score() >= 0 ? C_GOLD : C_RED;
                drawCenteredText(font, buffers, ps, sc, cx + cardW * 0.5f, y + h - 12.0f, 1.15f, scCol);
            } else {
                drawCenteredText(font, buffers, ps, "свободно", cx + cardW * 0.5f, y + h - footerH + 8.5f, 0.9f, 0x7764748B);
            }

            drawBorder(buffers, mat, cx, y, cardW, h, 2.2f, borderW, borderCol);
        }
    }

    private static void drawBotBadge(MultiBufferSource buffers, Font font, PoseStack ps,
                                     float x, float y, float w, float h, String name, int idx) {
        int col = BOT_COLORS[idx % BOT_COLORS.length];
        float size = Math.min(w, h) * 0.78f;
        float bx = x + (w - size) * 0.5f;
        float by = y + (h - size) * 0.5f;
        fillRect(buffers, ps.last().pose(), bx, by, size, size, 1.1f, (col & 0x00FFFFFF) | 0x44000000);
        drawBorder(buffers, ps.last().pose(), bx, by, size, size, 1.5f, 2.0f, col);
        String letter = (name == null || name.isBlank()) ? "?" : name.substring(0, 1).toUpperCase();
        drawCenteredText(font, buffers, ps, letter, x + w * 0.5f, by + size * 0.5f - 10, 2.4f, 0xFFFFFFFF);
    }

    private static void renderIdleStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                        float x, float y, float w, float h) {
        float midX = x + w * 0.5f;
        float midY = y + h * 0.5f;
        drawCenteredText(font, buffers, ps, "❄ EXODUS SIGAME ❄", midX, midY - 70, 3.6f, C_BORDER_ICE);
        drawCenteredText(font, buffers, ps, "ЗИМНИЙ ПРЯМОЙ ЭФИР", midX, midY - 26, 2.0f, C_GOLD);
        drawCenteredText(font, buffers, ps, "Пак: " + SiGameClientState.packTitle, midX, midY + 18, 1.55f, C_TEXT);
        String host = SiGameClientState.hostName.isBlank() ? "ожидание..." : SiGameClientState.hostName;
        drawCenteredText(font, buffers, ps, "Ведущий: " + host, midX, midY + 46, 1.3f, C_MUTED);
        drawCenteredText(font, buffers, ps, "ПКМ по стулу трибуны → " + SiGameClient.playerKey() + " Меню игрока • " + SiGameClient.hostKey() + " Пульт ведущего", midX, y + h - 28, 1.1f, 0xAA94A3B8);
    }

    private static void renderBoardStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                         float x, float y, float w, float h) {
        List<SiGameClientState.BoardTheme> board = SiGameClientState.board;
        drawLeftText(font, buffers, ps, SiGameClientState.roundName, x + 18, y + 10, 1.6f, C_GOLD);
        int picker = SiGameClientState.pickerSlot;
        if (picker >= 0 && picker < 6 && SiGameClientState.slots[picker].occupied()) {
            drawRightText(font, buffers, ps, "★ Выбирает: " + SiGameClientState.slots[picker].name(),
                    x + w - 18, y + 12, 1.3f, C_BORDER_ICE);
        }

        if (board.isEmpty()) {
            drawCenteredText(font, buffers, ps, "Раунд загружается...", x + w * 0.5f, y + h * 0.5f, 1.8f, C_MUTED);
            return;
        }

        float top = y + 40;
        float availH = h - 54;
        int rows = board.size();
        int maxCols = 1;
        for (var t : board) maxCols = Math.max(maxCols, t.questions().size());

        float gap = 8.0f;
        float rowH = (availH - gap * (rows - 1)) / rows;
        float themeScale = rows <= 5 ? 1.55f : (rows <= 7 ? 1.25f : 1.0f);
        float priceScale = rows <= 5 ? 2.25f : (rows <= 7 ? 1.85f : 1.45f);
        float priceYOff = 4.2f * priceScale;
        float themeColW = Math.min(342.0f, w * 0.37f);
        float cellsX = x + 16 + themeColW + gap;
        float cellsW = w - 32 - themeColW - gap;
        float cellW = (cellsW - gap * (maxCols - 1)) / maxCols;

        Matrix4f mat = ps.last().pose();
        for (int r = 0; r < rows; r++) {
            var th = board.get(r);
            float ry = top + r * (rowH + gap);
            fillRect(buffers, mat, x + 16, ry, themeColW, rowH, 1.1f, 0xFF0A192E);
            fillRect(buffers, mat, x + 16, ry, 4.0f, rowH, 1.5f, C_BORDER_ICE);
            drawBorder(buffers, mat, x + 16, ry, themeColW, rowH, 1.6f, 1.6f, C_BORDER_SOFT);
            drawCenteredWrappedText(font, buffers, ps, th.name(), x + 16 + 2.0f + themeColW * 0.5f, ry + rowH * 0.5f,
                    themeColW - 22, themeScale, C_TEXT, rows <= 6 ? 2 : 1);

            for (int c = 0; c < th.questions().size(); c++) {
                var q = th.questions().get(c);
                float qx = cellsX + c * (cellW + gap);
                if (q.used()) {
                    fillRect(buffers, mat, qx, ry, cellW, rowH, 1.1f, C_CELL_USED);
                } else {
                    fillRect(buffers, mat, qx, ry, cellW, rowH, 1.1f, C_CELL_OPEN);
                    drawBorder(buffers, mat, qx, ry, cellW, rowH, 1.6f, 1.8f, 0xAA38BDF8);
                    drawCenteredText(font, buffers, ps, String.valueOf(q.price()),
                            qx + cellW * 0.5f, ry + rowH * 0.5f - priceYOff, priceScale, C_GOLD);
                }
            }
        }
    }

    private static void renderCatStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                       float x, float y, float w, float h) {
        float midX = x + w * 0.5f;
        float midY = y + h * 0.5f;
        drawBorder(buffers, ps.last().pose(), x + 40, y + 30, w - 80, h - 60, 1.6f, 4.0f, C_GOLD);
        drawCenteredText(font, buffers, ps, "🐱 КОТ В МЕШКЕ!", midX, midY - 62, 3.6f, C_GOLD);
        String theme = SiGameClientState.question != null && !SiGameClientState.question.theme().isBlank()
                ? SiGameClientState.question.theme() : "Секретная тема";
        drawCenteredText(font, buffers, ps, "Тема: " + theme, midX, midY - 8, 2.0f, C_BORDER_ICE);
        int picker = SiGameClientState.pickerSlot;
        String who = (picker >= 0 && picker < 6 && SiGameClientState.slots[picker].occupied())
                ? SiGameClientState.slots[picker].name() : "ведущий";
        drawCenteredText(font, buffers, ps, "Передаёт вопрос: " + who + "  •  Жмите " + SiGameClient.playerKey() + "!", midX, midY + 42, 1.45f, C_TEXT);
    }

    private static void renderAuctionStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                           float x, float y, float w, float h, long nowMs) {
        float midX = x + w * 0.5f;
        Matrix4f mat = ps.last().pose();
        drawBorder(buffers, mat, x + 32, y + 20, w - 64, h - 40, 1.6f, 3.5f, C_BORDER_ICE);
        drawCenteredText(font, buffers, ps, "🔨 АУКЦИОН!", midX, y + 34, 2.8f, C_BORDER_ICE);

        int leader = SiGameClientState.auctionLeaderSlot;
        String leaderName = (leader >= 0 && leader < 6 && SiGameClientState.slots[leader].occupied())
                ? SiGameClientState.slots[leader].name() : "—";
        drawCenteredText(font, buffers, ps,
                "Текущая ставка: " + SiGameClientState.auctionCurrentBid + "  (" + leaderName + ")",
                midX, y + 84, 2.0f, C_GOLD);

        int turn = SiGameClientState.auctionTurnSlot;
        boolean pulse = ((nowMs / 300L) % 2L) == 0L;
        if (turn >= 0 && turn < 6 && SiGameClientState.slots[turn].occupied()) {
            drawCenteredText(font, buffers, ps, "Ход торгов: " + SiGameClientState.slots[turn].name(),
                    midX, y + 120, 1.45f, pulse ? C_GREEN : C_TEXT);
        }

        float ry = y + 158;
        for (SiGameClientState.SlotView s : SiGameClientState.slots) {
            if (!s.occupied()) continue;
            String st = s.auctionPassed() ? "ПАС"
                    : (s.index() == leader ? ("★ ЛИДЕР  " + s.auctionBid())
                    : (s.index() == turn ? "▶ делает ставку..." : ("счёт " + s.score())));
            int col = s.auctionPassed() ? C_RED : (s.index() == leader ? C_GOLD : (s.index() == turn ? C_GREEN : C_MUTED));
            drawCenteredText(font, buffers, ps, s.name() + "  —  " + st, midX, ry, 1.35f, col);
            ry += 26;
        }
    }

    private static void renderQuestionStage(Minecraft mc, MultiBufferSource buffers, Font font, PoseStack ps,
                                            float x, float y, float w, float h, long nowMs) {
        SiGameClientState.QuestionView q = SiGameClientState.question;
        if (q == null) return;
        Matrix4f mat = ps.last().pose();

        String headerLeft = q.theme().isBlank() ? SiGameClientState.roundName : q.theme();
        drawLeftText(font, buffers, ps, headerLeft, x + 22, y + 11, 1.7f, C_BORDER_ICE);
        if ("NO_RISK".equals(q.type())) {
            drawCenteredText(font, buffers, ps, "🛡 БЕЗ РИСКА", x + w * 0.5f, y + 11, 1.55f, C_GREEN);
        }
        if (q.price() > 0) {
            drawRightText(font, buffers, ps, q.price() + " очков", x + w - 22, y + 11, 1.7f, C_GOLD);
        }

        float barX = x + 22, barY = y + 36, barW = w - 44, barH = 10.0f;
        fillRect(buffers, mat, barX, barY, barW, barH, 1.1f, 0xFF0A1624);
        float frac = SiGameClientState.getSmoothTimerFraction(nowMs);
        if (frac > 0.001f) {
            int barCol = frac > 0.5f ? C_BORDER_ICE : (frac > 0.25f ? C_GOLD : C_RED);
            fillRect(buffers, mat, barX, barY, barW * frac, barH, 1.6f, barCol);
        }

        float contentTop = y + 58;
        float contentBottom = y + h - 46;
        boolean hasOptions = q.options() != null && !q.options().isEmpty();
        float optionsReserve = hasOptions ? 96.0f : 0.0f;
        float mainBottom = Math.max(contentTop + 44.0f, contentBottom - optionsReserve);
        boolean hasAudio = !q.audioKey().isBlank() || SiGameAudioPlayer.isActive();
        boolean hasImg = !q.imageKey().isBlank() && SiGameClientState.getImage(q.imageKey()) != null;
        boolean hasItem = !q.itemId().isBlank();
        boolean hasSound = !q.soundId().isBlank();

        if (hasAudio && !hasImg && !hasItem) {
            float eqH = Math.min(hasOptions ? 72.0f : 115.0f, (mainBottom - contentTop) * 0.48f);
            drawAudioEqualizer(buffers, font, ps, x + 80, contentTop + 4, w - 160, eqH);
            drawCenteredWrappedText(font, buffers, ps, q.prompt(),
                    x + w * 0.5f, contentTop + eqH + 14 + (mainBottom - (contentTop + eqH + 14)) * 0.5f,
                    w - 84, hasOptions ? 1.75f : 2.05f, C_TEXT, hasOptions ? 3 : 4);
        } else {
            float eqReserve = hasAudio ? 56.0f : 0.0f;
            float contentH = Math.max(40f, (mainBottom - eqReserve) - contentTop);
            if (hasImg) {
                SiGameClientState.CachedImage ci = SiGameClientState.getImage(q.imageKey());
                float imgBoxW = w * 0.48f;
                float imgBoxH = contentH - 10;
                float aspect = (float) ci.width() / Math.max(1, ci.height());
                float dw = imgBoxW;
                float dh = dw / aspect;
                if (dh > imgBoxH) {
                    dh = imgBoxH;
                    dw = dh * aspect;
                }
                float ix = x + 24 + (imgBoxW - dw) * 0.5f;
                float iy = contentTop + (contentH - dh) * 0.5f;
                drawTexturedRect(buffers, mat, ci.textureId(), ix, iy, dw, dh, 1.3f, 0, 0, 1, 1, 0xFFFFFFFF);
                drawBorder(buffers, mat, ix - 2, iy - 2, dw + 4, dh + 4, 1.8f, 2.0f, C_BORDER_ICE);

                float textX = x + 24 + imgBoxW + 24;
                float textW = w - (textX - x) - 24;
                drawCenteredWrappedText(font, buffers, ps, q.prompt(), textX + textW * 0.5f, contentTop + contentH * 0.5f,
                        textW, hasOptions ? 1.7f : 1.9f, C_TEXT, hasOptions ? 5 : 8);
            } else if (hasItem) {
                ItemStack stack = resolveItemStack(q.itemId());
                float iconSize = Math.min(hasOptions ? 78.0f : 110.0f, contentH * 0.72f);
                float iconCX = x + 36 + iconSize * 0.5f;
                float iconCY = contentTop + contentH * 0.5f;
                fillRect(buffers, mat, iconCX - iconSize * 0.58f, iconCY - iconSize * 0.58f, iconSize * 1.16f, iconSize * 1.16f, 1.1f, 0xAA0A192E);
                drawBorder(buffers, mat, iconCX - iconSize * 0.58f, iconCY - iconSize * 0.58f, iconSize * 1.16f, iconSize * 1.16f, 1.6f, 2.0f, C_BORDER_ICE);
                if (!stack.isEmpty()) {
                    ps.pushPose();
                    ps.translate(iconCX, iconCY, 6.0f);
                    ps.scale(iconSize * 0.85f, -iconSize * 0.85f, 2.0f);
                    mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                            ps, buffers, mc.level, 0);
                    ps.popPose();
                }
                float textX = iconCX + iconSize * 0.72f;
                float textW = w - (textX - x) - 28;
                drawCenteredWrappedText(font, buffers, ps, q.prompt(), textX + textW * 0.5f, contentTop + contentH * 0.5f,
                        textW, hasOptions ? 1.75f : 2.05f, C_TEXT, hasOptions ? 4 : 7);
            } else {
                float topOffset = hasSound ? 22.0f : 0.0f;
                if (hasSound) {
                    String pulseBars = ((nowMs / 250L) % 2L == 0L) ? "♪  ▂▅▇▅▂  СЛУШАЙТЕ ЗВУК  ▂▅▇▅▂  ♪" : "♫  ▅▇▂▇▅  СЛУШАЙТЕ ЗВУК  ▅▇▂▇▅  ♫";
                    drawCenteredText(font, buffers, ps, pulseBars, x + w * 0.5f, contentTop + 4, 1.45f, C_GOLD);
                }
                drawCenteredWrappedText(font, buffers, ps, q.prompt(),
                        x + w * 0.5f, contentTop + topOffset + (contentH - topOffset) * 0.5f,
                        w - 84, hasOptions ? 2.0f : 2.45f, C_TEXT, hasOptions ? 4 : 7);
            }
            if (hasAudio) {
                drawAudioEqualizer(buffers, font, ps, x + 60, mainBottom - 52, w - 120, 46);
            }
        }

        if (hasOptions) {
            drawOptionsGrid(buffers, font, ps, x + 28, contentBottom - 88, w - 56, 80,
                    q.options(), SiGameClientState.selectedOption, -1, false, nowMs);
        }

        // Bottom status strip
        String phase = SiGameClientState.phase;
        int statusBg = 0xCC0A1D36;
        String statusText;
        int statusCol = C_TEXT;
        int smoothSec = SiGameClientState.getSmoothTimerSeconds(nowMs);
        if (SiGameClientState.paused) {
            statusBg = 0xDD1E3A5F;
            statusText = "⏸  ПАУЗА ЭФИРА  •  Таймер: " + smoothSec + "с";
            statusCol = C_GOLD;
        } else if ("QUESTION_OPEN".equals(phase)) {
            boolean flash = (nowMs / 350L) % 2L == 0L;
            statusBg = flash ? 0xDD0F4C81 : 0xDD0B355C;
            statusText = hasOptions
                    ? ("▶  " + SiGameClient.buzzKey() + " ИЛИ [1]-[4] ВЫБРАТЬ ВАРИАНТ A/B/C/D!  (" + smoothSec + "с)  ◀")
                    : ("▶  ЖМИТЕ КНОПКУ ИЛИ " + SiGameClient.buzzKey() + "!  (" + smoothSec + "с)  ◀");
            statusCol = flash ? C_GOLD : C_TEXT;
        } else if ("ANSWER_WAIT".equals(phase)) {
            int b = SiGameClientState.activeBuzzerSlot;
            String who = (b >= 0 && b < 6) ? SiGameClientState.slots[b].name() : "Игрок";
            String selTag = SiGameClientState.selectedOption >= 0
                    ? (" • Выбрал [" + SiGameClientState.optionLetter(SiGameClientState.selectedOption) + "]") : "";
            statusBg = 0xDD92400E;
            statusText = "⚡ ОТВЕЧАЕТ: " + who + selTag + "  (" + smoothSec + "с)";
            statusCol = 0xFFFFFFFF;
        } else if ("FINAL_QUESTION".equals(phase)) {
            int submitted = 0, total = 0;
            for (var s : SiGameClientState.slots) {
                if (s.occupied() && s.score() > 0) {
                    total++;
                    if (s.answerSubmitted()) submitted++;
                }
            }
            statusBg = 0xDD1E3A5F;
            statusText = "ФИНАЛ • Ответы: " + submitted + "/" + total + " • Осталось: " + smoothSec + "с  (" + SiGameClient.playerKey() + " ввести ответ)";
            statusCol = C_GOLD;
        } else {
            statusText = "Читаем вопрос... Кнопки скоро откроются";
            statusCol = C_MUTED;
        }

        fillRect(buffers, mat, x + 16, y + h - 42, w - 32, 30, 1.1f, statusBg);
        drawCenteredText(font, buffers, ps, statusText, x + w * 0.5f, y + h - 33, 1.45f, statusCol);
    }

    private static void drawAudioEqualizer(MultiBufferSource buffers, Font font, PoseStack ps,
                                           float x, float y, float w, float h) {
        Matrix4f mat = ps.last().pose();
        fillRect(buffers, mat, x, y, w, h, 1.1f, 0xCC061321);
        drawBorder(buffers, mat, x, y, w, h, 1.6f, 1.8f, SiGameAudioPlayer.isPaused() ? C_GOLD : C_BORDER_ICE);

        float[] bars = SiGameAudioPlayer.getCurrentEqualizerBars();
        float pad = 12f;
        float barAreaY = y + 18f;
        float barAreaH = Math.max(14f, h - 34f);
        float gap = 5f;
        float barW = (w - pad * 2 - gap * (bars.length - 1)) / bars.length;

        for (int i = 0; i < bars.length; i++) {
            float lvl = Math.max(0.06f, Math.min(1.0f, bars[i]));
            float bh = barAreaH * lvl;
            float bx = x + pad + i * (barW + gap);
            float by = barAreaY + (barAreaH - bh);
            float t = (float) i / Math.max(1, bars.length - 1);
            int col = lerpColor(C_BORDER_ICE, C_GOLD, t);
            fillRect(buffers, mat, bx, by, barW, bh, 1.5f, col);
        }

        // Playback progress strip
        float pbx = x + pad, pby = y + h - 10f, pbw = w - pad * 2;
        fillRect(buffers, mat, pbx, pby, pbw, 4f, 1.4f, 0xFF0A1D36);
        fillRect(buffers, mat, pbx, pby, pbw * SiGameAudioPlayer.getPlaybackFraction(), 4f, 1.7f, C_GOLD);

        String badge;
        int badgeCol;
        if (SiGameAudioPlayer.isLoading()) {
            badge = "♪ Загрузка аудио...";
            badgeCol = C_BORDER_ICE;
        } else if (SiGameAudioPlayer.isPaused()) {
            badge = "⏸ ПАУЗА";
            badgeCol = C_GOLD;
        } else if (SiGameAudioPlayer.isPlaying()) {
            badge = "♪ ВОСПРОИЗВЕДЕНИЕ";
            badgeCol = C_GREEN;
        } else {
            badge = "♪ АУДИО";
            badgeCol = C_MUTED;
        }
        drawLeftText(font, buffers, ps, badge, x + pad, y + 5f, 1.0f, badgeCol);
        String timeTxt = fmtTime(SiGameAudioPlayer.getPositionSec()) + " / " + fmtTime(SiGameAudioPlayer.getDurationSec());
        drawRightText(font, buffers, ps, timeTxt, x + w - pad, y + 5f, 1.0f, C_TEXT);
    }

    private static void drawOptionsGrid(MultiBufferSource buffers, Font font, PoseStack ps,
                                        float x, float y, float w, float h,
                                        List<String> options, int selectedIdx, int correctIdx,
                                        boolean isReveal, long nowMs) {
        if (options == null || options.isEmpty()) return;
        Matrix4f mat = ps.last().pose();
        float gapX = 14f, gapY = 8f;
        float cellW = (w - gapX) / 2.0f;
        float cellH = (h - gapY) / 2.0f;
        boolean pulse = ((nowMs / 250L) % 2L) == 0L;

        for (int i = 0; i < options.size() && i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            float cx = x + col * (cellW + gapX);
            float cy = y + row * (cellH + gapY);

            int bg = 0xF409182C;
            int border = 0xAA38BDF8;
            int badgeBg = 0xFF1E4F80;
            int textCol = C_TEXT;
            String letter = SiGameClientState.optionLetter(i);

            if (isReveal) {
                if (i == correctIdx) {
                    bg = 0xF0114027;
                    border = C_GREEN;
                    badgeBg = 0xFF16A34A;
                    letter = "✓ " + letter;
                } else if (i == selectedIdx && selectedIdx != correctIdx) {
                    bg = 0xF046141A;
                    border = C_RED;
                    badgeBg = 0xFFDC2626;
                    letter = "✗ " + letter;
                } else {
                    bg = 0xCC0A1728;
                    border = 0x66334155;
                    textCol = C_MUTED;
                }
            } else if (i == selectedIdx) {
                bg = pulse ? 0xF45E3407 : 0xF44A2806;
                border = pulse ? C_GOLD : 0xFFFFE57A;
                badgeBg = 0xFFD97706;
            }

            fillRect(buffers, mat, cx, cy, cellW, cellH, 1.15f, bg);
            drawBorder(buffers, mat, cx, cy, cellW, cellH, 1.65f, (i == selectedIdx || (isReveal && i == correctIdx)) ? 2.8f : 1.8f, border);

            float badgeW = isReveal && (i == correctIdx || i == selectedIdx) ? 46f : 32f;
            fillRect(buffers, mat, cx + 4, cy + 4, badgeW, cellH - 8, 1.4f, badgeBg);
            drawCenteredText(font, buffers, ps, letter, cx + 4 + badgeW * 0.5f, cy + cellH * 0.5f - 7.0f, 1.35f, 0xFFFFFFFF);

            drawLeftText(font, buffers, ps, trim(options.get(i), 27), cx + badgeW + 14, cy + cellH * 0.5f - 7.0f, 1.48f, textCol);
        }
    }

    private static void renderRevealStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                          float x, float y, float w, float h, long nowMs) {
        String verdict = SiGameClientState.lastVerdict;
        int bannerCol = C_BORDER_ICE;
        String bannerText = "ПРАВИЛЬНЫЙ ОТВЕТ";
        if ("correct".equals(verdict)) {
            bannerCol = C_GREEN;
            bannerText = "✓ ВЕРНО!  " + SiGameClientState.lastJudgedName + "  +" + SiGameClientState.lastDelta;
        } else if ("wrong".equals(verdict)) {
            bannerCol = C_RED;
            bannerText = "✗ НЕВЕРНО!  " + SiGameClientState.lastJudgedName + "  " + SiGameClientState.lastDelta;
        } else if ("timeout".equals(verdict)) {
            bannerCol = C_GOLD;
            bannerText = "ВРЕМЯ ВЫШЛО!";
        }

        Matrix4f mat = ps.last().pose();
        fillRect(buffers, mat, x + 24, y + 18, w - 48, 46, 1.1f, (bannerCol & 0x00FFFFFF) | 0x33000000);
        drawBorder(buffers, mat, x + 24, y + 18, w - 48, 46, 1.6f, 3.0f, bannerCol);
        drawCenteredText(font, buffers, ps, bannerText, x + w * 0.5f, y + 32, 2.0f, bannerCol);

        SiGameClientState.QuestionView q = SiGameClientState.question;
        String ans = (q == null || q.answer().isBlank()) ? "—" : q.answer();
        boolean hasAnsImg = q != null && !q.answerImageKey().isBlank() && SiGameClientState.getImage(q.answerImageKey()) != null;
        boolean hasAnsAud = q != null && !q.answerAudioKey().isBlank() && SiGameAudioPlayer.isActive();
        boolean hasOptions = q != null && q.options() != null && !q.options().isEmpty();

        float bodyTop = y + 74;
        float bodyBottom = y + h - (hasAnsAud ? 72 : 44);
        float bodyH = Math.max(40f, bodyBottom - bodyTop);

        if (hasOptions && !hasAnsImg) {
            drawOptionsGrid(buffers, font, ps, x + 28, bodyTop + 10, w - 56, Math.min(118f, bodyH - 16),
                    q.options(), SiGameClientState.selectedOption, q.correctOption(), true, nowMs);
        } else if (hasAnsImg) {
            SiGameClientState.CachedImage ci = SiGameClientState.getImage(q.answerImageKey());
            float imgBoxW = w * 0.44f;
            float aspect = (float) ci.width() / Math.max(1, ci.height());
            float dw = imgBoxW;
            float dh = dw / aspect;
            if (dh > bodyH) {
                dh = bodyH;
                dw = dh * aspect;
            }
            float ix = x + 28 + (imgBoxW - dw) * 0.5f;
            float iy = bodyTop + (bodyH - dh) * 0.5f;
            drawTexturedRect(buffers, mat, ci.textureId(), ix, iy, dw, dh, 1.3f, 0, 0, 1, 1, 0xFFFFFFFF);
            drawBorder(buffers, mat, ix - 2, iy - 2, dw + 4, dh + 4, 1.8f, 2.0f, C_GREEN);

            float tx = x + 28 + imgBoxW + 24;
            float tw = w - (tx - x) - 28;
            drawCenteredWrappedText(font, buffers, ps, ans, tx + tw * 0.5f, bodyTop + bodyH * 0.5f, tw, 2.0f, C_TEXT, 5);
        } else {
            drawCenteredWrappedText(font, buffers, ps, ans, x + w * 0.5f, bodyTop + bodyH * 0.5f, w - 90, 2.4f, C_TEXT, 4);
        }

        if (hasAnsAud) {
            drawAudioEqualizer(buffers, font, ps, x + 80, y + h - 68, w - 160, 44);
        } else if (q != null && !q.comment().isBlank()) {
            drawCenteredWrappedText(font, buffers, ps, q.comment(), x + w * 0.5f, y + h - 38, w - 100, 1.35f, C_MUTED, 2);
        }
    }

    private static void renderFinalThemesStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                               float x, float y, float w, float h) {
        drawCenteredText(font, buffers, ps, "★ ФИНАЛ • ВЫБОР ТЕМЫ ★", x + w * 0.5f, y + 14, 2.1f, C_GOLD);
        int t = SiGameClientState.finalElimTurnSlot;
        if (t >= 0 && t < 6 && SiGameClientState.slots[t].occupied()) {
            drawCenteredText(font, buffers, ps, "Вычёркивает: " + SiGameClientState.slots[t].name(),
                    x + w * 0.5f, y + 40, 1.35f, C_BORDER_ICE);
        }
        List<SiGameClientState.BoardTheme> board = SiGameClientState.board;
        if (board.isEmpty()) return;

        float top = y + 66;
        float rowH = Math.min(50.0f, (h - 86) / Math.max(1, board.size()) - 10);
        Matrix4f mat = ps.last().pose();
        for (int i = 0; i < board.size(); i++) {
            var th = board.get(i);
            float ry = top + i * (rowH + 10);
            int bg = th.eliminated() ? 0x66111B29 : 0xFF133A63;
            int col = th.eliminated() ? 0x6664748B : C_TEXT;
            fillRect(buffers, mat, x + 80, ry, w - 160, rowH, 1.1f, bg);
            if (!th.eliminated()) {
                drawBorder(buffers, mat, x + 80, ry, w - 160, rowH, 1.6f, 2.5f, C_BORDER_ICE);
            }
            drawCenteredText(font, buffers, ps, th.name(), x + w * 0.5f, ry + rowH * 0.5f - 8, 1.8f, col);
            if (th.eliminated()) {
                fillRect(buffers, mat, x + 120, ry + rowH * 0.5f - 1.5f, w - 240, 3.0f, 2.4f, C_RED);
            }
        }
    }

    private static void renderFinalWagersStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                               float x, float y, float w, float h) {
        drawCenteredText(font, buffers, ps, "★ ФИНАЛ • ТАЙНЫЕ СТАВКИ ★", x + w * 0.5f, y + 26, 2.3f, C_GOLD);
        String theme = SiGameClientState.question == null ? "" : SiGameClientState.question.theme();
        drawCenteredText(font, buffers, ps, "Тема: " + theme, x + w * 0.5f, y + 66, 2.0f, C_BORDER_ICE);

        float rowY = y + 118;
        for (SiGameClientState.SlotView s : SiGameClientState.slots) {
            if (!s.occupied()) continue;
            // NEVER display secret numeric wager here!
            String st = s.score() <= 0 ? "выбывает (≤0)" : (s.wagerReady() ? "✓ ставка сделана" : "думает в " + SiGameClient.playerKey() + "...");
            int col = s.score() <= 0 ? C_RED : (s.wagerReady() ? C_GREEN : C_MUTED);
            drawCenteredText(font, buffers, ps, s.name() + "  —  " + st, x + w * 0.5f, rowY, 1.55f, col);
            rowY += 32;
        }
    }

    private static void renderFinalReviewStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                               float x, float y, float w, float h) {
        Matrix4f mat = ps.last().pose();
        SiGameClientState.QuestionView q = SiGameClientState.question;
        String ans = (q == null || q.answer().isBlank()) ? "—" : q.answer();

        fillRect(buffers, mat, x + 24, y + 14, w - 48, 48, 1.1f, 0x4416A34A);
        drawBorder(buffers, mat, x + 24, y + 14, w - 48, 48, 1.6f, 2.5f, C_GREEN);
        drawCenteredText(font, buffers, ps, "ПРАВИЛЬНЫЙ ОТВЕТ:  " + trim(ans, 48), x + w * 0.5f, y + 29, 1.7f, C_GREEN);

        float ry = y + 76;
        for (SiGameClientState.SlotView s : SiGameClientState.slots) {
            if (!s.occupied()) continue;
            int borderCol = s.finalJudged() > 0 ? C_GREEN : (s.finalJudged() < 0 ? C_RED : (s.finalRevealed() ? C_GOLD : C_BORDER_SOFT));
            fillRect(buffers, mat, x + 36, ry, w - 72, 42, 1.1f, 0xCC0A192E);
            drawBorder(buffers, mat, x + 36, ry, w - 72, 42, 1.6f, 2.0f, borderCol);

            drawLeftText(font, buffers, ps, s.name(), x + 52, ry + 13, 1.45f, C_TEXT);
            if (s.finalRevealed()) {
                String playerAns = s.finalAnswer().isBlank() ? "(пусто)" : ("«" + trim(s.finalAnswer(), 28) + "»");
                drawCenteredText(font, buffers, ps, playerAns, x + w * 0.5f, ry + 13, 1.45f, C_GOLD);
                String tail = s.finalJudged() > 0 ? ("✓ +" + s.wager())
                        : (s.finalJudged() < 0 ? ("✗ -" + s.wager()) : ("ставка " + s.wager()));
                drawRightText(font, buffers, ps, tail, x + w - 52, ry + 13, 1.45f,
                        s.finalJudged() > 0 ? C_GREEN : (s.finalJudged() < 0 ? C_RED : C_BORDER_ICE));
            } else {
                drawCenteredText(font, buffers, ps, "??? (скрыто ведущим)", x + w * 0.5f, ry + 14, 1.35f, C_MUTED);
            }
            ry += 50;
            if (ry + 44 > y + h) break;
        }
    }

    private static void renderPodiumStage(MultiBufferSource buffers, Font font, PoseStack ps,
                                          float x, float y, float w, float h, long nowMs) {
        drawCenteredText(font, buffers, ps, "🏆 ИТОГИ ЗИМНЕГО ЭФИРА 🏆", x + w * 0.5f, y + 18, 2.3f, C_GOLD);
        List<SiGameClientState.SlotView> ranked = SiGameClientState.rankedOccupiedSlots;

        if (ranked.isEmpty()) return;
        float topY = y + 72;
        int[] medalColors = {C_GOLD, 0xFFE2E8F0, 0xFFF59E0B};
        Matrix4f mat = ps.last().pose();
        for (int i = 0; i < ranked.size(); i++) {
            var s = ranked.get(i);
            float ry = topY + i * 44;
            int col = i < 3 ? medalColors[i] : C_MUTED;
            fillRect(buffers, mat, x + 70, ry, w - 140, 36, 1.1f, i == 0 ? 0x55D97706 : 0x660F2948);
            drawBorder(buffers, mat, x + 70, ry, w - 140, 36, 1.6f, i == 0 ? 3.0f : 1.5f, col);
            drawLeftText(font, buffers, ps, "#" + (i + 1) + "  " + s.name(), x + 90, ry + 10, 1.7f, col);
            drawRightText(font, buffers, ps, s.score() + " очков", x + w - 90, ry + 10, 1.7f, C_TEXT);
        }
    }

    private static void drawSnowOverlay(MultiBufferSource buffers, Matrix4f mat, float w, float h, long nowMs) {
        float t = (nowMs % 100000L) / 1000.0f;
        for (int i = 0; i < 24; i++) {
            float seed = i * 37.3f;
            float sx = ((seed * 19.7f + (float) Math.sin(t * 0.7f + i) * 26.0f) % w + w) % w;
            float sy = ((seed * 11.3f + t * (16.0f + (i % 4) * 6.0f)) % h + h) % h;
            float sz = 2.0f + (i % 3);
            fillRect(buffers, mat, sx, sy, sz, sz, 0.5f, 0x33E0F2FE);
        }
    }

    private static ItemStack resolveItemStack(String itemId) {
        return ITEM_CACHE.computeIfAbsent(itemId, id -> {
            try {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl == null) return ItemStack.EMPTY;
                Item item = BuiltInRegistries.ITEM.get(rl);
                return item == null ? ItemStack.EMPTY : new ItemStack(item);
            } catch (Throwable ignored) {
                return ItemStack.EMPTY;
            }
        });
    }

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static String fmtTime(float sec) {
        int s = Math.max(0, (int) sec);
        int rem = s % 60;
        return (s / 60) + (rem < 10 ? ":0" : ":") + rem;
    }

    private static void drawCenteredText(Font font, MultiBufferSource buffers, PoseStack ps,
                                         String text, float cx, float y, float scale, int color) {
        if (text == null || text.isEmpty()) return;
        float tw = font.width(text) * scale;
        ps.pushPose();
        ps.translate(cx - tw * 0.5f, y, 3.2f);
        ps.scale(scale, scale, 1.0f);
        font.drawInBatch(text, 0, 0, color, true, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
        ps.popPose();
    }

    private static void drawLeftText(Font font, MultiBufferSource buffers, PoseStack ps,
                                     String text, float x, float y, float scale, int color) {
        if (text == null || text.isEmpty()) return;
        ps.pushPose();
        ps.translate(x, y, 3.2f);
        ps.scale(scale, scale, 1.0f);
        font.drawInBatch(text, 0, 0, color, true, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
        ps.popPose();
    }

    private static void drawRightText(Font font, MultiBufferSource buffers, PoseStack ps,
                                      String text, float rx, float y, float scale, int color) {
        if (text == null || text.isEmpty()) return;
        float tw = font.width(text) * scale;
        drawLeftText(font, buffers, ps, text, rx - tw, y, scale, color);
    }

    private static void drawCenteredWrappedText(Font font, MultiBufferSource buffers, PoseStack ps,
                                                String text, float cx, float cy, float maxWidth,
                                                float scale, int color, int maxLines) {
        if (text == null || text.isEmpty()) return;
        int wrapPx = Math.max(40, (int) (maxWidth / scale));
        String cacheKey = wrapPx + "\u0000" + text;
        List<FormattedCharSequence> lines;
        synchronized (WRAP_CACHE) {
            lines = WRAP_CACHE.get(cacheKey);
        }
        if (lines == null) {
            lines = font.split(Component.literal(text), wrapPx);
            synchronized (WRAP_CACHE) {
                WRAP_CACHE.put(cacheKey, lines);
            }
        }
        int show = Math.min(lines.size(), maxLines);
        float lineH = 11.6f * scale;
        float startY = cy - (show * lineH) * 0.5f;
        for (int i = 0; i < show; i++) {
            FormattedCharSequence line = lines.get(i);
            float lw = font.width(line) * scale;
            ps.pushPose();
            ps.translate(cx - lw * 0.5f, startY + i * lineH, 3.2f);
            ps.scale(scale, scale, 1.0f);
            font.drawInBatch(line, 0, 0, color, true, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
            ps.popPose();
        }
    }

    private static void fillRect(MultiBufferSource buffers, Matrix4f mat,
                                 float x, float y, float w, float h, float z, int argb) {
        drawTexturedRect(buffers, mat, SiGameClientState.getWhitePixelTexture(), x, y, w, h, z, 0, 0, 1, 1, argb);
    }

    private static void drawBorder(MultiBufferSource buffers, Matrix4f mat,
                                   float x, float y, float w, float h, float z, float t, int argb) {
        fillRect(buffers, mat, x, y, w, t, z, argb);
        fillRect(buffers, mat, x, y + h - t, w, t, z, argb);
        fillRect(buffers, mat, x, y + t, t, h - t * 2, z, argb);
        fillRect(buffers, mat, x + w - t, y + t, t, h - t * 2, z, argb);
    }

    private static void drawTexturedRect(MultiBufferSource buffers, Matrix4f mat, ResourceLocation tex,
                                         float x, float y, float w, float h, float z,
                                         float u0, float v0, float u1, float v1, int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        if (a == 0) return;

        VertexConsumer vc = buffers.getBuffer(RenderType.text(tex));
        vc.addVertex(mat, x, y, z).setColor(r, g, b, a).setUv(u0, v0).setLight(FULL_BRIGHT);
        vc.addVertex(mat, x, y + h, z).setColor(r, g, b, a).setUv(u0, v1).setLight(FULL_BRIGHT);
        vc.addVertex(mat, x + w, y + h, z).setColor(r, g, b, a).setUv(u1, v1).setLight(FULL_BRIGHT);
        vc.addVertex(mat, x + w, y, z).setColor(r, g, b, a).setUv(u1, v0).setLight(FULL_BRIGHT);
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
