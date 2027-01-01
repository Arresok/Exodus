package com.exodus.sigame.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

public final class SiGameHostScreen extends Screen {
    private static final int C_BG = 0xFF07111E;
    private static final int C_PANEL = 0xFF0E1D33;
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

    private int activeTab = 0; // 0=Эфир, 1=Студия / Слоты, 2=Паки, 3=Гайд
    private int selectedSlotForSpecial = 0;
    private int specialStake = 300;
    private final int[] onlineCursor = new int[6];
    private String armedDangerAction = "";
    private long armedDangerUntilMs = 0L;
    private long lastClickMs = 0L;
    private int packScroll = 0;
    private int boardScroll = 0;
    private int winX, winY, winW, winH;
    private final List<Hit> hits = new ArrayList<>();

    public SiGameHostScreen() {
        super(Component.literal("Exodus SIGame — Пульт Ведущего"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Override vanilla 1.21.1 fullscreen Gaussian blur so our panel stays razor-sharp!
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        if (!armedDangerAction.isEmpty() && System.currentTimeMillis() > armedDangerUntilMs) {
            armedDangerAction = "";
        }

        winW = Math.min(this.width - 16, 568);
        winH = Math.min(this.height - 14, 348);
        winX = (this.width - winW) / 2;
        winY = (this.height - winH) / 2;

        g.fill(0, 0, this.width, this.height, 0x77000000);
        g.fill(winX, winY, winX + winW, winY + winH, C_BG);
        drawBorder(g, winX, winY, winW, winH, C_ICE);

        // Header bar
        g.fill(winX, winY, winX + winW, winY + 26, C_PANEL);
        String headerTitle = winW >= 510 ? "§b❄ SIGAME STUDIO §7• Пульт ведущего" : "§b❄ SIGAME";
        g.drawString(font, headerTitle, winX + 10, winY + 9, C_TEXT, false);

        String[] tabs = {"Эфир", "Студия / Слоты", "Паки (" + SiGameClientState.availablePacks.size() + ")", "?"};
        int[] tabWidths = {54, 88, 66, 22};
        int totalTabsW = 0;
        for (int tw : tabWidths) totalTabsW += tw + 4;
        int tx = winX + winW - 26 - totalTabsW;
        for (int i = 0; i < tabs.length; i++) {
            int tw = tabWidths[i];
            boolean sel = (i == activeTab);
            final int tabIdx = i;
            drawBtn(g, tx, winY + 4, tw, 18, tabs[i], sel ? C_ICE : C_CARD, sel ? 0xFF061321 : C_TEXT,
                    mouseX, mouseY, () -> activeTab = tabIdx);
            tx += tw + 4;
        }
        drawBtn(g, winX + winW - 24, winY + 4, 18, 18, "×", 0xFF3B151B, 0xFFFF8888,
                mouseX, mouseY, this::onClose);

        int bx = winX + 8;
        int by = winY + 31;
        int bw = winW - 16;
        int bh = winH - 38;

        if (activeTab == 0) renderLiveTab(g, bx, by, bw, bh, mouseX, mouseY);
        else if (activeTab == 1) renderStudioTab(g, bx, by, bw, bh, mouseX, mouseY);
        else if (activeTab == 2) renderPacksTab(g, bx, by, bw, bh, mouseX, mouseY);
        else renderGuideTab(g, bx, by, bw, bh);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderLiveTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        String phase = SiGameClientState.phase;
        int stripH = 62;
        int topH = h - stripH - 5;

        g.fill(x, y, x + w, y + topH, C_PANEL);
        drawBorder(g, x, y, w, topH, C_BORDER);

        // Top info line + double-click guarded Start/Stop
        String rInfo = "§7Раунд §b" + (SiGameClientState.roundIndex + 1) + "/" + Math.max(1, SiGameClientState.roundCount)
                + " §7• Сыграно: §a" + SiGameClientState.questionsPlayedCount
                + " §7• " + trim(SiGameClientState.packTitle, 24);
        g.drawString(font, rInfo, x + 8, y + 7, C_TEXT, false);

        if ("IDLE".equals(phase)) {
            drawBtn(g, x + w - 76, y + 4, 68, 16, "▶ Старт", 0xFF14532D, C_TEXT, mx, my,
                    () -> send("start_game", new JsonObject()));
        } else {
            boolean canPause = "QUESTION_READING".equals(phase) || "QUESTION_OPEN".equals(phase)
                    || "ANSWER_WAIT".equals(phase) || "FINAL_QUESTION".equals(phase);
            if (canPause) {
                boolean isP = SiGameClientState.paused;
                drawBtn(g, x + w - 224, y + 4, 72, 16,
                        isP ? "▶ Пуск" : "⏸ Пауза",
                        isP ? 0xFF15803D : 0xFF1E3A5F,
                        isP ? 0xFFFFFFFF : C_GOLD,
                        mx, my, () -> send("toggle_pause", new JsonObject()));
            }
            boolean armedRestart = "start_game".equals(armedDangerAction);
            boolean armedStop = "reset_game".equals(armedDangerAction);
            drawBtn(g, x + w - 148, y + 4, 70, 16,
                    armedRestart ? "Точно?" : "Рестарт",
                    armedRestart ? 0xFFB45309 : 0xFF1B3A2A,
                    armedRestart ? 0xFFFFFFFF : C_TEXT,
                    mx, my, () -> triggerDanger("start_game"));
            drawBtn(g, x + w - 74, y + 4, 66, 16,
                    armedStop ? "Точно?" : "Стоп",
                    armedStop ? 0xFFB91C1C : 0xFF3F1D24,
                    armedStop ? 0xFFFFFFFF : 0xFFFFAAAA,
                    mx, my, () -> triggerDanger("reset_game"));
        }

        // Visual 5-step phase pipeline bar so the host ALWAYS knows where they are
        int cy = y + 23;
        if (!"IDLE".equals(phase) && !"PODIUM".equals(phase)) {
            renderPhaseStepper(g, x + 8, cy, w - 16, phase);
            cy += 20;
        } else {
            cy += 2;
        }

        if ("IDLE".equals(phase)) {
            g.drawString(font, "§fЭфир ещё не запущен. §7Построй арену или начни игру с выбранным паком:",
                    x + 12, cy + 14, C_MUTED, false);
            drawBtn(g, x + 12, cy + 36, 190, 28, "⚡ Построить ТВ-арену", 0xFF0E4F78, C_TEXT, mx, my,
                    () -> { send("quick_studio", new JsonObject()); onClose(); });
            drawBtn(g, x + 210, cy + 36, 146, 28, "▶ Начать эфир", 0xFF15803D, C_TEXT, mx, my,
                    () -> send("start_game", new JsonObject()));
            drawBtn(g, x + 364, cy + 36, 128, 28, "? Шпаргалка", C_CARD, C_GOLD, mx, my,
                    () -> activeTab = 3);
        } else if ("BOARD".equals(phase)) {
            int picker = SiGameClientState.pickerSlot;
            String pickerName = (picker >= 0 && picker < 6 && SiGameClientState.slots[picker].occupied())
                    ? SiGameClientState.slots[picker].name() : "—";
            g.fill(x + 8, cy, x + w - 8, cy + 17, 0xFF0A2238);
            drawBorder(g, x + 8, cy, w - 16, 17, C_ICE);
            g.drawString(font, "§a★ Выбирает: §f" + pickerName + " §7(он видит табло в " + SiGameClient.playerKey() + " — либо кликни клетку сам)",
                    x + 14, cy + 5, C_TEXT, false);
            cy += 21;

            List<SiGameClientState.BoardTheme> board = SiGameClientState.board;
            int maxVisRows = 6;
            int totalRows = board.size();
            int maxBoardScroll = Math.max(0, totalRows - maxVisRows);
            boardScroll = Math.max(0, Math.min(boardScroll, maxBoardScroll));
            int visRows = Math.max(1, Math.min(maxVisRows, totalRows));
            int availH = (y + topH - 25) - cy;
            int rowH = Math.min(27, Math.max(17, (availH - (visRows - 1) * 3) / visRows));
            int rightPad = maxBoardScroll > 0 ? 22 : 0;

            for (int v = 0; v < visRows && (boardScroll + v) < totalRows; v++) {
                int r = boardScroll + v;
                var th = board.get(r);
                int ry = cy + v * (rowH + 3);
                g.fill(x + 8, ry, x + 156, ry + rowH, C_CARD);
                g.drawString(font, trim(th.name(), 23), x + 12, ry + (rowH - 8) / 2, C_TEXT, false);
                int cols = th.questions().size();
                int cw = cols > 0 ? Math.min(72, (w - 172 - rightPad - (cols - 1) * 3) / cols) : 50;
                for (int c = 0; c < cols; c++) {
                    var q = th.questions().get(c);
                    int qx = x + 162 + c * (cw + 3);
                    String hint = getHint(r, c);
                    String suffix = hint.equals("CAT_IN_BAG") ? " 🐱" : hint.equals("AUCTION") ? " 🔨" : hint.equals("NO_RISK") ? " 🛡" : "";
                    String lbl = q.used() ? "—" : q.price() + suffix;
                    final int ft = r, fq = c;
                    drawBtn(g, qx, ry, cw, rowH, lbl,
                            q.used() ? 0xFF0A1421 : 0xFF1D4E7A,
                            q.used() ? 0xFF475569 : C_GOLD,
                            mx, my, () -> {
                                if (!q.used()) {
                                    JsonObject j = new JsonObject();
                                    j.addProperty("theme", ft);
                                    j.addProperty("q", fq);
                                    send("select_cell", j);
                                }
                            });
                }
            }
            if (maxBoardScroll > 0) {
                drawBtn(g, x + w - 24, cy, 16, 18, "▲", C_CARD, C_ICE, mx, my, () -> boardScroll = Math.max(0, boardScroll - 1));
                drawBtn(g, x + w - 24, cy + 22, 16, 18, "▼", C_CARD, C_ICE, mx, my, () -> boardScroll = Math.min(maxBoardScroll, boardScroll + 1));
            }
            int rbY = y + topH - 22;
            int rbx = x + 8;
            for (int i = 0; i < SiGameClientState.roundNames.size(); i++) {
                final int rIdx = i;
                boolean cur = (i == SiGameClientState.roundIndex);
                drawBtn(g, rbx, rbY, 118, 17, trim(SiGameClientState.roundNames.get(i), 17),
                        cur ? C_ICE : C_CARD, cur ? 0xFF061321 : C_TEXT, mx, my, () -> {
                            JsonObject j = new JsonObject();
                            j.addProperty("round", rIdx);
                            send("switch_round", j);
                        });
                rbx += 122;
            }
            drawBtn(g, x + w - 98, rbY, 90, 17, "🏆 Подиум", 0xFF713F12, C_GOLD, mx, my,
                    () -> send("open_podium", new JsonObject()));
        } else if ("CAT_ASSIGN".equals(phase) || "AUCTION_BID".equals(phase)) {
            boolean isCat = "CAT_ASSIGN".equals(phase);
            if (isCat) {
                g.drawString(font, "§6🐱 КОТ В МЕШКЕ! §7Игрок передаёт в " + SiGameClient.playerKey() + " — либо перехвати вручную:", x + 10, cy + 2, C_TEXT, false);
            } else {
                int leader = SiGameClientState.auctionLeaderSlot;
                String leaderName = (leader >= 0 && leader < 6) ? SiGameClientState.slots[leader].name() : "—";
                int turn = SiGameClientState.auctionTurnSlot;
                String turnName = (turn >= 0 && turn < 6) ? SiGameClientState.slots[turn].name() : "—";
                g.drawString(font, "§b🔨 АУКЦИОН! §fСтавка: §e" + SiGameClientState.auctionCurrentBid
                        + " §7(" + leaderName + ") | Ход: §a" + turnName, x + 10, cy + 2, C_TEXT, false);
            }
            int sx = x + 10;
            for (int i = 0; i < 6; i++) {
                var s = SiGameClientState.slots[i];
                if (!s.occupied()) continue;
                final int fi = i;
                boolean sel = (selectedSlotForSpecial == i);
                String tag = (!isCat && s.auctionPassed()) ? " (пас)" : "";
                drawBtn(g, sx, cy + 20, 84, 22, trim(s.name() + tag, 12),
                        sel ? C_GOLD : C_CARD, sel ? 0xFF111111 : C_TEXT, mx, my, () -> selectedSlotForSpecial = fi);
                sx += 88;
            }
            g.drawString(font, "Перехват ставки: §e" + specialStake, x + 10, cy + 52, C_TEXT, false);
            drawBtn(g, x + 150, cy + 48, 44, 19, "-100", C_CARD, C_TEXT, mx, my, () -> specialStake = Math.max(100, specialStake - 100));
            drawBtn(g, x + 198, cy + 48, 44, 19, "+100", C_CARD, C_TEXT, mx, my, () -> specialStake += 100);
            drawBtn(g, x + 246, cy + 48, 48, 19, "+500", C_CARD, C_TEXT, mx, my, () -> specialStake += 500);

            drawBtn(g, x + 10, cy + 78, 220, 28, "▶ Передать вопрос (вручную)", 0xFF15803D, C_TEXT, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("slot", selectedSlotForSpecial);
                j.addProperty(isCat ? "price" : "bid", specialStake);
                send(isCat ? "cat_confirm" : "auction_confirm", j);
            });
            drawBtn(g, x + 238, cy + 78, 128, 28, "↩ Вернуть клетку", C_CARD, C_ICE, mx, my,
                    () -> send("undo_cell", new JsonObject()));
            drawBtn(g, x + 374, cy + 78, 110, 28, "Пропустить", C_CARD, C_MUTED, mx, my,
                    () -> send("back_to_board", new JsonObject()));
        } else if ("FINAL_THEMES".equals(phase)) {
            int t = SiGameClientState.finalElimTurnSlot;
            String who = (t >= 0 && t < 6) ? SiGameClientState.slots[t].name() : "—";
            g.drawString(font, "§6★ ФИНАЛ: §fВычёркивает §b" + who + " §7(или кликни сам):", x + 10, cy, C_GOLD, false);
            int ty = cy + 16;
            for (int i = 0; i < SiGameClientState.board.size(); i++) {
                var th = SiGameClientState.board.get(i);
                final int fi = i;
                drawBtn(g, x + 10, ty, w - 20, 21,
                        (th.eliminated() ? "§m" : "") + th.name(),
                        th.eliminated() ? 0xFF1F1215 : 0xFF153863,
                        th.eliminated() ? 0xFF64748B : C_TEXT, mx, my, () -> {
                            JsonObject j = new JsonObject();
                            j.addProperty("theme", fi);
                            send("final_eliminate", j);
                        });
                ty += 24;
                if (ty > y + topH - 36) break;
            }
            drawBtn(g, x + 10, y + topH - 27, 210, 22, "▶ Перейти к тайным ставкам", 0xFF15803D, C_TEXT, mx, my,
                    () -> send("final_wagers_open", new JsonObject()));
        } else if ("FINAL_WAGERS".equals(phase)) {
            g.drawString(font, "§6★ ФИНАЛ: Тайные ставки (суммы видны только ведущему):", x + 10, cy, C_GOLD, false);
            int ry = cy + 16;
            for (int i = 0; i < 6; i++) {
                var s = SiGameClientState.slots[i];
                if (!s.occupied()) continue;
                final int fi = i;
                var sec = SiGameClientState.getFinalSecret(i);
                int realWager = sec != null ? sec.wager() : 0;
                String ready = (sec != null && sec.wagerReady()) ? "§a✓" : "§7…";
                g.drawString(font, ready + " " + trim(s.name(), 12) + " §7(" + s.score() + ") → §e" + realWager,
                        x + 12, ry + 5, C_TEXT, false);
                drawBtn(g, x + 280, ry, 42, 17, "-100", C_CARD, C_TEXT, mx, my, () -> setWager(fi, realWager - 100));
                drawBtn(g, x + 326, ry, 42, 17, "+100", C_CARD, C_TEXT, mx, my, () -> setWager(fi, realWager + 100));
                drawBtn(g, x + 372, ry, 62, 17, "ВА-БАНК", 0xFF713F12, C_GOLD, mx, my, () -> setWager(fi, Math.max(0, s.score())));
                ry += 20;
            }
            drawBtn(g, x + 10, y + topH - 27, 230, 22, "▶ Показать финальный вопрос", 0xFF15803D, C_TEXT, mx, my,
                    () -> send("final_start_question", new JsonObject()));
        } else if ("FINAL_QUESTION".equals(phase)) {
            List<FormattedCharSequence> pLines = font.split(Component.literal(SiGameClientState.secretPrompt), w - 20);
            int ly = cy;
            for (int i = 0; i < Math.min(2, pLines.size()); i++) {
                g.drawString(font, pLines.get(i), x + 10, ly, C_TEXT, false);
                ly += 10;
            }
            g.drawString(font, "§aОТВЕТ: §f" + trim(SiGameClientState.secretAnswer, 54)
                    + " §7(" + SiGameClientState.getSmoothTimerSeconds() + "с)", x + 10, ly + 3, C_GREEN, false);
            ly += 16;
            for (int i = 0; i < 6; i++) {
                var s = SiGameClientState.slots[i];
                if (!s.occupied()) continue;
                var sec = SiGameClientState.getFinalSecret(i);
                String ans = (sec != null && sec.answerSubmitted()) ? ("§a✓ «" + trim(sec.finalAnswer(), 26) + "»") : "§7пишет ответ...";
                g.drawString(font, trim(s.name(), 12) + " §7(ставка " + (sec != null ? sec.wager() : 0) + "): " + ans,
                        x + 12, ly, C_TEXT, false);
                ly += 13;
            }
            drawBtn(g, x + 10, y + topH - 28, 220, 23, "▶ Перейти к проверке ответов", 0xFF0E4F78, C_ICE, mx, my,
                    () -> send("final_start_review", new JsonObject()));
            drawBtn(g, x + w - 122, y + topH - 28, 112, 23, "🏆 На подиум", 0xFF713F12, C_GOLD, mx, my,
                    () -> send("open_podium", new JsonObject()));
        } else if ("FINAL_REVIEW".equals(phase)) {
            g.fill(x + 8, cy, x + w - 8, cy + 20, 0xFF0A2418);
            drawBorder(g, x + 8, cy, w - 8, 20, C_GREEN);
            g.drawString(font, "§aПРАВИЛЬНЫЙ ОТВЕТ: §f" + trim(SiGameClientState.secretAnswer, 56), x + 14, cy + 6, C_GREEN, false);
            int ry = cy + 24;
            for (int i = 0; i < 6; i++) {
                var s = SiGameClientState.slots[i];
                if (!s.occupied()) continue;
                var sec = SiGameClientState.getFinalSecret(i);
                int wgr = sec != null ? sec.wager() : 0;
                String ans = (sec != null && !sec.finalAnswer().isBlank()) ? trim(sec.finalAnswer(), 18) : "—";
                boolean rev = sec != null && sec.finalRevealed();
                int jdg = sec != null ? sec.finalJudged() : 0;
                final int fi = i;

                g.drawString(font, (rev ? "§a" : "§7") + trim(s.name(), 10) + " §7[" + wgr + "]: §f" + ans,
                        x + 10, ry + 5, C_TEXT, false);
                if (!rev) {
                    drawBtn(g, x + 286, ry, 70, 17, "👁 Показать", 0xFF0E4F78, C_ICE, mx, my, () -> {
                        JsonObject j = new JsonObject();
                        j.addProperty("slot", fi);
                        send("final_reveal_slot", j);
                    });
                }
                if (jdg == 0) {
                    drawBtn(g, x + 360, ry, 58, 17, "✓ Верно", 0xFF15803D, C_TEXT, mx, my, () -> {
                        JsonObject j = new JsonObject();
                        j.addProperty("slot", fi);
                        j.addProperty("correct", true);
                        send("final_judge", j);
                    });
                    drawBtn(g, x + 422, ry, 58, 17, "✗ Минус", 0xFF991B1B, C_TEXT, mx, my, () -> {
                        JsonObject j = new JsonObject();
                        j.addProperty("slot", fi);
                        j.addProperty("correct", false);
                        send("final_judge", j);
                    });
                } else {
                    g.drawString(font, jdg > 0 ? "§a✓ ЗАЧТЕНО" : "§c✗ НЕВЕРНО", x + 366, ry + 5, C_TEXT, false);
                }
                ry += 20;
            }
            drawBtn(g, x + w - 122, y + topH - 28, 112, 23, "🏆 На подиум", 0xFF713F12, C_GOLD, mx, my,
                    () -> send("open_podium", new JsonObject()));
        } else if ("PODIUM".equals(phase)) {
            g.drawString(font, "§6🏆 ПОДИУМ! Итоги шоу выведены на 3D-экран.", x + 12, cy + 8, C_GOLD, false);
            g.drawString(font, "§7Сыграно вопросов: §e" + SiGameClientState.questionsPlayedCount
                    + " §7(правила выдачи и кулдаун в §frewards.json§7)", x + 12, cy + 23, C_MUTED, false);
            String rewardLbl = SiGameClientState.rewardsGiven ? "🎆 Ещё салют" : "🎁 Выдать призы CS2 + салют";
            drawBtn(g, x + 12, cy + 42, 224, 28, rewardLbl, 0xFF15803D, C_TEXT, mx, my,
                    () -> send("give_rewards", new JsonObject()));
            drawBtn(g, x + 244, cy + 42, 150, 28, "▶ Новая игра", C_CARD, C_TEXT, mx, my,
                    () -> send("start_game", new JsonObject()));
        } else {
            renderQuestionActionView(g, x, cy, w, (y + topH) - cy, phase, mx, my);
        }

        // Adaptive bottom player strip: 4 wide cards by default, expands to 5-6 if occupied!
        renderBottomSlotsStrip(g, x, y + topH + 5, w, stripH, mx, my);
    }

    private void renderPhaseStepper(GuiGraphics g, int x, int y, int w, String phase) {
        boolean isFinal = "FINAL_THEMES".equals(phase) || "FINAL_WAGERS".equals(phase)
                || "FINAL_QUESTION".equals(phase) || "FINAL_REVIEW".equals(phase);
        String[] labels = isFinal
                ? new String[]{"1. Темы", "2. Ставки", "3. Вопрос", "4. Проверка", "5. Подиум"}
                : new String[]{"1. Табло", "2. Чтение", "3. Кнопки", "4. Оценка", "5. Итог"};
        int activeIdx = switch (phase) {
            case "BOARD", "FINAL_THEMES" -> 0;
            case "CAT_ASSIGN", "AUCTION_BID", "QUESTION_READING", "FINAL_WAGERS" -> 1;
            case "QUESTION_OPEN", "FINAL_QUESTION" -> 2;
            case "ANSWER_WAIT", "FINAL_REVIEW" -> 3;
            case "ANSWER_REVEAL", "PODIUM" -> 4;
            default -> 0;
        };

        int gap = 4;
        int sw = (w - gap * (labels.length - 1)) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            int sx = x + i * (sw + gap);
            boolean cur = (i == activeIdx);
            boolean done = (i < activeIdx);
            int bg = cur ? 0xFF0E4F78 : (done ? 0xFF0D2B22 : 0xFF0A1421);
            int br = cur ? C_ICE : (done ? 0xFF1F6E4A : 0xFF1E2D42);
            int fg = cur ? 0xFFFFFFFF : (done ? 0xFF6EE7B7 : 0xFF64748B);
            g.fill(sx, y, sx + sw, y + 16, bg);
            drawBorder(g, sx, y, sw, 16, br);
            String txt = (done ? "✓ " : "") + labels[i];
            int tw = font.width(txt);
            g.drawString(font, txt, sx + (sw - tw) / 2, y + 4, fg, false);
        }
    }

