package com.exodus.cs2ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ExodusBalanceConfig {
    public record ReloadResult(boolean ok, String label, String summary, List<String> errors, List<String> warnings) {
        public static ReloadResult success(String label, String summary, List<String> warnings) {
            return new ReloadResult(true, label, summary, List.of(), List.copyOf(warnings));
        }

        public static ReloadResult failure(String label, String summary, List<String> errors, List<String> warnings) {
            return new ReloadResult(false, label, summary, List.copyOf(errors), List.copyOf(warnings));
        }
    }

    public record CoinCost(String coinKey, int amount) {}

    public record CoinCaseTier(String coinKey, int cost, int rewardCases) {}

    public record BoostSpec(String coinKey, int cost, int durationSec, double value) {}

    public record EconomyConfig(
            double mobCaseDropChance,
            double mobCaseDropChanceDouble,
            int blackMarketRerollCost,
            CoinCost bmLegendary,
            CoinCost bmEpic,
            CoinCost bmRare,
            List<CoinCaseTier> coinToCases,
            int upgradeCommonToRare,
            int upgradeRareToLegendary,
            int upgradeLegendaryToMythic,
            BoostSpec boostStim,
            BoostSpec boostAmmo,
            BoostSpec boostDouble,
            BoostSpec boostHeal,
            CoinCost serviceAmmo,
            CoinCost serviceKills,
            int serviceKillsAmount,
            CoinCost serviceAirdrop
    ) {}

    public record GunPriceConfig(
            Map<String, CoinCost> classDefaults,
            Map<String, CoinCost> overrides
    ) {}

    public record AttachmentPriceConfig(
            Map<String, CoinCost> defaults,
            Map<String, CoinCost> overrides
    ) {}

    public record BossDropsConfig(
            Map<String, Integer> cases,
            Map<String, CoinCost> coins
    ) {}

    public record BountyTierConfig(
            int tier,
            String nameRu,
            int cooldownSec,
            String bypassCoinKey,
            int bypassCost,
            double maxHp,
            double armor,
            double toughness,
            double attackDamage,
            double moveSpeed,
            int guardCount,
            double guardHp,
            int burstShots,
            int shootCooldownTicks,
            double arrowDamage,
            float chipDamage,
            float shockwaveDamage,
            int rewardCases,
            String rewardCoinKey,
            int rewardCoins,
            int rewardXp
    ) {}

    public record BountyConfig(
            int timeoutSec,
            float meleeDamageMultiplier,
            float gunDamageMultiplier,
            float headshotBonusMultiplier,
            List<BountyTierConfig> tiers
    ) {}

    public record AirdropConfig(
            int autoIntervalMin,
            int manualCooldownMin,
            int lockedLifetimeMin,
            int unlockedLifetimeMin,
            double leashSoftDist,
            double leashHardDist,
            double leashMaxYDiff,
            float meleeDamageMultiplier,
            int maxAttachments,
            double mythicCoinChance,
            int participantCases,
            String participantCoinKey,
            int participantCoins,
            double wave1GuardHp,
            double wave1HeavyHp,
            double wave2MarksmanHp,
            double wave2HeavyHp,
            double wave3BossHp,
            double wave3GuardHp
    ) {}

    public record KillstreakConfig(
            int windowSec,
            float dmgMult5,
            float dmgMult10,
            float dmgMult20,
            double caseDropMult20,
            double coinChance5,
            double coinChance10,
            double coinChance20
    ) {}

    public record BalanceData(
            EconomyConfig economy,
            GunPriceConfig gunPrices,
            AttachmentPriceConfig attachmentPrices,
            BossDropsConfig bossDrops,
            BountyConfig bounty,
            AirdropConfig airdrop,
            KillstreakConfig killstreak
    ) {}

    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final BalanceData DEFAULTS = createDefaults();
    private static volatile BalanceData active = DEFAULTS;
    private static volatile boolean loaded = false;

    private ExodusBalanceConfig() {}

    public static BalanceData defaults() {
        return DEFAULTS;
    }

    public static BalanceData current() {
        return active;
    }

    public static Path configPath() {
        return FMLPaths.CONFIGDIR.get().resolve("exodus_cs2_balance.json");
    }

    public static void atomicWrite(Path path, String content) throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        if (Files.exists(path)) {
            Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
            Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING);
        }
        Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicEx) {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        ReloadResult res = reloadValidated();
        if (!res.ok()) {
            System.err.println("[ExodusCS2] Invalid exodus_cs2_balance.json, keeping defaults: " + String.join("; ", res.errors()));
        }
        loaded = true;
    }

    public static synchronized ReloadResult reloadValidated() {
        String label = "Баланс (exodus_cs2_balance.json)";
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        try {
            Path path = configPath();
            if (!Files.exists(path)) {
                atomicWrite(path, PRETTY_GSON.toJson(toJson(DEFAULTS)));
                active = DEFAULTS;
                loaded = true;
                return ReloadResult.success(label, "создан файл по умолчанию", warnings);
            }
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            ReloadResult res = parseAndValidate(raw, DEFAULTS, true);
            loaded = true;
            return res;
        } catch (Throwable t) {
            errors.add("Ошибка чтения файла: " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()));
            loaded = true;
            return ReloadResult.failure(label, "оставлена прошлая рабочая версия", errors, warnings);
        }
    }

    public static synchronized ReloadResult parseAndValidate(String raw, BalanceData fallback, boolean applyIfValid) {
        String label = "Баланс (exodus_cs2_balance.json)";
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        JsonObject root;
        try {
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) {
                errors.add("Корневой элемент JSON должен быть объектом { ... }");
                return ReloadResult.failure(label, "оставлена прошлая рабочая версия", errors, warnings);
            }
            root = parsed.getAsJsonObject();
        } catch (Throwable t) {
            errors.add("Синтаксическая ошибка JSON: " + cleanErr(t));
            return ReloadResult.failure(label, "оставлена прошлая рабочая версия", errors, warnings);
        }

        EconomyConfig econ = parseEconomy(root, fallback.economy(), errors, "economy");
        GunPriceConfig gunPrices = parseGunPrices(root, fallback.gunPrices(), errors, warnings);
        AttachmentPriceConfig attPrices = parseAttachmentPrices(root, fallback.attachmentPrices(), errors, warnings);
        BossDropsConfig bossDrops = parseBossDrops(root, fallback.bossDrops(), errors, warnings);
        BountyConfig bounty = parseBounty(root, fallback.bounty(), errors);
        AirdropConfig airdrop = parseAirdrop(root, fallback.airdrop(), errors);
        KillstreakConfig killstreak = parseKillstreak(root, fallback.killstreak(), errors);

        if (!errors.isEmpty()) {
            return ReloadResult.failure(label, "отклонён (" + errors.size() + " ош.), оставлена прошлая рабочая версия", errors, warnings);
        }

        BalanceData validated = new BalanceData(econ, gunPrices, attPrices, bossDrops, bounty, airdrop, killstreak);
        if (applyIfValid) {
            active = validated;
        }
        String summary = "боссов: " + bossDrops.cases().size()
                + ", монет-боссов: " + bossDrops.coins().size()
                + ", фикс. цен пушек: " + gunPrices.overrides().size()
                + ", фикс. цен обвесов: " + attPrices.overrides().size();
        return ReloadResult.success(label, summary, warnings);
    }

    public static CoinCost priceForGun(BalanceData data, ResourceLocation id, WeaponClasses.WeaponClass wc) {
        if (data == null) data = DEFAULTS;
        GunPriceConfig gp = data.gunPrices();
        if (id != null) {
            CoinCost ov = gp.overrides().get(id.toString());
            if (ov != null) return ov;
            String p = id.getPath().toLowerCase(Locale.ROOT);
            if (p.contains("rpg") || p.contains("m320") || p.contains("grenade") || p.contains("launcher")
                    || p.contains("aw50") || p.contains("m200") || p.contains("m107") || p.contains("m95") || p.contains("gm6")) {
                return gp.classDefaults().getOrDefault("HEAVY_SR", new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 3));
            }
            if (p.contains("ai_awp") || p.contains("axmc") || p.contains("axsr") || p.contains("l115") || p.contains("dvl10")) {
                return gp.classDefaults().getOrDefault("SR", new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 2));
            }
            if (wc == WeaponClasses.WeaponClass.PISTOL
                    && (p.contains("deagle") || p.contains("taurus500") || p.contains("rhino357")
                    || p.contains("python") || p.contains("sw_686"))) {
                return gp.classDefaults().getOrDefault("HEAVY_PISTOL", new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 4));
            }
        }
        String key = wc != null ? wc.id() : "AR";
        return gp.classDefaults().getOrDefault(key, new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 1));
    }

    public static CoinCost priceForAttachment(BalanceData data, ResourceLocation id, AttachmentType type) {
        if (data == null) data = DEFAULTS;
        AttachmentPriceConfig ap = data.attachmentPrices();
        if (id != null) {
            CoinCost ov = ap.overrides().get(id.toString());
            if (ov != null) return ov;
        }
        String p = id != null ? id.getPath().toLowerCase(Locale.ROOT) : "";
        String key;
        if (type == AttachmentType.EXTENDED_MAG) {
            if (p.endsWith("_3") || p.contains("ammo_mod")) key = "MAG_T3";
            else if (p.endsWith("_2")) key = "MAG_T2";
            else key = "MAG_T1";
        } else if (type == AttachmentType.SCOPE) {
            key = p.startsWith("scope_") ? "SCOPE_OPTIC" : "SCOPE_SIGHT";
        } else if (type == AttachmentType.MUZZLE) {
            key = (p.contains("silen") || p.contains("suppress")) ? "MUZZLE_SILENCER" : "MUZZLE_OTHER";
        } else if (type == AttachmentType.GRIP) {
            key = (p.contains("m203") || p.contains("m32")) ? "GRIP_LAUNCHER" : "GRIP_OTHER";
        } else if (type == AttachmentType.LASER) {
            key = "LASER";
        } else if (type == AttachmentType.STOCK) {
            key = "STOCK";
        } else {
            key = "LASER";
        }
        return ap.defaults().getOrDefault(key, new CoinCost(PlayerCS2Data.VCOIN_COMMON, 4));
    }

    // ==================== SERIALIZATION ====================

    public static JsonObject toJson(BalanceData data) {
        JsonObject root = new JsonObject();
        root.add("economy", economyToJson(data.economy()));
        root.add("gunPrices", gunPricesToJson(data.gunPrices()));
        root.add("attachmentPrices", attachmentPricesToJson(data.attachmentPrices()));
        root.add("bossDrops", bossDropsToJson(data.bossDrops()));
        root.add("bounty", bountyToJson(data.bounty()));
        root.add("airdrop", airdropToJson(data.airdrop()));
        root.add("killstreak", killstreakToJson(data.killstreak()));
        return root;
    }

    public static JsonObject toClientSyncJson(BalanceData data) {
        JsonObject root = new JsonObject();
        root.add("economy", economyToJson(data.economy()));
        root.add("gunPrices", gunPricesToJson(data.gunPrices()));
        root.add("attachmentPrices", attachmentPricesToJson(data.attachmentPrices()));
        root.add("bounty", bountyToJson(data.bounty()));
        return root;
    }

    public static BalanceData fromClientSyncJson(JsonObject root) {
        if (root == null) return DEFAULTS;
        List<String> errs = new ArrayList<>();
        List<String> warns = new ArrayList<>();
        EconomyConfig econ = parseEconomy(root, DEFAULTS.economy(), errs, "economy");
        GunPriceConfig gp = parseGunPrices(root, DEFAULTS.gunPrices(), errs, warns);
        AttachmentPriceConfig ap = parseAttachmentPrices(root, DEFAULTS.attachmentPrices(), errs, warns);
        BountyConfig b = parseBounty(root, DEFAULTS.bounty(), errs);
        return new BalanceData(econ, gp, ap, DEFAULTS.bossDrops(), b, DEFAULTS.airdrop(), DEFAULTS.killstreak());
    }

    private static JsonObject economyToJson(EconomyConfig e) {
        JsonObject o = new JsonObject();
        o.addProperty("mobCaseDropChance", e.mobCaseDropChance());
        o.addProperty("mobCaseDropChanceDouble", e.mobCaseDropChanceDouble());
        o.addProperty("blackMarketRerollCost", e.blackMarketRerollCost());
        o.add("bmLegendary", coinCostToJson(e.bmLegendary()));
        o.add("bmEpic", coinCostToJson(e.bmEpic()));
        o.add("bmRare", coinCostToJson(e.bmRare()));
        JsonArray ctc = new JsonArray();
        for (CoinCaseTier t : e.coinToCases()) {
            JsonObject ti = new JsonObject();
            ti.addProperty("coin", CoinShopCatalog.tierNameFromKey(t.coinKey()));
            ti.addProperty("cost", t.cost());
            ti.addProperty("rewardCases", t.rewardCases());
            ctc.add(ti);
        }
        o.add("coinToCases", ctc);
        o.addProperty("upgradeCommonToRare", e.upgradeCommonToRare());
        o.addProperty("upgradeRareToLegendary", e.upgradeRareToLegendary());
        o.addProperty("upgradeLegendaryToMythic", e.upgradeLegendaryToMythic());
        o.add("boostStim", boostToJson(e.boostStim()));
        o.add("boostAmmo", boostToJson(e.boostAmmo()));
        o.add("boostDouble", boostToJson(e.boostDouble()));
        o.add("boostHeal", boostToJson(e.boostHeal()));
        o.add("serviceAmmo", coinCostToJson(e.serviceAmmo()));
        o.add("serviceKills", coinCostToJson(e.serviceKills()));
        o.addProperty("serviceKillsAmount", e.serviceKillsAmount());
        o.add("serviceAirdrop", coinCostToJson(e.serviceAirdrop()));
        return o;
    }

    private static JsonObject gunPricesToJson(GunPriceConfig gp) {
        JsonObject o = new JsonObject();
        JsonObject defs = new JsonObject();
        gp.classDefaults().forEach((k, v) -> defs.add(k, coinCostToJson(v)));
        o.add("classDefaults", defs);
        JsonObject ov = new JsonObject();
        gp.overrides().forEach((k, v) -> ov.add(k, coinCostToJson(v)));
        o.add("overrides", ov);
        return o;
    }

    private static JsonObject attachmentPricesToJson(AttachmentPriceConfig ap) {
        JsonObject o = new JsonObject();
        JsonObject defs = new JsonObject();
        ap.defaults().forEach((k, v) -> defs.add(k, coinCostToJson(v)));
        o.add("defaults", defs);
        JsonObject ov = new JsonObject();
        ap.overrides().forEach((k, v) -> ov.add(k, coinCostToJson(v)));
        o.add("overrides", ov);
        return o;
    }

    private static JsonObject bossDropsToJson(BossDropsConfig bd) {
        JsonObject o = new JsonObject();
        JsonObject cases = new JsonObject();
        bd.cases().forEach(cases::addProperty);
        o.add("cases", cases);
        JsonObject coins = new JsonObject();
        bd.coins().forEach((k, v) -> coins.add(k, coinCostToJson(v)));
        o.add("coins", coins);
        return o;
    }

    private static JsonObject bountyToJson(BountyConfig b) {
        JsonObject o = new JsonObject();
        o.addProperty("timeoutSec", b.timeoutSec());
        o.addProperty("meleeDamageMultiplier", b.meleeDamageMultiplier());
        o.addProperty("gunDamageMultiplier", b.gunDamageMultiplier());
        o.addProperty("headshotBonusMultiplier", b.headshotBonusMultiplier());
        JsonArray arr = new JsonArray();
        for (BountyTierConfig t : b.tiers()) {
            JsonObject ti = new JsonObject();
            ti.addProperty("tier", t.tier());
            ti.addProperty("nameRu", t.nameRu());
            ti.addProperty("cooldownSec", t.cooldownSec());
            ti.addProperty("bypassCoin", CoinShopCatalog.tierNameFromKey(t.bypassCoinKey()));
            ti.addProperty("bypassCost", t.bypassCost());
            ti.addProperty("maxHp", t.maxHp());
            ti.addProperty("armor", t.armor());
            ti.addProperty("toughness", t.toughness());
            ti.addProperty("attackDamage", t.attackDamage());
            ti.addProperty("moveSpeed", t.moveSpeed());
            ti.addProperty("guardCount", t.guardCount());
            ti.addProperty("guardHp", t.guardHp());
            ti.addProperty("burstShots", t.burstShots());
            ti.addProperty("shootCooldownTicks", t.shootCooldownTicks());
            ti.addProperty("arrowDamage", t.arrowDamage());
            ti.addProperty("chipDamage", t.chipDamage());
            ti.addProperty("shockwaveDamage", t.shockwaveDamage());
            ti.addProperty("rewardCases", t.rewardCases());
            ti.addProperty("rewardCoin", CoinShopCatalog.tierNameFromKey(t.rewardCoinKey()));
            ti.addProperty("rewardCoins", t.rewardCoins());
            ti.addProperty("rewardXp", t.rewardXp());
            arr.add(ti);
        }
        o.add("tiers", arr);
        return o;
    }

    private static JsonObject airdropToJson(AirdropConfig a) {
        JsonObject o = new JsonObject();
        o.addProperty("autoIntervalMin", a.autoIntervalMin());
        o.addProperty("manualCooldownMin", a.manualCooldownMin());
        o.addProperty("lockedLifetimeMin", a.lockedLifetimeMin());
        o.addProperty("unlockedLifetimeMin", a.unlockedLifetimeMin());
        o.addProperty("leashSoftDist", a.leashSoftDist());
        o.addProperty("leashHardDist", a.leashHardDist());
        o.addProperty("leashMaxYDiff", a.leashMaxYDiff());
        o.addProperty("meleeDamageMultiplier", a.meleeDamageMultiplier());
        o.addProperty("maxAttachments", a.maxAttachments());
        o.addProperty("mythicCoinChance", a.mythicCoinChance());
        o.addProperty("participantCases", a.participantCases());
        o.addProperty("participantCoin", CoinShopCatalog.tierNameFromKey(a.participantCoinKey()));
        o.addProperty("participantCoins", a.participantCoins());
        o.addProperty("wave1GuardHp", a.wave1GuardHp());
        o.addProperty("wave1HeavyHp", a.wave1HeavyHp());
        o.addProperty("wave2MarksmanHp", a.wave2MarksmanHp());
        o.addProperty("wave2HeavyHp", a.wave2HeavyHp());
        o.addProperty("wave3BossHp", a.wave3BossHp());
        o.addProperty("wave3GuardHp", a.wave3GuardHp());
        return o;
    }

    private static JsonObject killstreakToJson(KillstreakConfig k) {
        JsonObject o = new JsonObject();
        o.addProperty("windowSec", k.windowSec());
        o.addProperty("dmgMult5", k.dmgMult5());
        o.addProperty("dmgMult10", k.dmgMult10());
        o.addProperty("dmgMult20", k.dmgMult20());
        o.addProperty("caseDropMult20", k.caseDropMult20());
        o.addProperty("coinChance5", k.coinChance5());
        o.addProperty("coinChance10", k.coinChance10());
        o.addProperty("coinChance20", k.coinChance20());
        return o;
    }

    private static JsonObject coinCostToJson(CoinCost c) {
        JsonObject o = new JsonObject();
        o.addProperty("coin", CoinShopCatalog.tierNameFromKey(c.coinKey()));
        o.addProperty("cost", c.amount());
        return o;
    }

    private static JsonObject boostToJson(BoostSpec b) {
        JsonObject o = new JsonObject();
        o.addProperty("coin", CoinShopCatalog.tierNameFromKey(b.coinKey()));
        o.addProperty("cost", b.cost());
        o.addProperty("durationSec", b.durationSec());
        o.addProperty("value", b.value());
        return o;
    }

    // ==================== PARSING + VALIDATION ====================

    private static EconomyConfig parseEconomy(JsonObject root, EconomyConfig def, List<String> errors, String key) {
        JsonObject o = getObj(root, key);
        if (o == null) return def;

        double mobChance = readDouble(o, "mobCaseDropChance", def.mobCaseDropChance(), 0.0, 1.0, errors, "economy.mobCaseDropChance");
        double mobChanceDbl = readDouble(o, "mobCaseDropChanceDouble", def.mobCaseDropChanceDouble(), 0.0, 1.0, errors, "economy.mobCaseDropChanceDouble");
        int bmReroll = readInt(o, "blackMarketRerollCost", def.blackMarketRerollCost(), 1, 1000, errors, "economy.blackMarketRerollCost");
        CoinCost bmLeg = readCoinCost(o, "bmLegendary", def.bmLegendary(), 1, 1000, errors, "economy.bmLegendary");
        CoinCost bmEpic = readCoinCost(o, "bmEpic", def.bmEpic(), 1, 1000, errors, "economy.bmEpic");
        CoinCost bmRare = readCoinCost(o, "bmRare", def.bmRare(), 1, 1000, errors, "economy.bmRare");

        List<CoinCaseTier> ctc = def.coinToCases();
        if (o.has("coinToCases")) {
            if (!o.get("coinToCases").isJsonArray()) {
                errors.add("economy.coinToCases должен быть массивом из 4 элементов");
            } else {
                JsonArray arr = o.getAsJsonArray("coinToCases");
                if (arr.size() != 4) {
                    errors.add("economy.coinToCases должен содержать ровно 4 тира (common, rare, legendary, mythic)");
                } else {
                    List<CoinCaseTier> parsed = new ArrayList<>();
                    for (int i = 0; i < 4; i++) {
                        String path = "economy.coinToCases[" + i + "]";
                        if (!arr.get(i).isJsonObject()) {
                            errors.add(path + " должен быть объектом");
                            parsed.add(def.coinToCases().get(i));
                            continue;
                        }
                        JsonObject ti = arr.get(i).getAsJsonObject();
                        CoinCaseTier td = def.coinToCases().get(i);
                        String ck = readCoinKey(ti, "coin", td.coinKey(), errors, path + ".coin");
                        int cost = readInt(ti, "cost", td.cost(), 1, 1000, errors, path + ".cost");
                        int rew = readInt(ti, "rewardCases", td.rewardCases(), 1, 500, errors, path + ".rewardCases");
                        parsed.add(new CoinCaseTier(ck, cost, rew));
                    }
                    ctc = List.copyOf(parsed);
                }
            }
        }

        int upCR = readInt(o, "upgradeCommonToRare", def.upgradeCommonToRare(), 1, 1000, errors, "economy.upgradeCommonToRare");
        int upRL = readInt(o, "upgradeRareToLegendary", def.upgradeRareToLegendary(), 1, 1000, errors, "economy.upgradeRareToLegendary");
        int upLM = readInt(o, "upgradeLegendaryToMythic", def.upgradeLegendaryToMythic(), 1, 1000, errors, "economy.upgradeLegendaryToMythic");

        BoostSpec bStim = readBoost(o, "boostStim", def.boostStim(), 0.0, 200.0, errors, "economy.boostStim");
        BoostSpec bAmmo = readBoost(o, "boostAmmo", def.boostAmmo(), 0.0, 0.90, errors, "economy.boostAmmo");
        BoostSpec bDbl = readBoost(o, "boostDouble", def.boostDouble(), 1.0, 10.0, errors, "economy.boostDouble");
        BoostSpec bHeal = readBoost(o, "boostHeal", def.boostHeal(), 0.0, 40.0, errors, "economy.boostHeal");

        CoinCost sAmmo = readCoinCost(o, "serviceAmmo", def.serviceAmmo(), 1, 1000, errors, "economy.serviceAmmo");
        CoinCost sKills = readCoinCost(o, "serviceKills", def.serviceKills(), 1, 1000, errors, "economy.serviceKills");
        int sKillsAmt = readInt(o, "serviceKillsAmount", def.serviceKillsAmount(), 1, 1000, errors, "economy.serviceKillsAmount");
        CoinCost sAir = readCoinCost(o, "serviceAirdrop", def.serviceAirdrop(), 1, 1000, errors, "economy.serviceAirdrop");

        return new EconomyConfig(mobChance, mobChanceDbl, bmReroll, bmLeg, bmEpic, bmRare, ctc,
                upCR, upRL, upLM, bStim, bAmmo, bDbl, bHeal, sAmmo, sKills, sKillsAmt, sAir);
    }

    private static GunPriceConfig parseGunPrices(JsonObject root, GunPriceConfig def, List<String> errors, List<String> warnings) {
        JsonObject o = getObj(root, "gunPrices");
        if (o == null) return def;
        Map<String, CoinCost> defs = new LinkedHashMap<>(def.classDefaults());
        JsonObject dObj = getObj(o, "classDefaults");
        if (dObj != null) {
            for (Map.Entry<String, JsonElement> e : dObj.entrySet()) {
                CoinCost c = readCoinCostElement(e.getValue(), 1, 1000, errors, "gunPrices.classDefaults." + e.getKey());
                if (c != null) defs.put(e.getKey().trim().toUpperCase(Locale.ROOT), c);
            }
        }
        Map<String, CoinCost> ov = new LinkedHashMap<>();
        JsonObject oObj = getObj(o, "overrides");
        if (oObj != null) {
            for (Map.Entry<String, JsonElement> e : oObj.entrySet()) {
                String gid = e.getKey().trim();
                if (ResourceLocation.tryParse(gid) == null) {
                    errors.add("gunPrices.overrides: некорректный ID '" + gid + "'");
                    continue;
                }
                CoinCost c = readCoinCostElement(e.getValue(), 1, 1000, errors, "gunPrices.overrides." + gid);
                if (c != null) ov.put(gid, c);
            }
        }
        return new GunPriceConfig(Map.copyOf(defs), Map.copyOf(ov));
    }

    private static AttachmentPriceConfig parseAttachmentPrices(JsonObject root, AttachmentPriceConfig def, List<String> errors, List<String> warnings) {
        JsonObject o = getObj(root, "attachmentPrices");
        if (o == null) return def;
        Map<String, CoinCost> defs = new LinkedHashMap<>(def.defaults());
        JsonObject dObj = getObj(o, "defaults");
        if (dObj != null) {
            for (Map.Entry<String, JsonElement> e : dObj.entrySet()) {
                CoinCost c = readCoinCostElement(e.getValue(), 1, 1000, errors, "attachmentPrices.defaults." + e.getKey());
                if (c != null) defs.put(e.getKey().trim().toUpperCase(Locale.ROOT), c);
            }
        }
        Map<String, CoinCost> ov = new LinkedHashMap<>();
        JsonObject oObj = getObj(o, "overrides");
        if (oObj != null) {
            for (Map.Entry<String, JsonElement> e : oObj.entrySet()) {
                String aid = e.getKey().trim();
                if (ResourceLocation.tryParse(aid) == null) {
                    errors.add("attachmentPrices.overrides: некорректный ID '" + aid + "'");
                    continue;
                }
                CoinCost c = readCoinCostElement(e.getValue(), 1, 1000, errors, "attachmentPrices.overrides." + aid);
                if (c != null) ov.put(aid, c);
            }
        }
        return new AttachmentPriceConfig(Map.copyOf(defs), Map.copyOf(ov));
    }

    private static BossDropsConfig parseBossDrops(JsonObject root, BossDropsConfig def, List<String> errors, List<String> warnings) {
        JsonObject o = getObj(root, "bossDrops");
        if (o == null) return def;

        boolean checkRegistry = isEntityRegistryPopulated();
        Map<String, Integer> cases = new LinkedHashMap<>(def.cases());
        if (o.has("cases")) {
            JsonObject cObj = getObj(o, "cases");
            if (cObj == null) {
                errors.add("bossDrops.cases должен быть объектом { entityId: amount }");
            } else {
                cases = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> e : cObj.entrySet()) {
                    String eid = e.getKey().trim();
                    ResourceLocation rl = ResourceLocation.tryParse(eid);
                    if (rl == null) {
                        errors.add("bossDrops.cases: некорректный entityId '" + eid + "'");
                        continue;
                    }
                    int amt = readIntElement(e.getValue(), 1, 100, errors, "bossDrops.cases." + eid);
                    if (amt > 0) {
                        cases.put(eid, amt);
                        if (checkRegistry && !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                            warnings.add("Неизвестный моб в bossDrops.cases: " + eid);
                        }
                    }
                }
            }
        }

        Map<String, CoinCost> coins = new LinkedHashMap<>(def.coins());
        if (o.has("coins")) {
            JsonObject cnObj = getObj(o, "coins");
            if (cnObj == null) {
                errors.add("bossDrops.coins должен быть объектом { entityId: { coin, cost } }");
            } else {
                coins = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> e : cnObj.entrySet()) {
                    String eid = e.getKey().trim();
                    ResourceLocation rl = ResourceLocation.tryParse(eid);
                    if (rl == null) {
                        errors.add("bossDrops.coins: некорректный entityId '" + eid + "'");
                        continue;
                    }
                    CoinCost c = readCoinCostElement(e.getValue(), 1, 100, errors, "bossDrops.coins." + eid);
                    if (c != null) {
                        coins.put(eid, c);
                        if (checkRegistry && !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                            warnings.add("Неизвестный моб в bossDrops.coins: " + eid);
                        }
                    }
                }
            }
        }
        return new BossDropsConfig(Map.copyOf(cases), Map.copyOf(coins));
    }

    private static BountyConfig parseBounty(JsonObject root, BountyConfig def, List<String> errors) {
        JsonObject o = getObj(root, "bounty");
        if (o == null) return def;

        int timeoutSec = readInt(o, "timeoutSec", def.timeoutSec(), 30, 3600, errors, "bounty.timeoutSec");
        float meleeMult = (float) readDouble(o, "meleeDamageMultiplier", def.meleeDamageMultiplier(), 0.0, 2.0, errors, "bounty.meleeDamageMultiplier");
        float gunMult = (float) readDouble(o, "gunDamageMultiplier", def.gunDamageMultiplier(), 0.1, 5.0, errors, "bounty.gunDamageMultiplier");
        float hsMult = (float) readDouble(o, "headshotBonusMultiplier", def.headshotBonusMultiplier(), 0.5, 5.0, errors, "bounty.headshotBonusMultiplier");

        List<BountyTierConfig> tiers = def.tiers();
        if (o.has("tiers")) {
            if (!o.get("tiers").isJsonArray()) {
                errors.add("bounty.tiers должен быть массивом из 3 тиров");
            } else {
                JsonArray arr = o.getAsJsonArray("tiers");
                if (arr.size() != 3) {
                    errors.add("bounty.tiers должен содержать ровно 3 элемента");
                } else {
                    List<BountyTierConfig> parsed = new ArrayList<>();
                    for (int i = 0; i < 3; i++) {
                        String p = "bounty.tiers[" + i + "]";
                        BountyTierConfig td = def.tiers().get(i);
                        if (!arr.get(i).isJsonObject()) {
                            errors.add(p + " должен быть объектом");
                            parsed.add(td);
                            continue;
                        }
                        JsonObject ti = arr.get(i).getAsJsonObject();
                        String name = ti.has("nameRu") && ti.get("nameRu").isJsonPrimitive() && !ti.get("nameRu").getAsString().isBlank()
                                ? ti.get("nameRu").getAsString().trim() : td.nameRu();
                        parsed.add(new BountyTierConfig(
                                i + 1,
                                name,
                                readInt(ti, "cooldownSec", td.cooldownSec(), 0, 86400, errors, p + ".cooldownSec"),
                                readCoinKey(ti, "bypassCoin", td.bypassCoinKey(), errors, p + ".bypassCoin"),
                                readInt(ti, "bypassCost", td.bypassCost(), 1, 1000, errors, p + ".bypassCost"),
                                readDouble(ti, "maxHp", td.maxHp(), 10.0, 10000.0, errors, p + ".maxHp"),
                                readDouble(ti, "armor", td.armor(), 0.0, 30.0, errors, p + ".armor"),
                                readDouble(ti, "toughness", td.toughness(), 0.0, 20.0, errors, p + ".toughness"),
                                readDouble(ti, "attackDamage", td.attackDamage(), 1.0, 100.0, errors, p + ".attackDamage"),
                                readDouble(ti, "moveSpeed", td.moveSpeed(), 0.1, 0.7, errors, p + ".moveSpeed"),
                                readInt(ti, "guardCount", td.guardCount(), 0, 10, errors, p + ".guardCount"),
                                readDouble(ti, "guardHp", td.guardHp(), 10.0, 2000.0, errors, p + ".guardHp"),
                                readInt(ti, "burstShots", td.burstShots(), 1, 10, errors, p + ".burstShots"),
                                readInt(ti, "shootCooldownTicks", td.shootCooldownTicks(), 2, 100, errors, p + ".shootCooldownTicks"),
                                readDouble(ti, "arrowDamage", td.arrowDamage(), 0.5, 50.0, errors, p + ".arrowDamage"),
                                (float) readDouble(ti, "chipDamage", td.chipDamage(), 0.0, 30.0, errors, p + ".chipDamage"),
                                (float) readDouble(ti, "shockwaveDamage", td.shockwaveDamage(), 0.0, 40.0, errors, p + ".shockwaveDamage"),
                                readInt(ti, "rewardCases", td.rewardCases(), 0, 100, errors, p + ".rewardCases"),
                                readCoinKey(ti, "rewardCoin", td.rewardCoinKey(), errors, p + ".rewardCoin"),
                                readInt(ti, "rewardCoins", td.rewardCoins(), 0, 500, errors, p + ".rewardCoins"),
                                readInt(ti, "rewardXp", td.rewardXp(), 0, 50000, errors, p + ".rewardXp")
                        ));
                    }
                    tiers = List.copyOf(parsed);
                }
            }
        }
        return new BountyConfig(timeoutSec, meleeMult, gunMult, hsMult, tiers);
    }

    private static AirdropConfig parseAirdrop(JsonObject root, AirdropConfig def, List<String> errors) {
        JsonObject o = getObj(root, "airdrop");
        if (o == null) return def;
        return new AirdropConfig(
                readInt(o, "autoIntervalMin", def.autoIntervalMin(), 0, 1440, errors, "airdrop.autoIntervalMin"),
                readInt(o, "manualCooldownMin", def.manualCooldownMin(), 0, 1440, errors, "airdrop.manualCooldownMin"),
                readInt(o, "lockedLifetimeMin", def.lockedLifetimeMin(), 1, 120, errors, "airdrop.lockedLifetimeMin"),
                readInt(o, "unlockedLifetimeMin", def.unlockedLifetimeMin(), 1, 60, errors, "airdrop.unlockedLifetimeMin"),
                readDouble(o, "leashSoftDist", def.leashSoftDist(), 4.0, 64.0, errors, "airdrop.leashSoftDist"),
                readDouble(o, "leashHardDist", def.leashHardDist(), 6.0, 96.0, errors, "airdrop.leashHardDist"),
                readDouble(o, "leashMaxYDiff", def.leashMaxYDiff(), 3.0, 64.0, errors, "airdrop.leashMaxYDiff"),
                (float) readDouble(o, "meleeDamageMultiplier", def.meleeDamageMultiplier(), 0.0, 2.0, errors, "airdrop.meleeDamageMultiplier"),
                readInt(o, "maxAttachments", def.maxAttachments(), 0, 5, errors, "airdrop.maxAttachments"),
                readDouble(o, "mythicCoinChance", def.mythicCoinChance(), 0.0, 1.0, errors, "airdrop.mythicCoinChance"),
                readInt(o, "participantCases", def.participantCases(), 0, 50, errors, "airdrop.participantCases"),
                readCoinKey(o, "participantCoin", def.participantCoinKey(), errors, "airdrop.participantCoin"),
                readInt(o, "participantCoins", def.participantCoins(), 0, 100, errors, "airdrop.participantCoins"),
                readDouble(o, "wave1GuardHp", def.wave1GuardHp(), 10.0, 2000.0, errors, "airdrop.wave1GuardHp"),
                readDouble(o, "wave1HeavyHp", def.wave1HeavyHp(), 10.0, 2000.0, errors, "airdrop.wave1HeavyHp"),
                readDouble(o, "wave2MarksmanHp", def.wave2MarksmanHp(), 10.0, 2000.0, errors, "airdrop.wave2MarksmanHp"),
                readDouble(o, "wave2HeavyHp", def.wave2HeavyHp(), 10.0, 2000.0, errors, "airdrop.wave2HeavyHp"),
                readDouble(o, "wave3BossHp", def.wave3BossHp(), 20.0, 5000.0, errors, "airdrop.wave3BossHp"),
                readDouble(o, "wave3GuardHp", def.wave3GuardHp(), 10.0, 2000.0, errors, "airdrop.wave3GuardHp")
        );
    }

    private static KillstreakConfig parseKillstreak(JsonObject root, KillstreakConfig def, List<String> errors) {
        JsonObject o = getObj(root, "killstreak");
        if (o == null) return def;
        return new KillstreakConfig(
                readInt(o, "windowSec", def.windowSec(), 3, 120, errors, "killstreak.windowSec"),
                (float) readDouble(o, "dmgMult5", def.dmgMult5(), 1.0, 3.0, errors, "killstreak.dmgMult5"),
                (float) readDouble(o, "dmgMult10", def.dmgMult10(), 1.0, 3.0, errors, "killstreak.dmgMult10"),
                (float) readDouble(o, "dmgMult20", def.dmgMult20(), 1.0, 4.0, errors, "killstreak.dmgMult20"),
                readDouble(o, "caseDropMult20", def.caseDropMult20(), 1.0, 5.0, errors, "killstreak.caseDropMult20"),
                readDouble(o, "coinChance5", def.coinChance5(), 0.0, 1.0, errors, "killstreak.coinChance5"),
                readDouble(o, "coinChance10", def.coinChance10(), 0.0, 1.0, errors, "killstreak.coinChance10"),
                readDouble(o, "coinChance20", def.coinChance20(), 0.0, 1.0, errors, "killstreak.coinChance20")
        );
    }

    static boolean isItemRegistryPopulated() {
        try {
            return BuiltInRegistries.ITEM.size() > 10;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isEntityRegistryPopulated() {
        try {
            return BuiltInRegistries.ENTITY_TYPE.size() > 10;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static JsonObject getObj(JsonObject parent, String key) {
        if (parent == null || !parent.has(key) || parent.get(key).isJsonNull()) return null;
        return parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : null;
    }

    private static int readInt(JsonObject o, String key, int def, int min, int max, List<String> errors, String path) {
        if (!o.has(key) || o.get(key).isJsonNull()) return def;
        return readIntElement(o.get(key), min, max, errors, path);
    }

    private static int readIntElement(JsonElement el, int min, int max, List<String> errors, String path) {
        try {
            if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
                errors.add(path + " должно быть целым числом");
                return -1;
            }
            double d = el.getAsDouble();
            if (!Double.isFinite(d) || d != Math.rint(d)) {
                errors.add(path + " должно быть целым числом");
                return -1;
            }
            int v = (int) d;
            if (v < min || v > max) {
                errors.add(path + " вне диапазона [" + min + ".." + max + "]: " + v);
                return -1;
            }
            return v;
        } catch (Throwable t) {
            errors.add(path + ": некорректное число");
            return -1;
        }
    }

    private static double readDouble(JsonObject o, String key, double def, double min, double max, List<String> errors, String path) {
        if (!o.has(key) || o.get(key).isJsonNull()) return def;
        try {
            JsonElement el = o.get(key);
            if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
                errors.add(path + " должно быть числом");
                return def;
            }
            double v = el.getAsDouble();
            if (!Double.isFinite(v) || v < min || v > max) {
                errors.add(path + " вне диапазона [" + min + ".." + max + "]: " + v);
                return def;
            }
            return v;
        } catch (Throwable t) {
            errors.add(path + ": некорректное число");
            return def;
        }
    }

    private static String readCoinKey(JsonObject o, String key, String def, List<String> errors, String path) {
        if (!o.has(key) || o.get(key).isJsonNull()) return def;
        try {
            if (!o.get(key).isJsonPrimitive()) {
                errors.add(path + " должен быть строкой (common|rare|legendary|mythic)");
                return def;
            }
            String ck = CoinShopCatalog.coinKeyFromTier(o.get(key).getAsString());
            if (ck == null) {
                errors.add(path + ": неизвестный тир монет '" + o.get(key).getAsString() + "' (нужно: common|rare|legendary|mythic)");
                return def;
            }
            return ck;
        } catch (Throwable t) {
            errors.add(path + ": некорректный тир монет");
            return def;
        }
    }

    private static CoinCost readCoinCost(JsonObject o, String key, CoinCost def, int min, int max, List<String> errors, String path) {
        if (!o.has(key) || o.get(key).isJsonNull()) return def;
        CoinCost c = readCoinCostElement(o.get(key), min, max, errors, path);
        return c != null ? c : def;
    }

    private static CoinCost readCoinCostElement(JsonElement el, int min, int max, List<String> errors, String path) {
        if (!el.isJsonObject()) {
            errors.add(path + " должен быть объектом { \"coin\": \"...\", \"cost\": N }");
            return null;
        }
        JsonObject o = el.getAsJsonObject();
        if (!o.has("coin") || !o.has("cost")) {
            errors.add(path + " должен содержать поля coin и cost");
            return null;
        }
        String ck = readCoinKey(o, "coin", null, errors, path + ".coin");
        int cost = readInt(o, "cost", -1, min, max, errors, path + ".cost");
        if (ck == null || cost < 0) return null;
        return new CoinCost(ck, cost);
    }

    private static BoostSpec readBoost(JsonObject o, String key, BoostSpec def, double valMin, double valMax, List<String> errors, String path) {
        JsonObject b = getObj(o, key);
        if (b == null) return def;
        String ck = readCoinKey(b, "coin", def.coinKey(), errors, path + ".coin");
        int cost = readInt(b, "cost", def.cost(), 1, 1000, errors, path + ".cost");
        int dur = readInt(b, "durationSec", def.durationSec(), 30, 86400, errors, path + ".durationSec");
        double val = readDouble(b, "value", def.value(), valMin, valMax, errors, path + ".value");
        return new BoostSpec(ck, cost, dur, val);
    }

    private static String cleanErr(Throwable t) {
        String msg = t.getMessage();
        return (msg == null || msg.isBlank()) ? t.getClass().getSimpleName() : msg.replace('\n', ' ');
    }

    // ==================== DEFAULTS ====================

    private static BalanceData createDefaults() {
        EconomyConfig econ = new EconomyConfig(
                0.015,
                0.03,
                12,
                new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 8),
                new CoinCost(PlayerCS2Data.VCOIN_RARE, 12),
                new CoinCost(PlayerCS2Data.VCOIN_COMMON, 24),
                List.of(
                        new CoinCaseTier(PlayerCS2Data.VCOIN_COMMON, 24, 1),
                        new CoinCaseTier(PlayerCS2Data.VCOIN_RARE, 8, 1),
                        new CoinCaseTier(PlayerCS2Data.VCOIN_LEGENDARY, 2, 1),
                        new CoinCaseTier(PlayerCS2Data.VCOIN_MYTHIC, 1, 4)
                ),
                6, 7, 8,
                new BoostSpec(PlayerCS2Data.VCOIN_COMMON, 12, 1200, 15.0),
                new BoostSpec(PlayerCS2Data.VCOIN_COMMON, 14, 1200, 0.25),
                new BoostSpec(PlayerCS2Data.VCOIN_RARE, 8, 1800, 2.0),
                new BoostSpec(PlayerCS2Data.VCOIN_RARE, 6, 1200, 2.0),
                new CoinCost(PlayerCS2Data.VCOIN_COMMON, 8),
                new CoinCost(PlayerCS2Data.VCOIN_RARE, 8),
                25,
                new CoinCost(PlayerCS2Data.VCOIN_RARE, 12)
        );

        Map<String, CoinCost> gunDefs = new LinkedHashMap<>();
        gunDefs.put("PISTOL", new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 10));
        gunDefs.put("HEAVY_PISTOL", new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 14));
        gunDefs.put("SMG", new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 15));
        gunDefs.put("SHOTGUN", new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 18));
        gunDefs.put("AR", new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 4));
        gunDefs.put("LMG", new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 6));
        gunDefs.put("SR", new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 6));
        gunDefs.put("HEAVY_SR", new CoinCost(PlayerCS2Data.VCOIN_MYTHIC, 10));
        GunPriceConfig gunPrices = new GunPriceConfig(Map.copyOf(gunDefs), Map.of());

        Map<String, CoinCost> attDefs = new LinkedHashMap<>();
        attDefs.put("SCOPE_OPTIC", new CoinCost(PlayerCS2Data.VCOIN_RARE, 5));
        attDefs.put("SCOPE_SIGHT", new CoinCost(PlayerCS2Data.VCOIN_COMMON, 14));
        attDefs.put("MUZZLE_SILENCER", new CoinCost(PlayerCS2Data.VCOIN_RARE, 6));
        attDefs.put("MUZZLE_OTHER", new CoinCost(PlayerCS2Data.VCOIN_COMMON, 12));
        attDefs.put("MAG_T3", new CoinCost(PlayerCS2Data.VCOIN_RARE, 10));
        attDefs.put("MAG_T2", new CoinCost(PlayerCS2Data.VCOIN_RARE, 6));
        attDefs.put("MAG_T1", new CoinCost(PlayerCS2Data.VCOIN_COMMON, 14));
        attDefs.put("GRIP_LAUNCHER", new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 8));
        attDefs.put("GRIP_OTHER", new CoinCost(PlayerCS2Data.VCOIN_COMMON, 12));
        attDefs.put("LASER", new CoinCost(PlayerCS2Data.VCOIN_COMMON, 14));
        attDefs.put("STOCK", new CoinCost(PlayerCS2Data.VCOIN_COMMON, 12));
        AttachmentPriceConfig attPrices = new AttachmentPriceConfig(Map.copyOf(attDefs), Map.of());

        Map<String, Integer> bossCases = new LinkedHashMap<>();
        bossCases.put("minecraft:ender_dragon", 3);
        bossCases.put("minecraft:wither", 2);
        bossCases.put("minecraft:warden", 2);
        bossCases.put("minecraft:elder_guardian", 1);
        bossCases.put("cataclysm:ignis", 2);
        bossCases.put("cataclysm:netherite_monstrosity", 2);
        bossCases.put("cataclysm:the_harbinger", 2);
        bossCases.put("cataclysm:ender_guardian", 2);
        bossCases.put("cataclysm:the_leviathan", 2);
        bossCases.put("cataclysm:ancient_remnant", 2);
        bossCases.put("cataclysm:maledictus", 2);
        bossCases.put("cataclysm:scylla", 2);
        bossCases.put("cataclysm:ender_golem", 1);
        bossCases.put("cataclysm:ignited_revenant", 1);
        bossCases.put("cataclysm:ignited_berserker", 1);
        bossCases.put("cataclysm:the_prowler", 1);
        bossCases.put("cataclysm:coral_golem", 1);
        bossCases.put("cataclysm:coralssus", 1);
        bossCases.put("cataclysm:kobolediator", 1);
        bossCases.put("cataclysm:wadjet", 1);
        bossCases.put("cataclysm:aptrgangr", 1);
        bossCases.put("cataclysm:clawdian", 1);
        bossCases.put("cataclysm:amethyst_crab", 1);
        bossCases.put("mowziesmobs:ferrous_wroughtnaut", 1);
        bossCases.put("mowziesmobs:frostmaw", 1);
        bossCases.put("mowziesmobs:umvuthi", 1);
        bossCases.put("mowziesmobs:sculptor", 1);
        bossCases.put("mowziesmobs:naga", 1);
        bossCases.put("born_in_chaos_v1:lord_pumpkinhead", 1);
        bossCases.put("born_in_chaos_v1:lord_pumpkinhead_head", 1);
        bossCases.put("born_in_chaos_v1:lord_pumpkinhead_withouta_horse", 1);
        bossCases.put("born_in_chaos_v1:sir_pumpkinhead", 1);
        bossCases.put("born_in_chaos_v1:sir_pumpkinhead_without_horse", 1);
        bossCases.put("born_in_chaos_v1:krampus", 1);
        bossCases.put("born_in_chaos_v1:lifestealer_true_form", 1);
        bossCases.put("born_in_chaos_v1:supreme_bonescaller", 1);
        bossCases.put("born_in_chaos_v1:supreme_bonescaller_stage_2", 1);
        bossCases.put("born_in_chaos_v1:supreme_bonescaller_not_despawn", 1);
        bossCases.put("born_in_chaos_v1:senor_pumpkin", 1);
        bossCases.put("born_in_chaos_v1:fallen_chaos_knight", 1);
        bossCases.put("born_in_chaos_v1:missioner", 1);
        bossCases.put("born_in_chaos_v1:nightmare_stalker", 1);

        Map<String, CoinCost> bossCoins = new LinkedHashMap<>();
        CoinCost leg1 = new CoinCost(PlayerCS2Data.VCOIN_LEGENDARY, 1);
        CoinCost rare2 = new CoinCost(PlayerCS2Data.VCOIN_RARE, 2);
        CoinCost rare1 = new CoinCost(PlayerCS2Data.VCOIN_RARE, 1);
        bossCoins.put("minecraft:ender_dragon", leg1);
        bossCoins.put("cataclysm:ignis", leg1);
        bossCoins.put("cataclysm:netherite_monstrosity", leg1);
        bossCoins.put("cataclysm:the_harbinger", leg1);
        bossCoins.put("cataclysm:ender_guardian", leg1);
        bossCoins.put("cataclysm:the_leviathan", leg1);
        bossCoins.put("cataclysm:ancient_remnant", leg1);
        bossCoins.put("cataclysm:maledictus", leg1);
        bossCoins.put("cataclysm:scylla", leg1);
        bossCoins.put("minecraft:wither", rare2);
        bossCoins.put("minecraft:warden", rare2);
        bossCoins.put("mowziesmobs:ferrous_wroughtnaut", rare1);
        bossCoins.put("mowziesmobs:frostmaw", rare1);
        bossCoins.put("mowziesmobs:umvuthi", rare1);
        bossCoins.put("mowziesmobs:sculptor", rare1);
        bossCoins.put("born_in_chaos_v1:lord_pumpkinhead", rare1);
        bossCoins.put("born_in_chaos_v1:lord_pumpkinhead_head", rare1);
        bossCoins.put("born_in_chaos_v1:lord_pumpkinhead_withouta_horse", rare1);
        bossCoins.put("born_in_chaos_v1:krampus", rare1);
        BossDropsConfig bossDrops = new BossDropsConfig(Map.copyOf(bossCases), Map.copyOf(bossCoins));

        BountyConfig bounty = new BountyConfig(
                480, 0.25f, 1.35f, 1.5f,
                List.of(
                        new BountyTierConfig(1, "Наёмник", 300, PlayerCS2Data.VCOIN_COMMON, 2,
                                150.0, 10.0, 3.0, 9.0, 0.32, 1, 60.0,
                                2, 7, 6.5, 2.0f, 4.0f,
                                1, PlayerCS2Data.VCOIN_COMMON, 3, 200),
                        new BountyTierConfig(2, "Каратель", 720, PlayerCS2Data.VCOIN_RARE, 1,
                                300.0, 14.0, 6.0, 13.0, 0.35, 2, 90.0,
                                3, 6, 8.5, 3.5f, 6.0f,
                                2, PlayerCS2Data.VCOIN_RARE, 1, 500),
                        new BountyTierConfig(3, "Ликвидация", 1500, PlayerCS2Data.VCOIN_LEGENDARY, 1,
                                550.0, 18.0, 10.0, 18.0, 0.38, 3, 120.0,
                                4, 5, 10.5, 5.0f, 8.5f,
                                4, PlayerCS2Data.VCOIN_LEGENDARY, 1, 1200)
                )
        );

        AirdropConfig airdrop = new AirdropConfig(
                90, 20, 15, 5,
                14.0, 22.0, 10.0,
                0.25f, 2, 0.35,
                2, PlayerCS2Data.VCOIN_RARE, 2,
                120.0, 140.0, 150.0, 180.0, 420.0, 160.0
        );

        KillstreakConfig killstreak = new KillstreakConfig(
                15, 1.10f, 1.18f, 1.25f, 1.5, 0.02, 0.05, 0.10
        );

        return new BalanceData(econ, gunPrices, attPrices, bossDrops, bounty, airdrop, killstreak);
    }
}
