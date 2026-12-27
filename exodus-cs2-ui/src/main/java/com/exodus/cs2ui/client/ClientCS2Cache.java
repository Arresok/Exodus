package com.exodus.cs2ui.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ClientCS2Cache {
    public static int cases = 0;
    public static int casesOpened = 0;
    public static int casesFromBosses = 0;
    public static int casesFromMobs = 0;
    public static int casesFromStats = 0;
    public static int totalGunKills = 0;
    public static int totalHeadshots = 0;

    // Physical coins currently in player inventory
    public static int coinCommon = 0;
    public static int coinRare = 0;
    public static int coinLegendary = 0;
    public static int coinMythic = 0;

    // Virtual coins stored in CS2 wallet
    public static int vCoinCommon = 0;
    public static int vCoinRare = 0;
    public static int vCoinLegendary = 0;
    public static int vCoinMythic = 0;

    public static final Map<String, Integer> gunKills = new HashMap<>();
    public static final Map<String, Integer> statValues = new HashMap<>();
    public static final Set<String> claimedMilestones = new HashSet<>();
    public static final List<String> recentDrops = new ArrayList<>();
    public static final Set<String> unlockedSkins = new HashSet<>();

    private ClientCS2Cache() {}

    public static int totalInventoryCoins() {
        return coinCommon + coinRare + coinLegendary + coinMythic;
    }

    public static void updateFromJson(String json) {
        if (json == null || json.isBlank()) return;
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            cases = getInt(root, "cases");
            casesOpened = getInt(root, "casesOpened");
            casesFromBosses = getInt(root, "casesFromBosses");
            casesFromMobs = getInt(root, "casesFromMobs");
            casesFromStats = getInt(root, "casesFromStats");
            totalGunKills = getInt(root, "totalGunKills");
            totalHeadshots = getInt(root, "totalHeadshots");

            gunKills.clear();
            if (root.has("gunKills") && root.get("gunKills").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("gunKills").entrySet()) {
                    gunKills.put(e.getKey(), e.getValue().getAsInt());
                }
            }

            statValues.clear();
            if (root.has("statValues") && root.get("statValues").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("statValues").entrySet()) {
                    statValues.put(e.getKey(), e.getValue().getAsInt());
                }
            }

            claimedMilestones.clear();
            if (root.has("claimedMilestones") && root.get("claimedMilestones").isJsonArray()) {
                JsonArray arr = root.getAsJsonArray("claimedMilestones");
                for (JsonElement el : arr) claimedMilestones.add(el.getAsString());
            }

            recentDrops.clear();
            if (root.has("recentDrops") && root.get("recentDrops").isJsonArray()) {
                JsonArray arr = root.getAsJsonArray("recentDrops");
                for (JsonElement el : arr) recentDrops.add(el.getAsString());
            }

            unlockedSkins.clear();
            if (root.has("unlockedSkins") && root.get("unlockedSkins").isJsonArray()) {
                JsonArray arr = root.getAsJsonArray("unlockedSkins");
                for (JsonElement el : arr) unlockedSkins.add(el.getAsString());
            }

            if (root.has("coins") && root.get("coins").isJsonObject()) {
                JsonObject c = root.getAsJsonObject("coins");
                coinCommon = getInt(c, "common");
                coinRare = getInt(c, "rare");
                coinLegendary = getInt(c, "legendary");
                coinMythic = getInt(c, "mythic");
            }

            if (root.has("vCoins") && root.get("vCoins").isJsonObject()) {
                JsonObject vc = root.getAsJsonObject("vCoins");
                vCoinCommon = getInt(vc, "common");
                vCoinRare = getInt(vc, "rare");
                vCoinLegendary = getInt(vc, "legendary");
                vCoinMythic = getInt(vc, "mythic");
            }
        } catch (Throwable ignored) {
        }
    }

    private static int getInt(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : 0;
    }

    public static int getGunKills(String gunId) {
        return gunKills.getOrDefault(gunId, 0);
    }

    public static int getStatValue(String statId) {
        return statValues.getOrDefault(statId, 0);
    }

    public static boolean isUnlocked(String skinId) {
        return unlockedSkins.contains(skinId);
    }
}
