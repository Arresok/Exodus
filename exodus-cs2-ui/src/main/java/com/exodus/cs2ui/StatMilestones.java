package com.exodus.cs2ui;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;

import java.util.List;

public final class StatMilestones {
    public record Tier(String key, int target, int rewardCases, String shortLabel) {}

    public record Category(
            String id,
            ResourceLocation stat,
            String titleRu,
            String formatType,
            List<Tier> tiers
    ) {}

    public static final List<Category> CATEGORIES = List.of(
            new Category("play_time", Stats.PLAY_TIME, "Время игры", "time", List.of(
                    new Tier("play_time:72000", 72000, 1, "1ч"),
                    new Tier("play_time:360000", 360000, 1, "5ч"),
                    new Tier("play_time:1080000", 1080000, 2, "15ч"),
                    new Tier("play_time:2160000", 2160000, 2, "30ч"),
                    new Tier("play_time:4320000", 4320000, 3, "60ч"),
                    new Tier("play_time:7200000", 7200000, 5, "100ч")
            )),
            new Category("mob_kills", Stats.MOB_KILLS, "Убийства мобов", "int", List.of(
                    new Tier("mob_kills:100", 100, 1, "100"),
                    new Tier("mob_kills:500", 500, 1, "500"),
                    new Tier("mob_kills:1500", 1500, 2, "1.5k"),
                    new Tier("mob_kills:5000", 5000, 3, "5k"),
                    new Tier("mob_kills:10000", 10000, 5, "10k")
            )),
            new Category("damage_dealt", Stats.DAMAGE_DEALT, "Нанесённый урон", "damage", List.of(
                    new Tier("damage_dealt:10000", 10000, 1, "1k"),
                    new Tier("damage_dealt:50000", 50000, 1, "5k"),
                    new Tier("damage_dealt:250000", 250000, 2, "25k"),
                    new Tier("damage_dealt:1000000", 1000000, 4, "100k")
            )),
            new Category("walk_one_cm", Stats.WALK_ONE_CM, "Пройдено пешком", "dist", List.of(
                    new Tier("walk_one_cm:500000", 500000, 1, "5 км"),
                    new Tier("walk_one_cm:2500000", 2500000, 2, "25 км"),
                    new Tier("walk_one_cm:10000000", 10000000, 3, "100 км")
            )),
            new Category("sprint_one_cm", Stats.SPRINT_ONE_CM, "Пробежано бегом", "dist", List.of(
                    new Tier("sprint_one_cm:500000", 500000, 1, "5 км"),
                    new Tier("sprint_one_cm:2500000", 2500000, 2, "25 км"),
                    new Tier("sprint_one_cm:10000000", 10000000, 3, "100 км")
            )),
            new Category("jump", Stats.JUMP, "Прыжки", "int", List.of(
                    new Tier("jump:1000", 1000, 1, "1k"),
                    new Tier("jump:10000", 10000, 1, "10k"),
                    new Tier("jump:50000", 50000, 3, "50k")
            )),
            new Category("deaths", Stats.DEATHS, "Живучесть (смерти)", "int", List.of(
                    new Tier("deaths:1", 1, 1, "1"),
                    new Tier("deaths:10", 10, 1, "10"),
                    new Tier("deaths:50", 50, 2, "50")
            ))
    );

    private StatMilestones() {}

    public static String formatValue(String formatType, long rawValue) {
        if ("time".equals(formatType)) {
            long totalMinutes = rawValue / 1200L;
            long hours = totalMinutes / 60L;
            long minutes = totalMinutes % 60L;
            if (hours > 0) return hours + "ч " + minutes + "м";
            return minutes + "м";
        }
        if ("dist".equals(formatType)) {
            double km = rawValue / 100000.0;
            if (km >= 1.0) return String.format(java.util.Locale.ROOT, "%.1f км", km);
            return (rawValue / 100L) + " м";
        }
        if ("damage".equals(formatType)) {
            long hp = rawValue / 10L;
            return formatInt(hp) + " HP";
        }
        return formatInt(rawValue);
    }

    public static String formatInt(long v) {
        String s = Long.toString(v);
        if (s.length() <= 3) return s;
        StringBuilder sb = new StringBuilder();
        int len = s.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) sb.append(' ');
            sb.append(s.charAt(i));
        }
        return sb.toString();
    }
}
