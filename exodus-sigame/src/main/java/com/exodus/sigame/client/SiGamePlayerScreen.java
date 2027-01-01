package com.exodus.sigame.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class SiGamePlayerScreen extends Screen {
    private static final int C_BG = 0xE607111E;
    private static final int C_PANEL = 0xEE0E1D33;
    private static final int C_CARD = 0xFF142947;
    private static final int C_BORDER = 0xFF28466E;
    private static final int C_ICE = 0xFF38BDF8;
    private static final int C_GREEN = 0xFF22C55E;
    private static final int C_RED = 0xFFEF4444;
    private static final int C_GOLD = 0xFFFBBF24;
    private static final int C_TEXT = 0xFFF8FAFC;
    private static final int C_MUTED = 0xFF94A3B8;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private int catTargetSlot = -1;
    private int catPrice = 0;
    private int auctionDraftBid = 0;
    private int finalWagerDraft = 0;
    private int boardScroll = 0;
    private long lastClickMs = 0L;
    private String lastPhase = "";
    private EditBox finalAnswerBox;

    public SiGamePlayerScreen() {
        super(Component.literal("Exodus SIGame — Меню игрока"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No fullscreen blur so the 3D LED screen behind remains crystal clear!
    }

    @Override
    protected void init() {
        super.init();
        int boxW = Math.min(this.width - 24, 460);
        int bx = (this.width - boxW) / 2;
        int by = this.height - 54;
        finalAnswerBox = new EditBox(this.font, bx + 10, by, boxW - 126, 20, Component.literal("Твой ответ"));
        finalAnswerBox.setMaxLength(160);
        finalAnswerBox.setValue(SiGameClientState.myFinalAnswer);
        finalAnswerBox.setVisible(false);
        this.addRenderableWidget(finalAnswerBox);
    }

    @Override
    public void onClose() {
        SiGameClientState.dismissCurrentTurn();
        super.onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ("FINAL_QUESTION".equals(SiGameClientState.phase)
                && finalAnswerBox != null && finalAnswerBox.isVisible() && finalAnswerBox.isFocused()) {
            if (keyCode == 257 || keyCode == 335) { // Enter / Numpad Enter
                submitFinalAnswer();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        String phase = SiGameClientState.phase;
        int mySlot = SiGameClientState.getLocalAssignedSlot();
        SiGameClientState.SlotView me = (mySlot >= 0 && mySlot < 6) ? SiGameClientState.slots[mySlot] : null;

        if (!phase.equals(lastPhase)) {
            onPhaseEntered(phase, mySlot, me);
            lastPhase = phase;
        }

        boolean isFinalQ = "FINAL_QUESTION".equals(phase);
        if (finalAnswerBox != null) {
            boolean showBox = isFinalQ && me != null && me.score() > 0 && !me.answerSubmitted();
            finalAnswerBox.setVisible(showBox);
            if (showBox && !finalAnswerBox.isFocused()) {
                this.setFocused(finalAnswerBox);
                finalAnswerBox.setFocused(true);
            }
        }

        if (isFinalQ) {
            renderFinalQuestionDock(g, mySlot, me, mouseX, mouseY);
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }

        // Light dim so 3D studio remains visible in background
        g.fill(0, 0, this.width, this.height, 0x55000000);
        int winW = Math.min(this.width - 24, 520);
        int winH = Math.min(this.height - 24, 300);
        int winX = (this.width - winW) / 2;
        int winY = (this.height - winH) / 2;

        g.fill(winX, winY, winX + winW, winY + winH, C_BG);
        drawBorder(g, winX, winY, winW, winH, C_ICE);

        // Header bar with audio volume & close button
        g.fill(winX, winY, winX + winW, winY + 26, C_PANEL);
        String title = me != null
                ? ("§b❄ ТРИБУНА #" + (mySlot + 1) + "  §f" + trim(me.name(), 16) + "  §7| Счёт: §e" + me.score())
                : "§b❄ SIGAME • Меню игрока";
        g.drawString(font, title, winX + 10, winY + 9, C_TEXT, false);

        int volPct = Math.round(SiGameAudioPlayer.getVolume() * 100.0f);
        int rx = winX + winW - 26;
        drawBtn(g, rx, winY + 4, 18, 18, "×", 0xFF3B151B, 0xFFFF8888, mouseX, mouseY, this::onClose);
        rx -= 22;
        drawBtn(g, rx, winY + 4, 18, 18, "+", C_CARD, C_TEXT, mouseX, mouseY, () -> SiGameAudioPlayer.adjustVolume(0.1f));
        rx -= 44;
        g.drawString(font, "♪" + volPct + "%", rx + 4, winY + 9, C_ICE, false);
        rx -= 22;
        drawBtn(g, rx, winY + 4, 18, 18, "−", C_CARD, C_TEXT, mouseX, mouseY, () -> SiGameAudioPlayer.adjustVolume(-0.1f));

        int bx = winX + 10;
        int by = winY + 34;
        int bw = winW - 20;
        int bh = winH - 44;

        if (me == null) {
            renderSpectatorView(g, bx, by, bw, bh, mouseX, mouseY);
        } else {
            switch (phase) {
                case "BOARD" -> renderBoardView(g, bx, by, bw, bh, mySlot, mouseX, mouseY);
                case "CAT_ASSIGN" -> renderCatView(g, bx, by, bw, bh, mySlot, mouseX, mouseY);
                case "AUCTION_BID" -> renderAuctionView(g, bx, by, bw, bh, mySlot, me, mouseX, mouseY);
                case "FINAL_THEMES" -> renderFinalThemesView(g, bx, by, bw, bh, mySlot, mouseX, mouseY);
                case "FINAL_WAGERS" -> renderFinalWagersView(g, bx, by, bw, bh, mySlot, me, mouseX, mouseY);
                default -> renderWaitingView(g, bx, by, bw, bh, phase, mySlot, me, mouseX, mouseY);
            }
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void onPhaseEntered(String phase, int mySlot, SiGameClientState.SlotView me) {
        SiGameClientState.QuestionView q = SiGameClientState.question;
        if ("CAT_ASSIGN".equals(phase)) {
            int minP = q != null ? Math.max(100, q.catMinPrice()) : Math.max(100, SiGameClientState.effectivePrice);
            catPrice = minP;
            catTargetSlot = -1;
            int occ = 0;
            for (var s : SiGameClientState.slots) if (s.occupied()) occ++;
            for (var s : SiGameClientState.slots) {
                if (s.occupied() && (occ < 2 || s.index() != mySlot)) {
                    catTargetSlot = s.index();
                    break;
                }
            }
        } else if ("AUCTION_BID".equals(phase)) {
            auctionDraftBid = SiGameClientState.auctionCurrentBid + 100;
        } else if ("FINAL_WAGERS".equals(phase) && me != null) {
            if (SiGameClientState.myWagerLocked && SiGameClientState.myWager > 0) {
                finalWagerDraft = SiGameClientState.myWager;
            } else {
                finalWagerDraft = Math.max(1, Math.min(Math.max(1, me.score()), Math.max(1, me.score() / 2)));
            }
        } else if ("FINAL_QUESTION".equals(phase) && finalAnswerBox != null) {
            finalAnswerBox.setValue(SiGameClientState.myFinalAnswer);
        }
    }

    private void renderBoardView(GuiGraphics g, int x, int y, int w, int h, int mySlot, int mx, int my) {
        boolean myTurn = (mySlot == SiGameClientState.pickerSlot);
        int picker = SiGameClientState.pickerSlot;
        String pickerName = (picker >= 0 && picker < 6 && SiGameClientState.slots[picker].occupied())
                ? SiGameClientState.slots[picker].name() : "ведущий";

        g.fill(x, y, x + w, y + 20, myTurn ? 0xFF0A3320 : C_PANEL);
        drawBorder(g, x, y, w, 20, myTurn ? C_GREEN : C_BORDER);
        g.drawString(font, myTurn
                        ? "§a★ ТВОЙ ХОД! Выбери тему и цену на табло:"
                        : ("§7Сейчас выбирает: §f" + pickerName + " §7(раунд: " + SiGameClientState.roundName + ")"),
                x + 8, y + 6, C_TEXT, false);

        List<SiGameClientState.BoardTheme> board = SiGameClientState.board;
        if (board.isEmpty()) {
            g.drawString(font, "§7Табло загружается...", x + 10, y + 36, C_MUTED, false);
            return;
        }

        int top = y + 26;
        int maxVis = 6;
        int totalRows = board.size();
        int maxScroll = Math.max(0, totalRows - maxVis);
        boardScroll = Math.max(0, Math.min(boardScroll, maxScroll));
        int visRows = Math.max(1, Math.min(maxVis, totalRows));
        int rightPad = maxScroll > 0 ? 22 : 0;
        int rowH = Math.min(34, Math.max(20, (h - 30 - (visRows - 1) * 4) / visRows));
        int themeW = Math.min(180, (w - rightPad) / 3);
        for (int v = 0; v < visRows && (boardScroll + v) < totalRows; v++) {
            int r = boardScroll + v;
            var th = board.get(r);
            int ry = top + v * (rowH + 4);
            g.fill(x, ry, x + themeW, ry + rowH, C_CARD);
            drawBorder(g, x, ry, themeW, rowH, C_BORDER);
            g.drawString(font, trim(th.name(), 24), x + 6, ry + (rowH - 8) / 2, C_TEXT, false);

            int cols = th.questions().size();
            int cw = cols > 0 ? Math.max(36, (w - themeW - rightPad - 8 - (cols - 1) * 4) / cols) : 48;
            for (int c = 0; c < cols; c++) {
                var cell = th.questions().get(c);
                int cx = x + themeW + 6 + c * (cw + 4);
                final int ft = r, fq = c;
                if (cell.used()) {
                    g.fill(cx, ry, cx + cw, ry + rowH, 0xFF0A1421);
                    drawBorder(g, cx, ry, cw, rowH, 0xFF1E293B);
                } else if (myTurn) {
                    drawBtn(g, cx, ry, cw, rowH, String.valueOf(cell.price()), 0xFF1D4E7A, C_GOLD, mx, my, () -> {
                        JsonObject j = new JsonObject();
                        j.addProperty("theme", ft);
                        j.addProperty("q", fq);
                        SiGameClient.sendPlayerAction("pick_cell", j);
                    });
                } else {
                    g.fill(cx, ry, cx + cw, ry + rowH, 0xFF102540);
                    drawBorder(g, cx, ry, cw, rowH, 0xFF28466E);
                    String lbl = String.valueOf(cell.price());
                    g.drawString(font, lbl, cx + (cw - font.width(lbl)) / 2, ry + (rowH - 8) / 2, 0xFF94A3B8, false);
                }
            }
        }
        if (maxScroll > 0) {
            drawBtn(g, x + w - 18, top, 16, 18, "▲", C_CARD, C_ICE, mx, my, () -> boardScroll = Math.max(0, boardScroll - 1));
            drawBtn(g, x + w - 18, top + 22, 16, 18, "▼", C_CARD, C_ICE, mx, my, () -> boardScroll = Math.min(maxScroll, boardScroll + 1));
        }
    }

    private void renderCatView(GuiGraphics g, int x, int y, int w, int h, int mySlot, int mx, int my) {
        boolean myTurn = (mySlot == SiGameClientState.pickerSlot);
        SiGameClientState.QuestionView q = SiGameClientState.question;
        String catTheme = q != null && !q.theme().isBlank() ? q.theme() : "Секретная тема";
        int minP = q != null ? Math.max(100, q.catMinPrice()) : Math.max(100, SiGameClientState.effectivePrice);
        int maxP = q != null ? Math.max(minP, q.catMaxPrice()) : minP;
        int step = q != null ? Math.max(50, q.catStep()) : 100;
        if (catPrice < minP || catPrice > maxP) catPrice = minP;

        g.drawString(font, "§6🐱 КОТ В МЕШКЕ! §7Тема: §f" + catTheme, x + 4, y + 4, C_GOLD, false);
        if (!myTurn) {
            g.drawString(font, "§7Ждём, пока игрок передаст вопрос...", x + 4, y + 26, C_MUTED, false);
            return;
        }

        int occCount = 0;
        for (var s : SiGameClientState.slots) if (s.occupied()) occCount++;

        g.drawString(font, "§fВыбери, кому отдать вопрос:", x + 4, y + 24, C_TEXT, false);
        int sx = x + 4;
        int sy = y + 40;
        for (var s : SiGameClientState.slots) {
            if (!s.occupied()) continue;
            if (occCount >= 2 && s.index() == mySlot) continue;
            final int fi = s.index();
            boolean sel = (catTargetSlot == fi);
            drawBtn(g, sx, sy, 110, 26, trim(s.name(), 14) + " (" + s.score() + ")",
                    sel ? C_GOLD : C_CARD, sel ? 0xFF111111 : C_TEXT, mx, my, () -> catTargetSlot = fi);
            sx += 116;
            if (sx + 110 > x + w) {
                sx = x + 4;
                sy += 32;
            }
        }

        int py = sy + 44;
        g.drawString(font, "§fСтавка (мин. §e" + minP + "§f, макс. §e" + maxP + "§f): §6" + catPrice, x + 4, py, C_TEXT, false);
        if (maxP > minP) {
            drawBtn(g, x + 4, py + 16, 48, 20, "−" + step, C_CARD, C_TEXT, mx, my, () -> catPrice = Math.max(minP, catPrice - step));
            drawBtn(g, x + 58, py + 16, 48, 20, "+" + step, C_CARD, C_TEXT, mx, my, () -> catPrice = Math.min(maxP, catPrice + step));
            drawBtn(g, x + 112, py + 16, 62, 20, "Мин", C_CARD, C_ICE, mx, my, () -> catPrice = minP);
            drawBtn(g, x + 180, py + 16, 62, 20, "Макс", C_CARD, C_GOLD, mx, my, () -> catPrice = maxP);
        }

        drawBtn(g, x + 4, y + h - 32, 200, 26, "✓ Передать вопрос", 0xFF15803D, C_TEXT, mx, my, () -> {
            if (catTargetSlot < 0) return;
            JsonObject j = new JsonObject();
            j.addProperty("targetSlot", catTargetSlot);
            j.addProperty("price", catPrice);
            SiGameClient.sendPlayerAction("cat_pass", j);
        });
    }

    private void renderAuctionView(GuiGraphics g, int x, int y, int w, int h, int mySlot,
                                   SiGameClientState.SlotView me, int mx, int my) {
        int curBid = SiGameClientState.auctionCurrentBid;
        int leader = SiGameClientState.auctionLeaderSlot;
        int turn = SiGameClientState.auctionTurnSlot;
        String leaderName = (leader >= 0 && leader < 6) ? SiGameClientState.slots[leader].name() : "—";
        String turnName = (turn >= 0 && turn < 6) ? SiGameClientState.slots[turn].name() : "—";
        boolean myTurn = (mySlot == turn && !me.auctionPassed());

        int basePrice = SiGameClientState.question != null ? Math.max(100, SiGameClientState.question.price()) : 100;
        int maxBid = Math.max(me.score(), basePrice);
        if (auctionDraftBid <= curBid) auctionDraftBid = Math.min(maxBid, curBid + 100);
        if (auctionDraftBid > maxBid) auctionDraftBid = maxBid;

        g.drawString(font, "§b🔨 АУКЦИОН! §fТекущая ставка: §e" + curBid + " §7(" + leaderName + ")", x + 4, y + 6, C_ICE, false);
        g.drawString(font, myTurn ? "§a★ Твоя очередь! Сделай ставку или спасуй:" : ("§7Сейчас ходит: §f" + turnName),
                x + 4, y + 22, C_TEXT, false);

        // Slots summary
        int sy = y + 40;
        for (var s : SiGameClientState.slots) {
            if (!s.occupied()) continue;
            String st = s.auctionPassed() ? "§cПАС"
                    : (s.index() == leader ? ("§e★ ЛИДЕР " + s.auctionBid())
                    : (s.index() == turn ? "§a▶ думает..." : ("§7счёт " + s.score())));
            g.drawString(font, trim(s.name(), 14) + "  —  " + st, x + 8, sy, C_TEXT, false);
            sy += 13;
        }

        if (!myTurn) return;

        int by = y + h - 78;
        g.drawString(font, "§fТвоя ставка: §e" + auctionDraftBid + " §7(макс. " + maxBid + ")", x + 4, by, C_TEXT, false);
        int bRow = by + 16;
        drawBtn(g, x + 4, bRow, 56, 20, "+100", C_CARD, C_TEXT, mx, my,
                () -> auctionDraftBid = Math.min(maxBid, curBid + 100));
        drawBtn(g, x + 64, bRow, 56, 20, "+200", C_CARD, C_TEXT, mx, my,
                () -> auctionDraftBid = Math.min(maxBid, Math.max(curBid + 100, auctionDraftBid + 200)));
        drawBtn(g, x + 124, bRow, 56, 20, "+500", C_CARD, C_TEXT, mx, my,
                () -> auctionDraftBid = Math.min(maxBid, Math.max(curBid + 100, auctionDraftBid + 500)));
        drawBtn(g, x + 184, bRow, 76, 20, "ВА-БАНК", 0xFF713F12, C_GOLD, mx, my,
                () -> auctionDraftBid = maxBid);

        int aRow = bRow + 26;
        boolean canBid = maxBid > curBid && auctionDraftBid > curBid;
        if (canBid) {
            drawBtn(g, x + 4, aRow, 170, 24, "✓ Поставить " + auctionDraftBid, 0xFF15803D, C_TEXT, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("bid", auctionDraftBid);
                SiGameClient.sendPlayerAction("auction_bid", j);
            });
        }
        if (mySlot != leader) {
            drawBtn(g, x + 184, aRow, 96, 24, "✗ Пас", 0xFF7F1D1D, 0xFFFFAAAA, mx, my,
                    () -> SiGameClient.sendPlayerAction("auction_pass", new JsonObject()));
        }
    }

    private void renderFinalThemesView(GuiGraphics g, int x, int y, int w, int h, int mySlot, int mx, int my) {
        boolean myTurn = (mySlot == SiGameClientState.finalElimTurnSlot);
        int t = SiGameClientState.finalElimTurnSlot;
        String who = (t >= 0 && t < 6) ? SiGameClientState.slots[t].name() : "ведущий";
        g.drawString(font, myTurn
                        ? "§6★ ФИНАЛ: Выбери тему, которую хочешь ВЫЧЕРКНУТЬ:"
                        : ("§7ФИНАЛ: Тему вычёркивает §f" + who),
                x + 4, y + 4, C_GOLD, false);

        int ty = y + 24;
        for (int i = 0; i < SiGameClientState.board.size(); i++) {
            var th = SiGameClientState.board.get(i);
            final int fi = i;
            if (th.eliminated()) {
                g.fill(x + 4, ty, x + w - 4, ty + 24, 0xFF1A1216);
                g.drawString(font, "§m§7" + th.name(), x + 12, ty + 8, 0xFF64748B, false);
            } else if (myTurn) {
                drawBtn(g, x + 4, ty, w - 8, 24, "✗ Вычеркнуть: " + th.name(), 0xFF153863, C_TEXT, mx, my, () -> {
                    JsonObject j = new JsonObject();
                    j.addProperty("theme", fi);
                    SiGameClient.sendPlayerAction("final_eliminate", j);
                });
            } else {
                g.fill(x + 4, ty, x + w - 4, ty + 24, 0xFF102A48);
                drawBorder(g, x + 4, ty, w - 8, 24, C_BORDER);
                g.drawString(font, th.name(), x + 12, ty + 8, C_TEXT, false);
            }
            ty += 28;
        }
    }

    private void renderFinalWagersView(GuiGraphics g, int x, int y, int w, int h, int mySlot,
                                       SiGameClientState.SlotView me, int mx, int my) {
        String theme = SiGameClientState.question != null ? SiGameClientState.question.theme() : "";
        g.drawString(font, "§6★ ФИНАЛ • ТАЙНАЯ СТАВКА", x + 4, y + 6, C_GOLD, false);
        g.drawString(font, "§fТема: §b" + theme, x + 4, y + 22, C_ICE, false);

        if (me.score() <= 0) {
            g.drawString(font, "§cУ тебя ≤0 очков — ты наблюдаешь за финалом.", x + 4, y + 52, C_RED, false);
            return;
        }

        if (me.wagerReady() || SiGameClientState.myWagerLocked) {
            int shown = SiGameClientState.myWager > 0 ? SiGameClientState.myWager : finalWagerDraft;
            g.fill(x + 4, y + 48, x + w - 4, y + 90, 0xFF0A2418);
            drawBorder(g, x + 4, y + 48, w - 8, 42, C_GREEN);
            g.drawString(font, "§a✓ Твоя тайная ставка принята: §e" + shown, x + 14, y + 60, C_GREEN, false);
            g.drawString(font, "§7(Другие игроки её не видят. Ждём старт вопроса!)", x + 14, y + 74, C_MUTED, false);
        }

        int max = Math.max(1, me.score());
        finalWagerDraft = Math.max(1, Math.min(max, finalWagerDraft));
        int wy = y + 106;
        g.drawString(font, "§fВыбери ставку (1 .. " + max + "): §e" + finalWagerDraft, x + 4, wy, C_TEXT, false);
        int br = wy + 18;
        drawBtn(g, x + 4, br, 42, 20, "1", C_CARD, C_TEXT, mx, my, () -> finalWagerDraft = 1);
        drawBtn(g, x + 50, br, 48, 20, "25%", C_CARD, C_TEXT, mx, my, () -> finalWagerDraft = Math.max(1, max / 4));
        drawBtn(g, x + 102, br, 48, 20, "50%", C_CARD, C_TEXT, mx, my, () -> finalWagerDraft = Math.max(1, max / 2));
        drawBtn(g, x + 154, br, 48, 20, "75%", C_CARD, C_TEXT, mx, my, () -> finalWagerDraft = Math.max(1, (max * 3) / 4));
        drawBtn(g, x + 206, br, 66, 20, "ВА-БАНК", 0xFF713F12, C_GOLD, mx, my, () -> finalWagerDraft = max);
        drawBtn(g, x + 276, br, 44, 20, "−100", C_CARD, C_TEXT, mx, my, () -> finalWagerDraft = Math.max(1, finalWagerDraft - 100));
        drawBtn(g, x + 324, br, 44, 20, "+100", C_CARD, C_TEXT, mx, my, () -> finalWagerDraft = Math.min(max, finalWagerDraft + 100));

        drawBtn(g, x + 4, br + 30, 230, 26, "✓ Подтвердить тайную ставку", 0xFF15803D, C_TEXT, mx, my, () -> {
            JsonObject j = new JsonObject();
            j.addProperty("wager", finalWagerDraft);
            SiGameClient.sendPlayerAction("final_wager", j);
        });
    }

    private void renderFinalQuestionDock(GuiGraphics g, int mySlot, SiGameClientState.SlotView me, int mx, int my) {
        int boxW = Math.min(this.width - 24, 460);
        int boxH = 82;
        int bx = (this.width - boxW) / 2;
        int by = this.height - boxH - 12;

        g.fill(bx, by, bx + boxW, by + boxH, 0xEE071424);
        drawBorder(g, bx, by, boxW, boxH, C_GOLD);

        int sec = SiGameClientState.getSmoothTimerSeconds();
        g.drawString(font, "§6★ ФИНАЛЬНЫЙ ВОПРОС  §7| Осталось: §e" + sec + "с", bx + 10, by + 8, C_GOLD, false);
        drawBtn(g, bx + boxW - 24, by + 4, 18, 16, "×", 0xFF3B151B, 0xFFFF8888, mx, my, this::onClose);

        // Smooth timer bar
        float frac = SiGameClientState.getSmoothTimerFraction();
        g.fill(bx + 10, by + 22, bx + boxW - 10, by + 26, 0xFF0A1624);
        g.fill(bx + 10, by + 22, bx + 10 + Math.round((boxW - 20) * frac), by + 26, frac > 0.3f ? C_GOLD : C_RED);

        if (me == null || me.score() <= 0) {
            g.drawString(font, "§7Ты наблюдаешь за финалом (≤0 очков).", bx + 10, by + 44, C_MUTED, false);
            return;
        }
        if (me.answerSubmitted() || SiGameClientState.myAnswerSubmitted) {
            g.drawString(font, "§a✓ Твой ответ отправлен: §f" + trim(SiGameClientState.myFinalAnswer, 44),
                    bx + 10, by + 42, C_GREEN, false);
            g.drawString(font, "§7Ждём окончания таймера и проверки ведущим!", bx + 10, by + 58, C_MUTED, false);
            return;
        }

        drawBtn(g, bx + boxW - 110, by + 40, 100, 20, "✓ Отправить", 0xFF15803D, C_TEXT, mx, my, this::submitFinalAnswer);
        g.drawString(font, "§7(Введи ответ и нажми Enter — вид на 3D-экран открыт!)", bx + 10, by + 66, C_MUTED, false);
    }

    private void submitFinalAnswer() {
        if (finalAnswerBox == null) return;
        String text = finalAnswerBox.getValue().trim();
        if (text.isEmpty()) return;
        JsonObject j = new JsonObject();
        j.addProperty("text", text);
        SiGameClient.sendPlayerAction("final_answer", j);
    }

    private void renderWaitingView(GuiGraphics g, int x, int y, int w, int h, String phase,
                                   int mySlot, SiGameClientState.SlotView me, int mx, int my) {
        SiGameClientState.QuestionView q = SiGameClientState.question;
        boolean canPickOpts = q != null && !q.options().isEmpty()
                && (("QUESTION_OPEN".equals(phase) && !me.locked())
                || ("ANSWER_WAIT".equals(phase) && SiGameClientState.activeBuzzerSlot == mySlot));
        if (canPickOpts) {
            g.drawString(font, "§aВыбери вариант ответа (или клавиши §e[1]–[4]§a):", x + 6, y + 6, C_GREEN, false);
            int cols = 2;
            int gap = 8;
            int cw = (w - 12 - gap) / cols;
            int ch = 44;
            for (int i = 0; i < q.options().size() && i < 4; i++) {
                int col = i % 2;
                int row = i / 2;
                int ox = x + 6 + col * (cw + gap);
                int oy = y + 26 + row * (ch + gap);
                final int fi = i;
                boolean sel = (SiGameClientState.selectedOption == i);
                String lbl = "[" + SiGameClientState.optionLetter(i) + "] " + trim(q.options().get(i), 28);
                drawBtn(g, ox, oy, cw, ch, lbl,
                        sel ? 0xFF713F12 : C_CARD,
                        sel ? C_GOLD : C_TEXT, mx, my, () -> {
                            JsonObject j = new JsonObject();
                            j.addProperty("option", fi);
                            SiGameClient.sendPlayerAction("select_option", j);
                        });
            }
            return;
        }
        g.drawString(font, "§fЭтап: §e" + SiGameClientState.phaseLabelRu(phase), x + 8, y + 14, C_TEXT, false);
        g.drawString(font, "§7Закрой окно [Esc]/" + SiGameClient.playerKey()
                + ", чтобы смотреть 3D-экран и нажимать §e" + SiGameClient.buzzKey() + "§7!",
                x + 8, y + 34, C_MUTED, false);
        if (SiGameAudioPlayer.isActive()) {
            String st = SiGameAudioPlayer.isPaused() ? "§e⏸ Пауза" : (SiGameAudioPlayer.isPlaying() ? "§a♪ Играет" : "§bЗагрузка...");
            g.drawString(font, "§7Аудио: " + st + " §7| Громкость: §f" + Math.round(SiGameAudioPlayer.getVolume() * 100) + "%",
                    x + 8, y + 54, C_TEXT, false);
        }
    }

    private void drawBtn(GuiGraphics g, int x, int y, int w, int h, String label, int bg, int fg,
                         int mx, int my, Runnable action) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? lighten(bg) : bg);
        drawBorder(g, x, y, w, h, hov ? C_ICE : C_BORDER);
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + (h - 8) / 2, fg, false);
        hits.add(new Hit(x, y, w, h, action));
    }

    private void renderSpectatorView(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.drawString(font, "§b❄ РЕЖИМ ЗРИТЕЛЯ §7• Пак: §f" + trim(SiGameClientState.packTitle, 32), x + 8, y + 8, C_TEXT, false);
        g.drawString(font, "§7Этап: §e" + SiGameClientState.phaseLabelRu(SiGameClientState.phase)
                + " §7| Раунд: §b" + (SiGameClientState.roundIndex + 1) + "/" + Math.max(1, SiGameClientState.roundCount),
                x + 8, y + 22, C_MUTED, false);

        int sy = y + 44;
        g.drawString(font, "§fТекущий счёт участников:", x + 8, sy, C_ICE, false);
        sy += 15;
        int shown = 0;
        for (var s : SiGameClientState.slots) {
            if (!s.occupied()) continue;
            g.fill(x + 8, sy, x + w - 8, sy + 20, C_CARD);
            drawBorder(g, x + 8, sy, w - 16, 20, C_BORDER);
            g.drawString(font, "§e#" + (s.index() + 1) + " §f" + s.name(), x + 16, sy + 6, C_TEXT, false);
            String sc = String.valueOf(s.score());
            g.drawString(font, sc, x + w - font.width(sc) - 18, sy + 6, s.score() >= 0 ? C_GOLD : C_RED, false);
            sy += 23;
            shown++;
        }
        if (shown == 0) {
            g.drawString(font, "§7Пока никто не сидит за трибунами.", x + 10, sy + 4, C_MUTED, false);
        }

        String plLbl = SiGameClientState.showPodiumPlaques ? "3D таблички: ВКЛ" : "3D таблички: ВЫКЛ";
        drawBtn(g, x + 8, y + h - 48, 138, 22, plLbl,
                SiGameClientState.showPodiumPlaques ? 0xFF14532D : C_CARD, C_TEXT, mx, my, () -> {
                    SiGameClientState.showPodiumPlaques = !SiGameClientState.showPodiumPlaques;
                    SiGameAudioPlayer.saveClientPrefs();
                });
        g.drawString(font, "§7Громкость музыки: §e" + Math.round(SiGameAudioPlayer.getVolume() * 100) + "%",
                x + 158, y + h - 41, C_TEXT, false);
        drawBtn(g, x + 286, y + h - 48, 24, 22, "−", C_CARD, C_TEXT, mx, my, () -> SiGameAudioPlayer.adjustVolume(-0.1f));
        drawBtn(g, x + 314, y + h - 48, 24, 22, "+", C_CARD, C_TEXT, mx, my, () -> SiGameAudioPlayer.adjustVolume(0.1f));

        g.drawString(font, "§aЧтобы участвовать — подойди к свободному стулу трибуны и нажми ПКМ!",
                x + 8, y + h - 18, C_GREEN, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if ("BOARD".equals(SiGameClientState.phase)) {
            int dir = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
            if (dir != 0) {
                boardScroll = Math.max(0, boardScroll + dir);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            long now = System.currentTimeMillis();
            if (now - lastClickMs < 120L) return true;
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (h.contains(mouseX, mouseY)) {
                    lastClickMs = now;
                    h.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static int lighten(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 22);
        int g = Math.min(255, ((argb >>> 8) & 0xFF) + 22);
        int b = Math.min(255, (argb & 0xFF) + 22);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
