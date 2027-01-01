package com.exodus.cs2ui.client;

import com.exodus.cs2ui.ArsenalRank;
import com.exodus.cs2ui.AttachmentShopCatalog;
import com.exodus.cs2ui.BuybackCatalog;
import com.exodus.cs2ui.CoinShopCatalog;
import com.exodus.cs2ui.ExodusBalanceConfig;
import com.exodus.cs2ui.GunShopCatalog;
import com.exodus.cs2ui.KillFxHandler;
import com.exodus.cs2ui.ModNetworking;
import com.exodus.cs2ui.PlayerCS2Data;
import com.exodus.cs2ui.ShopManager;
import com.exodus.cs2ui.SkinCatalog;
import com.exodus.cs2ui.StatMilestones;
import com.exodus.cs2ui.WeaponClasses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.minechestplate.mcpskins.client.gui.Item3DPodiumWidget;
import org.minechestplate.mcpskins.network.ApplySkinPayload;
import org.minechestplate.mcpskins.skin.SkinAttachment;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

public final class ExodusCS2Screen extends Screen {
    // Minimalist Deep Obsidian + Emerald Palette
    private static final int C_BG_WINDOW = 0xFF080B0F;
    private static final int C_BG_PANEL = 0xFF0E1319;
    private static final int C_BG_CARD = 0xFF141B23;
    private static final int C_BG_CARD_HOV = 0xFF1B2430;
    private static final int C_BG_SELECTED = 0xFF12281C;
    private static final int C_BORDER = 0xFF1C2632;
    private static final int C_BORDER_STRONG = 0xFF2A394A;
    private static final int C_TEXT = 0xFFF3F6F9;
    private static final int C_MUTED = 0xFF94A3B4;
    private static final int C_DIM = 0xFF667586;

    private static final int C_ACCENT = 0xFF22C55E;
    private static final int C_ACCENT_BRIGHT = 0xFF4ADE80;
    private static final int C_ACCENT_DARK = 0xFF11291B;
    private static final int C_ACCENT_HOV = 0xFF193C27;

    private static final int C_RED = 0xFFEB4B4B;
    private static final int C_RED_DARK = 0xFF2A1216;
    private static final int C_PINK = 0xFFD32CE6;
    private static final int C_AMBER = 0xFFFBBF24;
    private static final int C_BLUE = 0xFF60A5FA;

    private static final int ROULETTE_TOTAL_CARDS = 48;
    private static final int ROULETTE_WINNER_INDEX = 36;
    private static final long ROULETTE_DURATION_MS = 3800L;

    private int activeTab;
    private int contractsSubTab = 0; // 0=Задания, 1=Охота за головами
    private int shopSubTab = 0;      // 0=Рынок, 1=Ресурсы, 2=Оружие, 3=Обвесы, 4=Скупка, 5=Бусты, 6=Сервисы
    private int statsSubTab = 0;     // 0=Вехи и ранг, 1=Сводка и Топ-5
    private int resTierFilter = 0;   // 0=Все, 1=Обычные, 2=Редкие, 3=Легендарные, 4=Мифические
    private double resScroll = 0;
    private int gunShopClassFilter = 0; // 0=Все, 1=ШВ, 2=СВ, 3=ПП, 4=Пист., 5=Дроб., 6=Пул.
    private double gunShopScroll = 0;
    private List<GunShopCatalog.GunOffer> cachedGunOffers = null;
    private final Map<String, ItemStack> gunShopIconCache = new HashMap<>();
    private int attTypeFilter = 0;   // 0=Все, 1=Прицелы, 2=Ствол, 3=Магазины, 4=Рукоятки, 5=Лазеры, 6=Приклады
    private double attScroll = 0;
    private final Map<String, ItemStack> attIconCache = new HashMap<>();
    private int buybackTierFilter = 0; // 0=Все, 1=Обычные, 2=Редкие, 3=Легендарные
    private double buybackScroll = 0;
    private final Map<String, ItemStack> buybackIconCache = new HashMap<>();

    // Coin conversion state (Shop -> Services)
    private int coinConvMode = 0; // 0=Повышение, 1=Размен, 2=В предметы
    private double coinConvScroll = 0;

    private record CoinConvOption(String id, String fromKey, int fromCost, String toKey, int toGain, boolean withdraw) {}

    // Buy / Sell quantity modal state
    private boolean buyModalOpen = false;
    private boolean buyModalSellMode = false;
    private String buyModalSellItemId = "";
    private int buyModalMaxQty = 64;
    private String buyModalPayloadId = "";
    private String buyModalName = "";
    private ItemStack buyModalIcon = ItemStack.EMPTY;
    private int buyModalPerBuyCount = 1;
    private String buyModalCoinKey = PlayerCS2Data.VCOIN_COMMON;
    private int buyModalUnitCost = 1;
    private int buyModalQty = 1;

    // Sell-All buyback confirmation modal state
    private static final class SellAllPreviewEntry {
        final String offerId;
        final String itemId;
        final String nameRu;
        final ItemStack icon;
        final int sellItems;
        final int batches;
        final String coinKey;
        final int rewardTotal;
        boolean selected = true;

        SellAllPreviewEntry(String offerId, String itemId, String nameRu, ItemStack icon,
                            int sellItems, int batches, String coinKey, int rewardTotal) {
            this.offerId = offerId;
            this.itemId = itemId;
            this.nameRu = nameRu;
            this.icon = icon;
            this.sellItems = sellItems;
            this.batches = batches;
            this.coinKey = coinKey;
            this.rewardTotal = rewardTotal;
        }
    }

    private boolean sellAllModalOpen = false;
    private final List<SellAllPreviewEntry> sellAllEntries = new ArrayList<>();
    private double sellAllModalScroll = 0;

    private final List<HitRect> modalHits = new ArrayList<>();
    private ItemStack pendingItemTooltip = null;

    private SkinCatalog.Snapshot catalog;
    private final Map<String, ItemStack> iconCache = new HashMap<>();
    private final Map<String, ItemStack> coinIconCache = new HashMap<>();
    private final Map<String, ItemStack> itemIconCache = new HashMap<>();
    private final Item3DPodiumWidget podium = new Item3DPodiumWidget();

    private int winX, winY, winW, winH;
    private final int headerH = 28;
    private int bodyX, bodyY, bodyW, bodyH;

    private EditBox searchBox;
    private String lastSearch = "";

    // Tab 0: Weapons & Skins
    private int weaponFilter = 0; // 0=All, 1=Kills, 2=Pending
    private String selectedGunId = null;
    private String selectedSkinId = null;
    private double gunListScroll = 0;
    private double gunSkinsScrollX = 0;

    // Tab 1: Inventory Skins
    private int skinRarityFilter = 0; // 0=All, 1=Covert, 2=Epic, 3=Rare
    private boolean showLockedSkins = false;
    private double invGridScroll = 0;

    // Tab 2: Cases & Roulette
    private boolean spinning = false;
    private boolean awaitingServerRoll = false;
    private long spinStartMs = 0L;
    private int lastTickCardIdx = -1;
    private final List<SkinCatalog.SkinInfo> reelCards = new ArrayList<>();
    private final List<SkinCatalog.SkinInfo> multiWonSkins = new ArrayList<>();
    private SkinCatalog.SkinInfo wonSkin = null;
    private String caseBannerMsg = "";
    private int caseBannerColor = C_ACCENT_BRIGHT;
    private final Random rng = new Random();
    private double spinOffsetPx = 0;

    // Tab 5: Stats
    private double statsScroll = 0;

    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<HitRect> hits = new ArrayList<>();
    private final List<HitRect> clippedHits = new ArrayList<>();
    private List<Component> pendingTooltip = null;
    private String statusToast = "";
    private boolean statusToastError = false;
    private long statusToastUntil = 0L;

    public ExodusCS2Screen(int initialTab) {
        super(Component.literal("Exodus CS2"));
        this.activeTab = Math.max(0, Math.min(5, initialTab));
        this.podium.setChrome(false);
    }

