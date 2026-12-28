package com.exodus.cs2ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BuybackCatalog {
    public record BuybackOffer(
            String id,
            String itemId,
            int count,
            String nameRu,
            String coinKey,
            int reward,
            int tierIndex
    ) {}

    public static final List<BuybackOffer> DEFAULT_OFFERS = List.of(
            // ==================== COMMON (16) ====================
            new BuybackOffer("bb_iron", "minecraft:iron_ingot", 64, "Железный слиток", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_copper", "minecraft:copper_ingot", 64, "Медный слиток", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_coal", "minecraft:coal", 64, "Уголь", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_redstone", "minecraft:redstone", 64, "Редстоун", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_lapis", "minecraft:lapis_lazuli", 64, "Лазурит", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_gold", "minecraft:gold_ingot", 32, "Золотой слиток", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_quartz", "minecraft:quartz", 48, "Кварц Незера", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_amethyst", "minecraft:amethyst_shard", 48, "Осколок аметиста", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_steel", "modern_industrialization:steel_ingot", 32, "Стальной слиток", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_certus", "ae2:certus_quartz_crystal", 32, "Истинный кварц", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_rotten_flesh", "minecraft:rotten_flesh", 64, "Гнилая плоть", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_gunpowder", "minecraft:gunpowder", 32, "Порох", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_corpse_maggot", "born_in_chaos_v1:corpse_maggot", 4, "Трупный опарыш", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_creepy_gift", "born_in_chaos_v1:creepy_gift", 4, "Жуткий подарок", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_creepy_nutcracker", "born_in_chaos_v1:creepy_nutcracker", 1, "Жуткий щелкунчик", PlayerCS2Data.VCOIN_COMMON, 1, 0),
            new BuybackOffer("bb_spooky_snowman_head", "born_in_chaos_v1:spooky_snowman_head", 1, "Жуткая голова снеговика", PlayerCS2Data.VCOIN_COMMON, 1, 0),

            // ==================== RARE (10) ====================
            new BuybackOffer("bb_fluix", "ae2:fluix_crystal", 32, "Флюисовый кристалл", PlayerCS2Data.VCOIN_COMMON, 2, 0),
            new BuybackOffer("bb_proc_calc", "ae2:calculation_processor", 16, "Вычисл. процессор", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_proc_eng", "ae2:engineering_processor", 16, "Инженерный процессор", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_proc_logic", "ae2:logic_processor", 16, "Логический процессор", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_diamond", "minecraft:diamond", 16, "Алмаз", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_emerald", "minecraft:emerald", 24, "Изумруд", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_scrap", "minecraft:netherite_scrap", 4, "Незеритовый лом", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_wither_skull", "minecraft:wither_skeleton_skull", 6, "Череп иссушителя", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_titanium", "modern_industrialization:titanium_ingot", 16, "Титановый слиток", PlayerCS2Data.VCOIN_RARE, 1, 1),
            new BuybackOffer("bb_iridium", "modern_industrialization:iridium_ingot", 8, "Иридиевый слиток", PlayerCS2Data.VCOIN_RARE, 1, 1),

            // ==================== LEGENDARY (3) — NO ELYTRA! ====================
            new BuybackOffer("bb_netherite", "minecraft:netherite_ingot", 2, "Незеритовый слиток", PlayerCS2Data.VCOIN_LEGENDARY, 1, 2),
            new BuybackOffer("bb_nether_star", "minecraft:nether_star", 2, "Звезда Незера", PlayerCS2Data.VCOIN_LEGENDARY, 1, 2),
            new BuybackOffer("bb_heavy_core", "minecraft:heavy_core", 1, "Тяжёлое ядро", PlayerCS2Data.VCOIN_LEGENDARY, 1, 2)
    );

    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static volatile List<BuybackOffer> activeOffers = DEFAULT_OFFERS;
    private static volatile Map<String, BuybackOffer> activeById = buildMap(DEFAULT_OFFERS);
    private static volatile boolean loaded = false;

    private BuybackCatalog() {}

    private static Map<String, BuybackOffer> buildMap(List<BuybackOffer> list) {
        Map<String, BuybackOffer> map = new LinkedHashMap<>();
        for (BuybackOffer o : list) {
            map.put(o.id(), o);
        }
        return map;
    }

    public static Path configPath() {
        return FMLPaths.CONFIGDIR.get().resolve("exodus_cs2_buyback.json");
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        reload();
    }

    public static synchronized int reload() {
        reloadValidated();
        return activeOffers.size();
    }

    public static synchronized ExodusBalanceConfig.ReloadResult reloadValidated() {
        String label = "Скупка (exodus_cs2_buyback.json)";
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        try {
            Path path = configPath();
            if (!Files.exists(path)) {
                activeOffers = List.copyOf(DEFAULT_OFFERS);
                activeById = buildMap(activeOffers);
                save();
                loaded = true;
                return ExodusBalanceConfig.ReloadResult.success(label, "создан файл (" + activeOffers.size() + " позиций)", warnings);
            }

            String raw = Files.readString(path, StandardCharsets.UTF_8);
            JsonElement parsed;
            try {
                parsed = JsonParser.parseString(raw);
            } catch (Throwable t) {
                errors.add("Синтаксическая ошибка JSON: " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()));
                loaded = true;
                return ExodusBalanceConfig.ReloadResult.failure(label, "оставлена прошлая рабочая версия", errors, warnings);
            }

            JsonArray arr = null;
            if (parsed.isJsonObject() && parsed.getAsJsonObject().has("offers") && parsed.getAsJsonObject().get("offers").isJsonArray()) {
                arr = parsed.getAsJsonObject().getAsJsonArray("offers");
            } else if (parsed.isJsonArray()) {
                arr = parsed.getAsJsonArray();
            } else {
                errors.add("Ожидался объект { \"offers\": [...] } или массив [...]");
                loaded = true;
                return ExodusBalanceConfig.ReloadResult.failure(label, "оставлена прошлая рабочая версия", errors, warnings);
            }

            boolean checkReg = ExodusBalanceConfig.isItemRegistryPopulated();
            List<BuybackOffer> list = new ArrayList<>();
            java.util.Set<String> seenIds = new java.util.HashSet<>();
            for (int i = 0; i < arr.size(); i++) {
                String p = "offers[" + i + "]";
                JsonElement el = arr.get(i);
                if (!el.isJsonObject()) {
                    errors.add(p + " должен быть объектом");
                    continue;
                }
                JsonObject o = el.getAsJsonObject();
                String id = getStr(o, "id");
                String item = getStr(o, "item");
                String name = getStr(o, "name");
                String coinKey = CoinShopCatalog.coinKeyFromTier(getStr(o, "coin"));
                if (id.isBlank()) {
                    errors.add(p + ": пустой id");
                    continue;
                }
                if (!seenIds.add(id)) {
                    errors.add(p + ": дубликат id '" + id + "'");
                    continue;
                }
                ResourceLocation rl = ResourceLocation.tryParse(item);
                if (item.isBlank() || rl == null) {
                    errors.add(p + " (" + id + "): некорректный item '" + item + "'");
                    continue;
                }
                if (coinKey == null) {
                    errors.add(p + " (" + id + "): неизвестный тир монет '" + getStr(o, "coin") + "'");
                    continue;
                }
                int count = 1;
                if (o.has("count") && !o.get("count").isJsonNull()) {
                    try {
                        count = o.get("count").getAsInt();
                    } catch (Throwable ignored) {
                        errors.add(p + " (" + id + "): count должен быть целым числом");
                        continue;
                    }
                    if (count < 1 || count > 256) {
                        errors.add(p + " (" + id + "): count вне диапазона [1..256]: " + count);
                        continue;
                    }
                }
                int reward = 1;
                if (o.has("reward") && !o.get("reward").isJsonNull()) {
                    try {
                        reward = o.get("reward").getAsInt();
                    } catch (Throwable ignored) {
                        errors.add(p + " (" + id + "): reward должен быть целым числом");
                        continue;
                    }
                    if (reward < 1 || reward > 1000) {
                        errors.add(p + " (" + id + "): reward вне диапазона [1..1000]: " + reward);
                        continue;
                    }
                }
                if (checkReg && !BuiltInRegistries.ITEM.containsKey(rl)) {
                    warnings.add("Неизвестный предмет " + item + " (позиция " + id + ")");
                }
                if (name.isBlank()) name = item;
                list.add(new BuybackOffer(id, item, count, name, coinKey, reward, CoinShopCatalog.tierIndexFromKey(coinKey)));
            }

            if (list.isEmpty() && errors.isEmpty()) {
                errors.add("Список позиций скупки пуст");
            }
            if (!errors.isEmpty()) {
                loaded = true;
                return ExodusBalanceConfig.ReloadResult.failure(label,
                        "отклонён (" + errors.size() + " ош.), оставлена прошлая рабочая версия", errors, warnings);
            }

            activeOffers = List.copyOf(list);
            activeById = buildMap(activeOffers);
            loaded = true;
            return ExodusBalanceConfig.ReloadResult.success(label, "позиций: " + activeOffers.size(), warnings);
        } catch (Throwable t) {
            errors.add("Ошибка чтения файла: " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()));
            loaded = true;
            return ExodusBalanceConfig.ReloadResult.failure(label, "оставлена прошлая рабочая версия", errors, warnings);
        }
    }

    public static synchronized boolean save() {
        try {
            JsonObject root = new JsonObject();
            root.add("offers", toJsonArray(activeOffers));
            ExodusBalanceConfig.atomicWrite(configPath(), PRETTY_GSON.toJson(root));
            return true;
        } catch (Throwable t) {
            System.err.println("[ExodusCS2] Failed to save exodus_cs2_buyback.json: " + t.getMessage());
            return false;
        }
    }

    public static List<BuybackOffer> offers() {
        ensureLoaded();
        return activeOffers;
    }

    public static BuybackOffer byId(String id) {
        ensureLoaded();
        return id == null ? null : activeById.get(id);
    }

    public static synchronized BuybackOffer addOffer(BuybackOffer offer) {
        ensureLoaded();
        List<BuybackOffer> copy = new ArrayList<>(activeOffers);
        int idx = -1;
        for (int i = 0; i < copy.size(); i++) {
            if (copy.get(i).id().equals(offer.id())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) copy.set(idx, offer);
        else copy.add(offer);
        activeOffers = List.copyOf(copy);
        activeById = buildMap(activeOffers);
        save();
        return offer;
    }

    public static synchronized BuybackOffer removeOffer(String id) {
        ensureLoaded();
        if (id == null) return null;
        List<BuybackOffer> copy = new ArrayList<>(activeOffers);
        BuybackOffer removed = null;
        for (int i = 0; i < copy.size(); i++) {
            if (copy.get(i).id().equals(id)) {
                removed = copy.remove(i);
                break;
            }
        }
        if (removed != null) {
            activeOffers = List.copyOf(copy);
            activeById = buildMap(activeOffers);
            save();
        }
        return removed;
    }

    public static synchronized String generateOfferId(String itemId) {
        ensureLoaded();
        String path = itemId == null ? "item" : itemId;
        int colon = path.indexOf(':');
        if (colon >= 0 && colon + 1 < path.length()) {
            path = path.substring(colon + 1);
        }
        StringBuilder sb = new StringBuilder("bb_");
        for (int i = 0; i < path.length() && sb.length() < 36; i++) {
            char c = Character.toLowerCase(path.charAt(i));
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') sb.append(c);
            else sb.append('_');
        }
        String base = sb.toString();
        if (!activeById.containsKey(base)) return base;
        for (int i = 2; i < 1000; i++) {
            String cand = base + "_" + i;
            if (!activeById.containsKey(cand)) return cand;
        }
        return base + "_" + System.currentTimeMillis();
    }

    public static JsonArray toJson() {
        ensureLoaded();
        return toJsonArray(activeOffers);
    }

    private static JsonArray toJsonArray(List<BuybackOffer> list) {
        JsonArray arr = new JsonArray();
        for (BuybackOffer o : list) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", o.id());
            obj.addProperty("item", o.itemId());
            obj.addProperty("count", o.count());
            obj.addProperty("name", o.nameRu());
            obj.addProperty("coin", CoinShopCatalog.tierNameFromKey(o.coinKey()));
            obj.addProperty("reward", o.reward());
            arr.add(obj);
        }
        return arr;
    }

    public static List<BuybackOffer> parseOffersArray(JsonArray arr) {
        List<BuybackOffer> result = new ArrayList<>();
        if (arr == null) return result;
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String id = getStr(o, "id");
            String item = getStr(o, "item");
            String name = getStr(o, "name");
            String coinKey = CoinShopCatalog.coinKeyFromTier(getStr(o, "coin"));
            if (id.isBlank() || item.isBlank() || coinKey == null) continue;
            int count = o.has("count") && !o.get("count").isJsonNull() ? Math.max(1, Math.min(256, o.get("count").getAsInt())) : 1;
            int reward = o.has("reward") && !o.get("reward").isJsonNull() ? Math.max(1, o.get("reward").getAsInt()) : 1;
            if (name.isBlank()) name = item;
            result.add(new BuybackOffer(id, item, count, name, coinKey, reward, CoinShopCatalog.tierIndexFromKey(coinKey)));
        }
        return result;
    }

    private static String getStr(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString().trim() : "";
    }
}
