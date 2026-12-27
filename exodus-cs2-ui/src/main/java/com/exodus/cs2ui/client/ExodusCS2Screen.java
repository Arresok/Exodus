package com.exodus.cs2ui.client;

import com.exodus.cs2ui.ModNetworking;
import com.exodus.cs2ui.PlayerCS2Data;
import com.exodus.cs2ui.SkinCatalog;
import com.exodus.cs2ui.StatMilestones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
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
import java.util.Random;

public final class ExodusCS2Screen extends Screen {
    // CS2 Dark Tactical Palette
    private static final int C_BG_WINDOW = 0xFF0D1117;
    private static final int C_BG_PANEL = 0xFF151B24;
    private static final int C_BG_CARD = 0xFF1C2330;
    private static final int C_BG_CARD_HOV = 0xFF252E3F;
    private static final int C_BG_SELECTED = 0xFF26334A;
    private static final int C_BORDER = 0xFF2A3446;
    private static final int C_BORDER_STRONG = 0xFF3F4F6B;
    private static final int C_TEXT = 0xFFF0F6FC;
    private static final int C_MUTED = 0xFF8B949E;
    private static final int C_DIM = 0xFF5A6577;
    private static final int C_GOLD = 0xFFF0B429;
    private static final int C_GREEN = 0xFF3FB950;
    private static final int C_RED = 0xFFEB4B4B;
    private static final int C_PINK = 0xFFD32CE6;
    private static final int C_PURPLE = 0xFF8847FF;
    private static final int C_CYAN = 0xFF58A6FF;

    private static final int ROULETTE_TOTAL_CARDS = 48;
    private static final int ROULETTE_WINNER_INDEX = 36;
    private static final long ROULETTE_DURATION_MS = 3800L;

    private int activeTab;
    private SkinCatalog.Snapshot catalog;
    private final Map<String, ItemStack> iconCache = new HashMap<>();
    private final Item3DPodiumWidget podium = new Item3DPodiumWidget();

    // Layout metrics
    private int winX, winY, winW, winH;
    private int headerH = 28;
    private int bodyX, bodyY, bodyW, bodyH;

    // Shared Search Box
    private EditBox searchBox;
    private String lastSearch = "";

    // Tab 0: Weapons & Skins
    private int weaponFilter = 0; // 0=All, 1=With Kills, 2=Pending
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
    private SkinCatalog.SkinInfo wonSkin = null;
    private String caseBannerMsg = "";
    private int caseBannerColor = C_GOLD;
    private final Random rng = new Random();
    private double spinOffsetPx = 0;
    private final Item3DPodiumWidget winPodium = new Item3DPodiumWidget();

    // Tab 3: Stats
    private double statsScroll = 0;

