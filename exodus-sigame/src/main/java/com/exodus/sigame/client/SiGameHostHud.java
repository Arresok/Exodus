package com.exodus.sigame.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;

public final class SiGameHostHud {
    private static String cachedStepKey = "";
    private static List<FormattedCharSequence> cachedStepLines = List.of();
    private static String cachedAnsKey = "";
    private static List<FormattedCharSequence> cachedAnsLines = List.of();

    private SiGameHostHud() {}

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (!SiGameClientState.isLocalHost()) return;
        if (!SiGameClientState.isLocalPlayerInEventZone()) return;
        int corner = SiGameClientState.hostHudCorner;
        if (corner == 3) return; // hidden
        String phase = SiGameClientState.phase;
        if ("IDLE".equals(phase)) return;

        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        String footer = "§7" + SiGameClient.hostKey() + "Пульт "
                + SiGameClient.unlockKey() + "Кн "
                + SiGameClient.correctKey() + "✓ "
                + SiGameClient.wrongKey() + "✗ "
                + SiGameClient.nextKey() + "Дальше";
        int boxW = Math.max(256, Math.min(sw - 16, font.width(footer) + 14));
        boolean showAnswer = isQuestionPhase(phase);

        int wrapW = boxW - 14;
        String nextStep = nextStepHint(phase);
        String stepKey = wrapW + "\u0000" + nextStep;
        List<FormattedCharSequence> stepLines;
        if (stepKey.equals(cachedStepKey)) {
            stepLines = cachedStepLines;
        } else {
            stepLines = font.split(Component.literal(nextStep), wrapW);
            cachedStepKey = stepKey;
            cachedStepLines = stepLines;
        }
        int showStep = Math.min(2, stepLines.size());

        List<FormattedCharSequence> ansLines = List.of();
        int showAns = 0;
        if (showAnswer) {
            String ans = SiGameClientState.secretAnswer.isBlank() ? "—" : SiGameClientState.secretAnswer;
            String optPref = SiGameClientState.secretCorrectOption >= 0
                    ? ("[" + SiGameClientState.optionLetter(SiGameClientState.secretCorrectOption) + "] ") : "";
            String ansText = "Ответ: " + optPref + ans;
            String ansKey = wrapW + "\u0000" + ansText;
            if (ansKey.equals(cachedAnsKey)) {
                ansLines = cachedAnsLines;
            } else {
                ansLines = font.split(Component.literal(ansText), wrapW);
                cachedAnsKey = ansKey;
                cachedAnsLines = ansLines;
            }
            showAns = Math.min(3, ansLines.size());
        }

        boolean showAud = SiGameAudioPlayer.isActive();
        int h = 24 + showStep * 10 + (showAns > 0 ? (showAns * 10 + 4) : 0) + (showAud ? 12 : 0);
        if ("ANSWER_WAIT".equals(phase) && SiGameClientState.activeBuzzerSlot >= 0) {
            h += 12;
        }
        h += 12;

        int x;
        int y;
        if (corner == 1) {
            x = sw - boxW - 8;
            y = sh - h - 8;
        } else if (corner == 2) {
            x = (sw - boxW) / 2;
            y = 8;
        } else {
            x = 8;
            y = 52;
        }

        g.fill(x, y, x + boxW, y + h, 0xCC071424);
        g.fill(x, y, x + boxW, y + 2, 0xFF38BDF8);
        g.fill(x, y + h - 1, x + boxW, y + h, 0x6638BDF8);

        g.drawString(font, "§b❄ ВЕДУЩИЙ • §e" + SiGameClientState.phaseLabelRu(phase), x + 7, y + 6, 0xFFFFFFFF, false);
        int curY = y + 19;