    @Override
    protected void init() {
        super.init();
        this.catalog = SkinCatalog.snapshot();
        this.winW = Math.min(this.width - 10, 680);
        this.winH = Math.min(this.height - 10, 380);
        this.winX = (this.width - this.winW) / 2;
        this.winY = (this.height - this.winH) / 2;
        this.bodyX = this.winX + 10;
        this.bodyY = this.winY + this.headerH + 8;
        this.bodyW = this.winW - 20;
        this.bodyH = this.winH - this.headerH - 16;

        if (this.searchBox == null) {
            this.searchBox = new EditBox(this.font, this.bodyX + 4, this.bodyY + 4, 140, 16, Component.literal("Поиск..."));
            this.searchBox.setMaxLength(48);
            this.searchBox.setBordered(true);
            this.searchBox.setHint(Component.literal("§8Поиск..."));
            this.searchBox.setResponder(s -> {
                if (!s.equals(this.lastSearch)) {
                    this.lastSearch = s;
                    this.gunListScroll = 0;
                    this.invGridScroll = 0;
                    this.resScroll = 0;
                    this.gunShopScroll = 0;
                    this.attScroll = 0;
                    this.buybackScroll = 0;
                }
            });
        }
        this.addRenderableWidget(this.searchBox);
        updateSearchVisibility();

        if (this.selectedGunId == null) {
            autoSelectInitialGun();
        } else {
            refreshPodiumStack();
        }

        if (this.reelCards.isEmpty()) {
            buildIdleReel();
        }

        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new ModNetworking.C2SRequestSyncPayload(false, ""));
        }
    }

    private ItemStack getCoinIcon(String vKey) {
        return this.coinIconCache.computeIfAbsent(vKey, k -> {
            String itemId = PlayerCS2Data.coinItemId(k);
            ResourceLocation rl = ResourceLocation.tryParse(itemId);
            if (rl != null) {
                Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(rl);
                if (opt.isPresent() && opt.get() != Items.AIR) {
                    return new ItemStack(opt.get());
                }
            }
            return new ItemStack(Items.GOLD_NUGGET);
        });
    }

    private ItemStack getOfferIcon(CoinShopCatalog.Offer offer) {
        String key = offer.itemId() + "#" + (offer.enchantId() == null ? "" : offer.enchantId());
        return this.itemIconCache.computeIfAbsent(key, k -> {
            ResourceLocation rl = ResourceLocation.tryParse(offer.itemId());
            if (rl != null) {
                Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(rl);
                if (opt.isPresent() && opt.get() != Items.AIR) {
                    return new ItemStack(opt.get());
                }
            }
            return new ItemStack(Items.BARRIER);
        });
    }

    private void drawCoinIcon(GuiGraphics g, String vKey, float x, float y, float scale) {
        drawScaledItem(g, getCoinIcon(vKey), x, y, scale);
    }

    private void autoSelectInitialGun() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            String held = TACZSkinHelper.getGunId(mc.player.getMainHandItem());
            if (held == null || held.isBlank()) {
                held = TACZSkinHelper.getGunId(mc.player.getOffhandItem());
            }
            if (held != null && this.catalog.gunById().containsKey(held)) {
                selectGun(held, null);
                return;
            }
        }
        if (!this.catalog.guns().isEmpty()) {
            String best = this.catalog.guns().get(0).gunId();
            int bestKills = -1;
            for (SkinCatalog.GunInfo g : this.catalog.guns()) {
                int k = ClientCS2Cache.getGunKills(g.gunId());
                if (k > bestKills && k > 0) {
                    bestKills = k;
                    best = g.gunId();
                }
            }
            selectGun(best, null);
        }
    }

    private void selectGun(String gunId, String preferredSkinId) {
        this.selectedGunId = gunId;
        this.gunSkinsScrollX = 0;
        SkinCatalog.GunInfo gi = this.catalog.gunById().get(gunId);
        if (gi == null) {
            this.selectedSkinId = null;
            this.podium.setStack(ItemStack.EMPTY);
            return;
        }
        if (preferredSkinId != null && gi.allSkins().stream().anyMatch(s -> s.id().equals(preferredSkinId))) {
            this.selectedSkinId = preferredSkinId;
        } else {
            String pick = gi.allSkins().get(0).id();
            for (SkinCatalog.SkinInfo s : gi.allSkins()) {
                if (isSkinOwned(s.id())) {
                    pick = s.id();
                    break;
                }
            }
            this.selectedSkinId = pick;
        }
        refreshPodiumStack();
    }

    private void refreshPodiumStack() {
        if (this.selectedGunId == null) {
            this.podium.setStack(ItemStack.EMPTY);
            return;
        }
        ItemStack st = (this.selectedSkinId != null && !this.selectedSkinId.isBlank())
                ? TACZSkinHelper.createGunStack(this.selectedGunId, this.selectedSkinId)
                : TACZSkinHelper.createGunStack(this.selectedGunId);
        this.podium.setStack(st);
    }

    private ItemStack getGunIcon(String gunId) {
        return this.iconCache.computeIfAbsent(gunId, TACZSkinHelper::createGunStack);
    }

    private ItemStack getSkinIcon(String gunId, String skinId) {
        String key = gunId + "#" + skinId;
        return this.iconCache.computeIfAbsent(key, k -> TACZSkinHelper.createGunStack(gunId, skinId));
    }

    private boolean isSkinOwned(String skinId) {
        if (ClientCS2Cache.isUnlocked(skinId)) return true;
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && SkinAttachment.hasSkin(mc.player, skinId);
    }

    private boolean isAnyModalOpen() {
        return this.buyModalOpen || this.sellAllModalOpen;
    }

    private void updateSearchVisibility() {
        if (this.searchBox != null) {
            this.searchBox.visible = !isAnyModalOpen() && (this.activeTab == 0 || this.activeTab == 1
                    || (this.activeTab == 4 && this.shopSubTab >= 1 && this.shopSubTab <= 4));
            this.searchBox.active = this.searchBox.visible;
            if (!this.searchBox.visible) {
                this.searchBox.setFocused(false);
            }
        }
    }

    private void openBuyModal(String payloadId, String name, ItemStack icon, int perBuyCount, String coinKey, int unitCost) {
        this.sellAllModalOpen = false;
        this.sellAllEntries.clear();
        this.buyModalOpen = true;
        this.buyModalSellMode = false;
        this.buyModalSellItemId = "";
        this.buyModalMaxQty = payloadId != null && payloadId.startsWith("gun:") ? 4 : 64;
        this.buyModalPayloadId = payloadId;
        this.buyModalName = name;
        this.buyModalIcon = icon == null ? ItemStack.EMPTY : icon.copy();
        this.buyModalPerBuyCount = Math.max(1, perBuyCount);
        this.buyModalCoinKey = coinKey;
        this.buyModalUnitCost = Math.max(1, unitCost);
        this.buyModalQty = 1;
        updateSearchVisibility();
        playClick();
    }

    private void openSellModal(String payloadId, String itemId, String name, ItemStack icon, int perSellCount, String coinKey, int unitReward) {
        this.sellAllModalOpen = false;
        this.sellAllEntries.clear();
        this.buyModalOpen = true;
        this.buyModalSellMode = true;
        this.buyModalSellItemId = itemId;
        this.buyModalMaxQty = 64;
        this.buyModalPayloadId = payloadId;
        this.buyModalName = name;
        this.buyModalIcon = icon == null ? ItemStack.EMPTY : icon.copy();
        this.buyModalPerBuyCount = Math.max(1, perSellCount);
        this.buyModalCoinKey = coinKey;
        this.buyModalUnitCost = Math.max(1, unitReward);
        this.buyModalQty = 1;
        updateSearchVisibility();
        playClick();
    }

    private void closeBuyModal() {
        this.buyModalOpen = false;
        this.modalHits.clear();
        updateSearchVisibility();
    }

    private List<SellAllPreviewEntry> buildSellAllPreview(List<BuybackCatalog.BuybackOffer> offers) {
        List<SellAllPreviewEntry> out = new ArrayList<>();
        Map<String, Integer> remainingByItem = new HashMap<>();
        for (BuybackCatalog.BuybackOffer offer : offers) {
            if (offer.count() <= 0 || offer.reward() <= 0) continue;
            int avail = remainingByItem.computeIfAbsent(offer.itemId(), this::countLocalItem);
            int batches = Math.min(1000, avail / offer.count());
            if (batches <= 0) continue;
            int sellItems = batches * offer.count();
            remainingByItem.put(offer.itemId(), avail - sellItems);
            out.add(new SellAllPreviewEntry(
                    offer.id(),
                    offer.itemId(),
                    offer.nameRu(),
                    getBuybackIcon(offer).copy(),
                    sellItems,
                    batches,
                    offer.coinKey(),
                    batches * offer.reward()
            ));
        }
        return out;
    }

    private void openSellAllModal(List<SellAllPreviewEntry> entries) {
        if (entries == null || entries.isEmpty()) return;
        this.buyModalOpen = false;
        this.sellAllModalOpen = true;
        this.sellAllEntries.clear();
        this.sellAllEntries.addAll(entries);
        this.sellAllModalScroll = 0;
        updateSearchVisibility();
        playClick();
    }

    private void closeSellAllModal() {
        this.sellAllModalOpen = false;
        this.sellAllEntries.clear();
        this.modalHits.clear();
        updateSearchVisibility();
    }

    private ItemStack getAttachmentIcon(String attachmentId) {
        return this.attIconCache.computeIfAbsent(attachmentId, id -> {
            ItemStack st = AttachmentShopCatalog.buildStack(id, 1);
            return st.isEmpty() ? new ItemStack(Items.BARRIER) : st;
        });
    }

    private ItemStack getGunShopIcon(String gunId) {
        return this.gunShopIconCache.computeIfAbsent(gunId, id -> {
            ItemStack st = GunShopCatalog.buildStack(id);
            return st.isEmpty() ? new ItemStack(Items.BARRIER) : st;
        });
    }

    private ItemStack getBuybackIcon(BuybackCatalog.BuybackOffer offer) {
        return this.buybackIconCache.computeIfAbsent(offer.itemId(), id -> {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl != null) {
                Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(rl);
                if (opt.isPresent() && opt.get() != Items.AIR) {
                    return new ItemStack(opt.get());
                }
            }
            return new ItemStack(Items.BARRIER);
        });
    }

    private List<GunShopCatalog.GunOffer> getGunShopOffers() {
        if (this.cachedGunOffers == null || this.cachedGunOffers.isEmpty()) {
            this.cachedGunOffers = GunShopCatalog.all(ClientCS2Cache.balance);
        }
        return this.cachedGunOffers;
    }

    private int countLocalItem(String itemId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || itemId == null || itemId.isBlank()) return 0;
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) return 0;
        Item target = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (target == Items.AIR) return 0;
        int total = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && st.is(target)) {
                total += st.getCount();
            }
        }
        return total;
    }

    public void switchTab(int tab) {
        int next = Math.max(0, Math.min(5, tab));
        if (next != this.activeTab && this.searchBox != null) {
            this.searchBox.setValue("");
            this.lastSearch = "";
        }
        this.activeTab = next;
        updateSearchVisibility();
        playClick();
    }

    public void onDataSynced() {
        this.catalog = SkinCatalog.snapshot();
        this.cachedGunOffers = null;
        if (this.selectedGunId == null || !this.catalog.gunById().containsKey(this.selectedGunId)) {
            autoSelectInitialGun();
        }
    }

    public void onActionFeedback(String message, boolean error) {
        setToast(message, error);
    }

    public void onCaseResult(String winnerSkinId, boolean allOwned, String message) {
        this.awaitingServerRoll = false;
        if (allOwned || winnerSkinId == null || winnerSkinId.isBlank()) {
            this.spinning = false;
            this.wonSkin = null;
            this.caseBannerMsg = (message == null || message.isBlank())
                    ? "Все " + this.catalog.allCs2Skins().size() + " скинов открыты!"
                    : message;
            this.caseBannerColor = C_ACCENT_BRIGHT;
            setToast(this.caseBannerMsg, false);
            return;
        }
        SkinCatalog.SkinInfo winner = this.catalog.skinById().get(winnerSkinId);
        if (winner == null) {
            this.catalog = SkinCatalog.snapshot();
            winner = this.catalog.skinById().get(winnerSkinId);
        }
        if (winner == null) {
            this.spinning = false;
            return;
        }
        buildSpinReel(winner);
        this.multiWonSkins.clear();
        this.wonSkin = winner;
        this.spinning = true;
        this.spinStartMs = System.currentTimeMillis();
        this.lastTickCardIdx = -1;
        this.caseBannerMsg = "";
    }

    public void onMultiCaseResult(String winnerIdsCsv, int compCount, String message) {
        this.awaitingServerRoll = false;
        this.spinning = false;
        this.wonSkin = null;
        this.multiWonSkins.clear();
        this.catalog = SkinCatalog.snapshot();

        if (winnerIdsCsv != null && !winnerIdsCsv.isBlank()) {
            String[] parts = winnerIdsCsv.split(",");
            for (String id : parts) {
                String trimmed = id.trim();
                if (trimmed.isEmpty()) continue;
                SkinCatalog.SkinInfo si = this.catalog.skinById().get(trimmed);
                if (si != null) {
                    this.multiWonSkins.add(si);
                }
            }
        }

        if (!this.multiWonSkins.isEmpty()) {
            this.caseBannerMsg = "Открыто ×" + this.multiWonSkins.size() + (compCount > 0 ? " (+" + compCount + " комп.)" : "");
            this.caseBannerColor = C_ACCENT_BRIGHT;
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.7f)
            );
            setToast("Выбито скинов: " + this.multiWonSkins.size(), false);
        } else if (message != null && !message.isBlank()) {
            this.caseBannerMsg = message;
            this.caseBannerColor = C_ACCENT_BRIGHT;
            setToast(message, false);
        }
    }

    private void buildIdleReel() {
        this.reelCards.clear();
        List<SkinCatalog.SkinInfo> pool = !this.catalog.casePool().isEmpty()
                ? this.catalog.casePool()
                : this.catalog.allCs2Skins();
        if (pool.isEmpty()) return;
        for (int i = 0; i < 16; i++) {
            this.reelCards.add(pool.get(this.rng.nextInt(pool.size())));
        }
    }

    private void buildSpinReel(SkinCatalog.SkinInfo winner) {
        this.reelCards.clear();
        List<SkinCatalog.SkinInfo> pool = !this.catalog.casePool().isEmpty()
                ? this.catalog.casePool()
                : this.catalog.allCs2Skins();
        if (pool.isEmpty()) {
            this.reelCards.add(winner);
            return;
        }
        for (int i = 0; i < ROULETTE_TOTAL_CARDS; i++) {
            this.reelCards.add(i == ROULETTE_WINNER_INDEX ? winner : pool.get(this.rng.nextInt(pool.size())));
        }
    }

    private void setToast(String msg) {
        setToast(msg, false);
    }

    private void setToast(String msg, boolean error) {
        this.statusToast = msg == null ? "" : msg;
        this.statusToastError = error;
        this.statusToastUntil = System.currentTimeMillis() + 3400L;
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.15f, 0.4f)
        );
    }

    private int countOwnedCs2() {
        int c = 0;
        for (SkinCatalog.SkinInfo s : this.catalog.allCs2Skins()) {
            if (isSkinOwned(s.id())) c++;
        }
        return c;
    }

    private int countOwnedCs2ByRarity(String rarity) {
        int c = 0;
        for (SkinCatalog.SkinInfo s : this.catalog.allCs2Skins()) {
            if (rarity.equalsIgnoreCase(s.rarityId()) && isSkinOwned(s.id())) c++;
        }
        return c;
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String label, int mx, int my,
                            int bg, int bgHover, int border, int textColor, Runnable action) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov && action != null ? bgHover : bg);
        drawBorder(g, x, y, w, h, hov && action != null ? C_ACCENT : border);
        int tw = this.font.width(label);
        g.drawString(this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, textColor, false);
        if (action != null) {
            this.hits.add(new HitRect(x, y, w, h, action));
        }
    }

    private int drawSubTabs(GuiGraphics g, int x, int y, String[] labels, int activeIdx, int mx, int my, java.util.function.IntConsumer onSelect) {
        int tx = x;
        int h = 20;
        for (int i = 0; i < labels.length; i++) {
            int idx = i;
            int w = this.font.width(labels[i]) + 18;
            boolean act = i == activeIdx;
            boolean hov = mx >= tx && mx < tx + w && my >= y && my < y + h;
            g.fill(tx, y, tx + w, y + h, act ? C_BG_SELECTED : (hov ? C_BG_CARD_HOV : C_BG_PANEL));
            drawBorder(g, tx, y, w, h, act ? C_ACCENT : C_BORDER);
            if (act) g.fill(tx, y + h - 2, tx + w, y + h, C_ACCENT);
            g.drawString(this.font, labels[i], tx + 9, y + 6, act ? C_TEXT : C_MUTED, false);
            this.hits.add(new HitRect(tx, y, w, h, () -> {
                onSelect.accept(idx);
                playClick();
            }));
            tx += w + 6;
        }
        return tx;
    }

    private void drawProgressBar(GuiGraphics g, int x, int y, int w, int h, double ratio, int fillColor) {
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        g.fill(x, y, x + w, y + h, 0xFF05070A);
        int fw = (int) Math.round(ratio * w);
        if (fw > 0) {
            g.fill(x, y, x + fw, y + h, fillColor);
        }
    }

    private String trimToWidth(String s, int maxW) {
        if (this.font.width(s) <= maxW) return s;
        String ell = "…";
        int ew = this.font.width(ell);
        return this.font.plainSubstrByWidth(s, Math.max(8, maxW - ew)) + ell;
    }

    private void drawScaledItem(GuiGraphics g, ItemStack stack, float x, float y, float scale) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        g.renderItem(stack, 0, 0);
        pose.popPose();
    }

    private static String formatMmSs(int sec) {
        int m = Math.max(0, sec) / 60;
        int s = Math.max(0, sec) % 60;
        return m + ":" + (s < 10 ? "0" + s : String.valueOf(s));
    }

    private static String shortCoinRu(String vKey) {
        if (PlayerCS2Data.VCOIN_COMMON.equals(vKey)) return "Обычн.";
        if (PlayerCS2Data.VCOIN_RARE.equals(vKey)) return "Редк.";
        if (PlayerCS2Data.VCOIN_LEGENDARY.equals(vKey)) return "Легенд.";
        if (PlayerCS2Data.VCOIN_MYTHIC.equals(vKey)) return "Мифич.";
        return "";
    }

    private static int coinColor(String vKey) {
        if (PlayerCS2Data.VCOIN_COMMON.equals(vKey)) return 0xFFD4D8DF;
        if (PlayerCS2Data.VCOIN_RARE.equals(vKey)) return C_ACCENT_BRIGHT;
        if (PlayerCS2Data.VCOIN_LEGENDARY.equals(vKey)) return C_PINK;
        if (PlayerCS2Data.VCOIN_MYTHIC.equals(vKey)) return C_RED;
        return C_MUTED;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Empty: render() draws backdrop once before window contents
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.hits.clear();
        this.clippedHits.clear();
        this.modalHits.clear();
        this.pendingTooltip = null;
        this.pendingItemTooltip = null;
        g.fillGradient(0, 0, this.width, this.height, 0x9E040609, 0xB806080C);

        g.fill(this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, C_BG_WINDOW);
        drawBorder(g, this.winX, this.winY, this.winW, this.winH, C_BORDER_STRONG);
        g.fill(this.winX + 1, this.winY + 1, this.winX + this.winW - 1, this.winY + 2, C_ACCENT);

        renderHeader(g, mx, my);

        switch (this.activeTab) {
            case 0 -> renderWeaponsTab(g, mx, my, pt);
            case 1 -> renderSkinsTab(g, mx, my);
            case 2 -> renderCasesTab(g, mx, my);
            case 3 -> renderContractsTab(g, mx, my);
            case 4 -> renderShopTab(g, mx, my);
            case 5 -> renderStatsTab(g, mx, my);
        }

        super.render(g, mx, my, pt);

        if (this.buyModalOpen) {
            g.flush();
            g.pose().pushPose();
            g.pose().translate(0.0f, 0.0f, 400.0f);
            renderBuyModal(g, mx, my);
            g.pose().popPose();
        } else if (this.sellAllModalOpen) {
            g.flush();
            g.pose().pushPose();
            g.pose().translate(0.0f, 0.0f, 400.0f);
            renderSellAllModal(g, mx, my);
            g.pose().popPose();
        }

        if (!this.statusToast.isEmpty() && System.currentTimeMillis() < this.statusToastUntil) {
            int tw = Math.min(this.winW - 24, this.font.width(this.statusToast) + 18);
            int tx = this.winX + (this.winW - tw) / 2;
            int ty = this.winY + this.winH - 25;
            g.pose().pushPose();
            g.pose().translate(0.0f, 0.0f, 600.0f);
            g.fill(tx, ty, tx + tw, ty + 18, this.statusToastError ? 0xF21E0C0F : 0xF20B1410);
            drawBorder(g, tx, ty, tw, 18, this.statusToastError ? C_RED : C_ACCENT);
            g.drawString(this.font, trimToWidth(this.statusToast, tw - 16), tx + 9, ty + 5,
                    this.statusToastError ? 0xFFFFB4B4 : C_TEXT, false);
            g.pose().popPose();
        }

        if (!isAnyModalOpen()) {
            if (this.pendingItemTooltip != null && !this.pendingItemTooltip.isEmpty()) {
                g.renderTooltip(this.font, this.pendingItemTooltip, mx, my);
            } else if (this.pendingTooltip != null && !this.pendingTooltip.isEmpty()) {
                g.renderComponentTooltip(this.font, this.pendingTooltip, mx, my);
            }
        }
    }

    private void renderHeader(GuiGraphics g, int mx, int my) {
        g.fill(this.winX + 1, this.winY + 2, this.winX + this.winW - 1, this.winY + this.headerH, C_BG_PANEL);
        g.fill(this.winX + 1, this.winY + this.headerH, this.winX + this.winW - 1, this.winY + this.headerH + 1, C_BORDER);

        int bx = this.winX + 10;
        g.fill(bx, this.winY + 11, bx + 4, this.winY + 17, C_ACCENT);
        g.drawString(this.font, "EXODUS", bx + 8, this.winY + 10, C_TEXT, false);

        int claimable = ClientCS2Cache.countClaimableContracts();
        String[] labels = {
                "Оружие",
                "Скины",
                "Кейсы" + (ClientCS2Cache.cases > 0 ? " " + ClientCS2Cache.cases : ""),
                "Контракты" + (claimable > 0 ? " " + claimable : ""),
                "Магазин",
                "Статы"
        };

        int tx = bx + this.font.width("EXODUS") + 14;
        for (int i = 0; i < labels.length; i++) {
            int tabIdx = i;
            int tw = this.font.width(labels[i]) + 11;
            boolean active = this.activeTab == i;
            boolean hov = mx >= tx && mx < tx + tw && my >= this.winY + 4 && my < this.winY + this.headerH;
            if (active) {
                g.fill(tx, this.winY + 4, tx + tw, this.winY + this.headerH, C_BG_SELECTED);
                g.fill(tx, this.winY + this.headerH - 2, tx + tw, this.winY + this.headerH, C_ACCENT);
            } else if (hov) {
                g.fill(tx, this.winY + 4, tx + tw, this.winY + this.headerH, C_BG_CARD_HOV);
            }
            boolean highlight = (i == 2 && ClientCS2Cache.cases > 0) || (i == 3 && claimable > 0);
            int tc = active ? C_TEXT : (highlight ? C_ACCENT_BRIGHT : C_MUTED);
            g.drawString(this.font, labels[i], tx + 5, this.winY + 10, tc, false);
            this.hits.add(new HitRect(tx, this.winY + 4, tw, this.headerH - 4, () -> switchTab(tabIdx)));
            tx += tw + 2;
        }

        // Compact Loadout button right after tabs
        String loLbl = "Слот";
        int loW = this.font.width(loLbl) + 10;
        drawButton(g, tx + 2, this.winY + 6, loW, 17, loLbl, mx, my,
                C_BG_CARD, C_ACCENT_DARK, C_BORDER_STRONG, C_ACCENT_BRIGHT, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SOpenLoadoutPayload());
                    playClick();
                });
        tx += loW + 6;

        // Right cluster: Close | Cases badge | Virtual Coin Wallet pill (real coin icons!)
        int closeX = this.winX + this.winW - 23;
        drawButton(g, closeX, this.winY + 6, 17, 17, "✕", mx, my,
                C_BG_CARD, 0xFF3A1A1E, C_BORDER, C_MUTED, this::onClose);

        String bal = "Кейсы: " + ClientCS2Cache.cases;
        int bw = this.font.width(bal) + 12;
        int balX = closeX - bw - 5;
        drawButton(g, balX, this.winY + 6, bw, 17, bal, mx, my,
                ClientCS2Cache.cases > 0 ? C_ACCENT_DARK : C_BG_CARD,
                C_ACCENT_HOV,
                ClientCS2Cache.cases > 0 ? C_ACCENT : C_BORDER,
                ClientCS2Cache.cases > 0 ? C_ACCENT_BRIGHT : C_MUTED,
                () -> switchTab(2));

        // Virtual Coin Wallet pill
        String[] vKeys = {
                PlayerCS2Data.VCOIN_COMMON, PlayerCS2Data.VCOIN_RARE,
                PlayerCS2Data.VCOIN_LEGENDARY, PlayerCS2Data.VCOIN_MYTHIC
        };
        int[] vVals = {
                ClientCS2Cache.vCoinCommon, ClientCS2Cache.vCoinRare,
                ClientCS2Cache.vCoinLegendary, ClientCS2Cache.vCoinMythic
        };
        int invTotal = ClientCS2Cache.totalInventoryCoins();
        String plusTag = invTotal > 0 ? " +" + invTotal : "";

        int pillW = 10 + (invTotal > 0 ? this.font.width(plusTag) + 2 : 0);
        for (int i = 0; i < 4; i++) {
            pillW += 13 + this.font.width(String.valueOf(vVals[i])) + (i < 3 ? 6 : 0);
        }
        int pillX = balX - pillW - 5;
        if (pillX > tx + 4) {
            boolean hov = mx >= pillX && mx < pillX + pillW && my >= this.winY + 6 && my < this.winY + 23;
            g.fill(pillX, this.winY + 6, pillX + pillW, this.winY + 23, hov ? C_BG_CARD_HOV : C_BG_CARD);
            drawBorder(g, pillX, this.winY + 6, pillW, 17, (hov || invTotal > 0) ? C_ACCENT : C_BORDER);

            int cx = pillX + 5;
            for (int i = 0; i < 4; i++) {
                drawCoinIcon(g, vKeys[i], cx, this.winY + 8.5f, 0.75f);
                cx += 13;
                String s = String.valueOf(vVals[i]);
                g.drawString(this.font, s, cx, this.winY + 11, vVals[i] > 0 ? coinColor(vKeys[i]) : C_DIM, false);
                cx += this.font.width(s) + (i < 3 ? 6 : 0);
            }
            if (invTotal > 0) {
                g.drawString(this.font, plusTag, cx + 1, this.winY + 11, C_ACCENT_BRIGHT, false);
            }

            this.hits.add(new HitRect(pillX, this.winY + 6, pillW, 17, () -> {
                if (invTotal > 0) {
                    PacketDistributor.sendToServer(new ModNetworking.C2SDepositCoinsPayload());
                } else {
                    switchTab(4);
                }
                playClick();
            }));

            if (hov) {
                List<Component> tip = new ArrayList<>();
                tip.add(Component.literal("§aБаланс монет (кошелёк CS2)"));
                tip.add(Component.literal("§7Обычные монеты: §f" + ClientCS2Cache.vCoinCommon));
                tip.add(Component.literal("§aРедкие монеты: §f" + ClientCS2Cache.vCoinRare));
                tip.add(Component.literal("§dЛегендарные монеты: §f" + ClientCS2Cache.vCoinLegendary));
                tip.add(Component.literal("§cМифические монеты: §f" + ClientCS2Cache.vCoinMythic));
                if (invTotal > 0) {
                    tip.add(Component.literal("§eКлик — внести +" + invTotal + " из инвентаря"));
                } else {
                    tip.add(Component.literal("§8Клик — открыть Магазин"));
                }
                this.pendingTooltip = tip;
            }
        }
    }

    // =========================================================================
    // TAB 0: WEAPONS & SKINS
    // =========================================================================
    private void renderWeaponsTab(GuiGraphics g, int mx, int my, float pt) {
        int leftW = Math.max(150, Math.min(188, (int) (this.bodyW * 0.28)));
        int leftX = this.bodyX;
        int leftY = this.bodyY;

        g.fill(leftX, leftY, leftX + leftW, leftY + this.bodyH, C_BG_PANEL);
        drawBorder(g, leftX, leftY, leftW, this.bodyH, C_BORDER);

        this.searchBox.setX(leftX + 6);
        this.searchBox.setY(leftY + 6);
        this.searchBox.setWidth(leftW - 12);
        this.searchBox.setHeight(16);

        int chipY = leftY + 26;
        String[] fNames = {"Все", "Киллы", "Фарм"};
        int chipW = (leftW - 16) / 3;
        for (int i = 0; i < 3; i++) {
            int fi = i;
            int cx = leftX + 6 + i * (chipW + 2);
            boolean act = this.weaponFilter == i;
            drawButton(g, cx, chipY, chipW, 14, fNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_ACCENT : C_BORDER, act ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                        this.weaponFilter = fi;
                        this.gunListScroll = 0;
                        playClick();
                    });
        }

        String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<SkinCatalog.GunInfo> filtered = new ArrayList<>();
        for (SkinCatalog.GunInfo gi : this.catalog.guns()) {
            int kills = ClientCS2Cache.getGunKills(gi.gunId());
            boolean hasLockedKill = gi.killTiers().stream().anyMatch(t -> !isSkinOwned(t.id()));
            if (this.weaponFilter == 1 && kills <= 0) continue;
            if (this.weaponFilter == 2 && !hasLockedKill) continue;
            if (!q.isEmpty() && !gi.displayName().toLowerCase(Locale.ROOT).contains(q)
                    && !gi.gunId().toLowerCase(Locale.ROOT).contains(q)) continue;
            filtered.add(gi);
        }
        filtered.sort(Comparator
                .comparingInt((SkinCatalog.GunInfo gi) -> -ClientCS2Cache.getGunKills(gi.gunId()))
                .thenComparing(SkinCatalog.GunInfo::displayName, String.CASE_INSENSITIVE_ORDER));

        int listX = leftX + 5;
        int listY = leftY + 45;
        int listW = leftW - 10;
        int listH = this.bodyH - 50;
        int rowH = 24;
        int maxScroll = Math.max(0, filtered.size() * rowH - listH);
        this.gunListScroll = Math.max(0, Math.min(maxScroll, this.gunListScroll));

        g.enableScissor(listX, listY, listX + listW, listY + listH);
        for (int i = 0; i < filtered.size(); i++) {
            int ry = listY + i * rowH - (int) this.gunListScroll;
            if (ry + rowH < listY || ry > listY + listH) continue;
            SkinCatalog.GunInfo gi = filtered.get(i);
            boolean sel = gi.gunId().equals(this.selectedGunId);
            boolean hov = mx >= listX && mx < listX + listW && my >= Math.max(ry, listY) && my < Math.min(ry + rowH - 2, listY + listH);
            g.fill(listX, ry, listX + listW, ry + rowH - 2, sel ? C_BG_SELECTED : (hov ? C_BG_CARD_HOV : C_BG_CARD));
            if (sel) g.fill(listX, ry, listX + 2, ry + rowH - 2, C_ACCENT);

            g.renderItem(getGunIcon(gi.gunId()), listX + 4, ry + 3);
            int kills = ClientCS2Cache.getGunKills(gi.gunId());
            int owned = 0;
            for (SkinCatalog.SkinInfo s : gi.allSkins()) if (isSkinOwned(s.id())) owned++;
            String rightTxt = (kills > 0 ? "§a" + kills : "§80") + " §7" + owned + "/" + gi.allSkins().size();
            int rw = this.font.width(rightTxt);
            g.drawString(this.font, trimToWidth(gi.displayName(), listW - 28 - rw), listX + 23, ry + 7, sel ? C_TEXT : 0xFFC5CCD4, false);
            g.drawString(this.font, rightTxt, listX + listW - rw - 4, ry + 7, C_MUTED, false);

            String targetGun = gi.gunId();
            this.clippedHits.add(new HitRect(listX, Math.max(ry, listY), listW, Math.min(ry + rowH - 2, listY + listH) - Math.max(ry, listY), () -> {
                selectGun(targetGun, null);
                playClick();
            }));
        }
        g.disableScissor();

        if (filtered.isEmpty()) {
            g.drawString(this.font, "Пусто", listX + 10, listY + 14, C_DIM, false);
        }

        int rightX = leftX + leftW + 8;
        int rightW = this.bodyW - leftW - 8;
        int stripH = 82;
        int topH = this.bodyH - stripH - 8;

        SkinCatalog.GunInfo selGun = this.selectedGunId != null ? this.catalog.gunById().get(this.selectedGunId) : null;
        SkinCatalog.SkinInfo selSkin = this.selectedSkinId != null ? this.catalog.skinById().get(this.selectedSkinId) : null;

        // 3D Podium
        int podiumW = (int) (rightW * 0.56);
        g.fill(rightX, leftY, rightX + podiumW, leftY + topH, 0xFF06090C);
        drawBorder(g, rightX, leftY, podiumW, topH, C_BORDER);
        this.podium.setBounds(rightX + 2, leftY + 2, podiumW - 4, topH - 4);
        this.podium.render(g, pt, 0);

        g.drawString(this.font, "3D • мышь / колесо", rightX + 8, leftY + topH - 13, C_DIM, false);
        drawButton(g, rightX + podiumW - 46, leftY + 6, 40, 14, "Сброс", mx, my,
                C_BG_PANEL, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                    this.podium.resetView();
                    playClick();
                });

        // Info Card
        int infoX = rightX + podiumW + 8;
        int infoW = rightW - podiumW - 8;
        g.fill(infoX, leftY, infoX + infoW, leftY + topH, C_BG_PANEL);
        drawBorder(g, infoX, leftY, infoW, topH, C_BORDER);

        if (selGun != null) {
            int iy = leftY + 10;
            int ix = infoX + 10;
            int iw = infoW - 20;
            int gunKills = ClientCS2Cache.getGunKills(selGun.gunId());
            int gunHs = ClientCS2Cache.getGunHeadshots(selGun.gunId());
            WeaponClasses.WeaponClass wc = WeaponClasses.classify(selGun.gunId());

            String badge = wc.shortRu();
            int bw = this.font.width(badge) + 8;
            g.fill(ix + iw - bw, iy - 1, ix + iw, iy + 10, C_BG_CARD);
            drawBorder(g, ix + iw - bw, iy - 1, bw, 11, wc.color());
            g.drawString(this.font, badge, ix + iw - bw + 4, iy + 1, wc.color(), false);

            g.drawString(this.font, trimToWidth(selGun.displayName(), iw - bw - 6), ix, iy, C_TEXT, false);
            iy += 14;
            g.drawString(this.font, "Киллов: §a" + gunKills + "  §8•  §7ХШ: §a" + gunHs, ix, iy, C_MUTED, false);
            iy += 14;

            for (SkinCatalog.KillSkinTier tier : selGun.killTiers()) {
                if (iy + 18 > leftY + topH - 86) break;
                boolean own = isSkinOwned(tier.id());
                String label = (own ? "§a✔ " : "§7▸ ") + shortFinish(tier.name()) + " §8" + Math.min(gunKills, tier.requiredKills()) + "/" + tier.requiredKills();
                g.drawString(this.font, trimToWidth(label, iw), ix, iy, C_TEXT, false);
                iy += 10;
                drawProgressBar(g, ix, iy, iw, 3, gunKills / (double) tier.requiredKills(), C_ACCENT);
                iy += 9;
            }

            g.fill(ix, iy + 1, ix + iw, iy + 2, C_BORDER);
            iy += 8;

            if (selSkin != null) {
                int rCol = SkinCatalog.rarityColor(selSkin.rarityId());
                g.fill(ix, iy, ix + 2, iy + 21, rCol);
                g.drawString(this.font, trimToWidth(shortFinish(selSkin.name()), iw - 8), ix + 7, iy, C_TEXT, false);
                g.drawString(this.font, trimToWidth(SkinCatalog.rarityLabelRu(selSkin.rarityId()), iw - 8), ix + 7, iy + 12, rCol, false);
                iy += 28;

                boolean owned = isSkinOwned(selSkin.id());
                String src = selSkin.isCs2()
                        ? (selSkin.requiredKills() > 0 ? "За " + selSkin.requiredKills() + " киллов" : "Кейс Exodus CS2")
                        : (selSkin.collection().isBlank() ? "Пак скинов" : selSkin.collection());
                g.drawString(this.font, trimToWidth(src, iw), ix, iy, C_MUTED, false);
                iy += 12;

                String fxTheme = KillFxHandler.fxLabelFor(selSkin);
                String fxCol = "legendary".equalsIgnoreCase(selSkin.rarityId()) ? "§c"
                        : ("epic".equalsIgnoreCase(selSkin.rarityId()) ? "§d" : "§9");
                g.drawString(this.font, trimToWidth((owned ? "§a✔ Открыт" : "§8✖ Закрыт") + "  " + fxCol + "★ " + fxTheme, iw), ix, iy, C_MUTED, false);

                int btnY = leftY + topH - 26;
                Minecraft mc = Minecraft.getInstance();
                boolean holdingGun = mc.player != null && (
                        selGun.gunId().equals(TACZSkinHelper.getGunId(mc.player.getMainHandItem())) ||
                        selGun.gunId().equals(TACZSkinHelper.getGunId(mc.player.getOffhandItem()))
                );
                if (owned && holdingGun) {
                    int eqW = iw - 44;
                    String sId = selSkin.id();
                    drawButton(g, ix, btnY, eqW, 19, "Надеть", mx, my,
                            C_ACCENT_DARK, C_ACCENT_HOV, C_ACCENT, C_ACCENT_BRIGHT, () -> {
                                PacketDistributor.sendToServer(ApplySkinPayload.equip(sId));
                                setToast("Скин применён: " + shortFinish(selSkin.name()));
                                playClick();
                            });
                    drawButton(g, ix + eqW + 4, btnY, 40, 19, "Снять", mx, my,
                            C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                                PacketDistributor.sendToServer(ApplySkinPayload.removeSkin());
                                setToast("Скин снят");
                                playClick();
                            });
                } else if (owned) {
                    g.drawString(this.font, trimToWidth("§8Возьмите пушку в руку", iw), ix, btnY + 5, C_MUTED, false);
                } else {
                    drawButton(g, ix, btnY, iw, 19, selSkin.requiredKills() > 0 ? "За " + selSkin.requiredKills() + " киллов" : "В кейсы →",
                            mx, my,
                            selSkin.requiredKills() > 0 ? C_BG_CARD : C_ACCENT_DARK,
                            selSkin.requiredKills() > 0 ? C_BG_CARD : C_ACCENT_HOV,
                            selSkin.requiredKills() > 0 ? C_BORDER : C_ACCENT,
                            selSkin.requiredKills() > 0 ? C_MUTED : C_ACCENT_BRIGHT,
                            selSkin.requiredKills() > 0 ? null : () -> switchTab(2));
                }
            }
        }

        // Bottom skins strip
        int stripY = leftY + topH + 8;
        g.fill(rightX, stripY, rightX + rightW, stripY + stripH, C_BG_PANEL);
        drawBorder(g, rightX, stripY, rightW, stripH, C_BORDER);
        g.drawString(this.font, "Доступные скины" + (selGun != null ? " (" + selGun.allSkins().size() + ")" : ""),
                rightX + 8, stripY + 6, C_MUTED, false);

        if (selGun != null) {
            int sx = rightX + 6;
            int sy = stripY + 18;
            int sw = rightW - 12;
            int sh = stripH - 23;
            int cardW = 86;
            int cardGap = 6;
            int maxSx = Math.max(0, selGun.allSkins().size() * (cardW + cardGap) - sw);
            this.gunSkinsScrollX = Math.max(0, Math.min(maxSx, this.gunSkinsScrollX));

            g.enableScissor(sx, sy, sx + sw, sy + sh);
            for (int i = 0; i < selGun.allSkins().size(); i++) {
                SkinCatalog.SkinInfo s = selGun.allSkins().get(i);
                int cx = sx + i * (cardW + cardGap) - (int) this.gunSkinsScrollX;
                if (cx + cardW < sx || cx > sx + sw) continue;

                boolean sel = s.id().equals(this.selectedSkinId);
                boolean owned = isSkinOwned(s.id());
                boolean hov = mx >= Math.max(cx, sx) && mx < Math.min(cx + cardW, sx + sw) && my >= sy && my < sy + sh;

                g.fill(cx, sy, cx + cardW, sy + sh, sel ? C_BG_SELECTED : (hov ? C_BG_CARD_HOV : C_BG_CARD));
                g.fill(cx, sy + sh - 2, cx + cardW, sy + sh, SkinCatalog.rarityColor(s.rarityId()));
                drawBorder(g, cx, sy, cardW, sh, sel ? C_ACCENT : C_BORDER);

                drawScaledItem(g, getSkinIcon(s.gunId(), s.id()), cx + (cardW - 28) / 2.0f, sy + 8.0f, 1.75f);
                g.drawString(this.font, owned ? "§a✔" : "§8✖", cx + cardW - 11, sy + 3, owned ? C_ACCENT_BRIGHT : C_DIM, false);
                g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 8), cx + 4, sy + sh - 13, owned ? C_TEXT : C_MUTED, false);

                String clickSkinId = s.id();
                this.clippedHits.add(new HitRect(Math.max(cx, sx), sy, Math.min(cx + cardW, sx + sw) - Math.max(cx, sx), sh, () -> {
                    this.selectedSkinId = clickSkinId;
                    refreshPodiumStack();
                    playClick();
                }));
            }
            g.disableScissor();
        }
    }

    // =========================================================================
    // TAB 1: INVENTORY SKINS
    // =========================================================================
    private void renderSkinsTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        g.fill(x, y, x + this.bodyW, y + this.bodyH, C_BG_PANEL);
        drawBorder(g, x, y, this.bodyW, this.bodyH, C_BORDER);

        this.searchBox.setX(x + 8);
        this.searchBox.setY(y + 8);
        this.searchBox.setWidth(150);
        this.searchBox.setHeight(16);

        int cx = x + 166;
        String[] rNames = {"Все", "Тайное", "Epic", "Rare"};
        for (int i = 0; i < rNames.length; i++) {
            int ri = i;
            int cw = this.font.width(rNames[i]) + 12;
            boolean act = this.skinRarityFilter == i;
            drawButton(g, cx, y + 8, cw, 16, rNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_ACCENT : C_BORDER, act ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                        this.skinRarityFilter = ri;
                        this.invGridScroll = 0;
                        playClick();
                    });
            cx += cw + 4;
        }

        int ownedCs2 = countOwnedCs2();
        int totalCs2 = this.catalog.allCs2Skins().size();
        String lockLabel = (this.showLockedSkins ? "§a✔ " : "§8○ ") + "Закрытые (" + ownedCs2 + "/" + totalCs2 + ")";
        int lw = this.font.width(lockLabel) + 14;
        drawButton(g, x + this.bodyW - lw - 8, y + 8, lw, 16, lockLabel, mx, my,
                this.showLockedSkins ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                this.showLockedSkins ? C_ACCENT : C_BORDER, C_TEXT, () -> {
                    this.showLockedSkins = !this.showLockedSkins;
                    this.invGridScroll = 0;
                    playClick();
                });

        String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<SkinCatalog.SkinInfo> items = new ArrayList<>();
        for (SkinCatalog.SkinInfo s : this.catalog.allCs2Skins()) {
            boolean own = isSkinOwned(s.id());
            if (!this.showLockedSkins && !own) continue;
            if (this.skinRarityFilter == 1 && !"legendary".equals(s.rarityId())) continue;
            if (this.skinRarityFilter == 2 && !"epic".equals(s.rarityId())) continue;
            if (this.skinRarityFilter == 3 && !"rare".equals(s.rarityId())) continue;
            if (!q.isEmpty() && !s.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            items.add(s);
        }

        int gx = x + 8;
        int gy = y + 32;
        int gw = this.bodyW - 16;
        int gh = this.bodyH - 40;
        int cols = Math.max(3, gw / 118);
        int gap = 6;
        int cardW = (gw - (cols - 1) * gap) / cols;
        int cardH = 56;
        int rows = (int) Math.ceil(items.size() / (double) cols);
        int maxScroll = Math.max(0, rows * (cardH + gap) - gh);
        this.invGridScroll = Math.max(0, Math.min(maxScroll, this.invGridScroll));

        g.enableScissor(gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < items.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int px = gx + col * (cardW + gap);
            int py = gy + row * (cardH + gap) - (int) this.invGridScroll;
            if (py + cardH < gy || py > gy + gh) continue;

            SkinCatalog.SkinInfo s = items.get(i);
            boolean own = isSkinOwned(s.id());
            int rCol = SkinCatalog.rarityColor(s.rarityId());
            boolean hov = mx >= px && mx < px + cardW && my >= Math.max(py, gy) && my < Math.min(py + cardH, gy + gh);

            g.fill(px, py, px + cardW, py + cardH, hov ? C_BG_CARD_HOV : C_BG_CARD);
            g.fill(px, py + cardH - 2, px + cardW, py + cardH, rCol);
            drawBorder(g, px, py, cardW, cardH, hov ? C_ACCENT : C_BORDER);

            drawScaledItem(g, getSkinIcon(s.gunId(), s.id()), px + 5.0f, py + 4.0f, 1.5f);
            g.drawString(this.font, own ? "§a✔" : "§8✖", px + cardW - 12, py + 5, own ? C_ACCENT_BRIGHT : C_DIM, false);
            g.drawString(this.font, trimToWidth(shortGun(s.name()), cardW - 44), px + 33, py + 10, C_MUTED, false);
            g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 12), px + 6, py + 32, own ? C_TEXT : C_MUTED, false);
            g.drawString(this.font, s.requiredKills() > 0 ? s.requiredKills() + " киллов" : "Кейс CS2", px + 6, py + 43, C_DIM, false);

            String tg = s.gunId();
            String ts = s.id();
            this.clippedHits.add(new HitRect(px, Math.max(py, gy), cardW, Math.min(py + cardH, gy + gh) - Math.max(py, gy), () -> {
                selectGun(tg, ts);
                switchTab(0);
            }));
        }
        g.disableScissor();

        if (items.isEmpty()) {
            String msg = this.showLockedSkins ? "Пусто" : "Скины ещё не выбиты — включи «Закрытые»";
            g.drawString(this.font, msg, gx + Math.max(0, (gw - this.font.width(msg)) / 2), gy + gh / 2 - 4, C_MUTED, false);
        }
    }

    // =========================================================================
    // TAB 2: CASES (Roulette + Zero Spoiler + Exchange with Real Coin Icons)
    // =========================================================================
    private void renderCasesTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        int stageH = 152;
        g.fill(x, y, x + w, y + stageH, C_BG_PANEL);
        drawBorder(g, x, y, w, stageH, C_BORDER);

        g.drawString(this.font, "Кейс Exodus CS2 • Тайное", x + 12, y + 8, C_TEXT, false);
        String balStr = "Доступно: §a" + ClientCS2Cache.cases + " " + PlayerCS2Data.pluralCases(ClientCS2Cache.cases);
        g.drawString(this.font, balStr, x + w - this.font.width(balStr) - 12, y + 8, C_MUTED, false);

        int reelX = x + 12;
        int reelY = y + 23;
        int reelW = w - 24;
        int reelH = 90;
        g.fill(reelX, reelY, reelX + reelW, reelY + reelH, 0xFF05070A);
        drawBorder(g, reelX, reelY, reelW, reelH, C_BORDER_STRONG);

        if (!this.spinning && !this.multiWonSkins.isEmpty()) {
            int count = this.multiWonSkins.size();
            int mGap = 6;
            int mCardW = (reelW - 12 - mGap * (count - 1)) / Math.max(1, count);
            int mStartX = reelX + 6;
            for (int i = 0; i < count; i++) {
                SkinCatalog.SkinInfo s = this.multiWonSkins.get(i);
                int cx = mStartX + i * (mCardW + mGap);
                int cy = reelY + 5;
                int ch = reelH - 10;
                int rCol = SkinCatalog.rarityColor(s.rarityId());
                boolean hov = mx >= cx && mx < cx + mCardW && my >= cy && my < cy + ch;
                g.fill(cx, cy, cx + mCardW, cy + ch, hov ? C_BG_CARD_HOV : C_BG_SELECTED);
                g.fill(cx, cy + ch - 3, cx + mCardW, cy + ch, rCol);
                drawBorder(g, cx, cy, mCardW, ch, hov ? C_ACCENT_BRIGHT : C_ACCENT);
                drawScaledItem(g, getSkinIcon(s.gunId(), s.id()), cx + (mCardW - 36) / 2.0f, cy + 8.0f, 2.25f);
                g.drawString(this.font, trimToWidth(shortGun(s.name()), mCardW - 8), cx + 4, cy + ch - 25, C_MUTED, false);
                g.drawString(this.font, trimToWidth(shortFinish(s.name()), mCardW - 8), cx + 4, cy + ch - 14, C_TEXT, false);
                String tg = s.gunId();
                String ts = s.id();
                this.hits.add(new HitRect(cx, cy, mCardW, ch, () -> {
                    selectGun(tg, ts);
                    switchTab(0);
                }));
            }
        } else {
            int cardW = 104;
            int cardGap = 5;
            int stepPx = cardW + cardGap;
            int centerPx = reelX + reelW / 2;

            if (this.spinning) {
                long elapsed = System.currentTimeMillis() - this.spinStartMs;
                double t = Math.min(1.0, elapsed / (double) ROULETTE_DURATION_MS);
                double ease = 1.0 - Math.pow(1.0 - t, 3.0);
                double targetOffset = ROULETTE_WINNER_INDEX * stepPx + (cardW / 2.0) - (reelW / 2.0);
                this.spinOffsetPx = targetOffset * ease;

                int curIdx = (int) Math.floor((this.spinOffsetPx + reelW / 2.0) / stepPx);
                if (curIdx != this.lastTickCardIdx) {
                    this.lastTickCardIdx = curIdx;
                    float pitch = (float) (0.95 + 0.5 * t);
                    Minecraft.getInstance().getSoundManager().play(
                            SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.5f)
                    );
                }
                if (t >= 1.0) {
                    this.spinning = false;
                    if (this.wonSkin != null) {
                        this.caseBannerMsg = this.wonSkin.name();
                        this.caseBannerColor = SkinCatalog.rarityColor(this.wonSkin.rarityId());
                    }
                }
            } else if (this.wonSkin == null && !this.reelCards.isEmpty()) {
                this.spinOffsetPx = (System.currentTimeMillis() / 45.0) % (Math.max(1, this.reelCards.size() - 6) * stepPx);
            }

            g.enableScissor(reelX + 1, reelY + 1, reelX + reelW - 1, reelY + reelH - 1);
            for (int i = 0; i < this.reelCards.size(); i++) {
                SkinCatalog.SkinInfo s = this.reelCards.get(i);
                int cx = reelX + (int) Math.round(i * stepPx - this.spinOffsetPx);
                if (cx + cardW < reelX || cx > reelX + reelW) continue;
                int rCol = SkinCatalog.rarityColor(s.rarityId());
                boolean isWin = !this.spinning && this.wonSkin != null && i == ROULETTE_WINNER_INDEX;
                g.fill(cx, reelY + 4, cx + cardW, reelY + reelH - 4, isWin ? C_BG_SELECTED : C_BG_CARD);
                g.fill(cx, reelY + reelH - 7, cx + cardW, reelY + reelH - 4, rCol);
                drawBorder(g, cx, reelY + 4, cardW, reelH - 8, isWin ? C_ACCENT : C_BORDER);
                drawScaledItem(g, getSkinIcon(s.gunId(), s.id()), cx + (cardW - 40) / 2.0f, reelY + 10.0f, 2.5f);
                g.drawString(this.font, trimToWidth(shortGun(s.name()), cardW - 10), cx + 5, reelY + 55, C_MUTED, false);
                g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 10), cx + 5, reelY + 67, C_TEXT, false);
            }
            g.disableScissor();

            g.fill(centerPx, reelY, centerPx + 2, reelY + reelH, C_ACCENT);
            g.fill(centerPx - 3, reelY, centerPx + 5, reelY + 3, C_ACCENT);
            g.fill(centerPx - 3, reelY + reelH - 3, centerPx + 5, reelY + reelH, C_ACCENT);
        }

        int actY = y + 120;
        if (this.spinning || this.awaitingServerRoll) {
            String spinTxt = this.awaitingServerRoll ? "Запрос..." : "Крутится рулетка...";
            g.drawString(this.font, spinTxt, x + (w - this.font.width(spinTxt)) / 2, actY + 8, C_ACCENT_BRIGHT, false);
        } else {
            int multiCnt = Math.min(5, ClientCS2Cache.cases);
            boolean can1 = ClientCS2Cache.cases >= 1;
            boolean canMulti = ClientCS2Cache.cases >= 2;
            String multiLabel = multiCnt >= 2 ? "ОТКРЫТЬ ×" + multiCnt : "ОТКРЫТЬ ×5";

            if (!this.caseBannerMsg.isEmpty() && this.wonSkin != null && this.multiWonSkins.isEmpty()) {
                g.drawString(this.font, trimToWidth("§a★ " + this.caseBannerMsg, w - 318), x + 12, actY + 7, this.caseBannerColor, false);
                int rightBtnX = x + w - 12 - 90;
                String wg = this.wonSkin.gunId();
                String ws = this.wonSkin.id();
                drawButton(g, rightBtnX, actY + 1, 90, 22, "Осмотреть 3D", mx, my,
                        C_BG_CARD, C_BG_CARD_HOV, C_ACCENT, C_TEXT, () -> {
                            selectGun(wg, ws);
                            switchTab(0);
                        });
                drawButton(g, rightBtnX - 96, actY + 1, 90, 22, multiLabel, mx, my,
                        canMulti ? C_ACCENT_DARK : C_BG_CARD,
                        canMulti ? C_ACCENT_HOV : C_BG_CARD,
                        canMulti ? C_ACCENT : C_BORDER,
                        canMulti ? C_ACCENT_BRIGHT : C_DIM,
                        canMulti ? () -> requestOpenMultiCase(multiCnt) : null);
                drawButton(g, rightBtnX - 188, actY + 1, 86, 22, can1 ? "Открыть ×1" : "Нет кейсов", mx, my,
                        C_BG_CARD, C_BG_CARD_HOV,
                        can1 ? C_ACCENT : C_BORDER,
                        can1 ? C_TEXT : C_DIM,
                        can1 ? this::requestOpenCase : null);
            } else {
                int b1W = 122, b5W = 122;
                int bx = x + (w - (b1W + 8 + b5W)) / 2;
                if (!this.caseBannerMsg.isEmpty()) {
                    g.drawString(this.font, trimToWidth("§a★ " + this.caseBannerMsg, w - 240), x + 12, actY + 7, this.caseBannerColor, false);
                    bx = x + w - 12 - (b1W + 8 + b5W);
                }
                drawButton(g, bx, actY + 1, b1W, 22, can1 ? "ОТКРЫТЬ ×1" : "НЕТ КЕЙСОВ", mx, my,
                        C_BG_CARD, C_BG_CARD_HOV,
                        can1 ? C_ACCENT : C_BORDER,
                        can1 ? C_TEXT : C_DIM,
                        can1 ? this::requestOpenCase : null);
                drawButton(g, bx + b1W + 8, actY + 1, b5W, 22, multiLabel, mx, my,
                        canMulti ? C_ACCENT_DARK : C_BG_CARD,
                        canMulti ? C_ACCENT_HOV : C_BG_CARD,
                        canMulti ? C_ACCENT : C_BORDER,
                        canMulti ? C_ACCENT_BRIGHT : C_DIM,
                        canMulti ? () -> requestOpenMultiCase(multiCnt) : null);
            }
        }

        // Bottom 2-column area: Exchange Coins -> Cases | Recent Drops (SPOILER-MASKED while spinning!)
        int botY = y + stageH + 10;
        int botH = this.bodyH - stageH - 10;
        int leftW = (int) (w * 0.58);

        g.fill(x, botY, x + leftW, botY + botH, C_BG_PANEL);
        drawBorder(g, x, botY, leftW, botH, C_BORDER);
        g.drawString(this.font, "Обмен монет на кейсы", x + 12, botY + 9, C_TEXT, false);

        int invTotal = ClientCS2Cache.totalInventoryCoins();
        String depLabel = invTotal > 0 ? "+ Внести (" + invTotal + ")" : "В инв: 0";
        int depW = this.font.width(depLabel) + 14;
        drawButton(g, x + leftW - depW - 10, botY + 6, depW, 15, depLabel, mx, my,
                invTotal > 0 ? C_ACCENT_DARK : C_BG_CARD,
                invTotal > 0 ? C_ACCENT_HOV : C_BG_CARD,
                invTotal > 0 ? C_ACCENT : C_BORDER,
                invTotal > 0 ? C_ACCENT_BRIGHT : C_DIM,
                invTotal > 0 ? () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SDepositCoinsPayload());
                    playClick();
                } : null);

        var ctc = ClientCS2Cache.balance.economy().coinToCases();
        int[] vHave = {ClientCS2Cache.vCoinCommon, ClientCS2Cache.vCoinRare, ClientCS2Cache.vCoinLegendary, ClientCS2Cache.vCoinMythic};

        int rowY = botY + 28;
        int rowH = Math.max(26, (botH - 36) / 4 - 4);
        for (int i = 0; i < Math.min(4, ctc.size()); i++) {
            int tier = i;
            ExodusBalanceConfig.CoinCaseTier ct = ctc.get(i);
            int ry = rowY + i * (rowH + 4);
            boolean can = vHave[i] >= ct.cost();
            g.fill(x + 10, ry, x + leftW - 10, ry + rowH, C_BG_CARD);
            drawBorder(g, x + 10, ry, leftW - 20, rowH, C_BORDER);
            drawCoinIcon(g, ct.coinKey(), x + 16, ry + (rowH - 14) / 2.0f, 0.875f);
            String label = PlayerCS2Data.formatCoinsRu(ct.coinKey(), ct.cost()) + "  §7→  §a+" + ct.rewardCases() + " " + PlayerCS2Data.pluralCases(ct.rewardCases());
            g.drawString(this.font, trimToWidth(label, leftW - 106), x + 35, ry + (rowH - 8) / 2, coinColor(ct.coinKey()), false);
            drawButton(g, x + leftW - 66, ry + (rowH - 16) / 2, 50, 16, "Обмен", mx, my,
                    can ? C_ACCENT_DARK : C_BG_PANEL, can ? C_ACCENT_HOV : C_BG_PANEL,
                    can ? C_ACCENT : C_BORDER, can ? C_ACCENT_BRIGHT : C_DIM, can ? () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SExchangeCoinsPayload(tier));
                        playClick();
                    } : null);
        }

        // Recent Drops (filter out the newly rolled wonSkin while spinning so zero spoiler!)
        int rx = x + leftW + 10;
        int rw = w - leftW - 10;
        g.fill(rx, botY, rx + rw, botY + botH, C_BG_PANEL);
        drawBorder(g, rx, botY, rw, botH, C_BORDER);
        g.drawString(this.font, "Последние дропы", rx + 12, botY + 9, C_TEXT, false);

        List<String> visibleDrops = new ArrayList<>();
        boolean skippedSpoiler = false;
        String hideId = (this.spinning && this.wonSkin != null) ? this.wonSkin.id() : null;
        for (String sid : ClientCS2Cache.recentDrops) {
            if (hideId != null && !skippedSpoiler && hideId.equals(sid)) {
                skippedSpoiler = true;
                continue;
            }
            visibleDrops.add(sid);
        }

        int maxShown = Math.max(1, (botH - 34) / 20);
        if (visibleDrops.isEmpty()) {
            g.drawString(this.font, "Пока пусто", rx + 12, botY + 34, C_DIM, false);
        } else {
            for (int i = 0; i < Math.min(maxShown, visibleDrops.size()); i++) {
                String sid = visibleDrops.get(i);
                SkinCatalog.SkinInfo si = this.catalog.skinById().get(sid);
                if (si == null) continue;
                int ry = botY + 28 + i * 20;
                int rCol = SkinCatalog.rarityColor(si.rarityId());
                boolean hov = mx >= rx + 10 && mx < rx + rw - 10 && my >= ry && my < ry + 18;
                g.fill(rx + 10, ry, rx + rw - 10, ry + 18, hov ? C_BG_CARD_HOV : C_BG_CARD);
                g.fill(rx + 10, ry, rx + 12, ry + 18, rCol);
                g.drawString(this.font, trimToWidth(si.name(), rw - 34), rx + 17, ry + 5, C_TEXT, false);
                String tg = si.gunId();
                String ts = si.id();
                this.hits.add(new HitRect(rx + 10, ry, rw - 20, 18, () -> {
                    selectGun(tg, ts);
                    switchTab(0);
                }));
            }
        }
    }

    private void requestOpenCase() {
        if (this.spinning || this.awaitingServerRoll || ClientCS2Cache.cases <= 0) return;
        this.awaitingServerRoll = true;
        this.multiWonSkins.clear();
        playClick();
        PacketDistributor.sendToServer(new ModNetworking.C2SOpenCasePayload());
    }

    private void requestOpenMultiCase(int count) {
        if (this.spinning || this.awaitingServerRoll || ClientCS2Cache.cases <= 0) return;
        this.awaitingServerRoll = true;
        playClick();
        PacketDistributor.sendToServer(new ModNetworking.C2SOpenMultiCasePayload(Math.max(1, Math.min(5, count))));
    }

    // =========================================================================
    // TAB 3: CONTRACTS & BOUNTY HUNTING (2 clean sub-tabs!)
    // =========================================================================
    private void renderContractsTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        int claimable = ClientCS2Cache.countClaimableContracts();
        String[] subs = {
                "Задания" + (claimable > 0 ? " (" + claimable + ")" : ""),
                "Охота за головами" + (ClientCS2Cache.bountyActive ? " • Активна" : "")
        };
        drawSubTabs(g, x, y, subs, this.contractsSubTab, mx, my, i -> this.contractsSubTab = i);

        String counterTxt = this.contractsSubTab == 0
                ? "Выполнено контрактов: §a" + ClientCS2Cache.contractsCompleted
                : "Выполнено охот: §a" + ClientCS2Cache.bountiesCompleted;
        g.drawString(this.font, counterTxt, x + w - this.font.width(counterTxt), y + 6, C_MUTED, false);

        int cy = y + 28;
        int ch = this.bodyH - 28;

        if (this.contractsSubTab == 0) {
            renderContractsSubTab(g, x, cy, w, ch, mx, my);
        } else {
            renderBountySubTab(g, x, cy, w, ch, mx, my);
        }
    }

    private void renderContractsSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        int gap = 10;
        int cW = (w - gap) / 2;
        int cH = (h - gap) / 2;

        for (int i = 0; i < Math.min(4, ClientCS2Cache.contracts.size()); i++) {
            ClientCS2Cache.ContractEntry ce = ClientCS2Cache.contracts.get(i);
            int col = i % 2;
            int row = i / 2;
            int cx = x + col * (cW + gap);
            int cy = y + row * (cH + gap);

            int accent = ce.ready() ? C_ACCENT : (ce.weekly() ? C_PINK : C_BORDER_STRONG);
            g.fill(cx, cy, cx + cW, cy + cH, ce.ready() ? C_BG_SELECTED : C_BG_PANEL);
            g.fill(cx, cy, cx + cW, cy + 2, accent);
            drawBorder(g, cx, cy, cW, cH, ce.ready() ? C_ACCENT : C_BORDER);

            String tag = ce.weekly() ? "НЕДЕЛЬНЫЙ" : "ЕЖЕДНЕВНЫЙ";
            int tagCol = ce.weekly() ? C_PINK : C_BLUE;
            g.drawString(this.font, tag, cx + 12, cy + 12, tagCol, false);

            int nextX = cx + 18 + this.font.width(tag);
            if (!"ANY".equalsIgnoreCase(ce.weaponClass()) && !ce.weaponClass().isBlank()) {
                WeaponClasses.WeaponClass wc = WeaponClasses.WeaponClass.byId(ce.weaponClass());
                g.drawString(this.font, "•  " + wc.nameRu(), nextX, cy + 12, wc.color(), false);
            }

            String progStr = Math.min(ce.progress(), ce.target()) + " / " + ce.target();
            g.drawString(this.font, progStr, cx + cW - this.font.width(progStr) - 12, cy + 12,
                    ce.ready() ? C_ACCENT_BRIGHT : C_TEXT, false);

            g.drawString(this.font, trimToWidth(ce.title(), cW - 24), cx + 12, cy + 32, C_TEXT, false);
            drawProgressBar(g, cx + 12, cy + 48, cW - 24, 6, ce.progress() / (double) Math.max(1, ce.target()),
                    ce.weekly() ? C_PINK : C_ACCENT);

            // Reward row with real coin icon & full Russian name
            int ry = cy + cH - 42;
            g.drawString(this.font, "Награда:", cx + 12, ry, C_DIM, false);
            ry += 13;
            drawCoinIcon(g, ce.rewardCoinKey(), cx + 12, ry - 2.0f, 0.75f);
            String rewardLine = "§a+" + ce.rewardCases() + " " + PlayerCS2Data.pluralCases(ce.rewardCases())
                    + "  §7•  +" + PlayerCS2Data.formatCoinsRu(ce.rewardCoinKey(), ce.rewardCoins())
                    + "  §7•  §b+" + ce.rewardXp() + " XP";
            g.drawString(this.font, trimToWidth(rewardLine, cW - 140), cx + 27, ry, coinColor(ce.rewardCoinKey()), false);

            int idx = ce.index();
            int btnW = 118;
            int btnX = cx + cW - btnW - 12;
            int btnY = cy + cH - 30;
            if (ce.claimed()) {
                drawButton(g, btnX, btnY, btnW, 20, "§a✔ Получено", mx, my,
                        C_BG_CARD, C_BG_CARD, C_BORDER, C_ACCENT_BRIGHT, null);
            } else if (ce.ready()) {
                drawButton(g, btnX, btnY, btnW, 20, "Забрать награду", mx, my,
                        C_ACCENT_DARK, C_ACCENT_HOV, C_ACCENT, C_ACCENT_BRIGHT, () -> {
                            PacketDistributor.sendToServer(new ModNetworking.C2SClaimContractPayload(idx));
                            playClick();
                        });
            } else if (!ce.weekly()) {
                boolean canReroll = ClientCS2Cache.vCoinCommon >= 2;
                drawButton(g, btnX, btnY, btnW, 20, "Заменить • 2 Обычные", mx, my,
                        C_BG_CARD, canReroll ? C_BG_CARD_HOV : C_BG_CARD,
                        canReroll ? C_BORDER_STRONG : C_BORDER, canReroll ? C_MUTED : C_DIM,
                        canReroll ? () -> {
                            PacketDistributor.sendToServer(new ModNetworking.C2SRerollContractPayload(idx));
                            playClick();
                        } : null);
            }
        }
    }

    private void renderBountySubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        // Top status / rules strip
        int stripH = 30;
        g.fill(x, y, x + w, y + stripH, ClientCS2Cache.bountyActive ? C_RED_DARK : C_BG_PANEL);
        drawBorder(g, x, y, w, stripH, ClientCS2Cache.bountyActive ? C_RED : C_BORDER);

        if (ClientCS2Cache.bountyActive) {
            int leftSec = ClientCS2Cache.getBountySecLeft();
            String msg = "§c☠ Активная цель: §f" + ClientCS2Cache.bountyName
                    + "  §7•  Мутатор: §e" + ClientCS2Cache.bountyMutator
                    + "  §7•  Осталось: §f" + formatMmSs(leftSec);
            g.drawString(this.font, trimToWidth(msg, w - 110), x + 12, y + 11, C_TEXT, false);
            drawButton(g, x + w - 96, y + 6, 86, 18, "Отменить", mx, my,
                    C_BG_CARD, 0xFF47181E, C_RED, 0xFFFFB4B4, () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SCancelBountyPayload());
                        playClick();
                    });
        } else {
            ExodusBalanceConfig.BountyConfig bc = ClientCS2Cache.balance.bounty();
            int meleePct = (int) Math.round((1.0f - bc.meleeDamageMultiplier()) * 100.0f);
            int gunPct = (int) Math.round((bc.gunDamageMultiplier() - 1.0f) * 100.0f);
            String rules = "§cБлижний бой −" + meleePct + "%   §8|   §aПули +" + gunPct + "%   §8|   §eХэдшот ×" + bc.headshotBonusMultiplier() + "   §8|   §fБоссы отстреливаются";
            g.drawString(this.font, rules, x + (w - this.font.width(rules)) / 2, y + 11, C_MUTED, false);
        }

        // 3 tall clean Bounty Tier cards
        int gap = 10;
        int bW = (w - 2 * gap) / 3;
        int bY = y + stripH + 10;
        int bH = h - stripH - 10;

        var bTiers = ClientCS2Cache.balance.bounty().tiers();
        String[] romans = {"I", "II", "III"};
        String[] atk = {"Очередь ×2 • пробив. урон", "×3 • огн. шар • рывок", "×4 + Wither • волна • подкр."};
        String[] loot = {"2× Алмаз  •  +", "Нез. лом, 4× Изумр.  •  +", "Нез. слиток  •  +"};
        int[] accents = {C_ACCENT, C_AMBER, C_RED};

        for (int i = 0; i < Math.min(3, bTiers.size()); i++) {
            ExodusBalanceConfig.BountyTierConfig tc = bTiers.get(i);
            int tier = i + 1;
            int bx = x + i * (bW + gap);
            g.fill(bx, bY, bx + bW, bY + bH, C_BG_PANEL);
            g.fill(bx, bY, bx + bW, bY + 2, accents[i]);
            drawBorder(g, bx, bY, bW, bH, C_BORDER);

            int iy = bY + 14;
            g.drawString(this.font, "Тир " + romans[i] + " • " + tc.nameRu(), bx + 12, iy, accents[i], false);
            iy += 18;
            String statLine = (int) Math.round(tc.maxHp()) + " HP  •  " + tc.guardCount() + " охран. (" + (int) Math.round(tc.guardHp()) + " HP)";
            g.drawString(this.font, statLine, bx + 12, iy, C_TEXT, false);
            iy += 14;
            g.drawString(this.font, "§7Атака: §f" + atk[i], bx + 12, iy, C_MUTED, false);
            iy += 14;
            g.drawString(this.font, "§7Мутатор: §fслучайный (4 вида)", bx + 12, iy, C_MUTED, false);
            iy += 20;

            g.fill(bx + 12, iy, bx + bW - 12, iy + 1, C_BORDER);
            iy += 10;

            g.drawString(this.font, "Награда:", bx + 12, iy, C_DIM, false);
            iy += 14;
            g.drawString(this.font, "§a+" + tc.rewardCases() + " " + PlayerCS2Data.pluralCases(tc.rewardCases()) + " CS2", bx + 12, iy, C_ACCENT_BRIGHT, false);
            iy += 15;
            drawCoinIcon(g, tc.rewardCoinKey(), bx + 12, iy - 2.0f, 0.75f);
            g.drawString(this.font, "+" + PlayerCS2Data.formatCoinsRu(tc.rewardCoinKey(), tc.rewardCoins()),
                    bx + 27, iy, coinColor(tc.rewardCoinKey()), false);
            iy += 15;
            g.drawString(this.font, trimToWidth(loot[i] + tc.rewardXp() + " XP", bW - 24), bx + 12, iy, C_MUTED, false);
            iy += 16;
            g.drawString(this.font, "Перезарядка: " + Math.max(0, tc.cooldownSec() / 60) + " мин", bx + 12, iy, C_DIM, false);

            int cd = ClientCS2Cache.getBountyCooldownSec(tier);
            int btnY = bY + bH - 34;
            if (ClientCS2Cache.bountyActive) {
                drawButton(g, bx + 12, btnY, bW - 24, 22, "Активна другая цель", mx, my,
                        C_BG_CARD, C_BG_CARD, C_BORDER, C_DIM, null);
            } else if (cd <= 0) {
                drawButton(g, bx + 12, btnY, bW - 24, 22, "Начать охоту", mx, my,
                        C_ACCENT_DARK, C_ACCENT_HOV, accents[i], C_TEXT, () -> {
                            PacketDistributor.sendToServer(new ModNetworking.C2SStartBountyPayload(tier, false));
                            playClick();
                        });
            } else {
                boolean canBypass = ClientCS2Cache.getVirtualCoin(tc.bypassCoinKey()) >= tc.bypassCost();
                String bLbl = "КД " + formatMmSs(cd) + " • " + PlayerCS2Data.formatCoinsRu(tc.bypassCoinKey(), tc.bypassCost());
                drawButton(g, bx + 12, btnY, bW - 24, 22, trimToWidth(bLbl, bW - 30), mx, my,
                        C_BG_CARD, canBypass ? C_BG_CARD_HOV : C_BG_CARD,
                        canBypass ? accents[i] : C_BORDER,
                        canBypass ? C_TEXT : C_DIM,
                        canBypass ? () -> {
                            PacketDistributor.sendToServer(new ModNetworking.C2SStartBountyPayload(tier, true));
                            playClick();
                        } : null);
            }
        }
    }

    // =========================================================================
    // TAB 4: SHOP (7 clean sub-tabs!)
    // =========================================================================
    private void renderShopTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        String[] subs = {"Рынок", "Ресурсы", "Оружие", "Обвесы", "Скупка", "Бусты", "Сервисы"};
        drawSubTabs(g, x, y, subs, this.shopSubTab, mx, my, i -> {
            if (this.shopSubTab != i) {
                this.shopSubTab = i;
                if (this.searchBox != null) {
                    this.searchBox.setValue("");
                    this.lastSearch = "";
                }
                this.resScroll = 0;
                this.gunShopScroll = 0;
                this.attScroll = 0;
                this.buybackScroll = 0;
                this.coinConvScroll = 0;
                updateSearchVisibility();
            }
        });

        if (this.shopSubTab == 0) {
            int rerollCost = ClientCS2Cache.balance.economy().blackMarketRerollCost();
            boolean canRerollBm = ClientCS2Cache.vCoinCommon >= rerollCost;
            String rerollLbl = "Обновить • " + PlayerCS2Data.formatCoinsRu(PlayerCS2Data.VCOIN_COMMON, rerollCost);
            int rw = Math.max(132, this.font.width(rerollLbl) + 18);
            drawButton(g, x + w - rw, y + 1, rw, 18, rerollLbl, mx, my,
                    C_BG_CARD, canRerollBm ? C_BG_CARD_HOV : C_BG_CARD,
                    canRerollBm ? C_ACCENT : C_BORDER, canRerollBm ? C_TEXT : C_DIM,
                    canRerollBm ? () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SRerollBlackMarketPayload());
                        playClick();
                    } : null);
        } else if (this.shopSubTab == 1) {
            String cntTxt = "Предложений: §a" + ClientCS2Cache.getCoinShopOffers().size();
            g.drawString(this.font, cntTxt, x + w - this.font.width(cntTxt), y + 6, C_MUTED, false);
        } else if (this.shopSubTab == 2) {
            String cntTxt = "Оружия: §a" + getGunShopOffers().size();
            g.drawString(this.font, cntTxt, x + w - this.font.width(cntTxt), y + 6, C_MUTED, false);
        } else if (this.shopSubTab == 3) {
            String cntTxt = "Обвесов: §a" + AttachmentShopCatalog.all(ClientCS2Cache.balance).size();
            g.drawString(this.font, cntTxt, x + w - this.font.width(cntTxt), y + 6, C_MUTED, false);
        } else if (this.shopSubTab == 4) {
            String cntTxt = "Позиций: §a" + ClientCS2Cache.getBuybackOffers().size();
            g.drawString(this.font, cntTxt, x + w - this.font.width(cntTxt), y + 6, C_MUTED, false);
        }

        int cy = y + 28;
        int ch = this.bodyH - 28;
        switch (this.shopSubTab) {
            case 0 -> renderBlackMarketSubTab(g, x, cy, w, ch, mx, my);
            case 1 -> renderResourcesSubTab(g, x, cy, w, ch, mx, my);
            case 2 -> renderGunShopSubTab(g, x, cy, w, ch, mx, my);
            case 3 -> renderAttachmentsSubTab(g, x, cy, w, ch, mx, my);
            case 4 -> renderBuybackSubTab(g, x, cy, w, ch, mx, my);
            case 5 -> renderBoostsSubTab(g, x, cy, w, ch, mx, my);
            default -> renderServicesSubTab(g, x, cy, w, ch, mx, my);
        }
    }

    private void renderResourcesSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        // Tier filter chips
        String[] fNames = {"Все", "Обычные", "Редкие", "Легендарные", "Мифические"};
        int[] fColors = {C_ACCENT_BRIGHT, 0xFFD4D8DF, C_ACCENT_BRIGHT, C_PINK, C_RED};
        int fx = x + 10;
        int fy = y + 8;
        for (int i = 0; i < fNames.length; i++) {
            int fi = i;
            int fw = this.font.width(fNames[i]) + 14;
            boolean act = this.resTierFilter == i;
            drawButton(g, fx, fy, fw, 17, fNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? fColors[i] : C_BORDER, act ? fColors[i] : C_MUTED, () -> {
                        this.resTierFilter = fi;
                        this.resScroll = 0;
                        playClick();
                    });
            fx += fw + 5;
        }
        int searchW = Math.max(96, Math.min(180, (x + w - 10) - (fx + 4)));
        this.searchBox.setX(x + w - 10 - searchW);
        this.searchBox.setY(fy);
        this.searchBox.setWidth(searchW);
        this.searchBox.setHeight(17);

        String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<CoinShopCatalog.Offer> list = new ArrayList<>();
        for (CoinShopCatalog.Offer o : ClientCS2Cache.getCoinShopOffers()) {
            if (this.resTierFilter > 0 && o.tierIndex() != this.resTierFilter - 1) continue;
            if (!q.isEmpty()) {
                boolean matchName = o.nameRu().toLowerCase(Locale.ROOT).contains(q);
                boolean matchItem = o.itemId().toLowerCase(Locale.ROOT).contains(q);
                boolean matchId = o.id().toLowerCase(Locale.ROOT).contains(q);
                boolean matchEnch = o.enchantId() != null && o.enchantId().toLowerCase(Locale.ROOT).contains(q);
                if (!matchName && !matchItem && !matchId && !matchEnch) continue;
            }
            list.add(o);
        }

        int gx = x + 10;
        int gy = y + 32;
        int gw = w - 20;
        int gh = h - 40;
        int cols = 2;
        int gap = 8;
        int cardW = (gw - gap) / cols;
        int cardH = 38;
        int rows = (int) Math.ceil(list.size() / (double) cols);
        int maxScroll = Math.max(0, rows * (cardH + gap) - gh);
        this.resScroll = Math.max(0, Math.min(maxScroll, this.resScroll));

        g.enableScissor(gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < list.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int px = gx + col * (cardW + gap);
            int py = gy + row * (cardH + gap) - (int) this.resScroll;
            if (py + cardH < gy || py > gy + gh) continue;

            CoinShopCatalog.Offer offer = list.get(i);
            int tCol = coinColor(offer.coinKey());
            boolean canBuy = ClientCS2Cache.getVirtualCoin(offer.coinKey()) >= offer.cost();

            g.fill(px, py, px + cardW, py + cardH, C_BG_CARD);
            g.fill(px, py, px + 2, py + cardH, tCol);
            drawBorder(g, px, py, cardW, cardH, C_BORDER);

            g.renderItem(getOfferIcon(offer), px + 8, py + 11);
            String title = offer.nameRu() + " §a×" + offer.count();
            g.drawString(this.font, trimToWidth(title, cardW - 102), px + 30, py + 7, C_TEXT, false);

            drawCoinIcon(g, offer.coinKey(), px + 30, py + 19.5f, 0.72f);
            g.drawString(this.font, trimToWidth(PlayerCS2Data.formatCoinsRu(offer.coinKey(), offer.cost()), cardW - 118),
                    px + 44, py + 22, tCol, false);

            int bx = px + cardW - 62;
            int by = py + 10;
            int bw = 54;
            int bh = 18;
            int clipTop = Math.max(by, gy);
            int clipBot = Math.min(by + bh, gy + gh);
            boolean hov = mx >= bx && mx < bx + bw && my >= clipTop && my < clipBot;
            g.fill(bx, by, bx + bw, by + bh, canBuy ? (hov ? C_ACCENT_HOV : C_ACCENT_DARK) : C_BG_PANEL);
            drawBorder(g, bx, by, bw, bh, canBuy ? (hov ? C_ACCENT_BRIGHT : C_ACCENT) : C_BORDER);
            String lbl = "Купить";
            g.drawString(this.font, lbl, bx + (bw - this.font.width(lbl)) / 2, by + 5, canBuy ? C_ACCENT_BRIGHT : C_DIM, false);

            int cardClipTop = Math.max(py, gy);
            int cardClipBot = Math.min(py + cardH, gy + gh);
            if (cardClipBot > cardClipTop && mx >= px && mx < px + cardW && my >= cardClipTop && my < cardClipBot) {
                String enchSuffix = (offer.enchantId() != null && !offer.enchantId().isBlank())
                        ? " (" + offer.enchantId() + " " + Math.max(1, offer.enchantLevel()) + ")"
                        : "";
                this.pendingTooltip = List.of(
                        Component.literal("§f" + offer.nameRu() + " §a×" + offer.count()),
                        Component.literal("§7Предмет: §8" + offer.itemId() + enchSuffix),
                        Component.literal("§7ID товара: §8" + offer.id())
                );
            }

            if (canBuy && clipBot > clipTop) {
                String payloadId = "coinres:" + offer.id();
                String oName = offer.nameRu();
                ItemStack oIcon = getOfferIcon(offer);
                int oCount = offer.count();
                String oCoin = offer.coinKey();
                int oCost = offer.cost();
                this.clippedHits.add(new HitRect(bx, clipTop, bw, clipBot - clipTop, () ->
                        openBuyModal(payloadId, oName, oIcon, oCount, oCoin, oCost)));
            }
        }
        g.disableScissor();

        if (list.isEmpty()) {
            String emptyMsg = "Ничего не найдено";
            g.drawString(this.font, emptyMsg, gx + Math.max(0, (gw - this.font.width(emptyMsg)) / 2), gy + gh / 2 - 4, C_MUTED, false);
        }
    }

    private void renderGunShopSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        String[] cNames = {"Все", "ШВ", "СВ", "ПП", "Пист.", "Дроб.", "Пул."};
        int[] cCols = {C_ACCENT_BRIGHT, 0xFF4ADE80, 0xFF60A5FA, 0xFFFBBF24, 0xFFC084FC, 0xFFFB923C, 0xFFF87171};
        int fx = x + 10;
        int fy = y + 8;
        for (int i = 0; i < cNames.length; i++) {
            int fi = i;
            int fw = this.font.width(cNames[i]) + 12;
            boolean act = this.gunShopClassFilter == i;
            drawButton(g, fx, fy, fw, 17, cNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? cCols[i] : C_BORDER, act ? cCols[i] : C_MUTED, () -> {
                        this.gunShopClassFilter = fi;
                        this.gunShopScroll = 0;
                        playClick();
                    });
            fx += fw + 4;
        }
        int searchW = Math.max(92, Math.min(180, (x + w - 10) - (fx + 4)));
        this.searchBox.setX(x + w - 10 - searchW);
        this.searchBox.setY(fy);
        this.searchBox.setWidth(searchW);
        this.searchBox.setHeight(17);

        String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<GunShopCatalog.GunOffer> list = new ArrayList<>();
        for (GunShopCatalog.GunOffer o : getGunShopOffers()) {
            if (this.gunShopClassFilter > 0 && o.classFilterIndex() != this.gunShopClassFilter) continue;
            if (!q.isEmpty()) {
                ItemStack st = getGunShopIcon(o.gunId());
                String disp = st.getHoverName().getString().toLowerCase(Locale.ROOT);
                boolean matchName = disp.contains(q);
                boolean matchId = o.gunId().toLowerCase(Locale.ROOT).contains(q);
                boolean matchCls = o.weaponClass().nameRu().toLowerCase(Locale.ROOT).contains(q);
                if (!matchName && !matchId && !matchCls) continue;
            }
            list.add(o);
        }

        int gx = x + 10;
        int gy = y + 32;
        int gw = w - 20;
        int gh = h - 40;
        int cols = 2;
        int gap = 8;
        int cardW = (gw - gap) / cols;
        int cardH = 38;
        int rows = (int) Math.ceil(list.size() / (double) cols);
        int maxScroll = Math.max(0, rows * (cardH + gap) - gh);
        this.gunShopScroll = Math.max(0, Math.min(maxScroll, this.gunShopScroll));

        g.enableScissor(gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < list.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int px = gx + col * (cardW + gap);
            int py = gy + row * (cardH + gap) - (int) this.gunShopScroll;
            if (py + cardH < gy || py > gy + gh) continue;

            GunShopCatalog.GunOffer gun = list.get(i);
            ItemStack st = getGunShopIcon(gun.gunId());
            String name = st.getHoverName().getString();
            int tCol = coinColor(gun.coinKey());
            boolean canBuy = ClientCS2Cache.getVirtualCoin(gun.coinKey()) >= gun.cost();

            g.fill(px, py, px + cardW, py + cardH, C_BG_CARD);
            g.fill(px, py, px + 2, py + cardH, tCol);
            drawBorder(g, px, py, cardW, cardH, C_BORDER);

            g.renderItem(st, px + 8, py + 11);
            String title = name + " §8• " + gun.weaponClass().shortRu();
            g.drawString(this.font, trimToWidth(title, cardW - 102), px + 30, py + 7, C_TEXT, false);

            drawCoinIcon(g, gun.coinKey(), px + 30, py + 19.5f, 0.72f);
            g.drawString(this.font, trimToWidth(PlayerCS2Data.formatCoinsRu(gun.coinKey(), gun.cost()), cardW - 118),
                    px + 44, py + 22, tCol, false);

            int bx = px + cardW - 62;
            int by = py + 10;
            int bw = 54;
            int bh = 18;
            int clipTop = Math.max(by, gy);
            int clipBot = Math.min(by + bh, gy + gh);
            boolean hov = !isAnyModalOpen() && mx >= bx && mx < bx + bw && my >= clipTop && my < clipBot;
            g.fill(bx, by, bx + bw, by + bh, canBuy ? (hov ? C_ACCENT_HOV : C_ACCENT_DARK) : C_BG_PANEL);
            drawBorder(g, bx, by, bw, bh, canBuy ? (hov ? C_ACCENT_BRIGHT : C_ACCENT) : C_BORDER);
            String lbl = "Купить";
            g.drawString(this.font, lbl, bx + (bw - this.font.width(lbl)) / 2, by + 5, canBuy ? C_ACCENT_BRIGHT : C_DIM, false);

            int cardClipTop = Math.max(py, gy);
            int cardClipBot = Math.min(py + cardH, gy + gh);
            if (!isAnyModalOpen() && cardClipBot > cardClipTop && mx >= px && mx < px + cardW && my >= cardClipTop && my < cardClipBot) {
                this.pendingItemTooltip = st;
            }

            if (canBuy && clipBot > clipTop) {
                String payloadId = "gun:" + gun.gunId();
                String gCoin = gun.coinKey();
                int gCost = gun.cost();
                this.clippedHits.add(new HitRect(bx, clipTop, bw, clipBot - clipTop, () ->
                        openBuyModal(payloadId, name, st, 1, gCoin, gCost)));
            }
        }
        g.disableScissor();

        if (list.isEmpty()) {
            String emptyMsg = "Оружие не найдено";
            g.drawString(this.font, emptyMsg, gx + Math.max(0, (gw - this.font.width(emptyMsg)) / 2), gy + gh / 2 - 4, C_MUTED, false);
        }
    }

    private void renderAttachmentsSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        String[] tNames = {"Все", "Прицелы", "Ствол", "Магазины", "Рукоятки", "Лазеры", "Приклады"};
        int fx = x + 10;
        int fy = y + 8;
        for (int i = 0; i < tNames.length; i++) {
            int fi = i;
            int fw = this.font.width(tNames[i]) + 10;
            boolean act = this.attTypeFilter == i;
            drawButton(g, fx, fy, fw, 17, tNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_ACCENT : C_BORDER, act ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                        this.attTypeFilter = fi;
                        this.attScroll = 0;
                        playClick();
                    });
            fx += fw + 4;
        }
        int searchW = Math.max(92, Math.min(180, (x + w - 10) - (fx + 4)));
        this.searchBox.setX(x + w - 10 - searchW);
        this.searchBox.setY(fy);
        this.searchBox.setWidth(searchW);
        this.searchBox.setHeight(17);

        String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<AttachmentShopCatalog.AttachmentOffer> list = new ArrayList<>();
        for (AttachmentShopCatalog.AttachmentOffer o : AttachmentShopCatalog.all(ClientCS2Cache.balance)) {
            if (this.attTypeFilter > 0 && o.typeFilterIndex() != this.attTypeFilter) continue;
            if (!q.isEmpty()) {
                ItemStack st = getAttachmentIcon(o.attachmentId());
                String disp = st.getHoverName().getString().toLowerCase(Locale.ROOT);
                boolean matchName = disp.contains(q);
                boolean matchId = o.attachmentId().toLowerCase(Locale.ROOT).contains(q);
                if (!matchName && !matchId) continue;
            }
            list.add(o);
        }

        int gx = x + 10;
        int gy = y + 32;
        int gw = w - 20;
        int gh = h - 40;
        int cols = 2;
        int gap = 8;
        int cardW = (gw - gap) / cols;
        int cardH = 38;
        int rows = (int) Math.ceil(list.size() / (double) cols);
        int maxScroll = Math.max(0, rows * (cardH + gap) - gh);
        this.attScroll = Math.max(0, Math.min(maxScroll, this.attScroll));

        g.enableScissor(gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < list.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int px = gx + col * (cardW + gap);
            int py = gy + row * (cardH + gap) - (int) this.attScroll;
            if (py + cardH < gy || py > gy + gh) continue;

            AttachmentShopCatalog.AttachmentOffer att = list.get(i);
            ItemStack st = getAttachmentIcon(att.attachmentId());
            String name = st.getHoverName().getString();
            int tCol = coinColor(att.coinKey());
            boolean canBuy = ClientCS2Cache.getVirtualCoin(att.coinKey()) >= att.cost();

            g.fill(px, py, px + cardW, py + cardH, C_BG_CARD);
            g.fill(px, py, px + 2, py + cardH, tCol);
            drawBorder(g, px, py, cardW, cardH, C_BORDER);

            g.renderItem(st, px + 8, py + 11);
            g.drawString(this.font, trimToWidth(name, cardW - 102), px + 30, py + 7, C_TEXT, false);

            drawCoinIcon(g, att.coinKey(), px + 30, py + 19.5f, 0.72f);
            g.drawString(this.font, trimToWidth(PlayerCS2Data.formatCoinsRu(att.coinKey(), att.cost()), cardW - 118),
                    px + 44, py + 22, tCol, false);

            int bx = px + cardW - 62;
            int by = py + 10;
            int bw = 54;
            int bh = 18;
            int clipTop = Math.max(by, gy);
            int clipBot = Math.min(by + bh, gy + gh);
            boolean hov = !isAnyModalOpen() && mx >= bx && mx < bx + bw && my >= clipTop && my < clipBot;
            g.fill(bx, by, bx + bw, by + bh, canBuy ? (hov ? C_ACCENT_HOV : C_ACCENT_DARK) : C_BG_PANEL);
            drawBorder(g, bx, by, bw, bh, canBuy ? (hov ? C_ACCENT_BRIGHT : C_ACCENT) : C_BORDER);
            String lbl = "Купить";
            g.drawString(this.font, lbl, bx + (bw - this.font.width(lbl)) / 2, by + 5, canBuy ? C_ACCENT_BRIGHT : C_DIM, false);

            int cardClipTop = Math.max(py, gy);
            int cardClipBot = Math.min(py + cardH, gy + gh);
            if (!isAnyModalOpen() && cardClipBot > cardClipTop && mx >= px && mx < px + cardW && my >= cardClipTop && my < cardClipBot) {
                this.pendingItemTooltip = st;
            }

            if (canBuy && clipBot > clipTop) {
                String payloadId = "attach:" + att.attachmentId();
                String aCoin = att.coinKey();
                int aCost = att.cost();
                this.clippedHits.add(new HitRect(bx, clipTop, bw, clipBot - clipTop, () ->
                        openBuyModal(payloadId, name, st, 1, aCoin, aCost)));
            }
        }
        g.disableScissor();

        if (list.isEmpty()) {
            String emptyMsg = "Обвесы не найдены";
            g.drawString(this.font, emptyMsg, gx + Math.max(0, (gw - this.font.width(emptyMsg)) / 2), gy + gh / 2 - 4, C_MUTED, false);
        }
    }

    private void renderBuybackSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);

        String[] fNames = {"Все", "Обычные", "Редкие", "Легендарные"};
        int[] fColors = {C_ACCENT_BRIGHT, 0xFFD4D8DF, C_ACCENT_BRIGHT, C_PINK};
        int fx = x + 10;
        int fy = y + 8;
        for (int i = 0; i < fNames.length; i++) {
            int fi = i;
            int fw = this.font.width(fNames[i]) + 14;
            boolean act = this.buybackTierFilter == i;
            drawButton(g, fx, fy, fw, 17, fNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? fColors[i] : C_BORDER, act ? fColors[i] : C_MUTED, () -> {
                        this.buybackTierFilter = fi;
                        this.buybackScroll = 0;
                        playClick();
                    });
            fx += fw + 5;
        }
        String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<BuybackCatalog.BuybackOffer> list = new ArrayList<>();
        for (BuybackCatalog.BuybackOffer o : ClientCS2Cache.getBuybackOffers()) {
            if (this.buybackTierFilter > 0 && o.tierIndex() != this.buybackTierFilter - 1) continue;
            if (!q.isEmpty()) {
                boolean matchName = o.nameRu().toLowerCase(Locale.ROOT).contains(q);
                boolean matchItem = o.itemId().toLowerCase(Locale.ROOT).contains(q);
                boolean matchId = o.id().toLowerCase(Locale.ROOT).contains(q);
                if (!matchName && !matchItem && !matchId) continue;
            }
            list.add(o);
        }
        List<SellAllPreviewEntry> sellAllList = buildSellAllPreview(list);

        boolean canSellAll = !sellAllList.isEmpty();
        String sellAllLbl = canSellAll ? "Продать всё (" + sellAllList.size() + ")" : "Продать всё";
        int sellAllW = this.font.width(sellAllLbl) + 14;
        int searchW = Math.max(84, Math.min(156, (x + w - 10) - (fx + sellAllW + 10)));
        int searchX = x + w - 10 - searchW;
        int sellAllX = searchX - sellAllW - 6;

        drawButton(g, sellAllX, fy, sellAllW, 17, sellAllLbl, mx, my,
                canSellAll ? C_ACCENT_DARK : C_BG_CARD,
                canSellAll ? C_ACCENT_HOV : C_BG_CARD,
                canSellAll ? C_ACCENT : C_BORDER,
                canSellAll ? C_ACCENT_BRIGHT : C_DIM,
                canSellAll ? () -> openSellAllModal(sellAllList) : null);
        if (!isAnyModalOpen() && mx >= sellAllX && mx < sellAllX + sellAllW && my >= fy && my < fy + 17) {
            this.pendingTooltip = canSellAll
                    ? List.of(
                            Component.literal("§aПродать всё из текущего списка"),
                            Component.literal("§7Доступно позиций: §e" + sellAllList.size()),
                            Component.literal("§8Откроется окно подтверждения со списком")
                    )
                    : List.of(Component.literal("§7Нет предметов из списка в инвентаре"));
        }

        this.searchBox.setX(searchX);
        this.searchBox.setY(fy);
        this.searchBox.setWidth(searchW);
        this.searchBox.setHeight(17);

        int gx = x + 10;
        int gy = y + 32;
        int gw = w - 20;
        int gh = h - 40;
        int cols = 2;
        int gap = 8;
        int cardW = (gw - gap) / cols;
        int cardH = 38;
        int rows = (int) Math.ceil(list.size() / (double) cols);
        int maxScroll = Math.max(0, rows * (cardH + gap) - gh);
        this.buybackScroll = Math.max(0, Math.min(maxScroll, this.buybackScroll));

        g.enableScissor(gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < list.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int px = gx + col * (cardW + gap);
            int py = gy + row * (cardH + gap) - (int) this.buybackScroll;
            if (py + cardH < gy || py > gy + gh) continue;

            BuybackCatalog.BuybackOffer offer = list.get(i);
            ItemStack st = getBuybackIcon(offer);
            int have = countLocalItem(offer.itemId());
            int tCol = coinColor(offer.coinKey());
            boolean canSell = have >= offer.count();

            g.fill(px, py, px + cardW, py + cardH, C_BG_CARD);
            g.fill(px, py, px + 2, py + cardH, canSell ? C_ACCENT : tCol);
            drawBorder(g, px, py, cardW, cardH, C_BORDER);

            g.renderItem(st, px + 8, py + 11);
            String title = offer.nameRu() + " §7×" + offer.count() + (canSell ? " §a(" + have + ")" : " §8(" + have + ")");
            g.drawString(this.font, trimToWidth(title, cardW - 104), px + 30, py + 7, C_TEXT, false);

            drawCoinIcon(g, offer.coinKey(), px + 30, py + 19.5f, 0.72f);
            g.drawString(this.font, trimToWidth("+" + PlayerCS2Data.formatCoinsRu(offer.coinKey(), offer.reward()), cardW - 118),
                    px + 44, py + 22, tCol, false);

            int bx = px + cardW - 64;
            int by = py + 10;
            int bw = 56;
            int bh = 18;
            int clipTop = Math.max(by, gy);
            int clipBot = Math.min(by + bh, gy + gh);
            boolean hov = !isAnyModalOpen() && mx >= bx && mx < bx + bw && my >= clipTop && my < clipBot;
            g.fill(bx, by, bx + bw, by + bh, canSell ? (hov ? C_ACCENT_HOV : C_ACCENT_DARK) : C_BG_PANEL);
            drawBorder(g, bx, by, bw, bh, canSell ? (hov ? C_ACCENT_BRIGHT : C_ACCENT) : C_BORDER);
            String lbl = "Продать";
            g.drawString(this.font, lbl, bx + (bw - this.font.width(lbl)) / 2, by + 5, canSell ? C_ACCENT_BRIGHT : C_DIM, false);

            int cardClipTop = Math.max(py, gy);
            int cardClipBot = Math.min(py + cardH, gy + gh);
            if (!isAnyModalOpen() && cardClipBot > cardClipTop && mx >= px && mx < px + cardW && my >= cardClipTop && my < cardClipBot) {
                this.pendingTooltip = List.of(
                        Component.literal("§f" + offer.nameRu() + " §7×" + offer.count()),
                        Component.literal("§7В инвентаре: " + (canSell ? "§a" : "§c") + have),
                        Component.literal("§7Награда: §e+" + PlayerCS2Data.formatCoinsRu(offer.coinKey(), offer.reward())),
                        Component.literal("§8" + offer.itemId() + " (ID: " + offer.id() + ")")
                );
            }

            if (canSell && clipBot > clipTop) {
                String payloadId = "sell:" + offer.id();
                String oItem = offer.itemId();
                String oName = offer.nameRu();
                int oCount = offer.count();
                String oCoin = offer.coinKey();
                int oRew = offer.reward();
                this.clippedHits.add(new HitRect(bx, clipTop, bw, clipBot - clipTop, () ->
                        openSellModal(payloadId, oItem, oName, st, oCount, oCoin, oRew)));
            }
        }
        g.disableScissor();

        if (list.isEmpty()) {
            String emptyMsg = "Ничего не найдено";
            g.drawString(this.font, emptyMsg, gx + Math.max(0, (gw - this.font.width(emptyMsg)) / 2), gy + gh / 2 - 4, C_MUTED, false);
        }
    }

    private void renderBuyModal(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, this.width, this.height, 0xBC05070B);

        int mw = 264;
        int mh = 158;
        int mx0 = (this.width - mw) / 2;
        int my0 = (this.height - mh) / 2;

        g.fill(mx0, my0, mx0 + mw, my0 + mh, C_BG_WINDOW);
        g.fill(mx0, my0, mx0 + mw, my0 + 2, C_ACCENT);
        drawBorder(g, mx0, my0, mw, mh, C_ACCENT);

        int haveCoins = ClientCS2Cache.getVirtualCoin(this.buyModalCoinKey);
        int haveItems = this.buyModalSellMode ? countLocalItem(this.buyModalSellItemId) : 0;
        int maxBuy = this.buyModalSellMode
                ? Math.max(1, Math.min(this.buyModalMaxQty, haveItems / Math.max(1, this.buyModalPerBuyCount)))
                : Math.max(1, Math.min(this.buyModalMaxQty, haveCoins / Math.max(1, this.buyModalUnitCost)));
        if (this.buyModalQty > maxBuy) this.buyModalQty = maxBuy;
        if (this.buyModalQty < 1) this.buyModalQty = 1;

        // Close button
        drawModalButton(g, mx0 + mw - 24, my0 + 8, 16, 16, "×", mx, my, C_BG_CARD, C_RED_DARK, C_BORDER, C_MUTED, this::closeBuyModal);

        // Header item
        g.renderItem(this.buyModalIcon, mx0 + 14, my0 + 14);
        g.drawString(this.font, trimToWidth(this.buyModalName, mw - 64), mx0 + 36, my0 + 14, C_TEXT, false);
        g.drawString(this.font, (this.buyModalSellMode ? "§7За 1 продажу: §e×" : "§7За 1 покупку: §a×") + this.buyModalPerBuyCount,
                mx0 + 36, my0 + 25, C_MUTED, false);

        // Quantity controls
        int qy = my0 + 48;
        int qx = mx0 + 14;
        drawModalButton(g, qx, qy, 34, 22, "-5", mx, my, C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_TEXT, () -> {
            this.buyModalQty = Math.max(1, this.buyModalQty - 5);
            playClick();
        });
        drawModalButton(g, qx + 38, qy, 28, 22, "-1", mx, my, C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_TEXT, () -> {
            this.buyModalQty = Math.max(1, this.buyModalQty - 1);
            playClick();
        });

        int boxX = qx + 70;
        int boxW = 54;
        g.fill(boxX, qy, boxX + boxW, qy + 22, C_BG_PANEL);
        drawBorder(g, boxX, qy, boxW, 22, C_BORDER_STRONG);
        String qTxt = String.valueOf(this.buyModalQty);
        g.drawString(this.font, qTxt, boxX + (boxW - this.font.width(qTxt)) / 2, qy + 7, C_ACCENT_BRIGHT, false);

        drawModalButton(g, boxX + boxW + 4, qy, 28, 22, "+1", mx, my, C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_TEXT, () -> {
            this.buyModalQty = Math.min(maxBuy, this.buyModalQty + 1);
            playClick();
        });
        drawModalButton(g, boxX + boxW + 36, qy, 34, 22, "+5", mx, my, C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_TEXT, () -> {
            this.buyModalQty = Math.min(maxBuy, this.buyModalQty + 5);
            playClick();
        });
        drawModalButton(g, boxX + boxW + 74, qy, 38, 22, "Макс", mx, my, C_ACCENT_DARK, C_ACCENT_HOV, C_ACCENT, C_ACCENT_BRIGHT, () -> {
            this.buyModalQty = maxBuy;
            playClick();
        });

        // Summary panel
        int sumY = my0 + 78;
        int sumH = 42;
        g.fill(mx0 + 14, sumY, mx0 + mw - 14, sumY + sumH, C_BG_PANEL);
        drawBorder(g, mx0 + 14, sumY, mw - 28, sumH, C_BORDER);

        int totalItems = this.buyModalQty * this.buyModalPerBuyCount;
        int totalCost = this.buyModalQty * this.buyModalUnitCost;
        boolean canConfirm = this.buyModalSellMode ? (haveItems >= totalItems) : (haveCoins >= totalCost);

        if (this.buyModalSellMode) {
            g.drawString(this.font, "Отдадите: §e×" + totalItems, mx0 + 22, sumY + 7, C_TEXT, false);
            String invStr = "В инвентаре: " + haveItems;
            g.drawString(this.font, invStr, mx0 + mw - 22 - this.font.width(invStr), sumY + 7, C_MUTED, false);

            g.drawString(this.font, "Получите:", mx0 + 22, sumY + 24, C_MUTED, false);
            drawCoinIcon(g, this.buyModalCoinKey, mx0 + 74, sumY + 21.5f, 0.72f);
            g.drawString(this.font, "+" + PlayerCS2Data.formatCoinsRu(this.buyModalCoinKey, totalCost),
                    mx0 + 89, sumY + 24, canConfirm ? coinColor(this.buyModalCoinKey) : C_RED, false);
        } else {
            g.drawString(this.font, "Получите: §a×" + totalItems, mx0 + 22, sumY + 7, C_TEXT, false);
            String balPlain = "Баланс: " + PlayerCS2Data.formatCoinsRu(this.buyModalCoinKey, haveCoins);
            g.drawString(this.font, "Баланс: §7" + PlayerCS2Data.formatCoinsRu(this.buyModalCoinKey, haveCoins),
                    mx0 + mw - 22 - this.font.width(balPlain), sumY + 7, C_MUTED, false);

            g.drawString(this.font, "Итого:", mx0 + 22, sumY + 24, C_MUTED, false);
            drawCoinIcon(g, this.buyModalCoinKey, mx0 + 60, sumY + 21.5f, 0.72f);
            g.drawString(this.font, PlayerCS2Data.formatCoinsRu(this.buyModalCoinKey, totalCost),
                    mx0 + 75, sumY + 24, canConfirm ? coinColor(this.buyModalCoinKey) : C_RED, false);
        }

        // Action buttons
        int actY = my0 + mh - 28;
        drawModalButton(g, mx0 + 14, actY, 136, 20, this.buyModalSellMode ? "Подтвердить продажу" : "Подтвердить покупку", mx, my,
                canConfirm ? C_ACCENT_DARK : C_BG_CARD,
                canConfirm ? C_ACCENT_HOV : C_BG_CARD,
                canConfirm ? C_ACCENT : C_BORDER,
                canConfirm ? C_ACCENT_BRIGHT : C_DIM,
                canConfirm ? () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SBuyShopItemPayload(this.buyModalPayloadId, this.buyModalQty));
                    playClick();
                    closeBuyModal();
                } : null);
        drawModalButton(g, mx0 + 158, actY, 92, 20, "Отмена", mx, my,
                C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                    playClick();
                    closeBuyModal();
                });

        // Clicking outside modal closes it (store backdrop hit first by NOT adding over modal)
    }

    private void renderSellAllModal(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, this.width, this.height, 0xBC05070B);

        int mw = Math.min(this.width - 24, 348);
        int mh = Math.min(this.height - 24, 248);
        int mx0 = (this.width - mw) / 2;
        int my0 = (this.height - mh) / 2;

        g.fill(mx0, my0, mx0 + mw, my0 + mh, C_BG_WINDOW);
        g.fill(mx0, my0, mx0 + mw, my0 + 2, C_ACCENT);
        drawBorder(g, mx0, my0, mw, mh, C_ACCENT);

        drawModalButton(g, mx0 + mw - 24, my0 + 8, 16, 16, "×", mx, my,
                C_BG_CARD, C_RED_DARK, C_BORDER, C_MUTED, this::closeSellAllModal);

        g.drawString(this.font, "Подтверждение продажи", mx0 + 12, my0 + 10, C_TEXT, false);
        g.drawString(this.font, trimToWidth("Будут проданы отмеченные предметы (клик — снять/выбрать):", mw - 44),
                mx0 + 12, my0 + 22, C_MUTED, false);

        int listX = mx0 + 12;
        int listY = my0 + 38;
        int listW = mw - 24;
        int listH = Math.max(40, mh - 114);
        g.fill(listX, listY, listX + listW, listY + listH, C_BG_PANEL);
        drawBorder(g, listX, listY, listW, listH, C_BORDER);

        int rowH = 22;
        int rowGap = 2;
        int stepH = rowH + rowGap;
        int innerY = listY + 2;
        int innerH = listH - 4;
        int totalH = this.sellAllEntries.size() * stepH - (this.sellAllEntries.isEmpty() ? 0 : rowGap);
        int maxScroll = Math.max(0, totalH - innerH);
        this.sellAllModalScroll = Math.max(0.0, Math.min(maxScroll, this.sellAllModalScroll));

        int scLeft = listX + 1;
        int scTop = listY + 1;
        int scRight = listX + listW - 1;
        int scBot = listY + listH - 1;
        int rowW = listW - (maxScroll > 0 ? 10 : 4);

        g.enableScissor(scLeft, scTop, scRight, scBot);
        for (int i = 0; i < this.sellAllEntries.size(); i++) {
            SellAllPreviewEntry e = this.sellAllEntries.get(i);
            int ry = innerY + i * stepH - (int) this.sellAllModalScroll;
            if (ry + rowH < scTop || ry > scBot) continue;

            int rx = listX + 2;
            int clipTop = Math.max(ry, scTop);
            int clipBot = Math.min(ry + rowH, scBot);
            boolean hov = clipBot > clipTop && mx >= rx && mx < rx + rowW && my >= clipTop && my < clipBot;

            g.fill(rx, ry, rx + rowW, ry + rowH, hov ? C_BG_CARD_HOV : (e.selected ? C_BG_CARD : C_BG_WINDOW));
            g.fill(rx, ry, rx + 2, ry + rowH, e.selected ? C_ACCENT : C_BORDER);
            drawBorder(g, rx, ry, rowW, rowH, hov ? C_ACCENT_BRIGHT : (e.selected ? C_BORDER_STRONG : C_BORDER));

            // 11x11 checkbox
            int cbX = rx + 6;
            int cbY = ry + 5;
            g.fill(cbX, cbY, cbX + 11, cbY + 11, e.selected ? C_ACCENT_DARK : C_BG_PANEL);
            drawBorder(g, cbX, cbY, 11, 11, e.selected ? C_ACCENT : C_BORDER_STRONG);
            if (e.selected) {
                g.drawString(this.font, "✓", cbX + 2, cbY + 2, C_ACCENT_BRIGHT, false);
            }

            // Item icon
            drawScaledItem(g, e.icon, rx + 21.0f, ry + 4.5f, 0.82f);

            // Right-aligned reward
            String rewTxt = "+" + e.rewardTotal;
            int rewW = this.font.width(rewTxt);
            int rewX = rx + rowW - 6 - rewW;
            drawCoinIcon(g, e.coinKey, rewX - 13.0f, ry + 5.0f, 0.72f);
            g.drawString(this.font, rewTxt, rewX, ry + 7, e.selected ? coinColor(e.coinKey) : C_DIM, false);

            // Name & exact quantity
            String leftTxt = e.nameRu + " §e×" + e.sellItems;
            int maxNameW = Math.max(20, (rewX - 18) - (rx + 38));
            g.drawString(this.font, trimToWidth(leftTxt, maxNameW), rx + 38, ry + 7, e.selected ? C_TEXT : C_DIM, false);

            if (clipBot > clipTop) {
                this.modalHits.add(new HitRect(rx, clipTop, rowW, clipBot - clipTop, () -> {
                    e.selected = !e.selected;
                    playClick();
                }));
            }
        }
        g.disableScissor();

        // Thin scrollbar thumb
        if (maxScroll > 0) {
            int barX = listX + listW - 6;
            int trackH = listH - 4;
            g.fill(barX, listY + 2, barX + 3, listY + listH - 2, C_BG_WINDOW);
            int thumbH = Math.max(16, (int) Math.round(trackH * (innerH / (double) Math.max(1, totalH))));
            int thumbY = listY + 2 + (int) Math.round((trackH - thumbH) * (this.sellAllModalScroll / maxScroll));
            g.fill(barX, thumbY, barX + 3, thumbY + thumbH, C_ACCENT);
        }

        // Totals over selected entries
        int selOffers = 0;
        int selItems = 0;
        int cCommon = 0, cRare = 0, cLeg = 0, cMythic = 0;
        for (SellAllPreviewEntry e : this.sellAllEntries) {
            if (!e.selected) continue;
            selOffers++;
            selItems += e.sellItems;
            if (PlayerCS2Data.VCOIN_COMMON.equals(e.coinKey)) cCommon += e.rewardTotal;
            else if (PlayerCS2Data.VCOIN_RARE.equals(e.coinKey)) cRare += e.rewardTotal;
            else if (PlayerCS2Data.VCOIN_LEGENDARY.equals(e.coinKey)) cLeg += e.rewardTotal;
            else if (PlayerCS2Data.VCOIN_MYTHIC.equals(e.coinKey)) cMythic += e.rewardTotal;
        }
        boolean allSelected = !this.sellAllEntries.isEmpty() && selOffers == this.sellAllEntries.size();

        int sumY = listY + listH + 6;
        int sumH = 34;
        g.fill(mx0 + 12, sumY, mx0 + mw - 12, sumY + sumH, C_BG_PANEL);
        drawBorder(g, mx0 + 12, sumY, mw - 24, sumH, C_BORDER);

        g.drawString(this.font, "Позиций: §a" + selOffers + " §7(предм.: §e" + selItems + "§7)", mx0 + 20, sumY + 5, C_TEXT, false);
        String toggleLbl = allSelected ? "Снять все" : "Выбрать все";
        int toggleW = this.font.width(toggleLbl) + 12;
        drawModalButton(g, mx0 + mw - 18 - toggleW, sumY + 3, toggleW, 13, toggleLbl, mx, my,
                C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                    boolean next = !allSelected;
                    for (SellAllPreviewEntry e : this.sellAllEntries) {
                        e.selected = next;
                    }
                    playClick();
                });

        int tx = mx0 + 20;
        g.drawString(this.font, "Итого:", tx, sumY + 20, C_MUTED, false);
        tx += this.font.width("Итого: ");
        String[] rKeys = {PlayerCS2Data.VCOIN_COMMON, PlayerCS2Data.VCOIN_RARE, PlayerCS2Data.VCOIN_LEGENDARY, PlayerCS2Data.VCOIN_MYTHIC};
        int[] rVals = {cCommon, cRare, cLeg, cMythic};
        boolean anyReward = false;
        for (int i = 0; i < rKeys.length; i++) {
            if (rVals[i] <= 0) continue;
            anyReward = true;
            drawCoinIcon(g, rKeys[i], tx, sumY + 18.0f, 0.72f);
            String rt = "+" + rVals[i];
            g.drawString(this.font, rt, tx + 13, sumY + 20, coinColor(rKeys[i]), false);
            tx += 13 + this.font.width(rt) + 10;
        }
        if (!anyReward) {
            g.drawString(this.font, "§8Ничего не выбрано", tx, sumY + 20, C_DIM, false);
        }

        int actY = my0 + mh - 28;
        int confirmW = 168;
        int cancelX = mx0 + 12 + confirmW + 8;
        int cancelW = (mx0 + mw - 12) - cancelX;
        boolean canConfirm = selOffers > 0;
        drawModalButton(g, mx0 + 12, actY, confirmW, 20, "Подтвердить продажу", mx, my,
                canConfirm ? C_ACCENT_DARK : C_BG_CARD,
                canConfirm ? C_ACCENT_HOV : C_BG_CARD,
                canConfirm ? C_ACCENT : C_BORDER,
                canConfirm ? C_ACCENT_BRIGHT : C_DIM,
                canConfirm ? () -> {
                    List<String> ids = new ArrayList<>();
                    for (SellAllPreviewEntry e : this.sellAllEntries) {
                        if (e.selected) ids.add(e.offerId);
                    }
                    if (!ids.isEmpty()) {
                        PacketDistributor.sendToServer(new ModNetworking.C2SSellAllBuybackPayload(ids));
                    }
                    playClick();
                    closeSellAllModal();
                } : null);
        drawModalButton(g, cancelX, actY, cancelW, 20, "Отмена", mx, my,
                C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                    playClick();
                    closeSellAllModal();
                });
    }

    private void drawModalButton(GuiGraphics g, int x, int y, int w, int h, String label, int mx, int my,
                                 int bg, int bgHov, int border, int textColor, Runnable action) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov && action != null ? bgHov : bg);
        drawBorder(g, x, y, w, h, hov && action != null ? C_ACCENT_BRIGHT : border);
        int tx = x + (w - this.font.width(label)) / 2;
        int ty = y + (h - 8) / 2;
        g.drawString(this.font, label, tx, ty, textColor, false);
        if (action != null) {
            this.modalHits.add(new HitRect(x, y, w, h, action));
        }
    }

    private void renderBlackMarketSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        drawBorder(g, x, y, w, h, C_BORDER);
        g.drawString(this.font, "4 случайных закрытых скина • обновляются ежедневно (клик по пушке — 3D осмотр)", x + 14, y + 12, C_MUTED, false);

        int gap = 10;
        int sW = (w - 28 - 3 * gap) / 4;
        int sY = y + 32;
        int sH = h - 46;

        if (ClientCS2Cache.blackMarketSlots.isEmpty()) {
            String msg = "Все доступные CS2-скины уже открыты!";
            g.drawString(this.font, msg, x + (w - this.font.width(msg)) / 2, sY + sH / 2 - 4, C_ACCENT_BRIGHT, false);
            return;
        }

        for (int i = 0; i < Math.min(4, ClientCS2Cache.blackMarketSlots.size()); i++) {
            ClientCS2Cache.BlackMarketSlot slot = ClientCS2Cache.blackMarketSlots.get(i);
            SkinCatalog.SkinInfo si = this.catalog.skinById().get(slot.skinId());
            int sx = x + 14 + i * (sW + gap);
            int rCol = SkinCatalog.rarityColor(slot.rarity());
            boolean hov = mx >= sx && mx < sx + sW && my >= sY && my < sY + sH - 42;

            g.fill(sx, sY, sx + sW, sY + sH, slot.bought() ? C_BG_WINDOW : (hov ? C_BG_CARD_HOV : C_BG_CARD));
            g.fill(sx, sY + sH - 3, sx + sW, sY + sH, rCol);
            drawBorder(g, sx, sY, sW, sH, slot.bought() ? C_BORDER : rCol);

            if (si != null) {
                drawScaledItem(g, getSkinIcon(si.gunId(), si.id()), sx + (sW - 38) / 2.0f, sY + 26.0f, 2.4f);
                g.drawString(this.font, trimToWidth(SkinCatalog.rarityLabelRu(slot.rarity()), sW - 16), sx + 10, sY + 12, rCol, false);
                g.drawString(this.font, trimToWidth(shortGun(si.name()), sW - 16), sx + 10, sY + 96, C_MUTED, false);
                g.drawString(this.font, trimToWidth(shortFinish(si.name()), sW - 16), sx + 10, sY + 110, C_TEXT, false);

                String tg = si.gunId();
                String ts = si.id();
                this.hits.add(new HitRect(sx, sY, sW, sH - 42, () -> {
                    selectGun(tg, ts);
                    switchTab(0);
                }));
            }

            // Price row with real coin icon + full Russian name
            int priceY = sY + sH - 48;
            drawCoinIcon(g, slot.coinKey(), sx + 10, priceY - 2.0f, 0.75f);
            g.drawString(this.font, trimToWidth(PlayerCS2Data.formatCoinsRu(slot.coinKey(), slot.cost()), sW - 32),
                    sx + 25, priceY, coinColor(slot.coinKey()), false);

            int btnY = sY + sH - 30;
            int slotIdx = slot.slot();
            if (slot.bought()) {
                drawButton(g, sx + 10, btnY, sW - 20, 20, "§a✔ Куплено", mx, my,
                        C_BG_PANEL, C_BG_PANEL, C_BORDER, C_ACCENT_BRIGHT, null);
            } else {
                boolean canBuy = ClientCS2Cache.getVirtualCoin(slot.coinKey()) >= slot.cost();
                drawButton(g, sx + 10, btnY, sW - 20, 20, "Купить скин", mx, my,
                        canBuy ? C_ACCENT_DARK : C_BG_PANEL,
                        canBuy ? C_ACCENT_HOV : C_BG_PANEL,
                        canBuy ? C_ACCENT : C_BORDER,
                        canBuy ? C_ACCENT_BRIGHT : C_DIM,
                        canBuy ? () -> {
                            PacketDistributor.sendToServer(new ModNetworking.C2SBuyBlackMarketPayload(slotIdx));
                            playClick();
                        } : null);
            }
        }
    }

    private void renderBoostsSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        ExodusBalanceConfig.EconomyConfig econ = ClientCS2Cache.balance.economy();
        String[] bIds = {"boost_stim", "boost_ammo", "boost_double", "boost_heal"};
        String[] bKeys = {"stim", "ammo_saver", "double_kills", "hunter_heal"};
        String[] bNames = {"Боевой стимулятор", "Экономизатор патронов", "×2 Прогресс и Дроп", "Охотничий вампиризм"};
        ExodusBalanceConfig.BoostSpec[] specs = {econ.boostStim(), econ.boostAmmo(), econ.boostDouble(), econ.boostHeal()};
        String[] bDescs = {
                "+" + (int) Math.round(econ.boostStim().value()) + "% урон пулями • Скорость I • Ночное зрение",
                (int) Math.round(econ.boostAmmo().value() * 100.0) + "% шанс не потратить патрон при выстреле",
                "×2 киллы к пушкам • " + String.format(Locale.ROOT, "%.1f", econ.mobCaseDropChanceDouble() * 100.0) + "% дроп кейса с мобов",
                "+" + String.format(Locale.ROOT, "%.1f", econ.boostHeal().value()) + " HP лечения за каждый хэдшот с оружия"
        };

        int gap = 10;
        int bcW = (w - gap) / 2;
        int bcH = (h - gap) / 2;
        for (int i = 0; i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            int bx = x + col * (bcW + gap);
            int by = y + row * (bcH + gap);
            int rem = ClientCS2Cache.getBoostRemainingSec(bKeys[i]);
            boolean can = ClientCS2Cache.getVirtualCoin(specs[i].coinKey()) >= specs[i].cost();
            String durTxt = Math.max(1, specs[i].durationSec() / 60) + " мин";

            g.fill(bx, by, bx + bcW, by + bcH, rem > 0 ? C_BG_SELECTED : C_BG_PANEL);
            g.fill(bx, by, bx + bcW, by + 2, rem > 0 ? C_ACCENT : C_BORDER_STRONG);
            drawBorder(g, bx, by, bcW, bcH, rem > 0 ? C_ACCENT : C_BORDER);

            g.drawString(this.font, bNames[i], bx + 14, by + 16, C_TEXT, false);
            g.drawString(this.font, durTxt, bx + bcW - this.font.width(durTxt) - 14, by + 16, C_DIM, false);
            g.drawString(this.font, trimToWidth(bDescs[i], bcW - 28), bx + 14, by + 36, C_MUTED, false);

            int rowY = by + bcH - 30;
            if (rem > 0) {
                g.drawString(this.font, "§a● Активен: " + formatMmSs(rem), bx + 14, rowY + 6, C_ACCENT_BRIGHT, false);
            } else {
                drawCoinIcon(g, specs[i].coinKey(), bx + 14, rowY + 3.0f, 0.75f);
                g.drawString(this.font, PlayerCS2Data.formatCoinsRu(specs[i].coinKey(), specs[i].cost()), bx + 30, rowY + 6, coinColor(specs[i].coinKey()), false);
            }

            String itemId = bIds[i];
            drawButton(g, bx + bcW - 106, rowY, 92, 20, rem > 0 ? "Продлить" : "Активировать", mx, my,
                    can ? C_ACCENT_DARK : C_BG_CARD, can ? C_ACCENT_HOV : C_BG_CARD,
                    can ? C_ACCENT : C_BORDER, can ? C_ACCENT_BRIGHT : C_DIM,
                    can ? () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SBuyShopItemPayload(itemId, 1));
                        playClick();
                    } : null);
        }
    }

    private void renderServicesSubTab(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        int gap = 10;
        int leftW = (w - gap) / 2;

        // Left: Services for held gun
        g.fill(x, y, x + leftW, y + h, C_BG_PANEL);
        drawBorder(g, x, y, leftW, h, C_BORDER);
        g.drawString(this.font, "Сервисы для оружия в руке", x + 14, y + 14, C_TEXT, false);

        boolean hasGun = !ClientCS2Cache.heldGunId.isBlank();
        g.fill(x + 14, y + 32, x + leftW - 14, y + 66, C_BG_CARD);
        drawBorder(g, x + 14, y + 32, leftW - 28, 34, hasGun ? C_ACCENT : C_BORDER);
        if (hasGun) {
            drawScaledItem(g, getGunIcon(ClientCS2Cache.heldGunId), x + 22.0f, y + 37.0f, 1.5f);
            g.drawString(this.font, "В руке:", x + 52, y + 39, C_DIM, false);
            g.drawString(this.font, trimToWidth(ClientCS2Cache.heldGunName, leftW - 76), x + 52, y + 50, C_TEXT, false);
        } else {
            g.drawString(this.font, "Возьмите оружие TaCZ в руку для сервисов", x + 24, y + 45, C_DIM, false);
        }

        ExodusBalanceConfig.EconomyConfig econ = ClientCS2Cache.balance.economy();
        int sy = y + 74;
        boolean canAmmo = hasGun && ClientCS2Cache.heldGunHasAmmo
                && ClientCS2Cache.getVirtualCoin(econ.serviceAmmo().coinKey()) >= econ.serviceAmmo().amount();
        drawServiceCard(g, x + 14, sy, leftW - 28, 44, "Стак патронов к пушке", "Выдаёт точный калибр",
                econ.serviceAmmo().coinKey(), econ.serviceAmmo().amount(), canAmmo, mx, my, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SBuyShopItemPayload("service_ammo", 1));
                    playClick();
                });

        sy += 50;
        boolean canKills = hasGun
                && ClientCS2Cache.getVirtualCoin(econ.serviceKills().coinKey()) >= econ.serviceKills().amount();
        drawServiceCard(g, x + 14, sy, leftW - 28, 44, "+" + econ.serviceKillsAmount() + " киллов к пушке", "Ускоряет скины за убийства",
                econ.serviceKills().coinKey(), econ.serviceKills().amount(), canKills, mx, my, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SBuyShopItemPayload("service_kills", 1));
                    playClick();
                });

        sy += 50;
        int adCd = ClientCS2Cache.getAirdropCallCdSec();
        boolean canAirdrop = !ClientCS2Cache.airdropActive && adCd <= 0
                && ClientCS2Cache.getVirtualCoin(econ.serviceAirdrop().coinKey()) >= econ.serviceAirdrop().amount();
        String adSub;
        if (ClientCS2Cache.airdropActive) {
            if (ClientCS2Cache.airdropUnlocked) {
                adSub = "Разблокирован: [" + ClientCS2Cache.airdropX + ", " + ClientCS2Cache.airdropZ + "]";
            } else if (ClientCS2Cache.airdropClearing) {
                adSub = "Зачистка: [" + ClientCS2Cache.airdropX + ", " + ClientCS2Cache.airdropZ + "] • Волна " + ClientCS2Cache.airdropWave + "/3";
            } else {
                adSub = "Активен: [" + ClientCS2Cache.airdropX + ", " + ClientCS2Cache.airdropZ + "] • Волна " + ClientCS2Cache.airdropWave + "/3";
            }
        } else if (adCd > 0) {
            adSub = "Перезарядка: " + formatMmSs(adCd);
        } else {
            adSub = "3 волны охраны • Босс • Топ-лут";
        }
        drawServiceCard(g, x + 14, sy, leftW - 28, 44, "Вызвать сброс груза", adSub,
                econ.serviceAirdrop().coinKey(), econ.serviceAirdrop().amount(), canAirdrop, mx, my, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SBuyShopItemPayload("service_airdrop", 1));
                    playClick();
                });

        // Right: Coin Conversion (Upgrades / Downgrades / Withdraw to items)
        int rx = x + leftW + gap;
        int rw = w - leftW - gap;
        g.fill(rx, y, rx + rw, y + h, C_BG_PANEL);
        drawBorder(g, rx, y, rw, h, C_BORDER);
        g.drawString(this.font, "Конвертация монет", rx + 14, y + 12, C_TEXT, false);
        int invCoins = ClientCS2Cache.totalInventoryCoins();
        String depLbl = invCoins > 0 ? "+ Внести из инв. (" + invCoins + ")" : "В инв: 0";
        int depW = this.font.width(depLbl) + 12;
        drawButton(g, rx + rw - depW - 14, y + 9, depW, 16, depLbl, mx, my,
                invCoins > 0 ? C_ACCENT_DARK : C_BG_CARD,
                invCoins > 0 ? C_ACCENT_HOV : C_BG_CARD,
                invCoins > 0 ? C_ACCENT : C_BORDER,
                invCoins > 0 ? C_ACCENT_BRIGHT : C_DIM,
                invCoins > 0 ? () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SDepositCoinsPayload());
                    playClick();
                } : null);

        String[] modes = {"Повышение ↑", "Размен ↓", "В предметы"};
        int mxChip = rx + 14;
        int myChip = y + 31;
        for (int i = 0; i < modes.length; i++) {
            int mi = i;
            int mwChip = this.font.width(modes[i]) + 14;
            boolean act = this.coinConvMode == i;
            drawButton(g, mxChip, myChip, mwChip, 16, modes[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_ACCENT : C_BORDER, act ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                        if (this.coinConvMode != mi) {
                            this.coinConvMode = mi;
                            this.coinConvScroll = 0;
                        }
                        playClick();
                    });
            mxChip += mwChip + 5;
        }

        int upCR = econ.upgradeCommonToRare();
        int upRL = econ.upgradeRareToLegendary();
        int upLM = econ.upgradeLegendaryToMythic();
        int dnCR = ShopManager.downgradeRareToCommon(econ);
        int dnRL = ShopManager.downgradeLegToRare(econ);
        int dnLM = ShopManager.downgradeMythicToLeg(econ);

        List<CoinConvOption> opts = new ArrayList<>();
        if (this.coinConvMode == 0) {
            opts.add(new CoinConvOption("upgrade_common", PlayerCS2Data.VCOIN_COMMON, upCR, PlayerCS2Data.VCOIN_RARE, 1, false));
            opts.add(new CoinConvOption("upgrade_rare", PlayerCS2Data.VCOIN_RARE, upRL, PlayerCS2Data.VCOIN_LEGENDARY, 1, false));
            opts.add(new CoinConvOption("upgrade_leg", PlayerCS2Data.VCOIN_LEGENDARY, upLM, PlayerCS2Data.VCOIN_MYTHIC, 1, false));
            opts.add(new CoinConvOption("upgrade_common_leg", PlayerCS2Data.VCOIN_COMMON, upCR * upRL, PlayerCS2Data.VCOIN_LEGENDARY, 1, false));
            opts.add(new CoinConvOption("upgrade_rare_mythic", PlayerCS2Data.VCOIN_RARE, upRL * upLM, PlayerCS2Data.VCOIN_MYTHIC, 1, false));
            opts.add(new CoinConvOption("upgrade_common_mythic", PlayerCS2Data.VCOIN_COMMON, upCR * upRL * upLM, PlayerCS2Data.VCOIN_MYTHIC, 1, false));
        } else if (this.coinConvMode == 1) {
            opts.add(new CoinConvOption("downgrade_rare", PlayerCS2Data.VCOIN_RARE, 1, PlayerCS2Data.VCOIN_COMMON, dnCR, false));
            opts.add(new CoinConvOption("downgrade_leg", PlayerCS2Data.VCOIN_LEGENDARY, 1, PlayerCS2Data.VCOIN_RARE, dnRL, false));
            opts.add(new CoinConvOption("downgrade_mythic", PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_LEGENDARY, dnLM, false));
            opts.add(new CoinConvOption("downgrade_leg_common", PlayerCS2Data.VCOIN_LEGENDARY, 1, PlayerCS2Data.VCOIN_COMMON, dnRL * dnCR, false));
            opts.add(new CoinConvOption("downgrade_mythic_rare", PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_RARE, dnLM * dnRL, false));
            opts.add(new CoinConvOption("downgrade_mythic_common", PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_COMMON, dnLM * dnRL * dnCR, false));
        } else {
            opts.add(new CoinConvOption("withdraw_common", PlayerCS2Data.VCOIN_COMMON, 1, PlayerCS2Data.VCOIN_COMMON, 1, true));
            opts.add(new CoinConvOption("withdraw_rare", PlayerCS2Data.VCOIN_RARE, 1, PlayerCS2Data.VCOIN_RARE, 1, true));
            opts.add(new CoinConvOption("withdraw_leg", PlayerCS2Data.VCOIN_LEGENDARY, 1, PlayerCS2Data.VCOIN_LEGENDARY, 1, true));
            opts.add(new CoinConvOption("withdraw_mythic", PlayerCS2Data.VCOIN_MYTHIC, 1, PlayerCS2Data.VCOIN_MYTHIC, 1, true));
        }

        int listX = rx + 14;
        int listY = y + 52;
        int listW = rw - 28;
        int listH = Math.max(40, h - 60);
        int cardH = 38;
        int cGap = 5;
        int totalListH = opts.size() * (cardH + cGap) - (opts.isEmpty() ? 0 : cGap);
        int maxScroll = Math.max(0, totalListH - listH);
        this.coinConvScroll = Math.max(0.0, Math.min(maxScroll, this.coinConvScroll));
        int cardW = listW - (maxScroll > 0 ? 6 : 0);

        g.enableScissor(listX, listY, listX + listW, listY + listH);
        for (int i = 0; i < opts.size(); i++) {
            CoinConvOption opt = opts.get(i);
            int cy = listY + i * (cardH + cGap) - (int) this.coinConvScroll;
            if (cy + cardH < listY || cy > listY + listH) continue;

            int have = ClientCS2Cache.getVirtualCoin(opt.fromKey());
            int maxTrades = opt.withdraw()
                    ? Math.min(64, have)
                    : Math.min(1000, have / Math.max(1, opt.fromCost()));

            g.fill(listX, cy, listX + cardW, cy + cardH, C_BG_CARD);
            g.fill(listX, cy, listX + 2, cy + cardH, maxTrades > 0 ? C_ACCENT : coinColor(opt.toKey()));
            drawBorder(g, listX, cy, cardW, cardH, C_BORDER);

            // Top line: rate expression with coin icons
            int tx = listX + 8;
            drawCoinIcon(g, opt.fromKey(), tx, cy + 5.5f, 0.72f);
            tx += 14;
            if (opt.withdraw()) {
                String head = opt.fromCost() + " " + shortCoinRu(opt.fromKey()) + " §7→ §fв инвентарь";
                g.drawString(this.font, trimToWidth(head, cardW - 118), tx, cy + 7, coinColor(opt.fromKey()), false);
            } else {
                String fromTxt = opt.fromCost() + " " + shortCoinRu(opt.fromKey()) + " §7→ ";
                g.drawString(this.font, fromTxt, tx, cy + 7, coinColor(opt.fromKey()), false);
                tx += this.font.width(fromTxt);
                drawCoinIcon(g, opt.toKey(), tx, cy + 5.5f, 0.72f);
                tx += 14;
                String toTxt = opt.toGain() + " " + shortCoinRu(opt.toKey());
                g.drawString(this.font, trimToWidth(toTxt, Math.max(12, (listX + cardW - 98) - tx)), tx, cy + 7, coinColor(opt.toKey()), false);
            }

            // Bottom line: availability / balance
            String subTxt;
            if (opt.withdraw()) {
                subTxt = have > 0 ? "§aНа балансе: " + have : "§8На балансе: 0";
            } else {
                subTxt = maxTrades > 0 ? "§aДоступно: ×" + maxTrades : "§8Недостаточно монет";
            }
            g.drawString(this.font, trimToWidth(subTxt, cardW - 108), listX + 8, cy + 22, C_MUTED, false);

            // Right compact batch buttons: ×1, ×5, Все (clipped!)
            int by = cy + (cardH - 18) / 2;
            int bh = 18;
            int clipTop = Math.max(by, listY);
            int clipBot = Math.min(by + bh, listY + listH);
            int allX = listX + cardW - 38;
            int x5X = allX - 27;
            int x1X = x5X - 27;
            String[] bLabels = {"×1", "×5", "Все"};
            int[] bXs = {x1X, x5X, allX};
            int[] bWs = {24, 24, 32};
            int[] bQtys = {1, 5, Math.max(1, maxTrades)};
            boolean[] bCan = {maxTrades >= 1, maxTrades >= 5, maxTrades >= 1};

            for (int b = 0; b < 3; b++) {
                int bx = bXs[b];
                int bw = bWs[b];
                boolean can = bCan[b];
                int sendQty = bQtys[b];
                boolean hov = !isAnyModalOpen() && clipBot > clipTop && mx >= bx && mx < bx + bw && my >= clipTop && my < clipBot;
                g.fill(bx, by, bx + bw, by + bh, can ? (hov ? C_ACCENT_HOV : C_ACCENT_DARK) : C_BG_PANEL);
                drawBorder(g, bx, by, bw, bh, can ? (hov ? C_ACCENT_BRIGHT : C_ACCENT) : C_BORDER);
                g.drawString(this.font, bLabels[b], bx + (bw - this.font.width(bLabels[b])) / 2, by + 5,
                        can ? C_ACCENT_BRIGHT : C_DIM, false);
                if (can && clipBot > clipTop) {
                    String id = opt.id();
                    this.clippedHits.add(new HitRect(bx, clipTop, bw, clipBot - clipTop, () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SBuyShopItemPayload(id, sendQty));
                        playClick();
                    }));
                }
            }

            // Card hover tooltip
            int cardClipTop = Math.max(cy, listY);
            int cardClipBot = Math.min(cy + cardH, listY + listH);
            if (!isAnyModalOpen() && cardClipBot > cardClipTop && mx >= listX && mx < listX + cardW && my >= cardClipTop && my < cardClipBot) {
                if (opt.withdraw()) {
                    this.pendingTooltip = List.of(
                            Component.literal("§fВывод монет в инвентарь"),
                            Component.literal("§7Монета: §e" + PlayerCS2Data.coinNameFull(opt.fromKey())),
                            Component.literal("§7На балансе: §a" + have),
                            Component.literal("§8До 64 шт. за один клик (1:1)")
                    );
                } else {
                    this.pendingTooltip = List.of(
                            Component.literal("§fКурс: §e" + PlayerCS2Data.formatCoinsRu(opt.fromKey(), opt.fromCost())
                                    + " §7→ §a" + PlayerCS2Data.formatCoinsRu(opt.toKey(), opt.toGain())),
                            Component.literal("§7На балансе: §e" + PlayerCS2Data.formatCoinsRu(opt.fromKey(), have)),
                            Component.literal("§7Доступно обменов: " + (maxTrades > 0 ? "§a×" + maxTrades : "§c0"))
                    );
                }
            }
        }
        g.disableScissor();

        if (maxScroll > 0) {
            int barX = listX + listW - 3;
            g.fill(barX, listY, barX + 3, listY + listH, C_BG_WINDOW);
            int thumbH = Math.max(16, (int) Math.round(listH * (listH / (double) Math.max(1, totalListH))));
            int thumbY = listY + (int) Math.round((listH - thumbH) * (this.coinConvScroll / maxScroll));
            g.fill(barX, thumbY, barX + 3, thumbY + thumbH, C_ACCENT);
        }
    }

    private void drawServiceCard(GuiGraphics g, int x, int y, int w, int h, String title, String sub,
                                 String coinKey, int cost, boolean canBuy, int mx, int my, Runnable action) {
        g.fill(x, y, x + w, y + h, C_BG_CARD);
        drawBorder(g, x, y, w, h, C_BORDER);
        boolean compact = h <= 46;
        g.drawString(this.font, title, x + 10, y + (compact ? 6 : 10), C_TEXT, false);
        g.drawString(this.font, trimToWidth(sub, w - 92), x + 10, y + (compact ? 17 : 23), C_MUTED, false);
        drawCoinIcon(g, coinKey, x + 10, y + (compact ? 28.0f : 36.0f), 0.7f);
        g.drawString(this.font, PlayerCS2Data.formatCoinsRu(coinKey, cost), x + 24, y + (compact ? 30 : 39), coinColor(coinKey), false);
        drawButton(g, x + w - 74, y + (h - 20) / 2, 64, 20, "Купить", mx, my,
                canBuy ? C_ACCENT_DARK : C_BG_PANEL, canBuy ? C_ACCENT_HOV : C_BG_PANEL,
                canBuy ? C_ACCENT : C_BORDER, canBuy ? C_ACCENT_BRIGHT : C_DIM,
                canBuy ? action : null);
    }

    // =========================================================================
    // TAB 5: STATISTICS (2 clean sub-tabs!)
    // =========================================================================
    private void renderStatsTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        String[] subs = {"Вехи и ранг арсенала", "Сводка и Топ-5"};
        drawSubTabs(g, x, y, subs, this.statsSubTab, mx, my, i -> this.statsSubTab = i);

        boolean fxOn = ClientCS2Cache.killFxEnabled;
        boolean hsOn = ClientCS2Cache.hsSoundEnabled;
        boolean hudOn = ClientCS2Cache.loadoutHudEnabled;
        drawButton(g, x + w - 310, y + 1, 98, 18, hudOn ? "HUD слотов: ВКЛ" : "HUD слотов: ВЫКЛ", mx, my,
                hudOn ? C_ACCENT_DARK : C_BG_CARD, hudOn ? C_ACCENT_HOV : C_BG_CARD_HOV,
                hudOn ? C_ACCENT : C_BORDER, hudOn ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SToggleLoadoutHudPayload());
                    playClick();
                });
        drawButton(g, x + w - 206, y + 1, 100, 18, hsOn ? "Звук ХШ: ВКЛ" : "Звук ХШ: ВЫКЛ", mx, my,
                hsOn ? C_ACCENT_DARK : C_BG_CARD, hsOn ? C_ACCENT_HOV : C_BG_CARD_HOV,
                hsOn ? C_ACCENT : C_BORDER, hsOn ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SToggleHeadshotSoundPayload());
                    playClick();
                });
        drawButton(g, x + w - 100, y + 1, 100, 18, fxOn ? "Kill-FX: ВКЛ" : "Kill-FX: ВЫКЛ", mx, my,
                fxOn ? C_ACCENT_DARK : C_BG_CARD, fxOn ? C_ACCENT_HOV : C_BG_CARD_HOV,
                fxOn ? C_ACCENT : C_BORDER, fxOn ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SToggleKillFxPayload());
                    playClick();
                });

        int cy = y + 28;
        int ch = this.bodyH - 28;
        if (this.statsSubTab == 0) {
            renderMilestonesSubTab(g, x, cy, w, ch);
        } else {
            renderOverviewSubTab(g, x, cy, w, ch);
        }
    }

    private void renderMilestonesSubTab(GuiGraphics g, int x, int y, int w, int h) {
        int ownedCs2 = Math.max(countOwnedCs2(), ClientCS2Cache.ownedCs2Count);
        ArsenalRank.Rank rank = ArsenalRank.forSkinCount(ownedCs2);
        ArsenalRank.Rank next = ArsenalRank.nextRank(ownedCs2);

        // Arsenal Rank Banner
        int rkH = 44;
        g.fill(x, y, x + w, y + rkH, C_BG_PANEL);
        g.fill(x, y, x + 3, y + rkH, rank.color());
        drawBorder(g, x, y, w, rkH, C_BORDER);
        g.drawString(this.font, "Ранг арсенала: " + rank.nameRu(), x + 14, y + 10, rank.color(), false);
        g.drawString(this.font, "§7" + rank.perksSummary(), x + 14, y + 25, C_MUTED, false);

        int progW = 190;
        int progX = x + w - progW - 14;
        if (next != null) {
            int span = Math.max(1, next.minSkins() - rank.minSkins());
            double ratio = (ownedCs2 - rank.minSkins()) / (double) span;
            String nTxt = "До «" + next.nameRu() + "»: " + ownedCs2 + " / " + next.minSkins();
            g.drawString(this.font, trimToWidth(nTxt, progW), progX, y + 10, C_MUTED, false);
            drawProgressBar(g, progX, y + 26, progW, 6, ratio, next.color());
        } else {
            g.drawString(this.font, "§aМаксимальный ранг!", progX + 40, y + 18, C_ACCENT_BRIGHT, false);
        }

        // Scrollable 2-column stat milestone cards
        int gridY = y + rkH + 10;
        int gridH = h - rkH - 10;
        int cols = 2;
        int gap = 8;
        int cardW = (w - gap) / cols;
        int cardH = 58;
        int rows = (int) Math.ceil(StatMilestones.CATEGORIES.size() / (double) cols);
        int maxScroll = Math.max(0, rows * (cardH + gap) - gridH);
        this.statsScroll = Math.max(0, Math.min(maxScroll, this.statsScroll));

        g.enableScissor(x, gridY, x + w, gridY + gridH);
        for (int i = 0; i < StatMilestones.CATEGORIES.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int px = x + col * (cardW + gap);
            int py = gridY + row * (cardH + gap) - (int) this.statsScroll;
            if (py + cardH < gridY || py > gridY + gridH) continue;

            StatMilestones.Category cat = StatMilestones.CATEGORIES.get(i);
            long curVal = ClientCS2Cache.getStatValue(cat.id());

            StatMilestones.Tier nextTier = null;
            int prevTarget = 0;
            for (StatMilestones.Tier t : cat.tiers()) {
                if (!ClientCS2Cache.claimedMilestones.contains(t.key()) && curVal < t.target()) {
                    nextTier = t;
                    break;
                }
                prevTarget = t.target();
            }

            g.fill(px, py, px + cardW, py + cardH, C_BG_PANEL);
            drawBorder(g, px, py, cardW, cardH, nextTier == null ? C_ACCENT : C_BORDER);

            g.drawString(this.font, cat.titleRu(), px + 10, py + 8, C_TEXT, false);
            String curStr = StatMilestones.formatValue(cat.formatType(), curVal);
            g.drawString(this.font, curStr, px + cardW - this.font.width(curStr) - 10, py + 8, C_ACCENT_BRIGHT, false);

            double ratio = 1.0;
            String nextTxt = "§aВсе вехи выполнены";
            if (nextTier != null) {
                long span = Math.max(1L, nextTier.target() - prevTarget);
                ratio = (curVal - prevTarget) / (double) span;
                nextTxt = "След: " + nextTier.shortLabel() + "  §a+" + nextTier.rewardCases() + " " + PlayerCS2Data.pluralCases(nextTier.rewardCases());
            }
            drawProgressBar(g, px + 10, py + 21, cardW - 20, 4, ratio, C_ACCENT);
            g.drawString(this.font, trimToWidth(nextTxt, cardW - 20), px + 10, py + 29, C_MUTED, false);

            int tx = px + 10;
            int ty = py + 42;
            for (StatMilestones.Tier t : cat.tiers()) {
                boolean done = ClientCS2Cache.claimedMilestones.contains(t.key()) || curVal >= t.target();
                String pl = t.shortLabel() + (done ? "✓" : "");
                int pw = this.font.width(pl) + 6;
                if (tx + pw > px + cardW - 8) break;
                g.fill(tx, ty, tx + pw, ty + 11, done ? C_ACCENT_DARK : C_BG_CARD);
                drawBorder(g, tx, ty, pw, 11, done ? C_ACCENT : C_BORDER);
                g.drawString(this.font, pl, tx + 3, ty + 2, done ? C_ACCENT_BRIGHT : C_DIM, false);
                tx += pw + 3;
            }
        }
        g.disableScissor();
    }

    private void renderOverviewSubTab(GuiGraphics g, int x, int y, int w, int h) {
        int kpiH = 54;
        int kGap = 8;
        int kW = (w - 3 * kGap) / 4;
        int ownedCs2 = Math.max(countOwnedCs2(), ClientCS2Cache.ownedCs2Count);
        int totalCs2 = Math.max(1, this.catalog.allCs2Skins().size());
        int hsPct = ClientCS2Cache.totalGunKills > 0
                ? (int) Math.round(100.0 * ClientCS2Cache.totalHeadshots / ClientCS2Cache.totalGunKills) : 0;

        renderKpiCard(g, x, y, kW, kpiH, "Киллы с оружия",
                String.valueOf(ClientCS2Cache.totalGunKills), "Хэдшоты: " + ClientCS2Cache.totalHeadshots + " (" + hsPct + "%)", C_ACCENT);
        renderKpiCard(g, x + (kW + kGap), y, kW, kpiH, "Коллекция CS2",
                ownedCs2 + " / " + totalCs2,
                "Тайное: " + countOwnedCs2ByRarity("legendary") + " | Epic: " + countOwnedCs2ByRarity("epic"), C_PINK);
        renderKpiCard(g, x + 2 * (kW + kGap), y, kW, kpiH, "Кейсы открыто",
                String.valueOf(ClientCS2Cache.casesOpened), "На балансе: " + ClientCS2Cache.cases, C_BLUE);
        renderKpiCard(g, x + 3 * (kW + kGap), y, kW, kpiH, "Источники кейсов",
                "Статы: " + ClientCS2Cache.casesFromStats + " | Контр.: " + ClientCS2Cache.casesFromContracts,
                "Охота: " + ClientCS2Cache.casesFromBounties + " | Боссы: " + ClientCS2Cache.casesFromBosses, C_AMBER);

        // Full-width Top-5 table
        int tY = y + kpiH + 10;
        int tH = h - kpiH - 10;
        g.fill(x, tY, x + w, tY + tH, C_BG_PANEL);
        drawBorder(g, x, tY, w, tH, C_BORDER);
        g.drawString(this.font, "Топ-5 оружия по убийствам (клик — осмотреть в 3D)", x + 14, tY + 12, C_TEXT, false);

        List<SkinCatalog.GunInfo> topGuns = new ArrayList<>();
        for (SkinCatalog.GunInfo gi : this.catalog.guns()) {
            if (ClientCS2Cache.getGunKills(gi.gunId()) > 0) topGuns.add(gi);
        }
        topGuns.sort(Comparator.comparingInt((SkinCatalog.GunInfo gi) -> -ClientCS2Cache.getGunKills(gi.gunId())));

        if (topGuns.isEmpty()) {
            g.drawString(this.font, "Пока нет убийств из огнестрела", x + 14, tY + 46, C_DIM, false);
            return;
        }

        int rowY = tY + 32;
        int rowH = Math.min(34, (tH - 44) / 5 - 4);
        for (int i = 0; i < Math.min(5, topGuns.size()); i++) {
            SkinCatalog.GunInfo gi = topGuns.get(i);
            int kills = ClientCS2Cache.getGunKills(gi.gunId());
            int hs = ClientCS2Cache.getGunHeadshots(gi.gunId());
            int pct = kills > 0 ? (int) Math.round(100.0 * hs / kills) : 0;
            WeaponClasses.WeaponClass wc = WeaponClasses.classify(gi.gunId());
            int ry = rowY + i * (rowH + 5);
            g.fill(x + 12, ry, x + w - 12, ry + rowH, C_BG_CARD);
            drawBorder(g, x + 12, ry, w - 24, rowH, C_BORDER);
            g.drawString(this.font, "#" + (i + 1), x + 22, ry + (rowH - 8) / 2, C_ACCENT_BRIGHT, false);
            g.renderItem(getGunIcon(gi.gunId()), x + 44, ry + (rowH - 16) / 2);
            g.drawString(this.font, gi.displayName(), x + 70, ry + (rowH - 8) / 2, C_TEXT, false);
            g.drawString(this.font, wc.nameRu(), x + 230, ry + (rowH - 8) / 2, wc.color(), false);
            g.drawString(this.font, "Киллов: §a" + kills, x + w - 210, ry + (rowH - 8) / 2, C_MUTED, false);
            g.drawString(this.font, "ХШ: §f" + hs + " §8(" + pct + "%)", x + w - 110, ry + (rowH - 8) / 2, C_MUTED, false);

            String gid = gi.gunId();
            this.hits.add(new HitRect(x + 12, ry, w - 24, rowH, () -> {
                selectGun(gid, null);
                switchTab(0);
            }));
        }
    }

    private void renderKpiCard(GuiGraphics g, int x, int y, int w, int h, String label, String value, String sub, int accent) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        g.fill(x, y, x + w, y + 2, accent);
        drawBorder(g, x, y, w, h, C_BORDER);
        g.drawString(this.font, trimToWidth(label, w - 16), x + 10, y + 10, C_MUTED, false);
        g.drawString(this.font, trimToWidth(value, w - 16), x + 10, y + 24, C_TEXT, false);
        g.drawString(this.font, trimToWidth(sub, w - 16), x + 10, y + 38, C_DIM, false);
    }

    private static String shortFinish(String fullName) {
        int idx = fullName.indexOf('|');
        return idx >= 0 ? fullName.substring(idx + 1).trim() : fullName;
    }

    private static String shortGun(String fullName) {
        int idx = fullName.indexOf('|');
        return idx >= 0 ? fullName.substring(0, idx).trim() : fullName;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (this.sellAllModalOpen) {
            if (button != 0) return true;
            for (int i = this.modalHits.size() - 1; i >= 0; i--) {
                HitRect h = this.modalHits.get(i);
                if (h.contains(mx, my)) {
                    h.action().run();
                    return true;
                }
            }
            int mw = Math.min(this.width - 24, 348);
            int mh = Math.min(this.height - 24, 248);
            int mx0 = (this.width - mw) / 2;
            int my0 = (this.height - mh) / 2;
            if (mx < mx0 || mx >= mx0 + mw || my < my0 || my >= my0 + mh) {
                closeSellAllModal();
            }
            return true;
        }
        if (this.buyModalOpen) {
            if (button != 0) return true;
            for (int i = this.modalHits.size() - 1; i >= 0; i--) {
                HitRect h = this.modalHits.get(i);
                if (h.contains(mx, my)) {
                    h.action().run();
                    return true;
                }
            }
            int mw = 264, mh = 158;
            int mx0 = (this.width - mw) / 2;
            int my0 = (this.height - mh) / 2;
            if (mx < mx0 || mx >= mx0 + mw || my < my0 || my >= my0 + mh) {
                closeBuyModal();
            }
            return true;
        }
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;

        if (this.activeTab == 0 && this.podium.isInBounds(mx, my)) {
            this.podium.onMouseClicked();
            return true;
        }
        for (int i = this.clippedHits.size() - 1; i >= 0; i--) {
            HitRect h = this.clippedHits.get(i);
            if (h.contains(mx, my)) { h.action().run(); return true; }
        }
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            HitRect h = this.hits.get(i);
            if (h.contains(mx, my)) { h.action().run(); return true; }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        this.podium.onMouseReleased();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && this.activeTab == 0 && this.podium.isInBounds(mx, my)) {
            this.podium.onMouseDragged(dx, dy);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.buyModalOpen && keyCode == 256) {
            closeBuyModal();
            return true;
        }
        if (this.sellAllModalOpen && keyCode == 256) {
            closeSellAllModal();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (this.buyModalOpen) return true;
        if (this.sellAllModalOpen) {
            this.sellAllModalScroll -= scrollY * 24.0;
            return true;
        }
        if (this.activeTab == 0) {
            if (this.podium.isInBounds(mx, my)) {
                this.podium.onMouseScrolled(scrollY);
                return true;
            }
            int leftW = Math.max(150, Math.min(188, (int) (this.bodyW * 0.28)));
            int stripY = this.bodyY + this.bodyH - 82;
            if (mx >= this.bodyX && mx < this.bodyX + leftW && my >= this.bodyY + 45) {
                this.gunListScroll -= scrollY * 22.0;
                return true;
            }
            if (mx >= this.bodyX + leftW && my >= stripY) {
                this.gunSkinsScrollX -= scrollY * 42.0;
                return true;
            }
        } else if (this.activeTab == 1) {
            this.invGridScroll -= scrollY * 28.0;
            return true;
        } else if (this.activeTab == 4 && this.shopSubTab == 1) {
            this.resScroll -= scrollY * 32.0;
            return true;
        } else if (this.activeTab == 4 && this.shopSubTab == 2) {
            this.gunShopScroll -= scrollY * 32.0;
            return true;
        } else if (this.activeTab == 4 && this.shopSubTab == 3) {
            this.attScroll -= scrollY * 32.0;
            return true;
        } else if (this.activeTab == 4 && this.shopSubTab == 4) {
            this.buybackScroll -= scrollY * 32.0;
            return true;
        } else if (this.activeTab == 4 && this.shopSubTab == 6) {
            int rightStart = this.bodyX + (this.bodyW - 10) / 2 + 10;
            if (mx >= rightStart) {
                this.coinConvScroll -= scrollY * 26.0;
                return true;
            }
        } else if (this.activeTab == 5 && this.statsSubTab == 0) {
            this.statsScroll -= scrollY * 26.0;
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