    // Actionable clickable regions collected per render frame
    private record HitRect(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<HitRect> hits = new ArrayList<>();
    private final List<HitRect> clippedHits = new ArrayList<>();
    private String statusToast = "";
    private long statusToastUntil = 0L;

    public ExodusCS2Screen(int initialTab) {
        super(Component.literal("Exodus CS2"));
        this.activeTab = Math.max(0, Math.min(3, initialTab));
        this.podium.setChrome(false);
        this.winPodium.setChrome(false);
    }

    @Override
    protected void init() {
        super.init();
        this.catalog = SkinCatalog.snapshot();
        this.winW = Math.min(this.width - 16, 620);
        this.winH = Math.min(this.height - 14, 360);
        this.winX = (this.width - this.winW) / 2;
        this.winY = (this.height - this.winH) / 2;
        this.bodyX = this.winX + 8;
        this.bodyY = this.winY + this.headerH + 6;
        this.bodyW = this.winW - 16;
        this.bodyH = this.winH - this.headerH - 12;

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
            // Prefer first gun with kills if any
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
            // Default to first unlocked skin, else first skin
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
        ItemStack st;
        if (this.selectedSkinId != null && !this.selectedSkinId.isBlank()) {
            st = TACZSkinHelper.createGunStack(this.selectedGunId, this.selectedSkinId);
        } else {
            st = TACZSkinHelper.createGunStack(this.selectedGunId);
        }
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

    private void updateSearchVisibility() {
        if (this.searchBox != null) {
            this.searchBox.visible = (this.activeTab == 0 || this.activeTab == 1);
            this.searchBox.active = this.searchBox.visible;
            if (!this.searchBox.visible) {
                this.searchBox.setFocused(false);
            }
        }
    }

    public void switchTab(int tab) {
        this.activeTab = Math.max(0, Math.min(3, tab));
        updateSearchVisibility();
        playClick();
    }

    public void onDataSynced() {
        this.catalog = SkinCatalog.snapshot();
        if (this.selectedGunId == null || !this.catalog.gunById().containsKey(this.selectedGunId)) {
            autoSelectInitialGun();
        }
    }

    public void onCaseResult(String winnerSkinId, boolean allOwned, String message) {
        this.awaitingServerRoll = false;
        if (allOwned || winnerSkinId == null || winnerSkinId.isBlank()) {
            this.spinning = false;
            this.wonSkin = null;
            this.caseBannerMsg = (message == null || message.isBlank()) ? "Все 179 скинов открыты!" : message;
            this.caseBannerColor = C_GREEN;
            setToast(this.caseBannerMsg);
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
        this.wonSkin = winner;
        this.winPodium.setStack(TACZSkinHelper.createGunStack(winner.gunId(), winner.id()));
        this.spinning = true;
        this.spinStartMs = System.currentTimeMillis();
        this.lastTickCardIdx = -1;
        this.caseBannerMsg = "";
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
            if (i == ROULETTE_WINNER_INDEX) {
                this.reelCards.add(winner);
            } else {
                this.reelCards.add(pool.get(this.rng.nextInt(pool.size())));
            }
        }
    }

    private void setToast(String msg) {
        this.statusToast = msg;
        this.statusToastUntil = System.currentTimeMillis() + 3500L;
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.1f, 0.45f)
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
        g.fill(x, y, x + w, y + h, hov ? bgHover : bg);
        drawBorder(g, x, y, w, h, hov ? C_GOLD : border);
        int tw = this.font.width(label);
        g.drawString(this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, textColor, false);
        if (action != null) {
            this.hits.add(new HitRect(x, y, w, h, action));
        }
    }

    private void drawProgressBar(GuiGraphics g, int x, int y, int w, int h, double ratio, int fillColor) {
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        g.fill(x, y, x + w, y + h, 0xFF0A0E14);
        int fw = (int) Math.round(ratio * w);
        if (fw > 0) {
            g.fill(x, y, x + fw, y + h, fillColor);
        }
        drawBorder(g, x, y, w, h, 0xFF283244);
    }

    private String trimToWidth(String s, int maxW) {
        if (this.font.width(s) <= maxW) return s;
        String ell = "…";
        int ew = this.font.width(ell);
        return this.font.plainSubstrByWidth(s, Math.max(8, maxW - ew)) + ell;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, this.width, this.height, 0xC4080B10, 0xD80A0D14);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.hits.clear();
        this.clippedHits.clear();
        renderBackground(g, mx, my, pt);

        // Main tactical window frame
        g.fill(this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, C_BG_WINDOW);
        drawBorder(g, this.winX, this.winY, this.winW, this.winH, C_BORDER_STRONG);

        // Subtle gold top accent line
        g.fill(this.winX + 1, this.winY + 1, this.winX + this.winW - 1, this.winY + 2, C_GOLD);

        renderHeader(g, mx, my);

        switch (this.activeTab) {
            case 0 -> renderWeaponsTab(g, mx, my, pt);
            case 1 -> renderSkinsTab(g, mx, my);
            case 2 -> renderCasesTab(g, mx, my, pt);
            case 3 -> renderStatsTab(g, mx, my);
        }

        // Render active EditBox widget if visible
        super.render(g, mx, my, pt);

        // Subtle toast banner at bottom of window
        if (!this.statusToast.isEmpty() && System.currentTimeMillis() < this.statusToastUntil) {
            int tw = this.font.width(this.statusToast) + 16;
            int tx = this.winX + (this.winW - tw) / 2;
            int ty = this.winY + this.winH - 24;
            g.fill(tx, ty, tx + tw, ty + 18, 0xEE18202C);
            drawBorder(g, tx, ty, tw, 18, C_GOLD);
            g.drawString(this.font, this.statusToast, tx + 8, ty + 5, C_TEXT, false);
        }
    }

    private void renderHeader(GuiGraphics g, int mx, int my) {
        g.fill(this.winX + 1, this.winY + 2, this.winX + this.winW - 1, this.winY + this.headerH, C_BG_PANEL);
        g.fill(this.winX + 1, this.winY + this.headerH, this.winX + this.winW - 1, this.winY + this.headerH + 1, C_BORDER);

        int bx = this.winX + 10;
        g.drawString(this.font, "★ EXODUS CS2", bx, this.winY + 10, C_GOLD, true);

        int ownedCs2 = countOwnedCs2();
        int totalCs2 = this.catalog.allCs2Skins().size();
        String[] labels = {
                "Оружие",
                "Скины " + ownedCs2 + "/" + totalCs2,
                "Кейсы" + (ClientCS2Cache.cases > 0 ? " (" + ClientCS2Cache.cases + ")" : ""),
                "Статистика"
        };

        int tx = bx + this.font.width("★ EXODUS CS2") + 14;
        for (int i = 0; i < labels.length; i++) {
            int tabIdx = i;
            int tw = this.font.width(labels[i]) + 14;
            boolean active = this.activeTab == i;
            boolean hov = mx >= tx && mx < tx + tw && my >= this.winY + 4 && my < this.winY + this.headerH;
            int bg = active ? C_BG_SELECTED : (hov ? C_BG_CARD_HOV : 0x00000000);
            if (bg != 0) g.fill(tx, this.winY + 4, tx + tw, this.winY + this.headerH, bg);
            if (active) g.fill(tx, this.winY + this.headerH - 2, tx + tw, this.winY + this.headerH, C_GOLD);
            int tc = active ? C_TEXT : (i == 2 && ClientCS2Cache.cases > 0 ? C_GOLD : C_MUTED);
            g.drawString(this.font, labels[i], tx + 7, this.winY + 10, tc, false);
            this.hits.add(new HitRect(tx, this.winY + 4, tw, this.headerH - 4, () -> switchTab(tabIdx)));
            tx += tw + 3;
        }

        // Right-side close button
        int closeX = this.winX + this.winW - 24;
        drawButton(g, closeX, this.winY + 6, 18, 17, "✕", mx, my,
                C_BG_CARD, 0xFF5A2226, C_BORDER, C_MUTED, this::onClose);

        // Balance pill
        String bal = "Кейсы: " + ClientCS2Cache.cases;
        int bw = this.font.width(bal) + 12;
        int balX = closeX - bw - 6;
        if (balX > tx + 4) {
            drawButton(g, balX, this.winY + 6, bw, 17, bal, mx, my,
                    0xFF261F10, 0xFF382D14, ClientCS2Cache.cases > 0 ? C_GOLD : C_BORDER,
                    ClientCS2Cache.cases > 0 ? C_GOLD : C_MUTED, () -> switchTab(2));
        }
    }