    private void renderQuestionActionView(GuiGraphics g, int x, int cy, int w, int availH, String phase, int mx, int my) {
        int price = SiGameClientState.effectivePrice;
        int smoothSec = SiGameClientState.getSmoothTimerSeconds();
        String theme = SiGameClientState.secretTheme.isBlank() ? SiGameClientState.roundName : SiGameClientState.secretTheme;

        // 1. Context line: Theme + Price + NO_RISK badge + Undo button + live timer on right
        String nrTag = "NO_RISK".equals(SiGameClientState.secretType) ? "  §a🛡 БЕЗ РИСКА" : "";
        String pTag = SiGameClientState.paused ? "  §e⏸ ПАУЗА" : "";
        g.drawString(font, "§b" + trim(theme, 26) + "  §7•  §e" + price + " оч." + nrTag + pTag, x + 10, cy + 2, C_TEXT, false);
        boolean canUndo = "QUESTION_READING".equals(phase) || "QUESTION_OPEN".equals(phase) || "ANSWER_WAIT".equals(phase);
        if (canUndo) {
            drawBtn(g, x + w - 74, cy - 1, 66, 13, "↩ Вернуть", C_CARD, C_MUTED, mx, my,
                    () -> send("undo_cell", new JsonObject()));
        }
        if ("QUESTION_OPEN".equals(phase) || "ANSWER_WAIT".equals(phase)) {
            int barW = 104;
            int bx = x + w - barW - 44 - (canUndo ? 70 : 0);
            float frac = SiGameClientState.getSmoothTimerFraction();
            g.fill(bx, cy + 4, bx + barW, cy + 9, 0xFF06111F);
            int bc = SiGameClientState.paused ? C_GOLD : (frac > 0.5f ? C_ICE : (frac > 0.25f ? C_GOLD : C_RED));
            g.fill(bx, cy + 4, bx + Math.round(barW * frac), cy + 9, bc);
            g.drawString(font, "§e" + smoothSec + "с", bx + barW + 5, cy + 2, C_GOLD, false);
        }
        cy += 14;

        // 2. Question prompt + Secret answer card (compact, readable, zero void!)
        List<FormattedCharSequence> pLines = font.split(Component.literal(SiGameClientState.secretPrompt), w - 28);
        int showP = Math.min(2, pLines.size());
        int cardH = 38 + showP * 10;
        if (!SiGameClientState.secretComment.isBlank()) cardH += 11;
        if (!SiGameClientState.secretOptions.isEmpty()) cardH += 13;

        g.fill(x + 8, cy, x + w - 8, cy + cardH, 0xFF0A1728);
        drawBorder(g, x + 8, cy, w - 16, cardH, C_BORDER);
        int ly = cy + 6;
        for (int i = 0; i < showP; i++) {
            g.drawString(font, pLines.get(i), x + 14, ly, C_TEXT, false);
            ly += 10;
        }
        ly += 3;

        String optPref = SiGameClientState.secretCorrectOption >= 0
                ? ("[" + SiGameClientState.optionLetter(SiGameClientState.secretCorrectOption) + "] ") : "";
        g.fill(x + 12, ly, x + w - 12, ly + 18, 0xFF0A2B1C);
        drawBorder(g, x + 12, ly, w - 24, 18, C_GREEN);
        g.drawString(font, "§aОТВЕТ: §f" + optPref + trim(SiGameClientState.secretAnswer, 56), x + 18, ly + 5, C_GREEN, false);
        ly += 21;

        if (!SiGameClientState.secretOptions.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < SiGameClientState.secretOptions.size() && i < 4; i++) {
                if (i > 0) sb.append("  ");
                String col = (i == SiGameClientState.secretCorrectOption) ? "§a"
                        : (i == SiGameClientState.selectedOption ? "§e" : "§7");
                sb.append(col).append("[").append(SiGameClientState.optionLetter(i)).append("] ")
                        .append(trim(SiGameClientState.secretOptions.get(i), 14));
            }
            g.drawString(font, sb.toString(), x + 14, ly, C_TEXT, false);
            ly += 13;
        }
        if (!SiGameClientState.secretComment.isBlank()) {
            g.drawString(font, "§7Факт: §f" + trim(SiGameClientState.secretComment, 64), x + 14, ly, C_MUTED, false);
        }
        cy += cardH + 6;