        if ("ANSWER_WAIT".equals(phase) && SiGameClientState.activeBuzzerSlot >= 0 && SiGameClientState.activeBuzzerSlot < 6) {
            String who = SiGameClientState.slots[SiGameClientState.activeBuzzerSlot].name();
            String selTag = "";
            if (SiGameClientState.selectedOption >= 0) {
                selTag = " §e[" + SiGameClientState.optionLetter(SiGameClientState.selectedOption) + "]";
                if (SiGameClientState.secretCorrectOption >= 0) {
                    selTag += (SiGameClientState.selectedOption == SiGameClientState.secretCorrectOption ? " §a✓" : " §c✗");
                }
            }
            g.drawString(font, "§6⚡ Отвечает: §f" + who + selTag + " §7(" + SiGameClientState.getSmoothTimerSeconds() + "с)", x + 7, curY, 0xFFFFFFFF, false);
            curY += 12;
        }

        for (int i = 0; i < showStep; i++) {
            g.drawString(font, stepLines.get(i), x + 7, curY + i * 10, 0xFFE2E8F0, false);
        }
        curY += showStep * 10;

        if (showAud) {
            String aState = SiGameAudioPlayer.isPaused() ? "§e⏸ Аудио на паузе"
                    : (SiGameAudioPlayer.isPlaying() ? "§a♪ Аудио играет" : "§bЗагрузка аудио...");
            g.drawString(font, aState + " §7(" + Math.round(SiGameAudioPlayer.getPositionSec()) + "/"
                    + Math.round(SiGameAudioPlayer.getDurationSec()) + "с)", x + 7, curY + 1, 0xFFFFFFFF, false);
            curY += 12;
        }

        if (showAns > 0) {
            curY += 3;
            for (int i = 0; i < showAns; i++) {
                g.drawString(font, ansLines.get(i), x + 7, curY + i * 10, 0xFF4ADE80, false);
            }
            curY += showAns * 10 + 1;
        }

        g.drawString(font, footer, x + 7, curY + 2, 0xFF94A3B8, false);
    }

    private static boolean isQuestionPhase(String phase) {
        return "QUESTION_READING".equals(phase)
                || "QUESTION_OPEN".equals(phase)
                || "ANSWER_WAIT".equals(phase)
                || "ANSWER_REVEAL".equals(phase)
                || "FINAL_QUESTION".equals(phase)
                || "FINAL_REVIEW".equals(phase);
    }

    private static String nextStepHint(String phase) {
        String pk = SiGameClient.playerKey();
        String hk = SiGameClient.hostKey();
        String uk = SiGameClient.unlockKey();
        String ck = SiGameClient.correctKey();
        String wk = SiGameClient.wrongKey();
        String nk = SiGameClient.nextKey();
        return switch (phase) {
            case "BOARD" -> "Игрок выбирает в " + pk + " — или открой " + hk;
            case "QUESTION_READING" -> "Прочитай вопрос → жми " + uk + " Открыть кнопки";
            case "QUESTION_OPEN" -> "Кнопки открыты! Ждём игрока (или " + nk + " ответ)";
            case "ANSWER_WAIT" -> ck + " ✓ Верно  |  " + wk + " ✗ Неверно";
            case "ANSWER_REVEAL" -> {
                String v = SiGameClientState.lastVerdict;
                String head = switch (v) {
                    case "correct" -> "§a✓ " + SiGameClientState.lastJudgedName + " +" + SiGameClientState.lastDelta + " §7→ ";
                    case "wrong" -> "§c✗ " + SiGameClientState.lastJudgedName + " " + SiGameClientState.lastDelta + " §7→ ";
                    case "timeout" -> "§eВремя вышло §7→ ";
                    default -> "";
                };
                yield head + "§f" + nk + " вернуться к табло";
            }
            case "FINAL_REVIEW" -> "Открой " + hk + " — раскрой и оцени ответы финала";
            case "CAT_ASSIGN", "AUCTION_BID", "FINAL_THEMES", "FINAL_WAGERS", "FINAL_QUESTION", "PODIUM" ->
                    "Открой пульт " + hk + " для управления этапом";
            default -> "Открой пульт " + hk;
        };
    }
}
