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
import java.util.Locale;
import java.util.Map;

public final class CoinShopCatalog {
    public record Offer(
            String id,
            String itemId,
            int count,
            String enchantId,
            int enchantLevel,
            String nameRu,
            String coinKey,
            int cost,
            int tierIndex
    ) {
        public Offer(String id, String itemId, int count, String enchantId,
                     String nameRu, String coinKey, int cost, int tierIndex) {
            this(id, itemId, count, enchantId, 1, nameRu, coinKey, cost, tierIndex);
        }
    }

    public static final List<Offer> DEFAULT_OFFERS = List.of(
            // ==================== COMMON (15) ====================
            // New Exodus (4)
            new Offer("res_quartz", "minecraft:quartz", 16, null, "Кварц Незера", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            new Offer("res_copper", "minecraft:copper_ingot", 16, null, "Медный слиток", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            new Offer("res_coal", "minecraft:coal", 16, null, "Уголь", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            new Offer("res_redstone", "minecraft:redstone", 16, null, "Редстоун", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            // StaTech Standard (11)
            new Offer("st_andesite", "minecraft:andesite", 16, null, "Андезит", PlayerCS2Data.VCOIN_COMMON, 2, 0),
            new Offer("st_amethyst", "minecraft:amethyst_shard", 8, null, "Осколок аметиста", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            new Offer("st_topaz", "spectrum:topaz_shard", 8, null, "Осколок топаза", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            new Offer("st_citrine", "spectrum:citrine_shard", 8, null, "Осколок цитрина", PlayerCS2Data.VCOIN_COMMON, 3, 0),
            new Offer("st_zinc_ore", "create:zinc_ore", 8, null, "Цинковая руда", PlayerCS2Data.VCOIN_COMMON, 4, 0),
            new Offer("st_salt_ore", "modern_industrialization:salt_ore", 8, null, "Соляная руда", PlayerCS2Data.VCOIN_COMMON, 4, 0),
            new Offer("st_coal_ore", "minecraft:coal_ore", 12, null, "Угольная руда", PlayerCS2Data.VCOIN_COMMON, 5, 0),
            new Offer("st_lignite_ore", "modern_industrialization:lignite_coal_ore", 12, null, "Лигнитовая руда", PlayerCS2Data.VCOIN_COMMON, 5, 0),
            new Offer("st_iron_ore", "minecraft:iron_ore", 8, null, "Железная руда", PlayerCS2Data.VCOIN_COMMON, 6, 0),
            new Offer("st_tin_ore", "modern_industrialization:tin_ore", 8, null, "Оловянная руда", PlayerCS2Data.VCOIN_COMMON, 6, 0),
            new Offer("st_copper_ore", "minecraft:copper_ore", 12, null, "Медная руда", PlayerCS2Data.VCOIN_COMMON, 7, 0),

            // ==================== RARE (18) ====================
            // New Exodus (6) — including eased Flawless Budding Quartz & Filter Mask!
            new Offer("res_diamond", "minecraft:diamond", 2, null, "Алмаз", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("res_scrap", "minecraft:netherite_scrap", 1, null, "Незеритовый лом", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("res_certus", "ae2:certus_quartz_crystal", 4, null, "Истинный кварц", PlayerCS2Data.VCOIN_RARE, 3, 1),
            new Offer("res_fluix", "ae2:fluix_crystal", 4, null, "Флюисовый кристалл", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("res_flawless_quartz", "ae2:flawless_budding_quartz", 1, null, "Безупр. цветущий кварц", PlayerCS2Data.VCOIN_RARE, 10, 1),
            new Offer("res_filter_mask", "kubejs:exodus_filter_mask", 1, null, "Защитная маска Exodus", PlayerCS2Data.VCOIN_RARE, 6, 1),
            // StaTech Standard (12)
            new Offer("st_antimony_ore", "modern_industrialization:antimony_ore", 8, null, "Сурьмяная руда", PlayerCS2Data.VCOIN_RARE, 3, 1),
            new Offer("st_diamond_ore", "minecraft:diamond_ore", 8, null, "Алмазная руда", PlayerCS2Data.VCOIN_RARE, 3, 1),
            new Offer("st_gold_ore", "minecraft:gold_ore", 16, null, "Золотая руда", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("st_redstone_ore", "minecraft:redstone_ore", 8, null, "Редстоуновая руда", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("st_lead_ore", "modern_industrialization:lead_ore", 8, null, "Свинцовая руда", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("st_nickel_ore", "modern_industrialization:nickel_ore", 8, null, "Никелевая руда", PlayerCS2Data.VCOIN_RARE, 4, 1),
            new Offer("st_bauxite_ore", "modern_industrialization:bauxite_ore", 8, null, "Бокситовая руда", PlayerCS2Data.VCOIN_RARE, 5, 1),
            new Offer("st_fluorite_ore", "modern_industrialization:fluorite_ore", 8, null, "Флюоритовая руда", PlayerCS2Data.VCOIN_RARE, 5, 1),
            new Offer("st_quartz_ore", "modern_industrialization:quartz_ore", 8, null, "Кварцевая руда MI", PlayerCS2Data.VCOIN_RARE, 5, 1),
            new Offer("st_ruby_ore", "modern_industrialization:ruby_ore", 8, null, "Рубиновая руда", PlayerCS2Data.VCOIN_RARE, 5, 1),
            new Offer("st_sapphire_ore", "modern_industrialization:sapphire_ore", 8, null, "Сапфировая руда", PlayerCS2Data.VCOIN_RARE, 6, 1),
            new Offer("st_kernite_ore", "modern_industrialization:kernite_ore", 8, null, "Кернитовая руда", PlayerCS2Data.VCOIN_RARE, 7, 1),

            // ==================== LEGENDARY (14) ====================
            // New Exodus (3)
            new Offer("res_netherite", "minecraft:netherite_ingot", 1, null, "Незеритовый слиток", PlayerCS2Data.VCOIN_LEGENDARY, 3, 2),
            new Offer("res_nether_star", "minecraft:nether_star", 1, null, "Звезда Незера", PlayerCS2Data.VCOIN_LEGENDARY, 4, 2),
            new Offer("res_heavy_core", "minecraft:heavy_core", 1, null, "Тяжёлое ядро", PlayerCS2Data.VCOIN_LEGENDARY, 4, 2),
            // StaTech Standard (11)
            new Offer("st_debris", "minecraft:ancient_debris", 2, null, "Древние обломки", PlayerCS2Data.VCOIN_LEGENDARY, 4, 2),
            new Offer("st_tungsten_ore", "modern_industrialization:tungsten_ore", 8, null, "Вольфрамовая руда", PlayerCS2Data.VCOIN_LEGENDARY, 4, 2),
            new Offer("st_monazite_ore", "modern_industrialization:monazite_ore", 8, null, "Монацитовая руда", PlayerCS2Data.VCOIN_LEGENDARY, 4, 2),
            new Offer("st_moon_ice_ore", "modern_industrialization:moon_ice_ore", 8, null, "Лунный лёд (руда)", PlayerCS2Data.VCOIN_LEGENDARY, 5, 2),
            new Offer("st_peridot_ore", "modern_industrialization:peridot_ore", 8, null, "Перидотовая руда", PlayerCS2Data.VCOIN_LEGENDARY, 5, 2),
            new Offer("st_emerald_ore", "minecraft:emerald_ore", 8, null, "Изумрудная руда", PlayerCS2Data.VCOIN_LEGENDARY, 5, 2),
            new Offer("st_desh_ore", "modern_industrialization:desh_ore", 8, null, "Дешевая руда", PlayerCS2Data.VCOIN_LEGENDARY, 6, 2),
            new Offer("st_uranium_ore", "modern_industrialization:uranium_ore", 8, null, "Урановая руда", PlayerCS2Data.VCOIN_LEGENDARY, 7, 2),
            new Offer("st_titanium_ore", "modern_industrialization:titanium_ore", 8, null, "Титановая руда", PlayerCS2Data.VCOIN_LEGENDARY, 7, 2),
            new Offer("st_platinum_ore", "modern_industrialization:platinum_ore", 8, null, "Платиновая руда", PlayerCS2Data.VCOIN_LEGENDARY, 7, 2),
            new Offer("st_ostrum_ore", "modern_industrialization:ostrum_ore", 8, null, "Острумовая руда", PlayerCS2Data.VCOIN_LEGENDARY, 9, 2),

            // ==================== MYTHIC (4) ====================
            new Offer("st_mending", "minecraft:enchanted_book", 1, "minecraft:mending", 1, "Книга: Починка I", PlayerCS2Data.VCOIN_MYTHIC, 4, 3),
            new Offer("st_soulbound", "minecraft:enchanted_book", 1, "yigd:soulbound", 1, "Книга: Привязка души I", PlayerCS2Data.VCOIN_MYTHIC, 4, 3),
            new Offer("st_calorite_ore", "modern_industrialization:calorite_ore", 8, null, "Калоритовая руда", PlayerCS2Data.VCOIN_MYTHIC, 7, 3),
            new Offer("st_iridium_ore", "modern_industrialization:iridium_ore", 8, null, "Иридиевая руда", PlayerCS2Data.VCOIN_MYTHIC, 7, 3)
    );

    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static volatile List<Offer> activeOffers = DEFAULT_OFFERS;
    private static volatile Map<String, Offer> activeById = buildMap(DEFAULT_OFFERS);
    private static volatile boolean loaded = false;

    private CoinShopCatalog() {}

    private static Map<String, Offer> buildMap(List<Offer> list) {
        Map<String, Offer> map = new LinkedHashMap<>();
        for (Offer o : list) {
            map.put(o.id(), o);
        }
        return map;
    }

    public static Path configPath() {
        return FMLPaths.CONFIGDIR.get().resolve("exodus_cs2_shop.json");
    }

    public static String coinKeyFromTier(String tier) {
        if (tier == null) return null;
        return switch (tier.trim().toLowerCase(Locale.ROOT)) {
            case "common", "vcoincommon" -> PlayerCS2Data.VCOIN_COMMON;
            case "rare", "vcoinrare" -> PlayerCS2Data.VCOIN_RARE;
            case "legendary", "vcoinlegendary" -> PlayerCS2Data.VCOIN_LEGENDARY;
            case "mythic", "vcoinmythic" -> PlayerCS2Data.VCOIN_MYTHIC;
            default -> null;
        };
    }

    public static String tierNameFromKey(String coinKey) {
        if (PlayerCS2Data.VCOIN_RARE.equals(coinKey)) return "rare";
        if (PlayerCS2Data.VCOIN_LEGENDARY.equals(coinKey)) return "legendary";
        if (PlayerCS2Data.VCOIN_MYTHIC.equals(coinKey)) return "mythic";
        return "common";
    }

    public static int tierIndexFromKey(String coinKey) {
        if (PlayerCS2Data.VCOIN_RARE.equals(coinKey)) return 1;
        if (PlayerCS2Data.VCOIN_LEGENDARY.equals(coinKey)) return 2;
        if (PlayerCS2Data.VCOIN_MYTHIC.equals(coinKey)) return 3;
        return 0;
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
        String label = "Магазин (exodus_cs2_shop.json)";
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        try {
            Path path = configPath();
            if (!Files.exists(path)) {
                activeOffers = List.copyOf(DEFAULT_OFFERS);
                activeById = buildMap(activeOffers);
                save();
                loaded = true;
                return ExodusBalanceConfig.ReloadResult.success(label, "создан файл (" + activeOffers.size() + " товаров)", warnings);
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
            List<Offer> list = new ArrayList<>();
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
                String coinKey = coinKeyFromTier(getStr(o, "coin"));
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
                    if (count < 1 || count > 64) {
                        errors.add(p + " (" + id + "): count вне диапазона [1..64]: " + count);
                        continue;
                    }
                }
                int cost = 1;
                if (o.has("cost") && !o.get("cost").isJsonNull()) {
                    try {
                        cost = o.get("cost").getAsInt();
                    } catch (Throwable ignored) {
                        errors.add(p + " (" + id + "): cost должен быть целым числом");
                        continue;
                    }
                    if (cost < 1 || cost > 1000) {
                        errors.add(p + " (" + id + "): cost вне диапазона [1..1000]: " + cost);
                        continue;
                    }
                }
                String enchant = getStr(o, "enchant");
                if (enchant.isBlank()) enchant = null;
                int enchantLevel = 1;
                if (o.has("enchantLevel") && !o.get("enchantLevel").isJsonNull()) {
                    try {
                        enchantLevel = Math.max(1, o.get("enchantLevel").getAsInt());
                    } catch (Throwable ignored) {
                        errors.add(p + " (" + id + "): enchantLevel должен быть целым числом");
                        continue;
                    }
                }
                if (checkReg && !BuiltInRegistries.ITEM.containsKey(rl)) {
                    warnings.add("Неизвестный предмет " + item + " (товар " + id + ")");
                }
                if (name.isBlank()) name = item;
                list.add(new Offer(id, item, count, enchant, enchantLevel, name, coinKey, cost, tierIndexFromKey(coinKey)));
            }

            if (list.isEmpty() && errors.isEmpty()) {
                errors.add("Список товаров пуст");
            }
            if (!errors.isEmpty()) {
                loaded = true;
                return ExodusBalanceConfig.ReloadResult.failure(label,
                        "отклонён (" + errors.size() + " ош.), оставлена прошлая рабочая версия", errors, warnings);
            }

            activeOffers = List.copyOf(list);
            activeById = buildMap(activeOffers);
            loaded = true;
            return ExodusBalanceConfig.ReloadResult.success(label, "товаров: " + activeOffers.size(), warnings);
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
            System.err.println("[ExodusCS2] Failed to save exodus_cs2_shop.json: " + t.getMessage());
            return false;
        }
    }

    public static List<Offer> offers() {
        ensureLoaded();
        return activeOffers;
    }

    public static Offer byId(String id) {
        ensureLoaded();
        return id == null ? null : activeById.get(id);
    }

    public static synchronized Offer addOffer(Offer offer) {
        ensureLoaded();
        List<Offer> copy = new ArrayList<>(activeOffers);
        int existingIdx = -1;
        for (int i = 0; i < copy.size(); i++) {
            if (copy.get(i).id().equals(offer.id())) {
                existingIdx = i;
                break;
            }
        }
        if (existingIdx >= 0) {
            copy.set(existingIdx, offer);
        } else {
            copy.add(offer);
        }
        activeOffers = List.copyOf(copy);
        activeById = buildMap(activeOffers);
        save();
        return offer;
    }

    public static synchronized Offer removeOffer(String id) {
        ensureLoaded();
        if (id == null) return null;
        List<Offer> copy = new ArrayList<>(activeOffers);
        Offer removed = null;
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
        StringBuilder sb = new StringBuilder("custom_");
        for (int i = 0; i < path.length() && sb.length() < 36; i++) {
            char c = Character.toLowerCase(path.charAt(i));
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        String base = sb.toString();
        if (!activeById.containsKey(base)) return base;
        for (int i = 2; i < 1000; i++) {
            String candidate = base + "_" + i;
            if (!activeById.containsKey(candidate)) return candidate;
        }
        return base + "_" + System.currentTimeMillis();
    }

    public static JsonArray toJson() {
        ensureLoaded();
        return toJsonArray(activeOffers);
    }

    private static JsonArray toJsonArray(List<Offer> list) {
        JsonArray arr = new JsonArray();
        for (Offer o : list) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", o.id());
            obj.addProperty("item", o.itemId());
            obj.addProperty("count", o.count());
            if (o.enchantId() != null && !o.enchantId().isBlank()) {
                obj.addProperty("enchant", o.enchantId());
                if (o.enchantLevel() > 1) {
                    obj.addProperty("enchantLevel", o.enchantLevel());
                }
            }
            obj.addProperty("name", o.nameRu());
            obj.addProperty("coin", tierNameFromKey(o.coinKey()));
            obj.addProperty("cost", o.cost());
            arr.add(obj);
        }
        return arr;
    }

    public static List<Offer> parseOffersArray(JsonArray arr) {
        List<Offer> result = new ArrayList<>();
        if (arr == null) return result;
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String id = getStr(o, "id");
            String item = getStr(o, "item");
            String name = getStr(o, "name");
            String coinRaw = getStr(o, "coin");
            String coinKey = coinKeyFromTier(coinRaw);
            if (id.isBlank() || item.isBlank() || coinKey == null) continue;

            int count = o.has("count") && !o.get("count").isJsonNull() ? o.get("count").getAsInt() : 1;
            count = Math.max(1, Math.min(64, count));

            int cost = o.has("cost") && !o.get("cost").isJsonNull() ? o.get("cost").getAsInt() : 1;
            cost = Math.max(1, cost);

            String enchant = getStr(o, "enchant");
            if (enchant.isBlank()) enchant = null;

            int enchantLevel = o.has("enchantLevel") && !o.get("enchantLevel").isJsonNull()
                    ? Math.max(1, o.get("enchantLevel").getAsInt()) : 1;

            if (name.isBlank()) name = item;

            result.add(new Offer(id, item, count, enchant, enchantLevel, name, coinKey, cost, tierIndexFromKey(coinKey)));
        }
        return result;
    }

    private static String getStr(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString().trim() : "";
    }
}