        // 3. Optional audio strip ONLY when this question/reveal has audio
        boolean hasAudio = !SiGameClientState.secretAudioKey.isBlank()
                || !SiGameClientState.secretAnswerAudioKey.isBlank()
                || SiGameAudioPlayer.isActive();
        if (hasAudio) {
            g.fill(x + 8, cy, x + w - 8, cy + 20, 0xFF102540);
            drawBorder(g, x + 8, cy, w - 16, 20, C_ICE);
            String playLbl = SiGameAudioPlayer.isPlaying() ? "⏸ Пауза" : "▶ Играть";
            drawBtn(g, x + 12, cy + 2, 60, 16, playLbl, 0xFF1E3A5F, C_TEXT, mx, my,
                    () -> send("toggle_audio", new JsonObject()));
            drawBtn(g, x + 76, cy + 2, 34, 16, "↺", C_CARD, C_ICE, mx, my,
                    () -> send("replay_audio", new JsonObject()));
            drawBtn(g, x + 114, cy + 2, 34, 16, "■", 0xFF3F1D24, 0xFFFF9999, mx, my,
                    () -> send("stop_audio", new JsonObject()));
            int pBarX = x + 156, pBarW = w - 270;
            g.fill(pBarX, cy + 8, pBarX + pBarW, cy + 12, 0xFF06111F);
            g.fill(pBarX, cy + 8, pBarX + Math.round(pBarW * SiGameAudioPlayer.getPlaybackFraction()), cy + 12, C_GOLD);
            g.drawString(font, formatTime(SiGameAudioPlayer.getPositionSec()) + "/" + formatTime(SiGameAudioPlayer.getDurationSec()),
                    pBarX + pBarW + 6, cy + 6, C_MUTED, false);
            drawBtn(g, x + w - 50, cy + 2, 18, 16, "−", C_CARD, C_TEXT, mx, my, () -> SiGameAudioPlayer.adjustVolume(-0.1f));
            drawBtn(g, x + w - 30, cy + 2, 18, 16, "+", C_CARD, C_TEXT, mx, my, () -> SiGameAudioPlayer.adjustVolume(0.1f));
            cy += 25;
        }