    // =========================================================================
    // TAB 0: WEAPONS & SKINS (3D Podium + Pre-Craft Preview + Kill Progress)
    // =========================================================================
    private void renderWeaponsTab(GuiGraphics g, int mx, int my, float pt) {
        int leftW = Math.max(142, Math.min(182, (int) (this.bodyW * 0.30)));
        int leftX = this.bodyX;
        int leftY = this.bodyY;

        // Left Panel
        g.fill(leftX, leftY, leftX + leftW, leftY + this.bodyH, C_BG_PANEL);
        drawBorder(g, leftX, leftY, leftW, this.bodyH, C_BORDER);

        // Position search box
        this.searchBox.setX(leftX + 5);
        this.searchBox.setY(leftY + 5);
        this.searchBox.setWidth(leftW - 10);
        this.searchBox.setHeight(16);

        // Filter chips
        int chipY = leftY + 25;
        String[] fNames = {"Все", "Киллы", "Фарм"};
        int chipW = (leftW - 14) / 3;
        for (int i = 0; i < 3; i++) {
            int fi = i;
            int cx = leftX + 5 + i * (chipW + 2);
            boolean act = this.weaponFilter == i;
            drawButton(g, cx, chipY, chipW, 14, fNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_GOLD : C_BORDER, act ? C_TEXT : C_MUTED, () -> {
                        this.weaponFilter = fi;
                        this.gunListScroll = 0;
                        playClick();
                    });
        }

        // Filtered & sorted gun list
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

        int listX = leftX + 4;
        int listY = leftY + 43;
        int listW = leftW - 8;
        int listH = this.bodyH - 47;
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
            if (sel) g.fill(listX, ry, listX + 2, ry + rowH - 2, C_GOLD);

            g.renderItem(getGunIcon(gi.gunId()), listX + 4, ry + 3);
            int kills = ClientCS2Cache.getGunKills(gi.gunId());
            int owned = 0;
            for (SkinCatalog.SkinInfo s : gi.allSkins()) if (isSkinOwned(s.id())) owned++;
            String rightTxt = (kills > 0 ? "§a" + kills : "§80") + " §7" + owned + "/" + gi.allSkins().size();
            int rw = this.font.width(rightTxt);
            g.drawString(this.font, trimToWidth(gi.displayName(), listW - 28 - rw), listX + 23, ry + 7, sel ? C_TEXT : 0xFFD0D7DE, false);
            g.drawString(this.font, rightTxt, listX + listW - rw - 4, ry + 7, C_MUTED, false);

            String targetGun = gi.gunId();
            this.clippedHits.add(new HitRect(listX, Math.max(ry, listY), listW, Math.min(ry + rowH - 2, listY + listH) - Math.max(ry, listY), () -> {
                selectGun(targetGun, null);
                playClick();
            }));
        }
        g.disableScissor();

        if (filtered.isEmpty()) {
            g.drawString(this.font, "Ничего не найдено", listX + 10, listY + 14, C_DIM, false);
        }

        // Right Area
        int rightX = leftX + leftW + 6;
        int rightW = this.bodyW - leftW - 6;
        int stripH = 82;
        int topH = this.bodyH - stripH - 6;

        SkinCatalog.GunInfo selGun = this.selectedGunId != null ? this.catalog.gunById().get(this.selectedGunId) : null;
        SkinCatalog.SkinInfo selSkin = this.selectedSkinId != null ? this.catalog.skinById().get(this.selectedSkinId) : null;

        // Top-left: 3D Podium
        int podiumW = (int) (rightW * 0.56);
        g.fill(rightX, leftY, rightX + podiumW, leftY + topH, 0xFF0E131B);
        drawBorder(g, rightX, leftY, podiumW, topH, C_BORDER);
        this.podium.setBounds(rightX + 2, leftY + 2, podiumW - 4, topH - 4);
        this.podium.render(g, pt, 0);

