package com.exodus.sigame;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class SiGameRewardConfig {
    public static final String FILE_NAME = "rewards.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public record Tier(int cases, String coinKey, int coins, String coinLabel) {}

    public final boolean enabled;
    public final int minQuestionsPlayed;
    public final int playerCooldownMinutes;
    public final boolean requireNonNegativeScore;
    public final List<Tier> places;
    public final Tier participation;

    public SiGameRewardConfig(boolean enabled, int minQuestionsPlayed, int playerCooldownMinutes,
                              boolean requireNonNegativeScore, List<Tier> places, Tier participation) {
        this.enabled = enabled;
        this.minQuestionsPlayed = Math.max(0, minQuestionsPlayed);
        this.playerCooldownMinutes = Math.max(0, playerCooldownMinutes);
        this.requireNonNegativeScore = requireNonNegativeScore;
        this.places = places == null ? List.of() : List.copyOf(places);
        this.participation = participation == null ? new Tier(1, "vCoinCommon", 3, "Обычные монеты") : participation;
    }

    public static SiGameRewardConfig defaults() {
        return new SiGameRewardConfig(
                true,
                3,
                60,
                false,
                List.of(
                        new Tier(3, "vCoinLegendary", 2, "Легендарные монеты"),
                        new Tier(2, "vCoinRare", 3, "Редкие монеты"),
                        new Tier(1, "vCoinCommon", 5, "Обычные монеты")
                ),
                new Tier(1, "vCoinCommon", 3, "Обычные монеты")
        );
    }

    public Tier tierForPlace(int zeroBasedPlace) {
        if (zeroBasedPlace >= 0 && zeroBasedPlace < places.size()) {
            return places.get(zeroBasedPlace);
        }
        return participation;
    }

    public static String defaultJsonString() {
        SiGameRewardConfig def = defaults();
        JsonObject root = new JsonObject();
        root.addProperty("enabled", def.enabled);
        root.addProperty("minQuestionsPlayed", def.minQuestionsPlayed);
        root.addProperty("playerCooldownMinutes", def.playerCooldownMinutes);
        root.addProperty("requireNonNegativeScore", def.requireNonNegativeScore);

        JsonArray placesArr = new JsonArray();
        for (Tier t : def.places) placesArr.add(tierToJson(t));
        root.add("places", placesArr);
        root.add("participation", tierToJson(def.participation));
        return GSON.toJson(root) + "\n";
    }

    public static SiGameRewardConfig loadOrCreate(Path configDir) {
        try {
            Files.createDirectories(configDir);
            Path file = configDir.resolve(FILE_NAME);
            if (!Files.exists(file)) {
                Files.writeString(file, defaultJsonString(), StandardCharsets.UTF_8);
                return defaults();
            }
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            return fromJson(raw);
        } catch (Throwable ignored) {
            return defaults();
        }
    }

    public static SiGameRewardConfig fromJson(String raw) {
        JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
        SiGameRewardConfig def = defaults();
        boolean enabled = o.has("enabled") ? o.get("enabled").getAsBoolean() : def.enabled;
        int minQ = o.has("minQuestionsPlayed") ? o.get("minQuestionsPlayed").getAsInt() : def.minQuestionsPlayed;
        int cdMin = o.has("playerCooldownMinutes") ? o.get("playerCooldownMinutes").getAsInt() : def.playerCooldownMinutes;
        boolean reqNonNeg = o.has("requireNonNegativeScore") ? o.get("requireNonNegativeScore").getAsBoolean() : def.requireNonNegativeScore;

        List<Tier> places = new ArrayList<>();
        if (o.has("places") && o.get("places").isJsonArray()) {
            for (JsonElement el : o.getAsJsonArray("places")) {
                if (el.isJsonObject()) {
                    places.add(tierFromJson(el.getAsJsonObject(), def.participation));
                }
            }
        }
        if (places.isEmpty()) {
            places.addAll(def.places);
        }

        Tier part = o.has("participation") && o.get("participation").isJsonObject()
                ? tierFromJson(o.getAsJsonObject("participation"), def.participation)
                : def.participation;

        return new SiGameRewardConfig(enabled, minQ, cdMin, reqNonNeg, places, part);
    }

    private static JsonObject tierToJson(Tier t) {
        JsonObject o = new JsonObject();
        o.addProperty("cases", t.cases());
        o.addProperty("coinKey", t.coinKey());
        o.addProperty("coins", t.coins());
        o.addProperty("coinLabel", t.coinLabel());
        return o;
    }

    private static Tier tierFromJson(JsonObject o, Tier fallback) {
        int cases = o.has("cases") ? Math.max(0, o.get("cases").getAsInt()) : fallback.cases();
        String coinKey = o.has("coinKey") ? o.get("coinKey").getAsString() : fallback.coinKey();
        int coins = o.has("coins") ? Math.max(0, o.get("coins").getAsInt()) : fallback.coins();
        String label = o.has("coinLabel") ? o.get("coinLabel").getAsString() : fallback.coinLabel();
        return new Tier(cases, coinKey, coins, label);
    }
}
