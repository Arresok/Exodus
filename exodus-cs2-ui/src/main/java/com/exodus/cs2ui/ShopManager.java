package com.exodus.cs2ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.minechestplate.mcpskins.api.UnlockSource;
import org.minechestplate.mcpskins.skin.SkinAttachment;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class ShopManager {
    private static final String TAG_BM = "blackMarket";
    public static final int BM_REROLL_COST_COMMON = 3;

    private ShopManager() {}

    public static int downgradeRareToCommon(ExodusBalanceConfig.EconomyConfig econ) {
        return Math.max(1, econ.upgradeCommonToRare() - 1);
    }

    public static int downgradeLegToRare(ExodusBalanceConfig.EconomyConfig econ) {
        return Math.max(1, econ.upgradeRareToLegendary() - 1);
    }

    public static int downgradeMythicToLeg(ExodusBalanceConfig.EconomyConfig econ) {
        return Math.max(1, econ.upgradeLegendaryToMythic() - 1);
    }

    private static CompoundTag getBmRoot(ServerPlayer player) {
        CompoundTag data = PlayerCS2Data.getOrCreate(player);
        if (!data.contains(TAG_BM, Tag.TAG_COMPOUND)) {
            data.put(TAG_BM, new CompoundTag());
        }
        return data.getCompound(TAG_BM);
    }

    public static void ensureBlackMarket(ServerPlayer player, boolean forceRegenerate) {
        long today = LocalDate.now(ZoneOffset.UTC).toEpochDay();
        CompoundTag bm = getBmRoot(player);
        ListTag existing = bm.contains("slots", Tag.TAG_LIST) ? bm.getList("slots", Tag.TAG_COMPOUND) : new ListTag();

        if (!forceRegenerate && bm.contains("day") && bm.getLong("day") == today && existing.size() == 4) {
            return;
        }

        SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
        List<SkinCatalog.SkinInfo> unownedLeg = new ArrayList<>();
        List<SkinCatalog.SkinInfo> unownedEpic = new ArrayList<>();
        List<SkinCatalog.SkinInfo> unownedRare = new ArrayList<>();
        List<SkinCatalog.SkinInfo> unownedAny = new ArrayList<>();

        for (SkinCatalog.SkinInfo s : catalog.allCs2Skins()) {
            if (SkinAttachment.hasSkin(player, s.id())) continue;
            unownedAny.add(s);
            if ("legendary".equalsIgnoreCase(s.rarityId())) unownedLeg.add(s);
            else if ("epic".equalsIgnoreCase(s.rarityId())) unownedEpic.add(s);
            else if ("rare".equalsIgnoreCase(s.rarityId())) unownedRare.add(s);
        }

        Collections.shuffle(unownedLeg, ThreadLocalRandom.current());
        Collections.shuffle(unownedEpic, ThreadLocalRandom.current());
        Collections.shuffle(unownedRare, ThreadLocalRandom.current());
        Collections.shuffle(unownedAny, ThreadLocalRandom.current());

        List<String> pickedIds = new ArrayList<>();
        ListTag slots = new ListTag();

        // Slot 0: Covert (2 vLeg)
        SkinCatalog.SkinInfo s0 = pickUnused(unownedLeg, pickedIds);
        if (s0 == null) s0 = pickUnused(unownedAny, pickedIds);
        if (s0 != null) slots.add(makeSlot(s0, pickedIds));

        // Slots 1, 2: Epic (3 vRare)
        for (int i = 0; i < 2; i++) {
            SkinCatalog.SkinInfo se = pickUnused(unownedEpic, pickedIds);
            if (se == null) se = pickUnused(unownedAny, pickedIds);
            if (se != null) slots.add(makeSlot(se, pickedIds));
        }

        // Slot 3: Rare (6 vCommon)
        SkinCatalog.SkinInfo sr = pickUnused(unownedRare, pickedIds);
        if (sr == null) sr = pickUnused(unownedAny, pickedIds);
        if (sr != null) slots.add(makeSlot(sr, pickedIds));

        bm.putLong("day", today);
        bm.put("slots", slots);
    }

    private static SkinCatalog.SkinInfo pickUnused(List<SkinCatalog.SkinInfo> list, List<String> used) {
        for (SkinCatalog.SkinInfo s : list) {
            if (!used.contains(s.id())) return s;
        }
        return null;
    }

    private static CompoundTag makeSlot(SkinCatalog.SkinInfo s, List<String> used) {
        used.add(s.id());
        String coinKey;
        int cost;
        ExodusBalanceConfig.EconomyConfig econ = ExodusBalanceConfig.current().economy();
        if ("legendary".equalsIgnoreCase(s.rarityId())) {
            coinKey = econ.bmLegendary().coinKey();
            cost = econ.bmLegendary().amount();
        } else if ("epic".equalsIgnoreCase(s.rarityId())) {
            coinKey = econ.bmEpic().coinKey();
            cost = econ.bmEpic().amount();
        } else {
            coinKey = econ.bmRare().coinKey();
            cost = econ.bmRare().amount();
        }
        CompoundTag t = new CompoundTag();
        t.putString("skinId", s.id());
        t.putString("rarity", s.rarityId());
        t.putString("coinKey", coinKey);
        t.putInt("cost", cost);
        t.putBoolean("bought", false);
        return t;
    }

    public static String buyBlackMarket(ServerPlayer player, int slotIdx) {
        ensureBlackMarket(player, false);
        ListTag slots = getBmRoot(player).getList("slots", Tag.TAG_COMPOUND);
        if (slotIdx < 0 || slotIdx >= slots.size()) return "ERROR:Неверный слот рынка";
        CompoundTag s = slots.getCompound(slotIdx);
        if (s.getBoolean("bought")) return "ERROR:Этот скин уже куплен";

        String skinId = s.getString("skinId");
        if (SkinAttachment.hasSkin(player, skinId)) {
            s.putBoolean("bought", true);
            return "ERROR:Этот скин уже открыт у вас!";
        }

        String coinKey = s.getString("coinKey");
        int cost = s.getInt("cost");
        if (!PlayerCS2Data.consumeVirtualCoin(player, coinKey, cost)) {
            return "ERROR:Недостаточно монет (нужно " + PlayerCS2Data.formatCoinsRu(coinKey, cost) + ")";
        }

        SkinAttachment.unlockSkin(player, skinId, UnlockSource.API);
        PlayerCS2Data.recordRecentDrop(player, skinId);
        s.putBoolean("bought", true);

        SkinCatalog.SkinInfo info = SkinCatalog.snapshot().skinById().get(skinId);
        String name = info != null ? info.name() : skinId;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.05f);
        if (player.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                    player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.35, 0.5, 0.35, 0.2);
        }
        return "Куплен скин: " + name + "!";
    }

    public static String rerollBlackMarket(ServerPlayer player) {
        int cost = ExodusBalanceConfig.current().economy().blackMarketRerollCost();
        if (!PlayerCS2Data.consumeVirtualCoin(player, PlayerCS2Data.VCOIN_COMMON, cost)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(PlayerCS2Data.VCOIN_COMMON, cost) + " для обновления";
        }
        ensureBlackMarket(player, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.85f, 1.25f);
        return "Ассортимент Чёрного рынка обновлён!";
    }

    public static String buyShopItem(ServerPlayer player, String itemId, int quantity) {
        if (itemId == null) return "ERROR:Неизвестный товар";
        if (itemId.startsWith("coinres:")) {
            return buyCoinResource(player, itemId.substring(8), quantity);
        }
        if (itemId.startsWith("attach:")) {
            return buyAttachment(player, itemId.substring(7), quantity);
        }
        if (itemId.startsWith("gun:")) {
            return buyGun(player, itemId.substring(4), quantity);
        }
        if (itemId.startsWith("sell:")) {
            return sellBuybackItem(player, itemId.substring(5), quantity);
        }
        ExodusBalanceConfig.EconomyConfig econ = ExodusBalanceConfig.current().economy();
        int upCR = econ.upgradeCommonToRare();
        int upRL = econ.upgradeRareToLegendary();
        int upLM = econ.upgradeLegendaryToMythic();
        int dnCR = downgradeRareToCommon(econ);
        int dnRL = downgradeLegToRare(econ);
        int dnLM = downgradeMythicToLeg(econ);
        return switch (itemId) {
            case "boost_stim" -> buyBoost(player, "stim", econ.boostStim().durationSec(), econ.boostStim().coinKey(), econ.boostStim().cost(), "Боевой стимулятор (" + (econ.boostStim().durationSec() / 60) + "м)");
            case "boost_ammo" -> buyBoost(player, "ammo_saver", econ.boostAmmo().durationSec(), econ.boostAmmo().coinKey(), econ.boostAmmo().cost(), "Экономизатор патронов (" + (econ.boostAmmo().durationSec() / 60) + "м)");
            case "boost_double" -> buyBoost(player, "double_kills", econ.boostDouble().durationSec(), econ.boostDouble().coinKey(), econ.boostDouble().cost(), "×2 Прогресс и Дроп (" + (econ.boostDouble().durationSec() / 60) + "м)");
            case "boost_heal" -> buyBoost(player, "hunter_heal", econ.boostHeal().durationSec(), econ.boostHeal().coinKey(), econ.boostHeal().cost(), "Охотничий вампиризм (" + (econ.boostHeal().durationSec() / 60) + "м)");
            case "service_ammo" -> buyAmmoPack(player);
            case "service_kills" -> buyKillBoost(player);
            case "service_airdrop" -> AirdropManager.callFromShop(player);
            // Upward conversions (adjacent + direct cross-tier)
            case "upgrade_common" -> exchangeCoin(player, PlayerCS2Data.VCOIN_COMMON, upCR, PlayerCS2Data.VCOIN_RARE, 1, quantity);
            case "upgrade_rare" -> exchangeCoin(player, PlayerCS2Data.VCOIN_RARE, upRL, PlayerCS2Data.VCOIN_LEGENDARY, 1, quantity);
            case "upgrade_leg" -> exchangeCoin(player, PlayerCS2Data.VCOIN_LEGENDARY, upLM, PlayerCS2Data.VCOIN_MYTHIC, 1, quantity);
            case "upgrade_common_leg" -> exchangeCoin(player, PlayerCS2Data.VCOIN_COMMON, upCR * upRL, PlayerCS2Data.VCOIN_LEGENDARY, 1, quantity);
            case "upgrade_rare_mythic" -> exchangeCoin(player, PlayerCS2Data.VCOIN_RARE, upRL * upLM, PlayerCS2Data.VCOIN_MYTHIC, 1, quantity);
            case "upgrade_common_mythic" -> exchangeCoin(player, PlayerCS2Data.VCOIN_COMMON, upCR * upRL * upLM, PlayerCS2Data.VCOIN_MYTHIC, 1, quantity);
            // Reverse downgrade conversions (non-arbitrage: upgradeRate - 1 per step)
            case "downgrade_rare" -> exchangeCoin(player, PlayerCS2Data.VCOIN_RARE, 1, PlayerCS2Data.VCOIN_COMMON, dnCR, quantity);
            case "downgrade_leg" -> exchangeCoin(player, PlayerCS2Data.VCOIN_LEGENDARY, 1, PlayerCS2Data.VCOIN_RARE, dnRL, quantity);
            case "downgrade_mythic" -> exchangeCoin(player, PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_LEGENDARY, dnLM, quantity);
            case "downgrade_leg_common" -> exchangeCoin(player, PlayerCS2Data.VCOIN_LEGENDARY, 1, PlayerCS2Data.VCOIN_COMMON, dnRL * dnCR, quantity);
            case "downgrade_mythic_rare" -> exchangeCoin(player, PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_RARE, dnLM * dnRL, quantity);
            case "downgrade_mythic_common" -> exchangeCoin(player, PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_COMMON, dnLM * dnRL * dnCR, quantity);
            // Virtual -> physical coin item withdrawals (1:1)
            case "withdraw_common" -> withdrawCoin(player, PlayerCS2Data.VCOIN_COMMON, quantity);
            case "withdraw_rare" -> withdrawCoin(player, PlayerCS2Data.VCOIN_RARE, quantity);
            case "withdraw_leg" -> withdrawCoin(player, PlayerCS2Data.VCOIN_LEGENDARY, quantity);
            case "withdraw_mythic" -> withdrawCoin(player, PlayerCS2Data.VCOIN_MYTHIC, quantity);
            default -> "ERROR:Неизвестный товар";
        };
    }

    private static String buyCoinResource(ServerPlayer player, String offerId, int rawQty) {
        CoinShopCatalog.Offer offer = CoinShopCatalog.byId(offerId);
        if (offer == null) return "ERROR:Товар не найден";

        int qty = Math.max(1, Math.min(64, rawQty));
        long totalCostLong = (long) offer.cost() * qty;
        if (totalCostLong > Integer.MAX_VALUE) return "ERROR:Слишком большое количество";
        int totalCost = (int) totalCostLong;

        boolean isBook = offer.enchantId() != null && !offer.enchantId().isBlank();
        ItemStack template;
        if (isBook) {
            ResourceLocation enchRl = ResourceLocation.tryParse(offer.enchantId());
            if (enchRl == null) return "ERROR:Некорректное зачарование";
            var reg = player.serverLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            Optional<Holder.Reference<Enchantment>> holder = reg.getHolder(ResourceKey.create(Registries.ENCHANTMENT, enchRl));
            if (holder.isEmpty()) return "ERROR:Зачарование не найдено: " + offer.enchantId();
            template = EnchantedBookItem.createForEnchantment(
                    new EnchantmentInstance(holder.get(), Math.max(1, offer.enchantLevel())));
        } else {
            ResourceLocation rl = ResourceLocation.tryParse(offer.itemId());
            if (rl == null) return "ERROR:Некорректный ID предмета";
            Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
            if (item == Items.AIR) return "ERROR:Предмет не найден: " + offer.itemId();
            template = new ItemStack(item, 1);
        }

        if (!PlayerCS2Data.consumeVirtualCoin(player, offer.coinKey(), totalCost)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(offer.coinKey(), totalCost);
        }

        int totalItems = Math.max(1, offer.count()) * qty;
        if (isBook) {
            for (int i = 0; i < qty; i++) {
                PlayerCS2Data.giveOrDrop(player, template.copy());
            }
            totalItems = qty;
        } else {
            int maxStack = Math.max(1, template.getMaxStackSize());
            int left = totalItems;
            while (left > 0) {
                int take = Math.min(maxStack, left);
                ItemStack s = template.copy();
                s.setCount(take);
                PlayerCS2Data.giveOrDrop(player, s);
                left -= take;
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9f, 1.2f);
        return "Куплено: " + totalItems + "× " + offer.nameRu();
    }

    private static String buyAttachment(ServerPlayer player, String attachmentId, int rawQty) {
        AttachmentShopCatalog.AttachmentOffer att = AttachmentShopCatalog.byId(attachmentId);
        if (att == null) return "ERROR:Обвес не найден: " + attachmentId;

        int qty = Math.max(1, Math.min(64, rawQty));
        long totalCostLong = (long) att.cost() * qty;
        if (totalCostLong > Integer.MAX_VALUE) return "ERROR:Слишком большое количество";
        int totalCost = (int) totalCostLong;

        ItemStack probe = AttachmentShopCatalog.buildStack(att.attachmentId(), 1);
        if (probe.isEmpty()) return "ERROR:Не удалось создать обвес: " + attachmentId;

        if (!PlayerCS2Data.consumeVirtualCoin(player, att.coinKey(), totalCost)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(att.coinKey(), totalCost);
        }

        for (int i = 0; i < qty; i++) {
            PlayerCS2Data.giveOrDrop(player, probe.copy());
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9f, 1.2f);
        return "Куплено: " + qty + "× " + probe.getHoverName().getString();
    }

    private static String buyGun(ServerPlayer player, String gunId, int rawQty) {
        GunShopCatalog.GunOffer gun = GunShopCatalog.byId(gunId);
        if (gun == null) return "ERROR:Оружие не найдено: " + gunId;

        int qty = Math.max(1, Math.min(4, rawQty));
        long totalCostLong = (long) gun.cost() * qty;
        if (totalCostLong > Integer.MAX_VALUE) return "ERROR:Слишком большое количество";
        int totalCost = (int) totalCostLong;

        ItemStack probe = GunShopCatalog.buildStack(gun.gunId());
        if (probe.isEmpty()) return "ERROR:Не удалось создать оружие: " + gunId;

        if (!PlayerCS2Data.consumeVirtualCoin(player, gun.coinKey(), totalCost)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(gun.coinKey(), totalCost);
        }

        for (int i = 0; i < qty; i++) {
            PlayerCS2Data.giveOrDrop(player, probe.copy());
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.15f);
        return "Куплено оружие: " + qty + "× " + probe.getHoverName().getString();
    }

    private static String sellBuybackItem(ServerPlayer player, String offerId, int rawQty) {
        BuybackCatalog.BuybackOffer offer = BuybackCatalog.byId(offerId);
        if (offer == null) return "ERROR:Позиция скупки не найдена";

        int qty = Math.max(1, Math.min(64, rawQty));
        int needItems = offer.count() * qty;
        int have = PlayerCS2Data.countItem(player, offer.itemId());
        if (have < needItems) {
            return "ERROR:Недостаточно предметов (нужно " + needItems + ", есть " + have + ")";
        }
        if (!PlayerCS2Data.consumeItem(player, offer.itemId(), needItems)) {
            return "ERROR:Не удалось списать предметы";
        }
        int rewardTotal = offer.reward() * qty;
        PlayerCS2Data.addVirtualCoin(player, offer.coinKey(), rewardTotal);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.25f);
        return "Продано: " + needItems + "× " + offer.nameRu() + " → +" + PlayerCS2Data.formatCoinsRu(offer.coinKey(), rewardTotal);
    }

    private static String buyBoost(ServerPlayer player, String boostId, int durationSec,
                                   String coinKey, int cost, String label) {
        if (!PlayerCS2Data.consumeVirtualCoin(player, coinKey, cost)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(coinKey, cost);
        }
        PlayerCS2Data.activateBoost(player, boostId, durationSec);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.3f);
        return "Активирован буст: " + label;
    }

    private static String buyAmmoPack(ServerPlayer player) {
        ItemStack gunStack = PlayerCS2Data.findHeldGunStack(player);
        if (gunStack.isEmpty()) {
            return "ERROR:Возьмите оружие TaCZ в руку!";
        }
        IGun igun = IGun.getIGunOrNull(gunStack);
        if (igun == null) return "ERROR:Возьмите оружие TaCZ в руку!";

        ResourceLocation gunId = igun.getGunId(gunStack);
        Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(gunId);
        if (opt.isEmpty() || opt.get().getGunData().getAmmoId() == null) {
            return "ERROR:Не удалось определить патроны для этого оружия";
        }
        ResourceLocation ammoId = opt.get().getGunData().getAmmoId();
        int mag = Math.max(1, opt.get().getGunData().getAmmoAmount());
        int count = Math.max(30, Math.min(64, mag * 2));

        ItemStack probe = AmmoItemBuilder.create().setId(ammoId).setCount(1).build();
        if (probe.isEmpty()) return "ERROR:Патроны не найдены";
        int finalCount = Math.min(count, probe.getMaxStackSize());

        ExodusBalanceConfig.CoinCost ammoCost = ExodusBalanceConfig.current().economy().serviceAmmo();
        if (!PlayerCS2Data.consumeVirtualCoin(player, ammoCost.coinKey(), ammoCost.amount())) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(ammoCost.coinKey(), ammoCost.amount());
        }

        ItemStack ammoStack = AmmoItemBuilder.create().setId(ammoId).setCount(finalCount).build();
        PlayerCS2Data.giveOrDrop(player, ammoStack);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9f, 1.15f);
        return "Выдано " + finalCount + " патр. для пушки в руке!";
    }

    private static String buyKillBoost(ServerPlayer player) {
        ItemStack gunStack = PlayerCS2Data.findHeldGunStack(player);
        if (gunStack.isEmpty()) {
            return "ERROR:Возьмите оружие TaCZ в руку!";
        }
        String gunId = TACZSkinHelper.getGunId(gunStack);
        if (gunId == null || gunId.isBlank()) {
            return "ERROR:Возьмите оружие TaCZ в руку!";
        }
        ExodusBalanceConfig.EconomyConfig econ = ExodusBalanceConfig.current().economy();
        if (!PlayerCS2Data.consumeVirtualCoin(player, econ.serviceKills().coinKey(), econ.serviceKills().amount())) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(econ.serviceKills().coinKey(), econ.serviceKills().amount());
        }

        int addKills = econ.serviceKillsAmount();
        int kills = PlayerCS2Data.addGunKills(player, gunId, addKills);
        ServerEventsHandler.checkKillSkins(player, gunId, kills);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.85f, 1.25f);
        return "+" + addKills + " киллов добавлено (всего: " + kills + ")";
    }

    public static String sellAllBuyback(ServerPlayer player, List<String> offerIds) {
        if (offerIds == null || offerIds.isEmpty()) {
            return "ERROR:Не выбрано ни одной позиции для продажи";
        }
        Set<String> uniqueIds = new LinkedHashSet<>();
        for (String id : offerIds) {
            if (id != null && !id.isBlank()) {
                uniqueIds.add(id.trim());
                if (uniqueIds.size() >= 256) break;
            }
        }
        if (uniqueIds.isEmpty()) {
            return "ERROR:Не выбрано ни одной позиции для продажи";
        }

        Map<String, Integer> earnedByCoin = new LinkedHashMap<>();
        earnedByCoin.put(PlayerCS2Data.VCOIN_COMMON, 0);
        earnedByCoin.put(PlayerCS2Data.VCOIN_RARE, 0);
        earnedByCoin.put(PlayerCS2Data.VCOIN_LEGENDARY, 0);
        earnedByCoin.put(PlayerCS2Data.VCOIN_MYTHIC, 0);

        int soldOffers = 0;
        int totalItemsSold = 0;
        for (String offerId : uniqueIds) {
            BuybackCatalog.BuybackOffer offer = BuybackCatalog.byId(offerId);
            if (offer == null || offer.count() <= 0 || offer.reward() <= 0) continue;
            int have = PlayerCS2Data.countItem(player, offer.itemId());
            int batches = Math.min(1000, have / offer.count());
            if (batches <= 0) continue;
            int needItems = batches * offer.count();
            if (!PlayerCS2Data.consumeItem(player, offer.itemId(), needItems)) continue;
            int rewardTotal = batches * offer.reward();
            PlayerCS2Data.addVirtualCoin(player, offer.coinKey(), rewardTotal);
            earnedByCoin.merge(offer.coinKey(), rewardTotal, Integer::sum);
            soldOffers++;
            totalItemsSold += needItems;
        }

        if (soldOffers == 0) {
            return "ERROR:В инвентаре нет выбранных предметов для скупки";
        }

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.25f);

        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : earnedByCoin.entrySet()) {
            if (e.getValue() > 0) {
                parts.add(PlayerCS2Data.formatCoinsRu(e.getKey(), e.getValue()));
            }
        }
        return "Продано позиций: " + soldOffers + " (предм.: " + totalItemsSold + ") → +" + String.join(", +", parts);
    }

    private static String exchangeCoin(ServerPlayer player, String fromKey, int costPerUnit,
                                       String toKey, int gainPerUnit, int rawQty) {
        int qty = Math.max(1, Math.min(1000, rawQty));
        long totalCostLong = (long) costPerUnit * qty;
        long totalGainLong = (long) gainPerUnit * qty;
        if (costPerUnit <= 0 || gainPerUnit <= 0 || totalCostLong > Integer.MAX_VALUE || totalGainLong > Integer.MAX_VALUE) {
            return "ERROR:Слишком большое количество";
        }
        int totalCost = (int) totalCostLong;
        int totalGain = (int) totalGainLong;
        if (!PlayerCS2Data.consumeVirtualCoin(player, fromKey, totalCost)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(fromKey, totalCost);
        }
        PlayerCS2Data.addVirtualCoin(player, toKey, totalGain);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.4f);
        return "Обмен: " + PlayerCS2Data.formatCoinsRu(fromKey, totalCost) + " → " + PlayerCS2Data.formatCoinsRu(toKey, totalGain);
    }

    private static String withdrawCoin(ServerPlayer player, String vKey, int rawQty) {
        int qty = Math.max(1, Math.min(64, rawQty));
        String itemId = PlayerCS2Data.coinItemId(vKey);
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return "ERROR:Некорректный ID монеты";
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (item == Items.AIR) return "ERROR:Предмет монеты не найден: " + itemId;
        if (!PlayerCS2Data.consumeVirtualCoin(player, vKey, qty)) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(vKey, qty);
        }
        int maxStack = Math.max(1, new ItemStack(item, 1).getMaxStackSize());
        int left = qty;
        while (left > 0) {
            int take = Math.min(maxStack, left);
            PlayerCS2Data.giveOrDrop(player, new ItemStack(item, take));
            left -= take;
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9f, 1.2f);
        return "Выдано в инвентарь: " + PlayerCS2Data.formatCoinsRu(vKey, qty);
    }

    public static JsonObject blackMarketToJson(ServerPlayer player) {
        ensureBlackMarket(player, false);
        ListTag slots = getBmRoot(player).getList("slots", Tag.TAG_COMPOUND);
        JsonArray arr = new JsonArray();
        for (int i = 0; i < slots.size(); i++) {
            CompoundTag t = slots.getCompound(i);
            JsonObject s = new JsonObject();
            s.addProperty("slot", i);
            s.addProperty("skinId", t.getString("skinId"));
            s.addProperty("rarity", t.getString("rarity"));
            s.addProperty("coinKey", t.getString("coinKey"));
            s.addProperty("cost", t.getInt("cost"));
            s.addProperty("bought", t.getBoolean("bought"));
            arr.add(s);
        }
        JsonObject root = new JsonObject();
        root.add("slots", arr);
        return root;
    }
}
