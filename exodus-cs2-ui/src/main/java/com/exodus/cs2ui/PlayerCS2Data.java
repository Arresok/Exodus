package com.exodus.cs2ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.minechestplate.mcpskins.api.RevokeSource;
import org.minechestplate.mcpskins.skin.SkinAttachment;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class PlayerCS2Data {
    public static final String ROOT_TAG = "exodus_cs2";
    public static final String COIN_COMMON = "kubejs:coin_common";
    public static final String COIN_RARE = "kubejs:coin_rare";
    public static final String COIN_LEGENDARY = "kubejs:coin_legendary";
    public static final String COIN_MYTHIC = "kubejs:coin_mythic";

    public static final String VCOIN_COMMON = "vCoinCommon";
    public static final String VCOIN_RARE = "vCoinRare";
    public static final String VCOIN_LEGENDARY = "vCoinLegendary";
    public static final String VCOIN_MYTHIC = "vCoinMythic";

    private static final long MAX_BOOST_MS = 2L * 60L * 60L * 1000L; // 2 hours cap

    private PlayerCS2Data() {}

    public static CompoundTag getOrCreate(ServerPlayer player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(ROOT_TAG, Tag.TAG_COMPOUND)) {
            persistent.put(ROOT_TAG, new CompoundTag());
        }
        return persistent.getCompound(ROOT_TAG);
    }

    public static String gunHsKey(String gunId) {
        return "cs2_hs_" + String.valueOf(gunId).replaceAll("[^a-z0-9_]", "_");
    }

    public static int getGunKills(ServerPlayer player, String gunId) {
        return player.getPersistentData().getInt(SkinCatalog.gunKey(gunId));
    }

    public static int getGunHeadshots(ServerPlayer player, String gunId) {
        return player.getPersistentData().getInt(gunHsKey(gunId));
    }

    public static int incrementGunKills(ServerPlayer player, String gunId) {
        return addGunKills(player, gunId, 1);
    }

    public static int addGunKills(ServerPlayer player, String gunId, int amount) {
        if (amount <= 0) return getGunKills(player, gunId);
        CompoundTag p = player.getPersistentData();
        String key = SkinCatalog.gunKey(gunId);
        int kills = p.getInt(key) + amount;
        p.putInt(key, kills);

        CompoundTag data = getOrCreate(player);
        data.putInt("totalGunKills", data.getInt("totalGunKills") + amount);
        return kills;
    }

    public static void incrementHeadshots(ServerPlayer player) {
        CompoundTag data = getOrCreate(player);
        data.putInt("totalHeadshots", data.getInt("totalHeadshots") + 1);
    }

    public static void incrementGunHeadshots(ServerPlayer player, String gunId) {
        CompoundTag p = player.getPersistentData();
        String key = gunHsKey(gunId);
        p.putInt(key, p.getInt(key) + 1);
        incrementHeadshots(player);
    }

    public static boolean isKillFxEnabled(ServerPlayer player) {
        return !getOrCreate(player).getBoolean("killFxDisabled");
    }

    public static void setKillFxEnabled(ServerPlayer player, boolean enabled) {
        getOrCreate(player).putBoolean("killFxDisabled", !enabled);
    }

    public static boolean isHeadshotSoundEnabled(ServerPlayer player) {
        return getOrCreate(player).getBoolean("hsSoundEnabled");
    }

    public static void setHeadshotSoundEnabled(ServerPlayer player, boolean enabled) {
        getOrCreate(player).putBoolean("hsSoundEnabled", enabled);
    }

    // ---- Combat Boosts ----
    public static int getBoostRemainingSec(ServerPlayer player, String boostId) {
        long expiry = getOrCreate(player).getLong("boost_" + boostId);
        long now = System.currentTimeMillis();
        if (expiry <= now) return 0;
        return (int) Math.min(Integer.MAX_VALUE, (expiry - now + 999L) / 1000L);
    }

    public static boolean isBoostActive(ServerPlayer player, String boostId) {
        return getOrCreate(player).getLong("boost_" + boostId) > System.currentTimeMillis();
    }

    public static void activateBoost(ServerPlayer player, String boostId, int durationSec) {
        CompoundTag data = getOrCreate(player);
        long now = System.currentTimeMillis();
        long cur = Math.max(now, data.getLong("boost_" + boostId));
        long next = Math.min(now + MAX_BOOST_MS, cur + durationSec * 1000L);
        data.putLong("boost_" + boostId, next);
    }

    // ---- Bounty Cooldowns & Counters ----
    public static int getBountyCooldownSec(ServerPlayer player, int tier) {
        long expiry = getOrCreate(player).getLong("bountyCd_" + tier);
        long now = System.currentTimeMillis();
        if (expiry <= now) return 0;
        return (int) Math.min(Integer.MAX_VALUE, (expiry - now + 999L) / 1000L);
    }

    public static void setBountyCooldownSec(ServerPlayer player, int tier, int durationSec) {
        long next = durationSec <= 0 ? 0L : System.currentTimeMillis() + durationSec * 1000L;
        getOrCreate(player).putLong("bountyCd_" + tier, next);
    }

    public static void resetAllBountyCooldowns(ServerPlayer player) {
        CompoundTag data = getOrCreate(player);
        data.putLong("bountyCd_1", 0L);
        data.putLong("bountyCd_2", 0L);
        data.putLong("bountyCd_3", 0L);
    }

    public static void incrementCounter(ServerPlayer player, String key, int delta) {
        CompoundTag data = getOrCreate(player);
        data.putInt(key, data.getInt(key) + delta);
    }

    public static int getCases(ServerPlayer player) {
        return getOrCreate(player).getInt("cases");
    }

    public static void addCases(ServerPlayer player, int amount, String sourceCounterKey) {
        if (amount <= 0) return;
        CompoundTag data = getOrCreate(player);
        data.putInt("cases", data.getInt("cases") + amount);
        if (sourceCounterKey != null && !sourceCounterKey.isEmpty()) {
            data.putInt(sourceCounterKey, data.getInt(sourceCounterKey) + amount);
        }
    }

    public static boolean consumeCase(ServerPlayer player) {
        CompoundTag data = getOrCreate(player);
        int cur = data.getInt("cases");
        if (cur <= 0) return false;
        data.putInt("cases", cur - 1);
        data.putInt("casesOpened", data.getInt("casesOpened") + 1);
        return true;
    }

    public static int getVirtualCoin(ServerPlayer player, String key) {
        return getOrCreate(player).getInt(key);
    }

    public static void addVirtualCoin(ServerPlayer player, String key, int amount) {
        if (amount <= 0) return;
        CompoundTag data = getOrCreate(player);
        data.putInt(key, data.getInt(key) + amount);
    }

    public static boolean consumeVirtualCoin(ServerPlayer player, String key, int amount) {
        if (amount <= 0) return false;
        CompoundTag data = getOrCreate(player);
        int cur = data.getInt(key);
        if (cur < amount) return false;
        data.putInt(key, cur - amount);
        return true;
    }

    public static String coinItemId(String vKey) {
        if (VCOIN_COMMON.equals(vKey)) return COIN_COMMON;
        if (VCOIN_RARE.equals(vKey)) return COIN_RARE;
        if (VCOIN_LEGENDARY.equals(vKey)) return COIN_LEGENDARY;
        if (VCOIN_MYTHIC.equals(vKey)) return COIN_MYTHIC;
        return COIN_COMMON;
    }

    public static String coinNameFull(String vKey) {
        if (VCOIN_COMMON.equals(vKey)) return "Обычные монеты";
        if (VCOIN_RARE.equals(vKey)) return "Редкие монеты";
        if (VCOIN_LEGENDARY.equals(vKey)) return "Легендарные монеты";
        if (VCOIN_MYTHIC.equals(vKey)) return "Мифические монеты";
        return "Монеты";
    }

    public static String formatCoinsRu(String vKey, int amount) {
        int m100 = Math.abs(amount) % 100;
        int m10 = Math.abs(amount) % 10;
        String sg, few, many;
        if (VCOIN_COMMON.equals(vKey)) {
            sg = "Обычная"; few = "Обычные"; many = "Обычных";
        } else if (VCOIN_RARE.equals(vKey)) {
            sg = "Редкая"; few = "Редкие"; many = "Редких";
        } else if (VCOIN_LEGENDARY.equals(vKey)) {
            sg = "Легендарная"; few = "Легендарные"; many = "Легендарных";
        } else if (VCOIN_MYTHIC.equals(vKey)) {
            sg = "Мифическая"; few = "Мифические"; many = "Мифических";
        } else {
            sg = "монета"; few = "монеты"; many = "монет";
        }
        String word;
        if (m100 >= 11 && m100 <= 14) word = many;
        else if (m10 == 1) word = sg;
        else if (m10 >= 2 && m10 <= 4) word = few;
        else word = many;
        return amount + " " + word;
    }

    public static String coinShortRu(String vKey) {
        return coinNameFull(vKey);
    }

    public static int[] depositAllPhysicalCoins(ServerPlayer player) {
        String[] itemIds = {COIN_COMMON, COIN_RARE, COIN_LEGENDARY, COIN_MYTHIC};
        String[] vKeys = {VCOIN_COMMON, VCOIN_RARE, VCOIN_LEGENDARY, VCOIN_MYTHIC};
        int[] deposited = new int[4];
        for (int i = 0; i < 4; i++) {
            int cnt = countItem(player, itemIds[i]);
            if (cnt > 0 && consumeItem(player, itemIds[i], cnt)) {
                addVirtualCoin(player, vKeys[i], cnt);
                deposited[i] = cnt;
            }
        }
        return deposited;
    }

    public static int revokeAllCs2Skins(ServerPlayer player) {
        int removed = 0;
        SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
        for (SkinCatalog.SkinInfo s : catalog.allCs2Skins()) {
            if (SkinAttachment.hasSkin(player, s.id())) {
                if (SkinAttachment.revokeSkin(player, s.id(), RevokeSource.API)) {
                    removed++;
                }
            }
        }
        CompoundTag data = getOrCreate(player);
        data.put("recentDrops", new ListTag());
        data.putInt("casesOpened", 0);
        return removed;
    }

    public static void applyOneTimeCs2Reset(ServerPlayer player) {
        CompoundTag data = getOrCreate(player);
        if (data.getBoolean("cs2ResetV1")) return;
        int removed = revokeAllCs2Skins(player);
        data.putBoolean("cs2ResetV1", true);
        if (removed > 0) {
            player.sendSystemMessage(Component.literal(
                    "§a[CS2] §fВаши старые CS2-скины сброшены (§e" + removed
                            + " шт.§f) из-за перехода на личную систему кейсов. Кейсы за вашу статистику начислены заново — откройте на §a[K]§f!"
            ));
        }
    }

    public static void recordRecentDrop(ServerPlayer player, String skinId) {
        CompoundTag data = getOrCreate(player);
        ListTag list = data.contains("recentDrops", Tag.TAG_LIST)
                ? data.getList("recentDrops", Tag.TAG_STRING)
                : new ListTag();
        List<String> updated = new ArrayList<>();
        updated.add(skinId);
        for (int i = 0; i < list.size() && updated.size() < 12; i++) {
            updated.add(list.getString(i));
        }
        ListTag out = new ListTag();
        for (String s : updated) out.add(StringTag.valueOf(s));
        data.put("recentDrops", out);
    }

    public static Set<String> getClaimedMilestones(ServerPlayer player) {
        CompoundTag data = getOrCreate(player);
        Set<String> set = new LinkedHashSet<>();
        if (data.contains("claimedMilestones", Tag.TAG_LIST)) {
            ListTag list = data.getList("claimedMilestones", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                set.add(list.getString(i));
            }
        }
        return set;
    }

    private static void saveClaimedMilestones(ServerPlayer player, Set<String> set) {
        ListTag list = new ListTag();
        for (String s : set) list.add(StringTag.valueOf(s));
        getOrCreate(player).put("claimedMilestones", list);
    }

    public static boolean checkAndGrantMilestones(ServerPlayer player) {
        ServerStatsCounter stats = player.getStats();
        Set<String> claimed = getClaimedMilestones(player);
        int gainedTotal = 0;

        for (StatMilestones.Category cat : StatMilestones.CATEGORIES) {
            int val = stats.getValue(Stats.CUSTOM.get(cat.stat()));
            for (StatMilestones.Tier tier : cat.tiers()) {
                if (val >= tier.target() && !claimed.contains(tier.key())) {
                    claimed.add(tier.key());
                    gainedTotal += tier.rewardCases();
                    player.sendSystemMessage(Component.literal(
                            "§a★ [Статистика] §fДостижение «" + cat.titleRu() + " — " + tier.shortLabel()
                                    + "»! Начислено §a+" + tier.rewardCases() + " " + pluralCases(tier.rewardCases())
                                    + " §7(открой на [K])"
                    ));
                }
            }
        }

        if (gainedTotal > 0) {
            saveClaimedMilestones(player, claimed);
            addCases(player, gainedTotal, "casesFromStats");
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.15f);
            return true;
        }
        return false;
    }

    public static String pluralCases(int n) {
        int m100 = Math.abs(n) % 100;
        int m10 = Math.abs(n) % 10;
        if (m100 >= 11 && m100 <= 14) return "кейсов";
        if (m10 == 1) return "кейс";
        if (m10 >= 2 && m10 <= 4) return "кейса";
        return "кейсов";
    }

    public static int countItem(ServerPlayer player, String itemId) {
        Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId)).orElse(null);
        if (item == null) return 0;
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && st.is(item)) {
                total += st.getCount();
            }
        }
        return total;
    }

    public static boolean consumeItem(ServerPlayer player, String itemId, int amount) {
        Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId)).orElse(null);
        if (item == null || countItem(player, itemId) < amount) return false;
        Inventory inv = player.getInventory();
        int left = amount;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && st.is(item)) {
                int take = Math.min(left, st.getCount());
                st.shrink(take);
                left -= take;
            }
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        player.inventoryMenu.broadcastChanges();
    }

    public static ItemStack findHeldGunStack(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty() && IGun.getIGunOrNull(main) != null) return main;
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && IGun.getIGunOrNull(off) != null) return off;
        return ItemStack.EMPTY;
    }

    public static String buildSyncJson(ServerPlayer player) {
        CompoundTag data = getOrCreate(player);
        SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
        ServerStatsCounter stats = player.getStats();

        JsonObject root = new JsonObject();
        root.addProperty("cases", data.getInt("cases"));
        root.addProperty("casesOpened", data.getInt("casesOpened"));
        root.addProperty("casesFromBosses", data.getInt("casesFromBosses"));
        root.addProperty("casesFromMobs", data.getInt("casesFromMobs"));
        root.addProperty("casesFromStats", data.getInt("casesFromStats"));
        root.addProperty("casesFromContracts", data.getInt("casesFromContracts"));
        root.addProperty("casesFromBounties", data.getInt("casesFromBounties"));
        root.addProperty("contractsCompleted", data.getInt("contractsCompleted"));
        root.addProperty("bountiesCompleted", data.getInt("bountiesCompleted"));
        root.addProperty("totalHeadshots", data.getInt("totalHeadshots"));
        root.addProperty("killFxEnabled", isKillFxEnabled(player));

        int sumKills = 0;
        JsonObject gunKills = new JsonObject();
        JsonObject gunHeadshots = new JsonObject();
        for (SkinCatalog.GunInfo g : catalog.guns()) {
            int k = getGunKills(player, g.gunId());
            if (k > 0) {
                gunKills.addProperty(g.gunId(), k);
                sumKills += k;
            }
            int hs = getGunHeadshots(player, g.gunId());
            if (hs > 0) {
                gunHeadshots.addProperty(g.gunId(), hs);
            }
        }
        int totalKills = Math.max(data.getInt("totalGunKills"), sumKills);
        root.addProperty("totalGunKills", totalKills);
        root.add("gunKills", gunKills);
        root.add("gunHeadshots", gunHeadshots);

        JsonObject statVals = new JsonObject();
        for (StatMilestones.Category cat : StatMilestones.CATEGORIES) {
            statVals.addProperty(cat.id(), stats.getValue(Stats.CUSTOM.get(cat.stat())));
        }
        root.add("statValues", statVals);

        JsonArray claimedArr = new JsonArray();
        for (String key : getClaimedMilestones(player)) {
            claimedArr.add(key);
        }
        root.add("claimedMilestones", claimedArr);

        JsonArray recentArr = new JsonArray();
        if (data.contains("recentDrops", Tag.TAG_LIST)) {
            ListTag rList = data.getList("recentDrops", Tag.TAG_STRING);
            for (int i = 0; i < rList.size(); i++) {
                recentArr.add(rList.getString(i));
            }
        }
        root.add("recentDrops", recentArr);

        JsonObject coins = new JsonObject();
        coins.addProperty("common", countItem(player, COIN_COMMON));
        coins.addProperty("rare", countItem(player, COIN_RARE));
        coins.addProperty("legendary", countItem(player, COIN_LEGENDARY));
        coins.addProperty("mythic", countItem(player, COIN_MYTHIC));
        root.add("coins", coins);

        JsonObject vCoins = new JsonObject();
        vCoins.addProperty("common", data.getInt(VCOIN_COMMON));
        vCoins.addProperty("rare", data.getInt(VCOIN_RARE));
        vCoins.addProperty("legendary", data.getInt(VCOIN_LEGENDARY));
        vCoins.addProperty("mythic", data.getInt(VCOIN_MYTHIC));
        root.add("vCoins", vCoins);

        int ownedCs2 = 0;
        JsonArray unlockedArr = new JsonArray();
        for (SkinCatalog.SkinInfo s : catalog.allWeaponSkins()) {
            if (SkinAttachment.hasSkin(player, s.id())) {
                unlockedArr.add(s.id());
                if (s.isCs2()) ownedCs2++;
            }
        }
        root.add("unlockedSkins", unlockedArr);
        root.addProperty("ownedCs2Count", ownedCs2);

        // Combat boosts remaining seconds
        JsonObject boosts = new JsonObject();
        boosts.addProperty("stim", getBoostRemainingSec(player, "stim"));
        boosts.addProperty("ammo_saver", getBoostRemainingSec(player, "ammo_saver"));
        boosts.addProperty("double_kills", getBoostRemainingSec(player, "double_kills"));
        boosts.addProperty("hunter_heal", getBoostRemainingSec(player, "hunter_heal"));
        root.add("boosts", boosts);

        // Held gun info for Shop services
        JsonObject heldGun = new JsonObject();
        ItemStack heldStack = findHeldGunStack(player);
        if (!heldStack.isEmpty()) {
            String gid = TACZSkinHelper.getGunId(heldStack);
            if (gid != null && !gid.isBlank()) {
                SkinCatalog.GunInfo gi = catalog.gunById().get(gid);
                String dName = gi != null ? gi.displayName() : gid;
                boolean hasAmmo = false;
                try {
                    ResourceLocation rl = ResourceLocation.tryParse(gid);
                    if (rl != null) {
                        Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(rl);
                        hasAmmo = opt.isPresent() && opt.get().getGunData().getAmmoId() != null;
                    }
                } catch (Throwable ignored) {
                }
                heldGun.addProperty("gunId", gid);
                heldGun.addProperty("displayName", dName);
                heldGun.addProperty("hasAmmo", hasAmmo);
            }
        }
        root.add("heldGun", heldGun);

        // Contracts, Bounties, Black Market, Dynamic Coin Shop & Airdrop
        root.add("contracts", ContractManager.toJson(player));
        root.add("bounty", BountyManager.toJson(player));
        root.add("blackMarket", ShopManager.blackMarketToJson(player));
        root.add("coinShop", CoinShopCatalog.toJson());
        root.add("buyback", BuybackCatalog.toJson());
        root.add("balance", ExodusBalanceConfig.toClientSyncJson(ExodusBalanceConfig.current()));
        root.add("loadout", LoadoutManager.toSyncJson(player));
        root.add("airdrop", AirdropManager.toJson());
        root.addProperty("hsSoundEnabled", isHeadshotSoundEnabled(player));
        root.addProperty("voidPortalUnlocked", VoidPortalManager.isUnlocked(player));

        return root.toString();
    }
}