        g.drawString(this.font, "3D • мышь / колесо", rightX + 6, leftY + topH - 12, C_DIM, false);
        drawButton(g, rightX + podiumW - 44, leftY + 5, 39, 14, "Сброс", mx, my,
                C_BG_PANEL, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                    this.podium.resetView();
                    playClick();
                });

        // Top-right: Gun + Skin Info Card
        int infoX = rightX + podiumW + 6;
        int infoW = rightW - podiumW - 6;
        g.fill(infoX, leftY, infoX + infoW, leftY + topH, C_BG_PANEL);
        drawBorder(g, infoX, leftY, infoW, topH, C_BORDER);

        if (selGun != null) {
            int iy = leftY + 8;
            int ix = infoX + 8;
            int iw = infoW - 16;
            int gunKills = ClientCS2Cache.getGunKills(selGun.gunId());

            g.drawString(this.font, trimToWidth(selGun.displayName(), iw), ix, iy, C_TEXT, true);
            iy += 12;
            g.drawString(this.font, "Киллов с пушки: §a" + gunKills, ix, iy, C_MUTED, false);
            iy += 12;

            // Kill-skin progress bars (up to 2)
            for (SkinCatalog.KillSkinTier tier : selGun.killTiers()) {
                if (iy + 18 > leftY + topH - 72) break;
                boolean own = isSkinOwned(tier.id());
                String finish = shortFinish(tier.name());
                String label = (own ? "§a✔ " : "§e▸ ") + finish + " §7" + Math.min(gunKills, tier.requiredKills()) + "/" + tier.requiredKills();
                g.drawString(this.font, trimToWidth(label, iw), ix, iy, C_TEXT, false);
                iy += 10;
                drawProgressBar(g, ix, iy, iw, 4, gunKills / (double) tier.requiredKills(),
                        own ? C_GREEN : SkinCatalog.rarityColor(tier.rarityId()));
                iy += 8;
            }

            // Divider
            g.fill(ix, iy + 2, ix + iw, iy + 3, C_BORDER);
            iy += 8;

            if (selSkin != null) {
                int rCol = SkinCatalog.rarityColor(selSkin.rarityId());
                g.fill(ix, iy, ix + 3, iy + 20, rCol);
                g.drawString(this.font, trimToWidth(shortFinish(selSkin.name()), iw - 6), ix + 7, iy, C_TEXT, true);
                g.drawString(this.font, trimToWidth(SkinCatalog.rarityLabelRu(selSkin.rarityId()), iw - 6), ix + 7, iy + 11, rCol, false);
                iy += 26;

                boolean owned = isSkinOwned(selSkin.id());
                String src;
                if (selSkin.isCs2()) {
                    if (selSkin.requiredKills() > 0) src = "За " + selSkin.requiredKills() + " киллов";
                    else src = "Кейс Exodus CS2";
                } else {
                    src = selSkin.collection().isBlank() ? "Пак скинов" : selSkin.collection();
                }
                g.drawString(this.font, trimToWidth("Источник: §f" + src, iw), ix, iy, C_MUTED, false);
                iy += 11;
                g.drawString(this.font, owned ? "§a✔ Открыт в коллекции" : "§8✖ Ещё не открыт", ix, iy, C_MUTED, false);

                // Bottom action button
                int btnY = leftY + topH - 24;
                Minecraft mc = Minecraft.getInstance();
                boolean holdingGun = mc.player != null && (
                        selGun.gunId().equals(TACZSkinHelper.getGunId(mc.player.getMainHandItem())) ||
                        selGun.gunId().equals(TACZSkinHelper.getGunId(mc.player.getOffhandItem()))
                );
                if (owned && holdingGun) {
                    int eqW = iw - 42;
                    String sId = selSkin.id();
                    drawButton(g, ix, btnY, eqW, 18, "Надеть", mx, my,
                            0xFF1E4629, 0xFF285C36, C_GREEN, C_TEXT, () -> {
                                PacketDistributor.sendToServer(ApplySkinPayload.equip(sId));
                                setToast("Скин применён: " + shortFinish(selSkin.name()));
                                playClick();
                            });
                    drawButton(g, ix + eqW + 4, btnY, 38, 18, "Снять", mx, my,
                            C_BG_CARD, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                                PacketDistributor.sendToServer(ApplySkinPayload.removeSkin());
                                setToast("Скин снят");
                                playClick();
                            });
                } else if (owned) {
                    g.drawString(this.font, trimToWidth("§7Возьмите пушку в руку", iw), ix, btnY + 5, C_MUTED, false);
                } else {
                    drawButton(g, ix, btnY, iw, 18, selSkin.requiredKills() > 0 ? "За " + selSkin.requiredKills() + " киллов" : "Открыть кейс →",
                            mx, my, selSkin.requiredKills() > 0 ? C_BG_CARD : 0xFF332610,
                            selSkin.requiredKills() > 0 ? C_BG_CARD : 0xFF473614,
                            selSkin.requiredKills() > 0 ? C_BORDER : C_GOLD,
                            selSkin.requiredKills() > 0 ? C_MUTED : C_GOLD,
                            selSkin.requiredKills() > 0 ? null : () -> switchTab(2));
                }
            }
        }

        // Bottom strip: ALL skins available for selected gun
        int stripY = leftY + topH + 6;
        g.fill(rightX, stripY, rightX + rightW, stripY + stripH, C_BG_PANEL);
        drawBorder(g, rightX, stripY, rightW, stripH, C_BORDER);
        g.drawString(this.font, "Доступные скины" + (selGun != null ? " (" + selGun.allSkins().size() + ")" : ""),
                rightX + 8, stripY + 5, C_MUTED, false);

        if (selGun != null) {
            int sx = rightX + 6;
            int sy = stripY + 17;
            int sw = rightW - 12;
            int sh = stripH - 22;
            int cardW = 86;
            int cardGap = 5;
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
                int rCol = SkinCatalog.rarityColor(s.rarityId());
                g.fill(cx, sy + sh - 3, cx + cardW, sy + sh, rCol);
                drawBorder(g, cx, sy, cardW, sh, sel ? C_GOLD : C_BORDER);

                g.renderItem(getSkinIcon(s.gunId(), s.id()), cx + cardW / 2 - 8, sy + 12);
                g.drawString(this.font, owned ? "§a✔" : "§8✖", cx + cardW - 11, sy + 3, owned ? C_GREEN : C_DIM, false);
                g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 8), cx + 4, sy + sh - 15, owned ? C_TEXT : C_MUTED, false);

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
    // TAB 1: CS2 INVENTORY (Unlocked Skins Grid)
    // =========================================================================
    private void renderSkinsTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        g.fill(x, y, x + this.bodyW, y + this.bodyH, C_BG_PANEL);
        drawBorder(g, x, y, this.bodyW, this.bodyH, C_BORDER);

        this.searchBox.setX(x + 8);
        this.searchBox.setY(y + 7);
        this.searchBox.setWidth(148);
        this.searchBox.setHeight(16);

        int cx = x + 164;
        String[] rNames = {"Все", "★ Тайное", "Epic", "Rare"};
        for (int i = 0; i < rNames.length; i++) {
            int ri = i;
            int cw = this.font.width(rNames[i]) + 12;
            boolean act = this.skinRarityFilter == i;
            drawButton(g, cx, y + 7, cw, 16, rNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_GOLD : C_BORDER, act ? C_TEXT : C_MUTED, () -> {
                        this.skinRarityFilter = ri;
                        this.invGridScroll = 0;
                        playClick();
                    });
            cx += cw + 4;
        }

        String lockLabel = (this.showLockedSkins ? "§a✔ " : "§7○ ") + "Закрытые";
        int lw = this.font.width(lockLabel) + 12;
        drawButton(g, x + this.bodyW - lw - 8, y + 7, lw, 16, lockLabel, mx, my,
                this.showLockedSkins ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                this.showLockedSkins ? C_GOLD : C_BORDER, C_TEXT, () -> {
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
        int gy = y + 30;
        int gw = this.bodyW - 16;
        int gh = this.bodyH - 36;
        int cols = Math.max(3, gw / 112);
        int gap = 6;
        int cardW = (gw - (cols - 1) * gap) / cols;
        int cardH = 54;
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
            g.fill(px, py + cardH - 3, px + cardW, py + cardH, rCol);
            drawBorder(g, px, py, cardW, cardH, hov ? C_GOLD : C_BORDER);

            g.renderItem(getSkinIcon(s.gunId(), s.id()), px + 6, py + 8);
            g.drawString(this.font, own ? "§a✔" : "§8✖", px + cardW - 12, py + 5, own ? C_GREEN : C_DIM, false);
            g.drawString(this.font, trimToWidth(shortGun(s.name()), cardW - 38), px + 26, py + 8, C_MUTED, false);
            g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 10), px + 6, py + 29, own ? C_TEXT : C_MUTED, false);
            String src = s.requiredKills() > 0 ? s.requiredKills() + " киллов" : "Кейс CS2";
            g.drawString(this.font, src, px + 6, py + 40, C_DIM, false);

            String tg = s.gunId();
            String ts = s.id();
            this.clippedHits.add(new HitRect(px, Math.max(py, gy), cardW, Math.min(py + cardH, gy + gh) - Math.max(py, gy), () -> {
                selectGun(tg, ts);
                switchTab(0);
            }));
        }
        g.disableScissor();

        if (items.isEmpty()) {
            String msg = this.showLockedSkins ? "Ничего не найдено" : "Скины ещё не выбиты — открой кейс или включи «Закрытые»";
            g.drawString(this.font, msg, gx + Math.max(0, (gw - this.font.width(msg)) / 2), gy + gh / 2 - 4, C_MUTED, false);
        }
    }

    // =========================================================================
    // TAB 2: CASES (In-Window Horizontal CS2 Roulette + Coin Exchange)
    // =========================================================================
    private void renderCasesTab(GuiGraphics g, int mx, int my, float pt) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        // Roulette Stage Panel
        int stageH = 148;
        g.fill(x, y, x + w, y + stageH, C_BG_PANEL);
        drawBorder(g, x, y, w, stageH, C_BORDER);

        g.drawString(this.font, "★ Кейс Exodus CS2 — Тайное (Covert)", x + 10, y + 7, C_GOLD, true);
        String balStr = "Баланс: §d" + ClientCS2Cache.cases + " " + PlayerCS2Data.pluralCases(ClientCS2Cache.cases);
        g.drawString(this.font, balStr, x + w - this.font.width(balStr) - 10, y + 7, C_TEXT, false);

        int reelX = x + 10;
        int reelY = y + 22;
        int reelW = w - 20;
        int reelH = 82;
        g.fill(reelX, reelY, reelX + reelW, reelY + reelH, 0xFF0A0D13);
        drawBorder(g, reelX, reelY, reelW, reelH, C_BORDER_STRONG);

        int cardW = 82;
        int cardGap = 4;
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
                        SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.55f)
                );
            }

            if (t >= 1.0) {
                this.spinning = false;
                if (this.wonSkin != null) {
                    this.caseBannerMsg = "ВЫ ВЫБИЛИ: " + this.wonSkin.name();
                    this.caseBannerColor = SkinCatalog.rarityColor(this.wonSkin.rarityId());
                }
            }
        } else if (this.wonSkin == null && !this.reelCards.isEmpty()) {
            // Gentle idle preview drift
            this.spinOffsetPx = (System.currentTimeMillis() / 45.0) % (Math.max(1, this.reelCards.size() - 8) * stepPx);
        }

        g.enableScissor(reelX + 1, reelY + 1, reelX + reelW - 1, reelY + reelH - 1);
        for (int i = 0; i < this.reelCards.size(); i++) {
            SkinCatalog.SkinInfo s = this.reelCards.get(i);
            int cx = reelX + (int) Math.round(i * stepPx - this.spinOffsetPx);
            if (cx + cardW < reelX || cx > reelX + reelW) continue;
            int rCol = SkinCatalog.rarityColor(s.rarityId());
            boolean isWin = !this.spinning && this.wonSkin != null && i == ROULETTE_WINNER_INDEX;
            g.fill(cx, reelY + 5, cx + cardW, reelY + reelH - 5, isWin ? 0xFF281D23 : C_BG_CARD);
            g.fill(cx, reelY + reelH - 9, cx + cardW, reelY + reelH - 5, rCol);
            drawBorder(g, cx, reelY + 5, cardW, reelH - 10, isWin ? C_GOLD : C_BORDER);
            g.renderItem(getSkinIcon(s.gunId(), s.id()), cx + cardW / 2 - 8, reelY + 18);
            g.drawString(this.font, trimToWidth(shortGun(s.name()), cardW - 8), cx + 4, reelY + 42, C_MUTED, false);
            g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 8), cx + 4, reelY + 54, C_TEXT, false);
        }
        g.disableScissor();

        // Center golden/crimson indicator needle
        g.fill(centerPx - 1, reelY, centerPx + 1, reelY + reelH, C_GOLD);
        g.fill(centerPx - 4, reelY, centerPx + 4, reelY + 4, C_GOLD);
        g.fill(centerPx - 4, reelY + reelH - 4, centerPx + 4, reelY + reelH, C_GOLD);

        // Action row below roulette
        int actY = y + 114;
        if (this.spinning || this.awaitingServerRoll) {
            String spinTxt = this.awaitingServerRoll ? "Запрос к серверу..." : "Крутится рулетка...";
            g.drawString(this.font, spinTxt, x + (w - this.font.width(spinTxt)) / 2, actY + 7, C_GOLD, false);
        } else {
            int openW = 160;
            int openX = x + (w - openW) / 2;
            if (!this.caseBannerMsg.isEmpty() && this.wonSkin != null) {
                g.drawString(this.font, trimToWidth(this.caseBannerMsg, w - 260), x + 12, actY + 8, this.caseBannerColor, true);
                int rightBtnX = x + w - 10 - 94;
                String wg = this.wonSkin.gunId();
                String ws = this.wonSkin.id();
                drawButton(g, rightBtnX, actY + 2, 94, 22, "Осмотреть 3D", mx, my,
                        C_BG_CARD, C_BG_CARD_HOV, C_GOLD, C_TEXT, () -> {
                            selectGun(wg, ws);
                            switchTab(0);
                        });
                drawButton(g, rightBtnX - 104, actY + 2, 98, 22,
                        ClientCS2Cache.cases > 0 ? "Открыть ещё" : "Нет кейсов", mx, my,
                        ClientCS2Cache.cases > 0 ? 0xFF3A280A : C_BG_CARD,
                        ClientCS2Cache.cases > 0 ? 0xFF52380E : C_BG_CARD,
                        ClientCS2Cache.cases > 0 ? C_GOLD : C_BORDER,
                        ClientCS2Cache.cases > 0 ? C_GOLD : C_DIM,
                        ClientCS2Cache.cases > 0 ? this::requestOpenCase : null);
            } else {
                drawButton(g, openX, actY + 2, openW, 24,
                        ClientCS2Cache.cases > 0 ? "ОТКРЫТЬ КЕЙС (" + ClientCS2Cache.cases + ")" : "НЕТ КЕЙСОВ", mx, my,
                        ClientCS2Cache.cases > 0 ? 0xFF3A280A : C_BG_CARD,
                        ClientCS2Cache.cases > 0 ? 0xFF52380E : C_BG_CARD,
                        ClientCS2Cache.cases > 0 ? C_GOLD : C_BORDER,
                        ClientCS2Cache.cases > 0 ? C_GOLD : C_DIM,
                        ClientCS2Cache.cases > 0 ? this::requestOpenCase : null);
            }
        }

        // Bottom 2-column area: Coin Exchange + Recent Drops
        int botY = y + stageH + 8;
        int botH = this.bodyH - stageH - 8;
        int leftW = (w - 8) / 2;

        // Coin Exchange Panel
        g.fill(x, botY, x + leftW, botY + botH, C_BG_PANEL);
        drawBorder(g, x, botY, leftW, botH, C_BORDER);
        g.drawString(this.font, "Обмен монет StaTech", x + 10, botY + 8, C_TEXT, true);

        int[] have = {ClientCS2Cache.coinCommon, ClientCS2Cache.coinRare, ClientCS2Cache.coinLegendary};
        int[] costs = {4, 2, 1};
        int[] rewards = {1, 3, 5};
        String[] cNames = {"Обычных", "Редких", "Легендарных"};
        int[] cCols = {0xFFAAAAAA, C_GREEN, C_PINK};
        for (int i = 0; i < 3; i++) {
            int tier = i;
            int ry = botY + 26 + i * 32;
            g.fill(x + 8, ry, x + leftW - 8, ry + 26, C_BG_CARD);
            drawBorder(g, x + 8, ry, leftW - 8, 26, C_BORDER);
            g.drawString(this.font, costs[i] + "× " + cNames[i], x + 14, ry + 4, cCols[i], false);
            g.drawString(this.font, "→ §d+" + rewards[i] + " " + PlayerCS2Data.pluralCases(rewards[i])
                    + " §8(у вас: " + have[i] + ")", x + 14, ry + 14, C_MUTED, false);
            boolean can = have[i] >= costs[i];
            drawButton(g, x + leftW - 74, ry + 5, 60, 16, "Обменять", mx, my,
                    can ? 0xFF1E4629 : C_BG_PANEL, can ? 0xFF285C36 : C_BG_PANEL,
                    can ? C_GREEN : C_BORDER, can ? C_TEXT : C_DIM, can ? () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SExchangeCoinsPayload(tier));
                        playClick();
                    } : null);
        }

        // Recent Drops Panel
        int rx = x + leftW + 8;
        int rw = w - leftW - 8;
        g.fill(rx, botY, rx + rw, botY + botH, C_BG_PANEL);
        drawBorder(g, rx, botY, rw, botH, C_BORDER);
        g.drawString(this.font, "Последние дропы", rx + 10, botY + 8, C_TEXT, true);

        int maxShown = Math.max(1, (botH - 28) / 18);
        if (ClientCS2Cache.recentDrops.isEmpty()) {
            g.drawString(this.font, "Пока пусто — открой кейс!", rx + 10, botY + 30, C_DIM, false);
        } else {
            for (int i = 0; i < Math.min(maxShown, ClientCS2Cache.recentDrops.size()); i++) {
                String sid = ClientCS2Cache.recentDrops.get(i);
                SkinCatalog.SkinInfo si = this.catalog.skinById().get(sid);
                if (si == null) continue;
                int ry = botY + 25 + i * 18;
                int rCol = SkinCatalog.rarityColor(si.rarityId());
                boolean hov = mx >= rx + 8 && mx < rx + rw - 8 && my >= ry && my < ry + 16;
                g.fill(rx + 8, ry, rx + rw - 8, ry + 16, hov ? C_BG_CARD_HOV : C_BG_CARD);
                g.fill(rx + 8, ry, rx + 11, ry + 16, rCol);
                g.drawString(this.font, trimToWidth(si.name(), rw - 32), rx + 16, ry + 4, C_TEXT, false);
                String tg = si.gunId();
                String ts = si.id();
                this.hits.add(new HitRect(rx + 8, ry, rw - 16, 16, () -> {
                    selectGun(tg, ts);
                    switchTab(0);
                }));
            }
        }
    }

    private void requestOpenCase() {
        if (this.spinning || this.awaitingServerRoll || ClientCS2Cache.cases <= 0) return;
        this.awaitingServerRoll = true;
        playClick();
        PacketDistributor.sendToServer(new ModNetworking.C2SOpenCasePayload());
    }

    // =========================================================================
    // TAB 3: STATISTICS (Combat Summary + Top-5 + 7 Auto-Milestone Categories)
    // =========================================================================
    private void renderStatsTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        // Top 4 KPI summary cards
        int kpiH = 44;
        int kGap = 6;
        int kW = (w - 3 * kGap) / 4;
        int ownedCs2 = countOwnedCs2();
        int totalCs2 = Math.max(1, this.catalog.allCs2Skins().size());
        int hsPct = ClientCS2Cache.totalGunKills > 0
                ? (int) Math.round(100.0 * ClientCS2Cache.totalHeadshots / ClientCS2Cache.totalGunKills) : 0;

        renderKpiCard(g, x, y, kW, kpiH, "Киллы с оружия",
                String.valueOf(ClientCS2Cache.totalGunKills), "Хэдшоты: " + ClientCS2Cache.totalHeadshots + " (" + hsPct + "%)", C_GREEN);
        renderKpiCard(g, x + (kW + kGap), y, kW, kpiH, "Коллекция CS2",
                ownedCs2 + " / " + totalCs2,
                "Тайное: " + countOwnedCs2ByRarity("legendary") + " | Epic: " + countOwnedCs2ByRarity("epic"), C_RED);
        renderKpiCard(g, x + 2 * (kW + kGap), y, kW, kpiH, "Кейсы открыто",
                String.valueOf(ClientCS2Cache.casesOpened), "На балансе: " + ClientCS2Cache.cases, C_GOLD);
        renderKpiCard(g, x + 3 * (kW + kGap), y, kW, kpiH, "Источники кейсов",
                "Статы: " + ClientCS2Cache.casesFromStats,
                "Боссы: " + ClientCS2Cache.casesFromBosses + " | Мобы: " + ClientCS2Cache.casesFromMobs, C_CYAN);

        // Top-5 guns strip
        int topY = y + kpiH + 6;
        int topH = 38;
        g.fill(x, topY, x + w, topY + topH, C_BG_PANEL);
        drawBorder(g, x, topY, w, topH, C_BORDER);
        g.drawString(this.font, "Топ-5:", x + 8, topY + 15, C_GOLD, true);

        List<SkinCatalog.GunInfo> topGuns = new ArrayList<>();
        for (SkinCatalog.GunInfo gi : this.catalog.guns()) {
            if (ClientCS2Cache.getGunKills(gi.gunId()) > 0) topGuns.add(gi);
        }
        topGuns.sort(Comparator.comparingInt((SkinCatalog.GunInfo gi) -> -ClientCS2Cache.getGunKills(gi.gunId())));
        int maxTop = Math.min(5, topGuns.size());
        int slotX = x + 46;
        int slotW = (w - 54 - 4 * 5) / 5;
        for (int i = 0; i < 5; i++) {
            int sx = slotX + i * (slotW + 5);
            g.fill(sx, topY + 5, sx + slotW, topY + topH - 5, C_BG_CARD);
            drawBorder(g, sx, topY + 5, slotW, topH - 10, C_BORDER);
            if (i < maxTop) {
                SkinCatalog.GunInfo gi = topGuns.get(i);
                g.renderItem(getGunIcon(gi.gunId()), sx + 4, topY + 11);
                g.drawString(this.font, trimToWidth("#" + (i + 1) + " " + gi.displayName(), slotW - 26), sx + 22, topY + 8, C_TEXT, false);
                g.drawString(this.font, ClientCS2Cache.getGunKills(gi.gunId()) + " килл.", sx + 22, topY + 20, C_GREEN, false);
                String gid = gi.gunId();
                this.hits.add(new HitRect(sx, topY + 5, slotW, topH - 10, () -> {
                    selectGun(gid, null);
                    switchTab(0);
                }));
            } else {
                g.drawString(this.font, "—", sx + slotW / 2 - 2, topY + 15, C_DIM, false);
            }
        }

        // Scrollable 2-column grid of 7 personal stat milestone categories
        int gridY = topY + topH + 6;
        int gridH = this.bodyH - (gridY - y);
        int cols = 2;
        int gap = 6;
        int cardW = (w - gap) / cols;
        int cardH = 56;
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
            drawBorder(g, px, py, cardW, cardH, nextTier == null ? C_GREEN : C_BORDER);

            g.drawString(this.font, cat.titleRu(), px + 8, py + 6, C_TEXT, true);
            String curStr = StatMilestones.formatValue(cat.formatType(), curVal);
            g.drawString(this.font, curStr, px + cardW - this.font.width(curStr) - 8, py + 6, C_CYAN, false);

            double ratio = 1.0;
            String nextTxt = "§aВсе вехи выполнены!";
            if (nextTier != null) {
                long span = Math.max(1L, nextTier.target() - prevTarget);
                ratio = (curVal - prevTarget) / (double) span;
                nextTxt = "След: " + nextTier.shortLabel() + "  §d+" + nextTier.rewardCases() + " " + PlayerCS2Data.pluralCases(nextTier.rewardCases());
            }
            drawProgressBar(g, px + 8, py + 20, cardW - 16, 6, ratio, nextTier == null ? C_GREEN : C_GOLD);
            g.drawString(this.font, trimToWidth(nextTxt, cardW - 16), px + 8, py + 29, C_MUTED, false);

            // Compact tier pills
            int tx = px + 8;
            int ty = py + 41;
            for (StatMilestones.Tier t : cat.tiers()) {
                boolean done = ClientCS2Cache.claimedMilestones.contains(t.key()) || curVal >= t.target();
                String pl = t.shortLabel() + (done ? "✓" : "");
                int pw = this.font.width(pl) + 6;
                if (tx + pw > px + cardW - 6) break;
                g.fill(tx, ty, tx + pw, ty + 11, done ? 0xFF1A3A24 : C_BG_CARD);
                drawBorder(g, tx, ty, pw, 11, done ? C_GREEN : C_BORDER);
                g.drawString(this.font, pl, tx + 3, ty + 2, done ? C_GREEN : C_DIM, false);
                tx += pw + 3;
            }
        }
        g.disableScissor();
    }

    private void renderKpiCard(GuiGraphics g, int x, int y, int w, int h, String label, String value, String sub, int accent) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        g.fill(x, y, x + w, y + 2, accent);
        drawBorder(g, x, y, w, h, C_BORDER);
        g.drawString(this.font, trimToWidth(label, w - 12), x + 6, y + 6, C_MUTED, false);
        g.drawString(this.font, trimToWidth(value, w - 12), x + 6, y + 18, C_TEXT, true);
        g.drawString(this.font, trimToWidth(sub, w - 12), x + 6, y + 31, C_DIM, false);
    }

    private static String shortFinish(String fullName) {
        int idx = fullName.indexOf('|');
        return idx >= 0 ? fullName.substring(idx + 1).trim() : fullName;
    }

    private static String shortGun(String fullName) {
        int idx = fullName.indexOf('|');
        return idx >= 0 ? fullName.substring(0, idx).trim() : fullName;
    }

    // =========================================================================
    // INPUT HANDLING
    // =========================================================================
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        if (button != 0) return false;

        if (this.activeTab == 0 && this.podium.isInBounds(mx, my)) {
            this.podium.onMouseClicked();
            return true;
        }

        for (int i = this.clippedHits.size() - 1; i >= 0; i--) {
            HitRect h = this.clippedHits.get(i);
            if (h.contains(mx, my)) {
                h.action().run();
                return true;
            }
        }
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            HitRect h = this.hits.get(i);
            if (h.contains(mx, my)) {
                h.action().run();
                return true;
            }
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
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (this.activeTab == 0) {
            if (this.podium.isInBounds(mx, my)) {
                this.podium.onMouseScrolled(scrollY);
                return true;
            }
            int leftW = Math.max(142, Math.min(182, (int) (this.bodyW * 0.30)));
            int stripY = this.bodyY + this.bodyH - 82;
            if (mx >= this.bodyX && mx < this.bodyX + leftW && my >= this.bodyY + 43) {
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
        } else if (this.activeTab == 3) {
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
