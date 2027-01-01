package com.exodus.sigame.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

public final class SiGamePlayerHud {
    private SiGamePlayerHud() {}

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (!SiGameClientState.isLocalPlayerInEventZone()) return;

        int slotIdx = SiGameClientState.getLocalSeatedSlot();
        if (slotIdx < 0 || slotIdx >= 6) return;

        SiGameClientState.SlotView me = SiGameClientState.slots[slotIdx];
        String phase = SiGameClientState.phase;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;

        String pk = SiGameClient.playerKey();
        String bk = SiGameClient.buzzKey();
        String vk = SiGameClient.voicePttKey();
        String sk = SiGameClient.dismountKey();

        long nowMs = System.currentTimeMillis();
        boolean pulse = ((nowMs / 250L) % 2L) == 0L;
        boolean myTurn = SiGameClientState.isLocalPlayerActionTurn();

        int borderCol = 0xFF38BDF8;
        int bgCol = 0xDD071424;
        String statusText;
        int statusCol = 0xFFF8FAFC;
        boolean showBar = false;

        if (myTurn) {
            borderCol = pulse ? 0xFFFBBF24 : 0xFF4ADE80;
            bgCol = pulse ? 0xEE18351B : 0xEE0D2A1F;
            statusText = switch (phase) {
                case "BOARD" -> "★ ТВОЙ ХОД! Нажми " + pk + " чтобы выбрать вопрос";
                case "CAT_ASSIGN" -> "★ КОТ В МЕШКЕ! Нажми " + pk + " чтобы передать вопрос";
                case "AUCTION_BID" -> "★ АУКЦИОН! Твоя ставка — жми " + pk;
                case "FINAL_THEMES" -> "★ ФИНАЛ! Вычеркни тему — жми " + pk;
                case "FINAL_WAGERS" -> "★ ФИНАЛ! Сделай тайную ставку — жми " + pk;
                case "FINAL_QUESTION" -> "★ ФИНАЛ! Напиши ответ — жми " + pk;
                default -> "★ ТВОЙ ХОД! Нажми " + pk;
            };
            statusCol = pulse ? 0xFFFBBF24 : 0xFFFFFFFF;
            if ("FINAL_QUESTION".equals(phase)) showBar = true;
        } else if ("QUESTION_OPEN".equals(phase)) {
            boolean hasOpts = SiGameClientState.question != null && !SiGameClientState.question.options().isEmpty();
            if (me.locked()) {
                borderCol = 0xFFEF4444;
                bgCol = 0xDD261015;
                statusText = "✗ Попытка на этот вопрос использована";
                statusCol = 0xFFFF8888;
            } else {
                borderCol = pulse ? 0xFFFBBF24 : 0xFF38BDF8;
                bgCol = pulse ? 0xDD11355C : 0xDD0C2847;
                statusText = hasOpts
                        ? (bk + " или [1]-[4] выбрать A/B/C/D!  (" + SiGameClientState.getSmoothTimerSeconds() + "с)")
                        : (bk + "  ⚡ ЖМИ, ЧТОБЫ ОТВЕТИТЬ!  (" + SiGameClientState.getSmoothTimerSeconds() + "с)");
                statusCol = pulse ? 0xFFFBBF24 : 0xFFFFFFFF;
                showBar = true;
            }
        } else if ("ANSWER_WAIT".equals(phase)) {
            int b = SiGameClientState.activeBuzzerSlot;
            boolean hasOpts = SiGameClientState.question != null && !SiGameClientState.question.options().isEmpty();
            showBar = true;
            if (b == slotIdx) {
                borderCol = 0xFFFBBF24;
                bgCol = 0xEE5E3407;
                if (hasOpts) {
                    int sel = SiGameClientState.selectedOption;
                    statusText = sel >= 0
                            ? ("⚡ ВЫБРАН [" + SiGameClientState.optionLetter(sel) + "] — ждём ведущего (" + SiGameClientState.getSmoothTimerSeconds() + "с)")
                            : ("⚡ Жми [1]A [2]B [3]C [4]D или говори в " + vk + " (" + SiGameClientState.getSmoothTimerSeconds() + "с)");
                } else {
                    statusText = "⚡ ТЫ ОТВЕЧАЕШЬ! Говори в " + vk + "  (" + SiGameClientState.getSmoothTimerSeconds() + "с)";
                }
                statusCol = 0xFFFFFFFF;
            } else {
                String who = (b >= 0 && b < 6) ? SiGameClientState.slots[b].name() : "Игрок";
                borderCol = 0xFFD97706;
                statusText = "Отвечает: " + who + "  (" + SiGameClientState.getSmoothTimerSeconds() + "с)";
                statusCol = 0xFFFCD34D;
            }
        } else if ("QUESTION_READING".equals(phase)) {
            statusText = "Слушай вопрос... Скоро откроются кнопки";
            statusCol = 0xFF94A3B8;
        } else if ("ANSWER_REVEAL".equals(phase)) {
            statusText = "Ответ на экране — ждём следующий вопрос";
            statusCol = 0xFF4ADE80;
        } else if ("FINAL_WAGERS".equals(phase) && me.wagerReady()) {
            borderCol = 0xFF22C55E;
            statusText = "✓ Тайная ставка принята — ждём остальных";
            statusCol = 0xFF4ADE80;
        } else if ("FINAL_QUESTION".equals(phase)) {
            showBar = true;
            statusText = me.answerSubmitted()
                    ? "✓ Ответ отправлен! Осталось: " + SiGameClientState.getSmoothTimerSeconds() + "с"
                    : "★ ФИНАЛ! Осталось: " + SiGameClientState.getSmoothTimerSeconds() + "с";
            statusCol = me.answerSubmitted() ? 0xFF4ADE80 : 0xFFFBBF24;
        } else if ("FINAL_REVIEW".equals(phase)) {
            borderCol = 0xFFFBBF24;
            statusText = "★ ФИНАЛ: Ведущий раскрывает ответы и ставки";
            statusCol = 0xFFFBBF24;
        } else if ("PODIUM".equals(phase)) {
            borderCol = 0xFFFBBF24;
            statusText = "🏆 Итоги шоу на экране!";
            statusCol = 0xFFFBBF24;
        } else {
            statusText = "Ожидание хода • " + pk + " открыть меню";
            statusCol = 0xFFCBD5E1;
        }

