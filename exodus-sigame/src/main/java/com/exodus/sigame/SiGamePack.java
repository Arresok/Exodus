package com.exodus.sigame;

import java.util.List;

public final class SiGamePack {
    private SiGamePack() {}

    public enum QuestionType {
        NORMAL,
        CAT_IN_BAG,
        AUCTION,
        NO_RISK,
        FINAL;

        public static QuestionType fromString(String raw) {
            if (raw == null || raw.isBlank()) return NORMAL;
            String s = raw.trim().toLowerCase();
            if (s.contains("cat") || s.contains("bag") || s.contains("secret") || s.contains("кот")) {
                return CAT_IN_BAG;
            }
            if (s.contains("auction") || s.contains("stake") || s.contains("аукц")) {
                return AUCTION;
            }
            if (s.contains("norisk") || s.contains("no_risk") || s.contains("no risk") || s.contains("без риска") || s.contains("безриска")) {
                return NO_RISK;
            }
            if (s.contains("final") || s.contains("финал")) {
                return FINAL;
            }
            return NORMAL;
        }
    }

    public record Question(
            int price,
            QuestionType type,
            String promptText,
            String answerText,
            String comment,
            String itemId,
            String soundId,
            String imageKey,
            String audioKey,
            String answerImageKey,
            String answerAudioKey,
            String catTheme,
            int catPrice,
            int catMinPrice,
            int catMaxPrice,
            int catStep,
            List<String> options,
            int correctOption
    ) {
        public Question {
            if (type == null) type = QuestionType.NORMAL;
            if (promptText == null) promptText = "";
            if (answerText == null) answerText = "";
            if (comment == null) comment = "";
            if (itemId == null) itemId = "";
            if (soundId == null) soundId = "";
            if (imageKey == null) imageKey = "";
            if (audioKey == null) audioKey = "";
            if (answerImageKey == null) answerImageKey = "";
            if (answerAudioKey == null) answerAudioKey = "";
            if (catTheme == null) catTheme = "";
            if (catMinPrice <= 0) {
                catMinPrice = catPrice > 0 ? catPrice : Math.max(100, price);
            }
            if (catMaxPrice < catMinPrice) {
                catMaxPrice = Math.max(catMinPrice, catPrice > 0 ? catPrice : price);
            }
            if (catPrice <= 0) {
                catPrice = catMinPrice;
            }
            if (catStep <= 0) {
                catStep = 100;
            }
            options = options == null ? List.of() : List.copyOf(options);
            if (options.isEmpty() || correctOption < 0 || correctOption >= options.size()) {
                correctOption = -1;
            }
        }
    }

    public record Theme(
            String name,
            List<Question> questions
    ) {
        public Theme {
            if (name == null || name.isBlank()) name = "Тема";
            questions = questions == null ? List.of() : List.copyOf(questions);
        }
    }

    public record Round(
            String name,
            boolean isFinal,
            List<Theme> themes
    ) {
        public Round {
            if (name == null || name.isBlank()) name = isFinal ? "Финал" : "Раунд";
            themes = themes == null ? List.of() : List.copyOf(themes);
        }
    }

    public record Pack(
            String id,
            String title,
            String author,
            String description,
            String sourceType,
            int imageCount,
            int audioCount,
            int skippedMediaCount,
            List<Round> rounds
    ) {
        public Pack {
            if (id == null || id.isBlank()) id = "pack";
            if (title == null || title.isBlank()) title = id;
            if (author == null) author = "";
            if (description == null) description = "";
            if (sourceType == null) sourceType = "json";
            rounds = rounds == null ? List.of() : List.copyOf(rounds);
        }

        public int totalQuestions() {
            int count = 0;
            for (Round r : rounds) {
                for (Theme t : r.themes()) {
                    count += t.questions().size();
                }
            }
            return count;
        }
    }
}