        // 4. Warn if 0 players occupied
        int occCount = 0;
        for (var sv : SiGameClientState.slots) if (sv.occupied()) occCount++;
        if (occCount == 0) {
            g.fill(x + 8, cy, x + w - 118, cy + 20, 0xFF3F1D24);
            drawBorder(g, x + 8, cy, w - 126, 20, C_RED);
            g.drawString(font, "§cНет игроков! Сядь на стул (ПКМ) или добавь слоты →", x + 14, cy + 6, C_TEXT, false);
            drawBtn(g, x + w - 114, cy, 106, 20, "Студия / Слоты", C_CARD, C_GOLD, mx, my, () -> activeTab = 1);
            cy += 25;
        }

        // 5. GIANT, crystal-clear Hero Action Zone right beneath the card!
        if ("QUESTION_READING".equals(phase)) {
            g.drawString(font, "§7Шаг сейчас: прочитай вопрос вслух и открой кнопки игрокам:", x + 10, cy + 2, C_MUTED, false);
            int by = cy + 15;
            drawBtn(g, x + 10, by, w - 152, 28, "▶  ОТКРЫТЬ КНОПКИ ИГРОКАМ  " + SiGameClient.unlockKey(), 0xFF15803D, 0xFFFFFFFF, mx, my,
                    () -> send("toggle_buzzers", new JsonObject()));
            drawBtn(g, x + w - 134, by, 124, 28, "Показать ответ " + SiGameClient.nextKey(), C_CARD, C_GOLD, mx, my,
                    () -> send("reveal_or_next", new JsonObject()));
        } else if ("QUESTION_OPEN".equals(phase)) {
            g.fill(x + 8, cy, x + w - 8, cy + 19, 0xFF0A2B4A);
            drawBorder(g, x + 8, cy, w - 16, 19, C_ICE);
            g.drawString(font, "§b⏳ КНОПКИ ОТКРЫТЫ (" + smoothSec + "с) — ждём нажатия " + SiGameClient.buzzKey() + " / кнопки трибуны!",
                    x + 14, cy + 6, C_ICE, false);
            int by = cy + 24;
            int hasSnd = !SiGameClientState.secretSoundId.isBlank() ? 76 : 0;
            int leftW = (w - 28 - hasSnd) / 2;
            drawBtn(g, x + 10, by, leftW, 26, "⏸ Закрыть кнопки " + SiGameClient.unlockKey(), 0xFF0E4F78, C_TEXT, mx, my,
                    () -> send("toggle_buzzers", new JsonObject()));
            drawBtn(g, x + 16 + leftW, by, leftW, 26, "▸ Показать ответ " + SiGameClient.nextKey(), C_CARD, C_GOLD, mx, my,
                    () -> send("reveal_or_next", new JsonObject()));
            if (hasSnd > 0) {
                drawBtn(g, x + w - 80, by, 70, 26, "♪ Звук", 0xFF4C1D95, C_TEXT, mx, my,
                        () -> send("replay_sound", new JsonObject()));
            }
        } else if ("ANSWER_WAIT".equals(phase)) {
            String who = (SiGameClientState.activeBuzzerSlot >= 0 && SiGameClientState.activeBuzzerSlot < 6)
                    ? SiGameClientState.slots[SiGameClientState.activeBuzzerSlot].name() : "Игрок";
            String pickInfo = "";
            if (SiGameClientState.selectedOption >= 0) {
                pickInfo = "  •  Выбрал [" + SiGameClientState.optionLetter(SiGameClientState.selectedOption) + "]";
                if (SiGameClientState.secretCorrectOption >= 0) {
                    pickInfo += (SiGameClientState.selectedOption == SiGameClientState.secretCorrectOption
                            ? "  §a✓ СОВПАЛО!" : "  §c✗ МИМО!");
                }
            }
            g.fill(x + 8, cy, x + w - 8, cy + 20, 0xFF4A2E07);
            drawBorder(g, x + 8, cy, w - 16, 20, C_GOLD);
            g.drawString(font, "§6⚡ ОТВЕЧАЕТ: §f" + who + pickInfo + "  §7(" + smoothSec + "с)", x + 14, cy + 6, C_GOLD, false);

            int by = cy + 25;
            int resetW = 84;
            int halfW = (w - 28 - resetW) / 2;
            drawBtn(g, x + 10, by, halfW, 30, "✓  ВЕРНО  +" + price + "  " + SiGameClient.correctKey(), 0xFF15803D, 0xFFFFFFFF, mx, my,
                    () -> send("judge_correct", new JsonObject()));
            drawBtn(g, x + 14 + halfW, by, halfW, 30, "✗  НЕВЕРНО  -" + price + "  " + SiGameClient.wrongKey(), 0xFF991B1B, 0xFFFFFFFF, mx, my,
                    () -> send("judge_wrong", new JsonObject()));
            drawBtn(g, x + w - resetW - 8, by, resetW, 30, "Ответ " + SiGameClient.nextKey(), C_CARD, C_MUTED, mx, my,
                    () -> send("reveal_or_next", new JsonObject()));
        } else { // ANSWER_REVEAL
            String verdict = SiGameClientState.lastVerdict;
            int vBg = 0xFF0A2238;
            int vBr = C_ICE;
            String vTxt = "Ответ показан на 3D-экране";
            if ("correct".equals(verdict)) {
                vBg = 0xFF0B3320;
                vBr = C_GREEN;
                vTxt = "§a✓ ВЕРНО!  §f" + SiGameClientState.lastJudgedName + "  §a+" + SiGameClientState.lastDelta;
            } else if ("wrong".equals(verdict)) {
                vBg = 0xFF3A1419;
                vBr = C_RED;
                vTxt = "§c✗ НЕВЕРНО!  §f" + SiGameClientState.lastJudgedName + "  §c" + SiGameClientState.lastDelta;
            } else if ("timeout".equals(verdict)) {
                vBg = 0xFF3A2B0A;
                vBr = C_GOLD;
                vTxt = "§eВРЕМЯ ВЫШЛО!";
            }
            int pSlot = SiGameClientState.pickerSlot;
            String nextPicker = (pSlot >= 0 && pSlot < 6 && SiGameClientState.slots[pSlot].occupied())
                    ? SiGameClientState.slots[pSlot].name() : "—";

            g.fill(x + 8, cy, x + w - 8, cy + 22, vBg);
            drawBorder(g, x + 8, cy, w - 16, 22, vBr);
            g.drawString(font, vTxt, x + 14, cy + 7, C_TEXT, false);
            String npStr = "§7Дальше выбирает: §b" + nextPicker;
            g.drawString(font, npStr, x + w - font.width(npStr) - 14, cy + 7, C_MUTED, false);

            int by = cy + 28;
            drawBtn(g, x + 10, by, w - 20, 30, "▸  ВЕРНУТЬСЯ К ТАБЛО  " + SiGameClient.nextKey(), 0xFF0E4F78, 0xFFFFFFFF, mx, my,
                    () -> send("reveal_or_next", new JsonObject()));
        }
    }

    private void renderBottomSlotsStrip(GuiGraphics g, int x, int sy, int w, int sh, int mx, int my) {
        g.fill(x, sy, x + w, sy + sh, C_PANEL);
        drawBorder(g, x, sy, w, sh, C_BORDER);

        int maxOcc = -1;
        for (int i = 0; i < 6; i++) {
            if (SiGameClientState.slots[i].occupied()) maxOcc = i;
        }
        int count = Math.max(4, maxOcc + 1);
        int gap = 5;
        int slotW = (w - 14 - gap * (count - 1)) / count;
        boolean isOpen = "QUESTION_OPEN".equals(SiGameClientState.phase);

        for (int i = 0; i < count; i++) {
            var s = SiGameClientState.slots[i];
            int sx = x + 7 + i * (slotW + gap);
            final int fi = i;
            boolean isBuzz = (i == SiGameClientState.activeBuzzerSlot);
            boolean isPick = (i == SiGameClientState.pickerSlot && "BOARD".equals(SiGameClientState.phase));

            g.fill(sx, sy + 4, sx + slotW, sy + sh - 4, isBuzz ? 0xFF3E2607 : C_CARD);
            drawBorder(g, sx, sy + 4, slotW, sh - 8,
                    isBuzz ? C_GOLD : (s.locked() ? C_RED : (isPick ? C_ICE : C_BORDER)));

            String prefix = isBuzz ? "§6⚡" : (isPick ? "§b★" : (s.locked() ? "§c✗" : "§7#" + (i + 1) + " "));
            g.drawString(font, s.occupied() ? (prefix + trim(s.name(), 11)) : "§7Слот " + (i + 1),
                    sx + 5, sy + 8, C_TEXT, false);
            g.drawString(font, s.occupied() ? ("§e" + s.score()) : "—", sx + 5, sy + 19, C_GOLD, false);
            if (s.occupied()) {
                drawBtn(g, sx + 4, sy + 30, (slotW - 12) / 3, 12, "-100", 0xFF3F1D24, 0xFFFF9999, mx, my, () -> adjScore(fi, -100));
                drawBtn(g, sx + 6 + (slotW - 12) / 3, sy + 30, (slotW - 12) / 3, 12, "+100", 0xFF143A28, 0xFF86EFAC, mx, my, () -> adjScore(fi, 100));
                drawBtn(g, sx + 8 + ((slotW - 12) * 2) / 3, sy + 30, (slotW - 12) / 3, 12, "★",
                        isPick ? 0xFF0E4F78 : C_PANEL, isPick ? C_GOLD : C_ICE, mx, my, () -> {
                            JsonObject j = new JsonObject();
                            j.addProperty("slot", fi);
                            send("set_picker", j);
                        });
                drawBtn(g, sx + 4, sy + 44, slotW - 8, 12, "⚡ Тест-клик",
                        isOpen ? 0xFF0E4F78 : 0xFF102033,
                        isOpen ? C_GOLD : C_MUTED, mx, my, () -> {
                            JsonObject j = new JsonObject();
                            j.addProperty("slot", fi);
                            send("bot_buzz", j);
                        });
            }
        }
    }

    private void triggerDanger(String action) {
        long now = System.currentTimeMillis();
        if (action.equals(armedDangerAction) && now <= armedDangerUntilMs) {
            armedDangerAction = "";
            send(action, new JsonObject());
        } else {
            armedDangerAction = action;
            armedDangerUntilMs = now + 3500L;
        }
    }

    private void renderStudioTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        g.drawString(font, "§bНастройка студии, HUD, 3D-табличек и аудио", x + 10, y + 7, C_TEXT, false);
        drawBtn(g, x + 10, y + 21, 144, 20, "⚡ ТВ-арена (сланец)", 0xFF0E4F78, C_TEXT, mx, my,
                () -> { send("quick_studio", new JsonObject()); onClose(); });
        drawBtn(g, x + 159, y + 21, 74, 20, "Экран: Pos1", C_CARD, C_ICE, mx, my,
                () -> send("bind_screen_pos1", new JsonObject()));
        drawBtn(g, x + 238, y + 21, 74, 20, "Экран: Pos2", C_CARD, C_ICE, mx, my,
                () -> send("bind_screen_pos2", new JsonObject()));
        String vgLbl = SiGameClientState.voiceGroup ? "Войс: ВКЛ" : "Войс: ВЫКЛ";
        drawBtn(g, x + 317, y + 21, 74, 20, vgLbl,
                SiGameClientState.voiceGroup ? 0xFF15803D : C_CARD, C_TEXT, mx, my,
                () -> send("toggle_voice_group", new JsonObject()));
        drawBtn(g, x + 396, y + 21, w - 406, 20, "HUD: " + SiGameClientState.hostHudCornerLabel(),
                C_CARD, C_GOLD, mx, my, SiGameClientState::cycleHostHudCorner);

        String plLbl = SiGameClientState.showPodiumPlaques ? "3D таблички: ВКЛ" : "3D таблички: ВЫКЛ";
        drawBtn(g, x + 10, y + 45, 130, 17, plLbl,
                SiGameClientState.showPodiumPlaques ? 0xFF14532D : C_CARD, C_TEXT, mx, my, () -> {
                    SiGameClientState.showPodiumPlaques = !SiGameClientState.showPodiumPlaques;
                    SiGameAudioPlayer.saveClientPrefs();
                });
        int volPct = Math.round(SiGameAudioPlayer.getVolume() * 100.0f);
        g.drawString(font, "§7Громкость аудио: §e" + volPct + "%", x + 150, y + 49, C_MUTED, false);
        drawBtn(g, x + 266, y + 45, 22, 17, "−", C_CARD, C_TEXT, mx, my, () -> SiGameAudioPlayer.adjustVolume(-0.1f));
        drawBtn(g, x + 292, y + 45, 22, 17, "+", C_CARD, C_TEXT, mx, my, () -> SiGameAudioPlayer.adjustVolume(0.1f));

        var a = SiGameClientState.arena;
        int btnCnt = 0, lmpCnt = 0, seatCnt = 0;
        for (int i = 0; i < 6; i++) {
            if (a.buttons() != null && a.buttons()[i] != null && !a.buttons()[i].isBlank()) btnCnt++;
            if (a.lamps() != null && a.lamps()[i] != null && !a.lamps()[i].isBlank()) lmpCnt++;
            if (a.seats() != null && a.seats()[i] != null && !a.seats()[i].isBlank()) seatCnt++;
        }
        String scrStat = a.configured()
                ? ("§a" + (Math.abs(a.x2() - a.x1()) + Math.abs(a.z2() - a.z1()) + 1) + "×" + (Math.abs(a.y2() - a.y1()) + 1))
                : "§cнет";
        String wcStat = WebcamBridge.isWebcamModDetected() ? "§aOK" : "§eнет";
        g.drawString(font, "§7Экр:" + scrStat + " К:" + btnCnt + " Л:" + lmpCnt + " С:" + seatCnt + " Cam:" + wcStat,
                x + 324, y + 49, C_MUTED, false);

        int ry = y + 72;
        for (int i = 0; i < 6; i++) {
            var s = SiGameClientState.slots[i];
            boolean hasBtn = a.buttons() != null && a.buttons()[i] != null && !a.buttons()[i].isBlank();
            boolean hasLmp = a.lamps() != null && a.lamps()[i] != null && !a.lamps()[i].isBlank();
            boolean hasSeat = a.seats() != null && a.seats()[i] != null && !a.seats()[i].isBlank();
            final int fi = i;
            g.fill(x + 10, ry, x + w - 10, ry + 28, C_CARD);
            g.drawString(font, "§e#" + (i + 1) + " §f" + (s.occupied() ? trim(s.name(), 11) : "§7(пусто)") + (s.seated() ? " §a●" : ""),
                    x + 16, ry + 6, C_TEXT, false);
            g.drawString(font, "§7К:" + (hasBtn ? "§a✓" : "§8—") + " Л:" + (hasLmp ? "§a✓" : "§8—") + " С:" + (hasSeat ? "§a✓" : "§8—"),
                    x + 16, ry + 17, C_MUTED, false);

            drawBtn(g, x + 144, ry + 5, 70, 18, "+ Игрок", 0xFF14532D, C_TEXT, mx, my, () -> {
                List<String> online = SiGameClientState.onlinePlayers;
                String targetName = "";
                if (!online.isEmpty()) {
                    targetName = online.get(onlineCursor[fi] % online.size());
                    onlineCursor[fi] = (onlineCursor[fi] + 1) % online.size();
                } else if (Minecraft.getInstance().player != null) {
                    targetName = Minecraft.getInstance().player.getGameProfile().getName();
                }
                if (!targetName.isBlank()) {
                    JsonObject j = new JsonObject();
                    j.addProperty("slot", fi);
                    j.addProperty("name", targetName);
                    send("assign_player", j);
                }
            });
            drawBtn(g, x + 218, ry + 5, 52, 18, "+ Бот", 0xFF1E3A5F, C_ICE, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("slot", fi);
                j.addProperty("name", "Бот-" + (fi + 1));
                send("add_bot", j);
            });
            drawBtn(g, x + 274, ry + 5, 50, 18, "Кнопка", C_PANEL, C_GOLD, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("slot", fi);
                send("bind_button", j);
            });
            drawBtn(g, x + 328, ry + 5, 50, 18, "Лампа", C_PANEL, C_ICE, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("slot", fi);
                send("bind_lamp", j);
            });
            drawBtn(g, x + 382, ry + 5, 50, 18, "Стул", C_PANEL, C_GREEN, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("slot", fi);
                send("bind_seat", j);
            });
            drawBtn(g, x + 436, ry + 5, Math.max(54, w - 452), 18, "Очистить", 0xFF3F1D24, 0xFFFF9999, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("slot", fi);
                send("clear_slot", j);
            });
            ry += 32;
        }

        g.drawString(font, "§7Паки (.siq / .json) и награды (rewards.json): §fconfig/exodus_sigame/",
                x + 12, y + h - 18, C_MUTED, false);
    }

    private void renderPacksTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        g.drawString(font, "§bПаки из §fconfig/exodus_sigame/ §7(.siq и .json + rewards.json)", x + 10, y + 10, C_TEXT, false);
        drawBtn(g, x + w - 134, y + 6, 124, 18, "↻ Перезагрузить", 0xFF0E4F78, C_TEXT, mx, my,
                () -> send("reload_packs", new JsonObject()));

        List<SiGameClientState.PackSummary> packs = SiGameClientState.availablePacks;
        int maxVis = Math.max(1, (h - 56) / 40);
        int maxScroll = Math.max(0, packs.size() - maxVis);
        packScroll = Math.max(0, Math.min(packScroll, maxScroll));

        if (maxScroll > 0) {
            int endIdx = Math.min(packs.size(), packScroll + maxVis);
            g.drawString(font, "§7(" + (packScroll + 1) + "–" + endIdx + " из " + packs.size() + ")",
                    x + w - 216, y + 10, C_MUTED, false);
            drawBtn(g, x + w - 166, y + 6, 14, 18, "▲", C_CARD, C_ICE, mx, my, () -> packScroll = Math.max(0, packScroll - 1));
            drawBtn(g, x + w - 150, y + 6, 14, 18, "▼", C_CARD, C_ICE, mx, my, () -> packScroll = Math.min(maxScroll, packScroll + 1));
        }

        int py = y + 32;
        for (int idx = packScroll; idx < packs.size() && idx < packScroll + maxVis; idx++) {
            var p = packs.get(idx);
            boolean cur = p.id().equals(SiGameClientState.packId);
            g.fill(x + 10, py, x + w - 10, py + 34, cur ? 0xFF14382A : C_CARD);
            drawBorder(g, x + 10, py, w - 20, 34, cur ? C_GREEN : C_BORDER);
            g.drawString(font, "§f" + trim(p.title(), 38) + " §7[" + p.sourceType().toUpperCase() + "]", x + 16, py + 6, C_TEXT, false);
            g.drawString(font, "§7Раундов: " + p.rounds() + " | Вопр: " + p.questions()
                            + " | Карт: " + p.images() + " | ♪ Аудио: " + p.audios()
                            + (p.skipped() > 0 ? " | Проп: " + p.skipped() : ""),
                    x + 16, py + 19, C_MUTED, false);
            final String pid = p.id();
            drawBtn(g, x + w - 156, py + 7, 68, 20, "Выбрать", C_PANEL, C_ICE, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("packId", pid);
                send("select_pack", j);
            });
            drawBtn(g, x + w - 82, py + 7, 66, 20, "▶ Старт", 0xFF15803D, C_TEXT, mx, my, () -> {
                JsonObject j = new JsonObject();
                j.addProperty("packId", pid);
                send("start_game", j);
                activeTab = 0;
            });
            py += 40;
        }

        if (!SiGameClientState.warnings.isEmpty()) {
            g.drawString(font, "§c" + trim(SiGameClientState.warnings.get(0), 68), x + 10, y + h - 16, C_RED, false);
        }
    }

    private void renderGuideTab(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, C_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        int ly = y + 10;
        g.drawString(font, "§b1. Интерактивный цикл раунда:", x + 12, ly, C_ICE, false); ly += 13;
        String pk = SiGameClient.playerKey();
        String uk = SiGameClient.unlockKey();
        String ck = SiGameClient.correctKey();
        String wk = SiGameClient.wrongKey();
        String nk = SiGameClient.nextKey();
        String bk = SiGameClient.buzzKey();
        String vk = SiGameClient.voicePttKey();
        g.drawString(font, "§7• Игроки садятся на стул (§aПКМ§7) — в свой ход им само открывается меню §e" + pk + "§7.", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• На вопросах с вариантами игроки жмут §e[1]–[4] §7(авто-баззер + выбор A/B/C/D).", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• Прочитай вопрос → §a" + uk + " Открыть кнопки §7→ игрок жмёт §e" + bk + "§7.", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• Оцени: §a" + ck + " ✓ Верно §7или §c" + wk + " ✗ Неверно§7, затем §e" + nk + " Вернуться к табло§7.", x + 16, ly, C_TEXT, false); ly += 16;

        g.drawString(font, "§b2. Финал (тайные ставки и письменные ответы):", x + 12, ly, C_ICE, false); ly += 13;
        g.drawString(font, "§7• Игроки по очереди вычёркивают темы, тайно ставят и пишут ответ в §e" + pk + "§7.", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• На этапе §e«Проверка» §7раскрывай их ответы по одному (👁) и жми ✓ / ✗!", x + 16, ly, C_TEXT, false); ly += 16;

        g.drawString(font, "§b3. Паки .siq, музыка (MP3/OGG/WAV) и награды:", x + 12, ly, C_ICE, false); ly += 13;
        g.drawString(font, "§7• Кидай .siq/.json в §fconfig/exodus_sigame/ §7и жми §b«↻ Перезагрузить»§7.", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• Музыка играет автоматически (пауза на баззере, продолжение при промахе)!", x + 16, ly, C_GREEN, false); ly += 11;
        g.drawString(font, "§7• Награды и кулдаун настраиваются в §fconfig/exodus_sigame/rewards.json§7.", x + 16, ly, C_TEXT, false); ly += 16;

        g.drawString(font, "§b4. Команды и 3D-визуал:", x + 12, ly, C_ICE, false); ly += 13;
        g.drawString(font, "§7• §f/sigame quickstudio §7— большая тёмная сланцевая ТВ-арена (23×21, экран 15×8).", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• §f/sigame rewards [force] §7— выдать призы. Кнопки «Рестарт/Стоп» — двойной клик.", x + 16, ly, C_TEXT, false); ly += 11;
        g.drawString(font, "§7• Войс: §f" + vk + " §7| Вебки: на §e[C] §7(как нож CS2) — переназначь одну в управлении!", x + 16, ly, C_MUTED, false);
    }

    private void drawBtn(GuiGraphics g, int x, int y, int w, int h, String label, int bg, int fg,
                         int mx, int my, Runnable action) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        int drawBg = hov ? lighten(bg) : bg;
        g.fill(x, y, x + w, y + h, drawBg);
        drawBorder(g, x, y, w, h, hov ? C_ICE : C_BORDER);
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + (h - 8) / 2, fg, false);
        hits.add(new Hit(x, y, w, h, action));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int dir = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
        if (dir != 0) {
            if (activeTab == 2) {
                packScroll = Math.max(0, packScroll + dir);
                return true;
            }
            if (activeTab == 0 && "BOARD".equals(SiGameClientState.phase)) {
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
            if (now - lastClickMs < 120L) return true; // debounce accidental multi-events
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

    private void send(String action, JsonObject data) {
        SiGameClient.sendAction(action, data);
    }

    private void adjScore(int slot, int delta) {
        JsonObject j = new JsonObject();
        j.addProperty("slot", slot);
        j.addProperty("delta", delta);
        send("adjust_score", j);
    }

    private void setWager(int slot, int wager) {
        JsonObject j = new JsonObject();
        j.addProperty("slot", slot);
        j.addProperty("wager", Math.max(0, wager));
        send("final_set_wager", j);
    }

    private String getHint(int r, int c) {
        if (r < 0 || r >= SiGameClientState.boardHints.size()) return "";
        var row = SiGameClientState.boardHints.get(r);
        return (c < 0 || c >= row.size()) ? "" : row.get(c);
    }

    private static String formatTime(float sec) {
        int s = Math.max(0, (int) sec);
        return (s / 60) + ":" + String.format("%02d", s % 60);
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