        // Header strip
        String audBadge = "";
        if (SiGameAudioPlayer.isActive()) {
            audBadge = SiGameAudioPlayer.isPaused() ? "  §e⏸" : (SiGameAudioPlayer.isPlaying() ? "  §a♪" : "  §b…");
        }
        String headerText = "§b❄ ТРИБУНА #" + (slotIdx + 1) + "  §7| Счёт: §e" + me.score() + audBadge;
        String exitHint = "§7" + pk + " Меню  " + sk + " Встать";

        int boxW = Math.max(324, Math.min(sw - 16,
                Math.max(font.width(statusText) + 20, font.width(headerText) + font.width(exitHint) + 24)));
        int boxH = 56;
        int x = (sw - boxW) / 2;
        int y = sh - 60 - boxH;

        // Frosted buzzer console
        g.fill(x, y, x + boxW, y + boxH, bgCol);
        g.fill(x, y, x + boxW, y + 2, borderCol);
        g.fill(x, y + boxH - 1, x + boxW, y + boxH, borderCol);
        g.fill(x, y, x + 1, y + boxH, borderCol);
        g.fill(x + boxW - 1, y, x + boxW, y + boxH, borderCol);

        g.drawString(font, headerText, x + 8, y + 7, 0xFFFFFFFF, false);
        g.drawString(font, exitHint, x + boxW - font.width(exitHint) - 8, y + 7, 0xFF94A3B8, false);

        // Main status line centered
        int tw = font.width(statusText);
        g.drawString(font, statusText, x + (boxW - tw) / 2, y + 24, statusCol, false);

        // Smooth countdown bar at bottom edge
        int bx = x + 8, by = y + boxH - 10, bw = boxW - 16;
        g.fill(bx, by, bx + bw, by + 4, 0xFF0A1624);
        if (showBar) {
            float frac = SiGameClientState.getSmoothTimerFraction();
            int barCol = frac > 0.5f ? 0xFF38BDF8 : (frac > 0.25f ? 0xFFFBBF24 : 0xFFEF4444);
            g.fill(bx, by, bx + Math.round(bw * frac), by + 4, barCol);
        }
    }
}
