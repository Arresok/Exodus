package com.exodus.cs2ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class ContractManager {
    private static final String TAG_ROOT = "contractsData";
    public static final int REROLL_COST_COMMON = 2;

    private ContractManager() {}

    private static CompoundTag getRoot(ServerPlayer player) {
        CompoundTag data = PlayerCS2Data.getOrCreate(player);
        if (!data.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            data.put(TAG_ROOT, new CompoundTag());
        }
        return data.getCompound(TAG_ROOT);
    }

    public static void ensureUpToDate(ServerPlayer player) {
        long today = LocalDate.now(ZoneOffset.UTC).toEpochDay();
        long thisWeek = today / 7L;
        CompoundTag root = getRoot(player);

        ListTag list = root.contains("list", Tag.TAG_LIST)
                ? root.getList("list", Tag.TAG_COMPOUND)
                : new ListTag();

        boolean needDaily = !root.contains("dailyDay") || root.getLong("dailyDay") != today || list.size() < 3;
        boolean needWeekly = !root.contains("weeklyWeek") || root.getLong("weeklyWeek") != thisWeek || list.size() < 4;

        if (!needDaily && !needWeekly) return;

        CompoundTag[] slots = new CompoundTag[4];
        for (int i = 0; i < Math.min(4, list.size()); i++) {
            slots[i] = list.getCompound(i);
        }

        if (needDaily) {
            List<WeaponClasses.WeaponClass> pool = new ArrayList<>();
            Collections.addAll(pool, WeaponClasses.WeaponClass.values());
            Collections.shuffle(pool, ThreadLocalRandom.current());

            slots[0] = makeDailyKills(pool.get(0), 20, 35, 1, PlayerCS2Data.VCOIN_COMMON, 3, 150);
            slots[1] = makeDailyHeadshots(pool.get(1), 8, 14, 1, PlayerCS2Data.VCOIN_COMMON, 4, 200);
            if (ThreadLocalRandom.current().nextBoolean()) {
                slots[2] = makeDailyKills(pool.get(2), 25, 40, 1, PlayerCS2Data.VCOIN_RARE, 1, 250);
            } else {
                slots[2] = makeDailyBounty(1, 1, PlayerCS2Data.VCOIN_RARE, 1, 250);
            }
            root.putLong("dailyDay", today);
        }

        if (needWeekly || slots[3] == null) {
            slots[3] = makeWeekly();
            root.putLong("weeklyWeek", thisWeek);
        }

        ListTag out = new ListTag();
        for (int i = 0; i < 4; i++) {
            out.add(slots[i] != null ? slots[i] : makeDailyBounty(1, 1, PlayerCS2Data.VCOIN_RARE, 1, 250));
        }
        root.put("list", out);
    }

    private static CompoundTag makeContract(String id, boolean weekly, String type, String weaponClass,
                                            String title, int target, int rewardCases,
                                            String coinKey, int rewardCoins, int rewardXp) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putBoolean("weekly", weekly);
        t.putString("type", type);
        t.putString("weaponClass", weaponClass);
        t.putString("title", title);
        t.putInt("target", target);
        t.putInt("progress", 0);
        t.putInt("rewardCases", rewardCases);
        t.putString("rewardCoinKey", coinKey);
        t.putInt("rewardCoins", rewardCoins);
        t.putInt("rewardXp", rewardXp);
        t.putBoolean("claimed", false);
        return t;
    }

    private static CompoundTag makeDailyKills(WeaponClasses.WeaponClass wc, int min, int max,
                                              int cases, String coinKey, int coins, int xp) {
        int target = ThreadLocalRandom.current().nextInt(min, max + 1);
        return makeContract(
                "d_kills_" + wc.id() + "_" + System.nanoTime(),
                false, "CLASS_KILLS", wc.id(),
                "Убить " + target + " врагов (" + wc.nameRu() + ")",
                target, cases, coinKey, coins, xp
        );
    }

    private static CompoundTag makeDailyHeadshots(WeaponClasses.WeaponClass wc, int min, int max,
                                                  int cases, String coinKey, int coins, int xp) {
        int target = ThreadLocalRandom.current().nextInt(min, max + 1);
        return makeContract(
                "d_hs_" + wc.id() + "_" + System.nanoTime(),
                false, "CLASS_HS", wc.id(),
                target + " хэдшотов (" + wc.nameRu() + ")",
                target, cases, coinKey, coins, xp
        );
    }

    private static CompoundTag makeDailyBounty(int target, int cases, String coinKey, int coins, int xp) {
        return makeContract(
                "d_bounty_" + System.nanoTime(),
                false, "BOUNTY", "ANY",
                "Устранить " + target + " цель Охоты",
                target, cases, coinKey, coins, xp
        );
    }

    private static CompoundTag makeWeekly() {
        int roll = ThreadLocalRandom.current().nextInt(3);
        if (roll == 0) {
            return makeContract(
                    "w_hs_" + System.nanoTime(),
                    true, "ANY_HS", "ANY",
                    "Неделя: 60 хэдшотов с любого оружия",
                    60, 4, PlayerCS2Data.VCOIN_LEGENDARY, 1, 800
            );
        } else if (roll == 1) {
            WeaponClasses.WeaponClass[] all = WeaponClasses.WeaponClass.values();
            WeaponClasses.WeaponClass wc = all[ThreadLocalRandom.current().nextInt(all.length)];
            return makeContract(
                    "w_kills_" + wc.id() + "_" + System.nanoTime(),
                    true, "CLASS_KILLS", wc.id(),
                    "Неделя: 120 убийств (" + wc.nameRu() + ")",
                    120, 4, PlayerCS2Data.VCOIN_LEGENDARY, 1, 800
            );
        } else {
            return makeContract(
                    "w_bounty_" + System.nanoTime(),
                    true, "BOUNTY", "ANY",
                    "Неделя: устранить 3 цели Охоты",
                    3, 4, PlayerCS2Data.VCOIN_LEGENDARY, 1, 800
            );
        }
    }

    public static boolean onGunKill(ServerPlayer player, String gunId, boolean headshot) {
        ensureUpToDate(player);
        ListTag list = getRoot(player).getList("list", Tag.TAG_COMPOUND);
        WeaponClasses.WeaponClass wc = WeaponClasses.classify(gunId);
        boolean changed = false;

        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (c.getBoolean("claimed")) continue;
            int prog = c.getInt("progress");
            int target = c.getInt("target");
            if (prog >= target) continue;

            String type = c.getString("type");
            String reqClass = c.getString("weaponClass");
            boolean match = false;
            if ("CLASS_KILLS".equals(type) && wc.id().equals(reqClass)) {
                match = true;
            } else if ("CLASS_HS".equals(type) && headshot && wc.id().equals(reqClass)) {
                match = true;
            } else if ("ANY_HS".equals(type) && headshot) {
                match = true;
            }

            if (match) {
                int next = Math.min(target, prog + 1);
                c.putInt("progress", next);
                changed = true;
                if (next >= target) {
                    notifyReady(player, c.getString("title"));
                }
            }
        }
        return changed;
    }

    public static boolean onBountyKill(ServerPlayer player) {
        ensureUpToDate(player);
        ListTag list = getRoot(player).getList("list", Tag.TAG_COMPOUND);
        boolean changed = false;

        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (c.getBoolean("claimed")) continue;
            if (!"BOUNTY".equals(c.getString("type"))) continue;
            int prog = c.getInt("progress");
            int target = c.getInt("target");
            if (prog >= target) continue;

            int next = Math.min(target, prog + 1);
            c.putInt("progress", next);
            changed = true;
            if (next >= target) {
                notifyReady(player, c.getString("title"));
            }
        }
        return changed;
    }

    private static void notifyReady(ServerPlayer player, String title) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.3f);
        player.sendSystemMessage(Component.literal(
                "§a★ [Контракт] §fВыполнен «" + title + "» — забери награду в §a[K] → Контракты§f!"
        ));
    }

    public static String claim(ServerPlayer player, int index) {
        ensureUpToDate(player);
        ListTag list = getRoot(player).getList("list", Tag.TAG_COMPOUND);
        if (index < 0 || index >= list.size()) return null;
        CompoundTag c = list.getCompound(index);
        if (c.getBoolean("claimed")) return null;
        if (c.getInt("progress") < c.getInt("target")) return null;

        c.putBoolean("claimed", true);
        int cases = c.getInt("rewardCases");
        String coinKey = c.getString("rewardCoinKey");
        int coins = c.getInt("rewardCoins");
        int xp = c.getInt("rewardXp");

        PlayerCS2Data.addCases(player, cases, "casesFromContracts");
        PlayerCS2Data.addVirtualCoin(player, coinKey, coins);
        player.giveExperiencePoints(xp);
        PlayerCS2Data.incrementCounter(player, "contractsCompleted", 1);

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.85f, 1.1f);
        return "Награда: +" + cases + " " + PlayerCS2Data.pluralCases(cases)
                + ", +" + PlayerCS2Data.formatCoinsRu(coinKey, coins)
                + ", +" + xp + " XP";
    }

    public static String rerollDaily(ServerPlayer player, int index) {
        ensureUpToDate(player);
        if (index < 0 || index > 2) return null;
        ListTag list = getRoot(player).getList("list", Tag.TAG_COMPOUND);
        if (index >= list.size()) return null;
        CompoundTag cur = list.getCompound(index);
        if (cur.getBoolean("claimed")) return null;

        if (!PlayerCS2Data.consumeVirtualCoin(player, PlayerCS2Data.VCOIN_COMMON, REROLL_COST_COMMON)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(PlayerCS2Data.VCOIN_COMMON, REROLL_COST_COMMON) + " для замены";
        }

        String oldClass = cur.getString("weaponClass");
        String oldType = cur.getString("type");
        List<WeaponClasses.WeaponClass> pool = new ArrayList<>();
        for (WeaponClasses.WeaponClass wc : WeaponClasses.WeaponClass.values()) {
            if (!wc.id().equals(oldClass)) pool.add(wc);
        }
        WeaponClasses.WeaponClass picked = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));

        CompoundTag replacement;
        if (index == 1) {
            replacement = makeDailyHeadshots(picked, 8, 14, 1, PlayerCS2Data.VCOIN_COMMON, 4, 200);
        } else if (index == 2 && !"BOUNTY".equals(oldType) && ThreadLocalRandom.current().nextBoolean()) {
            replacement = makeDailyBounty(1, 1, PlayerCS2Data.VCOIN_RARE, 1, 250);
        } else if (index == 2) {
            replacement = makeDailyKills(picked, 25, 40, 1, PlayerCS2Data.VCOIN_RARE, 1, 250);
        } else {
            replacement = makeDailyKills(picked, 20, 35, 1, PlayerCS2Data.VCOIN_COMMON, 3, 150);
        }

        list.set(index, replacement);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        return "Контракт заменён: " + replacement.getString("title");
    }

    public static JsonArray toJson(ServerPlayer player) {
        ensureUpToDate(player);
        ListTag list = getRoot(player).getList("list", Tag.TAG_COMPOUND);
        JsonArray arr = new JsonArray();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            JsonObject o = new JsonObject();
            o.addProperty("index", i);
            o.addProperty("weekly", c.getBoolean("weekly"));
            o.addProperty("type", c.getString("type"));
            o.addProperty("weaponClass", c.getString("weaponClass"));
            o.addProperty("title", c.getString("title"));
            o.addProperty("target", c.getInt("target"));
            o.addProperty("progress", c.getInt("progress"));
            o.addProperty("rewardCases", c.getInt("rewardCases"));
            o.addProperty("rewardCoinKey", c.getString("rewardCoinKey"));
            o.addProperty("rewardCoins", c.getInt("rewardCoins"));
            o.addProperty("rewardXp", c.getInt("rewardXp"));
            o.addProperty("claimed", c.getBoolean("claimed"));
            arr.add(o);
        }
        return arr;
    }
}
