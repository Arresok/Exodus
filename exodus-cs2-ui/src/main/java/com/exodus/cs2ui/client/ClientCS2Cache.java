package com.exodus.cs2ui.client;

import com.exodus.cs2ui.BuybackCatalog;
import com.exodus.cs2ui.CoinShopCatalog;
import com.exodus.cs2ui.ExodusBalanceConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ClientCS2Cache {
    public record ContractEntry(
            int index,
            boolean weekly,
            String type,
            String weaponClass,
            String title,
            int target,
            int progress,
            int rewardCases,
            String rewardCoinKey,
            int rewardCoins,
            int rewardXp,
            boolean claimed
    ) {
        public boolean ready() { return !claimed && progress >= target; }
    }

    public record BlackMarketSlot(
            int slot,
            String skinId,
            String rarity,
            String coinKey,
            int cost,
            boolean bought
    ) {}

    public record LoadoutSlotInfo(
            boolean empty,
            boolean drawn,
            String itemId,
            String gunId,
            String skinId,
            String name
    ) {
        public static final LoadoutSlotInfo EMPTY = new LoadoutSlotInfo(true, false, "", "", "", "");
    }

    public static int cases = 0;
    public static int casesOpened = 0;
    public static int casesFromBosses = 0;
    public static int casesFromMobs = 0;
    public static int casesFromStats = 0;
    public static int casesFromContracts = 0;
    public static int casesFromBounties = 0;
    public static int contractsCompleted = 0;
    public static int bountiesCompleted = 0;
    public static int totalGunKills = 0;
    public static int totalHeadshots = 0;
    public static int ownedCs2Count = 0;
    public static boolean killFxEnabled = true;
    public static boolean hsSoundEnabled = false;
    public static boolean voidPortalUnlocked = false;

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

    // Active bounty & cooldowns (live ticked from lastSyncMs)
    public static long lastSyncMs = 0L;
    public static boolean bountyActive = false;
    public static int bountyTier = 0;
    public static String bountyName = "";
    public static String bountyMutator = "";
    public static int bountySecLeftSynced = 0;
    public static final int[] bountyCooldownsSynced = new int[3];

    // Active Airdrop & cooldown
    public static boolean airdropActive = false;
    public static int airdropX = 0;
    public static int airdropY = 0;
    public static int airdropZ = 0;
    public static int airdropWave = 0;
    public static boolean airdropUnlocked = false;
    public static boolean airdropClearing = false;
    public static int airdropGuardsLeft = 0;
    public static int airdropSecLeftSynced = 0;
    public static int airdropCallCdSynced = 0;

    // Held gun info for shop services
    public static String heldGunId = "";
    public static String heldGunName = "";
    public static boolean heldGunHasAmmo = false;

    public static final Map<String, Integer> gunKills = new HashMap<>();
    public static final Map<String, Integer> gunHeadshots = new HashMap<>();
    public static final Map<String, Integer> statValues = new HashMap<>();
    public static final Set<String> claimedMilestones = new HashSet<>();
    public static final List<String> recentDrops = new ArrayList<>();
    public static final Set<String> unlockedSkins = new HashSet<>();
    public static final List<ContractEntry> contracts = new ArrayList<>();
    public static final List<BlackMarketSlot> blackMarketSlots = new ArrayList<>();
    public static final List<CoinShopCatalog.Offer> coinShopOffers = new ArrayList<>();
    public static final List<BuybackCatalog.BuybackOffer> buybackOffers = new ArrayList<>();
    public static ExodusBalanceConfig.BalanceData balance = ExodusBalanceConfig.defaults();

    // Tactical Loadout & Ammo Box cache
    public static int loadoutDrawnSlot = -1;
    public static boolean loadoutHudEnabled = true;
    public static final LoadoutSlotInfo[] loadoutSlots = {
            LoadoutSlotInfo.EMPTY, LoadoutSlotInfo.EMPTY, LoadoutSlotInfo.EMPTY
    };
    public static boolean ammoBoxAllCreative = false;
    public static final Map<String, Integer> ammoBoxCounts = new HashMap<>();
    public static final Map<String, Integer> boostRemainingSynced = new HashMap<>();

    private ClientCS2Cache() {}

    public static int totalInventoryCoins() {
        return coinCommon + coinRare + coinLegendary + coinMythic;
    }

    public static int remainingSeconds(int syncedSec) {
        if (syncedSec <= 0 || lastSyncMs <= 0L) return 0;
        long elapsedSec = Math.max(0L, (System.currentTimeMillis() - lastSyncMs) / 1000L);
        return (int) Math.max(0L, syncedSec - elapsedSec);
    }

    public static int getBoostRemainingSec(String boostId) {
        return remainingSeconds(boostRemainingSynced.getOrDefault(boostId, 0));
    }

    public static int getBountyCooldownSec(int tier) {
        if (tier < 1 || tier > 3) return 0;
        return remainingSeconds(bountyCooldownsSynced[tier - 1]);
    }

    public static int getBountySecLeft() {
        return remainingSeconds(bountySecLeftSynced);
    }

    public static int getAirdropSecLeft() {
        return remainingSeconds(airdropSecLeftSynced);
    }

    public static int getAirdropCallCdSec() {
        return remainingSeconds(airdropCallCdSynced);
    }

    public static int countClaimableContracts() {
        int c = 0;
        for (ContractEntry e : contracts) {
            if (e.ready()) c++;
        }
        return c;
    }

    public static List<CoinShopCatalog.Offer> getCoinShopOffers() {
        return coinShopOffers.isEmpty() ? CoinShopCatalog.offers() : coinShopOffers;
    }

    public static List<BuybackCatalog.BuybackOffer> getBuybackOffers() {
        return buybackOffers.isEmpty() ? BuybackCatalog.offers() : buybackOffers;
    }

    public static int getVirtualCoin(String key) {
        if ("vCoinCommon".equals(key)) return vCoinCommon;
        if ("vCoinRare".equals(key)) return vCoinRare;
        if ("vCoinLegendary".equals(key)) return vCoinLegendary;
        if ("vCoinMythic".equals(key)) return vCoinMythic;
        return 0;
    }

    public static int getAmmoBoxCountForGun(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return 0;
        if (ammoBoxAllCreative) return 9999;
        IGun igun = IGun.getIGunOrNull(gunStack);
        if (igun == null) return 0;
        ResourceLocation gid = igun.getGunId(gunStack);
        if (gid == null) return 0;
        try {
            Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(gid);
            if (opt.isPresent() && opt.get().getGunData() != null && opt.get().getGunData().getAmmoId() != null) {
                String aid = opt.get().getGunData().getAmmoId().toString();
                return ammoBoxCounts.getOrDefault(aid, 0);
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    public static void updateFromJson(String json) {
        if (json == null || json.isBlank()) return;
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            lastSyncMs = System.currentTimeMillis();

            cases = getInt(root, "cases");
            casesOpened = getInt(root, "casesOpened");
            casesFromBosses = getInt(root, "casesFromBosses");
            casesFromMobs = getInt(root, "casesFromMobs");
            casesFromStats = getInt(root, "casesFromStats");
            casesFromContracts = getInt(root, "casesFromContracts");
            casesFromBounties = getInt(root, "casesFromBounties");
            contractsCompleted = getInt(root, "contractsCompleted");
            bountiesCompleted = getInt(root, "bountiesCompleted");
            totalGunKills = getInt(root, "totalGunKills");
            totalHeadshots = getInt(root, "totalHeadshots");
            ownedCs2Count = getInt(root, "ownedCs2Count");
            killFxEnabled = !root.has("killFxEnabled") || root.get("killFxEnabled").getAsBoolean();
            hsSoundEnabled = root.has("hsSoundEnabled") && root.get("hsSoundEnabled").getAsBoolean();
            voidPortalUnlocked = root.has("voidPortalUnlocked") && root.get("voidPortalUnlocked").getAsBoolean();

            gunKills.clear();
            if (root.has("gunKills") && root.get("gunKills").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("gunKills").entrySet()) {
                    gunKills.put(e.getKey(), e.getValue().getAsInt());
                }
            }

            gunHeadshots.clear();
            if (root.has("gunHeadshots") && root.get("gunHeadshots").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("gunHeadshots").entrySet()) {
                    gunHeadshots.put(e.getKey(), e.getValue().getAsInt());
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
                for (JsonElement el : root.getAsJsonArray("claimedMilestones")) {
                    claimedMilestones.add(el.getAsString());
                }
            }

            recentDrops.clear();
            if (root.has("recentDrops") && root.get("recentDrops").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("recentDrops")) {
                    recentDrops.add(el.getAsString());
                }
            }

            unlockedSkins.clear();
            if (root.has("unlockedSkins") && root.get("unlockedSkins").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("unlockedSkins")) {
                    unlockedSkins.add(el.getAsString());
                }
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

            boostRemainingSynced.clear();
            if (root.has("boosts") && root.get("boosts").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("boosts").entrySet()) {
                    boostRemainingSynced.put(e.getKey(), e.getValue().getAsInt());
                }
            }

            heldGunId = "";
            heldGunName = "";
            heldGunHasAmmo = false;
            if (root.has("heldGun") && root.get("heldGun").isJsonObject()) {
                JsonObject hg = root.getAsJsonObject("heldGun");
                heldGunId = getStr(hg, "gunId");
                heldGunName = getStr(hg, "displayName");
                heldGunHasAmmo = hg.has("hasAmmo") && hg.get("hasAmmo").getAsBoolean();
            }

            contracts.clear();
            if (root.has("contracts") && root.get("contracts").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("contracts")) {
                    if (!el.isJsonObject()) continue;
                    JsonObject o = el.getAsJsonObject();
                    contracts.add(new ContractEntry(
                            getInt(o, "index"),
                            o.has("weekly") && o.get("weekly").getAsBoolean(),
                            getStr(o, "type"),
                            getStr(o, "weaponClass"),
                            getStr(o, "title"),
                            getInt(o, "target"),
                            getInt(o, "progress"),
                            getInt(o, "rewardCases"),
                            getStr(o, "rewardCoinKey"),
                            getInt(o, "rewardCoins"),
                            getInt(o, "rewardXp"),
                            o.has("claimed") && o.get("claimed").getAsBoolean()
                    ));
                }
            }

            bountyActive = false;
            bountyTier = 0;
            bountyName = "";
            bountyMutator = "";
            bountySecLeftSynced = 0;
            bountyCooldownsSynced[0] = 0;
            bountyCooldownsSynced[1] = 0;
            bountyCooldownsSynced[2] = 0;
            if (root.has("bounty") && root.get("bounty").isJsonObject()) {
                JsonObject b = root.getAsJsonObject("bounty");
                bountyActive = b.has("active") && b.get("active").getAsBoolean();
                bountyTier = getInt(b, "tier");
                bountyName = getStr(b, "name");
                bountyMutator = getStr(b, "mutator");
                bountySecLeftSynced = getInt(b, "secLeft");
                if (b.has("cooldowns") && b.get("cooldowns").isJsonArray()) {
                    JsonArray arr = b.getAsJsonArray("cooldowns");
                    for (int i = 0; i < Math.min(3, arr.size()); i++) {
                        bountyCooldownsSynced[i] = arr.get(i).getAsInt();
                    }
                }
            }

            blackMarketSlots.clear();
            if (root.has("blackMarket") && root.get("blackMarket").isJsonObject()) {
                JsonObject bm = root.getAsJsonObject("blackMarket");
                if (bm.has("slots") && bm.get("slots").isJsonArray()) {
                    for (JsonElement el : bm.getAsJsonArray("slots")) {
                        if (!el.isJsonObject()) continue;
                        JsonObject s = el.getAsJsonObject();
                        blackMarketSlots.add(new BlackMarketSlot(
                                getInt(s, "slot"),
                                getStr(s, "skinId"),
                                getStr(s, "rarity"),
                                getStr(s, "coinKey"),
                                getInt(s, "cost"),
                                s.has("bought") && s.get("bought").getAsBoolean()
                        ));
                    }
                }
            }

            if (root.has("coinShop") && root.get("coinShop").isJsonArray()) {
                coinShopOffers.clear();
                coinShopOffers.addAll(CoinShopCatalog.parseOffersArray(root.getAsJsonArray("coinShop")));
            }

            if (root.has("buyback") && root.get("buyback").isJsonArray()) {
                buybackOffers.clear();
                buybackOffers.addAll(BuybackCatalog.parseOffersArray(root.getAsJsonArray("buyback")));
            }

            if (root.has("balance") && root.get("balance").isJsonObject()) {
                balance = ExodusBalanceConfig.fromClientSyncJson(root.getAsJsonObject("balance"));
            }

            loadoutDrawnSlot = -1;
            loadoutHudEnabled = true;
            loadoutSlots[0] = LoadoutSlotInfo.EMPTY;
            loadoutSlots[1] = LoadoutSlotInfo.EMPTY;
            loadoutSlots[2] = LoadoutSlotInfo.EMPTY;
            ammoBoxAllCreative = false;
            ammoBoxCounts.clear();
            if (root.has("loadout") && root.get("loadout").isJsonObject()) {
                JsonObject lo = root.getAsJsonObject("loadout");
                loadoutDrawnSlot = lo.has("drawnSlot") && !lo.get("drawnSlot").isJsonNull() ? lo.get("drawnSlot").getAsInt() : -1;
                loadoutHudEnabled = !lo.has("hudEnabled") || lo.get("hudEnabled").getAsBoolean();
                ammoBoxAllCreative = lo.has("allCreativeAmmo") && lo.get("allCreativeAmmo").getAsBoolean();
                if (lo.has("slots") && lo.get("slots").isJsonArray()) {
                    JsonArray arr = lo.getAsJsonArray("slots");
                    for (int i = 0; i < Math.min(3, arr.size()); i++) {
                        if (!arr.get(i).isJsonObject()) continue;
                        JsonObject s = arr.get(i).getAsJsonObject();
                        boolean empty = !s.has("empty") || s.get("empty").getAsBoolean();
                        if (empty) {
                            loadoutSlots[i] = LoadoutSlotInfo.EMPTY;
                        } else {
                            loadoutSlots[i] = new LoadoutSlotInfo(
                                    false,
                                    s.has("drawn") && s.get("drawn").getAsBoolean(),
                                    getStr(s, "itemId"),
                                    getStr(s, "gunId"),
                                    getStr(s, "skinId"),
                                    getStr(s, "name")
                            );
                        }
                    }
                }
                if (lo.has("ammoCounts") && lo.get("ammoCounts").isJsonObject()) {
                    for (Map.Entry<String, JsonElement> e : lo.getAsJsonObject("ammoCounts").entrySet()) {
                        ammoBoxCounts.put(e.getKey(), e.getValue().getAsInt());
                    }
                }
            }

            airdropActive = false;
            airdropX = 0;
            airdropY = 0;
            airdropZ = 0;
            airdropWave = 0;
            airdropUnlocked = false;
            airdropClearing = false;
            airdropGuardsLeft = 0;
            airdropSecLeftSynced = 0;
            airdropCallCdSynced = 0;
            if (root.has("airdrop") && root.get("airdrop").isJsonObject()) {
                JsonObject ad = root.getAsJsonObject("airdrop");
                airdropActive = ad.has("active") && ad.get("active").getAsBoolean();
                airdropX = getInt(ad, "x");
                airdropY = getInt(ad, "y");
                airdropZ = getInt(ad, "z");
                airdropWave = getInt(ad, "wave");
                airdropUnlocked = ad.has("unlocked") && ad.get("unlocked").getAsBoolean();
                airdropClearing = ad.has("clearing") && ad.get("clearing").getAsBoolean();
                airdropGuardsLeft = getInt(ad, "guardsLeft");
                airdropSecLeftSynced = getInt(ad, "secLeft");
                airdropCallCdSynced = getInt(ad, "callCooldownSec");
            }
        } catch (Throwable ignored) {
        }
    }

    private static int getInt(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : 0;
    }

    private static String getStr(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    public static int getGunKills(String gunId) {
        return gunKills.getOrDefault(gunId, 0);
    }

    public static int getGunHeadshots(String gunId) {
        return gunHeadshots.getOrDefault(gunId, 0);
    }

    public static int getStatValue(String statId) {
        return statValues.getOrDefault(statId, 0);
    }

    public static boolean isUnlocked(String skinId) {
        return unlockedSkins.contains(skinId);
    }
}
