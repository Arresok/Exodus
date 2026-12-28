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
    // Brighter Deep Black + Emerald Green Minimalist Palette
    private static final int C_BG_WINDOW = 0xFF070A0D;
    private static final int C_BG_PANEL = 0xFF0D1117;
    private static final int C_BG_CARD = 0xFF141B24;
    private static final int C_BG_CARD_HOV = 0xFF1D2734;
    private static final int C_BG_SELECTED = 0xFF132D1F;
    private static final int C_BORDER = 0xFF23303E;
    private static final int C_BORDER_STRONG = 0xFF33475B;
    private static final int C_TEXT = 0xFFF5F8FA;
    private static final int C_MUTED = 0xFF9EAAB8;
    private static final int C_DIM = 0xFF707E8E;

    private static final int C_ACCENT = 0xFF22C55E;
    private static final int C_ACCENT_BRIGHT = 0xFF4ADE80;
    private static final int C_ACCENT_DARK = 0xFF122C1D;
    private static final int C_ACCENT_HOV = 0xFF1A3D28;

    private static final int C_RED = 0xFFEB4B4B;
    private static final int C_PINK = 0xFFD32CE6;

    private static final int ROULETTE_TOTAL_CARDS = 48;
    private static final int ROULETTE_WINNER_INDEX = 36;
    private static final long ROULETTE_DURATION_MS = 3800L;

    private int activeTab;
    private SkinCatalog.Snapshot catalog;
    private final Map<String, ItemStack> iconCache = new HashMap<>();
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

    // Tab 3: Stats
    private double statsScroll = 0;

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
            this.caseBannerColor = C_ACCENT_BRIGHT;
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
            setToast("Выбито скинов: " + this.multiWonSkins.size());
        } else if (message != null && !message.isBlank()) {
            this.caseBannerMsg = message;
            this.caseBannerColor = C_ACCENT_BRIGHT;
            setToast(message);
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
        this.statusToast = msg;
        this.statusToastUntil = System.currentTimeMillis() + 3200L;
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

    private void drawProgressBar(GuiGraphics g, int x, int y, int w, int h, double ratio, int fillColor) {
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        g.fill(x, y, x + w, y + h, 0xFF040608);
        int fw = (int) Math.round(ratio * w);
        if (fw > 0) {
            g.fill(x, y, x + fw, y + h, fillColor);
        }
        drawBorder(g, x, y, w, h, C_BORDER);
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

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Intentionally empty: super.render() calls renderBackground(), which would
        // paint a dark veil on top of our window. We draw our backdrop once at the
        // very start of render().
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.hits.clear();
        this.clippedHits.clear();
        g.fillGradient(0, 0, this.width, this.height, 0x9E040609, 0xB806080C);

        g.fill(this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, C_BG_WINDOW);
        drawBorder(g, this.winX, this.winY, this.winW, this.winH, C_BORDER_STRONG);
        g.fill(this.winX + 1, this.winY + 1, this.winX + this.winW - 1, this.winY + 2, C_ACCENT);

        renderHeader(g, mx, my);

        switch (this.activeTab) {
            case 0 -> renderWeaponsTab(g, mx, my, pt);
            case 1 -> renderSkinsTab(g, mx, my);
            case 2 -> renderCasesTab(g, mx, my);
            case 3 -> renderStatsTab(g, mx, my);
        }

        super.render(g, mx, my, pt);

        if (!this.statusToast.isEmpty() && System.currentTimeMillis() < this.statusToastUntil) {
            int tw = this.font.width(this.statusToast) + 16;
            int tx = this.winX + (this.winW - tw) / 2;
            int ty = this.winY + this.winH - 24;
            g.fill(tx, ty, tx + tw, ty + 18, 0xF20B1410);
            drawBorder(g, tx, ty, tw, 18, C_ACCENT);
            g.drawString(this.font, this.statusToast, tx + 8, ty + 5, C_TEXT, false);
        }
    }

    private void renderHeader(GuiGraphics g, int mx, int my) {
        g.fill(this.winX + 1, this.winY + 2, this.winX + this.winW - 1, this.winY + this.headerH, C_BG_PANEL);
        g.fill(this.winX + 1, this.winY + this.headerH, this.winX + this.winW - 1, this.winY + this.headerH + 1, C_BORDER);

        int bx = this.winX + 10;
        g.fill(bx, this.winY + 11, bx + 4, this.winY + 17, C_ACCENT);
        g.drawString(this.font, "EXODUS", bx + 8, this.winY + 10, C_TEXT, false);

        int ownedCs2 = countOwnedCs2();
        int totalCs2 = this.catalog.allCs2Skins().size();
        String[] labels = {
                "Оружие",
                "Скины " + ownedCs2 + "/" + totalCs2,
                "Кейсы" + (ClientCS2Cache.cases > 0 ? " " + ClientCS2Cache.cases : ""),
                "Статистика"
        };

        int tx = bx + this.font.width("EXODUS") + 22;
        for (int i = 0; i < labels.length; i++) {
            int tabIdx = i;
            int tw = this.font.width(labels[i]) + 14;
            boolean active = this.activeTab == i;
            boolean hov = mx >= tx && mx < tx + tw && my >= this.winY + 4 && my < this.winY + this.headerH;
            if (active) {
                g.fill(tx, this.winY + 4, tx + tw, this.winY + this.headerH, C_BG_SELECTED);
                g.fill(tx, this.winY + this.headerH - 2, tx + tw, this.winY + this.headerH, C_ACCENT);
            } else if (hov) {
                g.fill(tx, this.winY + 4, tx + tw, this.winY + this.headerH, C_BG_CARD_HOV);
            }
            int tc = active ? C_TEXT : (i == 2 && ClientCS2Cache.cases > 0 ? C_ACCENT_BRIGHT : C_MUTED);
            g.drawString(this.font, labels[i], tx + 7, this.winY + 10, tc, false);
            this.hits.add(new HitRect(tx, this.winY + 4, tw, this.headerH - 4, () -> switchTab(tabIdx)));
            tx += tw + 3;
        }

        int closeX = this.winX + this.winW - 24;
        drawButton(g, closeX, this.winY + 6, 18, 17, "✕", mx, my,
                C_BG_CARD, 0xFF3A1A1E, C_BORDER, C_MUTED, this::onClose);

        String bal = "Кейсы: " + ClientCS2Cache.cases;
        int bw = this.font.width(bal) + 12;
        int balX = closeX - bw - 6;
        if (balX > tx + 4) {
            drawButton(g, balX, this.winY + 6, bw, 17, bal, mx, my,
                    ClientCS2Cache.cases > 0 ? C_ACCENT_DARK : C_BG_CARD,
                    C_ACCENT_HOV,
                    ClientCS2Cache.cases > 0 ? C_ACCENT : C_BORDER,
                    ClientCS2Cache.cases > 0 ? C_ACCENT_BRIGHT : C_MUTED,
                    () -> switchTab(2));
        }
    }

    // =========================================================================
    // TAB 0: WEAPONS & SKINS
    // =========================================================================
    private void renderWeaponsTab(GuiGraphics g, int mx, int my, float pt) {
        int leftW = Math.max(142, Math.min(182, (int) (this.bodyW * 0.30)));
        int leftX = this.bodyX;
        int leftY = this.bodyY;

        g.fill(leftX, leftY, leftX + leftW, leftY + this.bodyH, C_BG_PANEL);
        drawBorder(g, leftX, leftY, leftW, this.bodyH, C_BORDER);

        this.searchBox.setX(leftX + 5);
        this.searchBox.setY(leftY + 5);
        this.searchBox.setWidth(leftW - 10);
        this.searchBox.setHeight(16);

        int chipY = leftY + 25;
        String[] fNames = {"Все", "Киллы", "Фарм"};
        int chipW = (leftW - 14) / 3;
        for (int i = 0; i < 3; i++) {
            int fi = i;
            int cx = leftX + 5 + i * (chipW + 2);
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

        int rightX = leftX + leftW + 6;
        int rightW = this.bodyW - leftW - 6;
        int stripH = 80;
        int topH = this.bodyH - stripH - 6;

        SkinCatalog.GunInfo selGun = this.selectedGunId != null ? this.catalog.gunById().get(this.selectedGunId) : null;
        SkinCatalog.SkinInfo selSkin = this.selectedSkinId != null ? this.catalog.skinById().get(this.selectedSkinId) : null;

        // 3D Podium
        int podiumW = (int) (rightW * 0.56);
        g.fill(rightX, leftY, rightX + podiumW, leftY + topH, 0xFF070A0D);
        drawBorder(g, rightX, leftY, podiumW, topH, C_BORDER);
        this.podium.setBounds(rightX + 2, leftY + 2, podiumW - 4, topH - 4);
        this.podium.render(g, pt, 0);

        g.drawString(this.font, "3D • мышь / колесо", rightX + 6, leftY + topH - 12, C_DIM, false);
        drawButton(g, rightX + podiumW - 44, leftY + 5, 39, 14, "Сброс", mx, my,
                C_BG_PANEL, C_BG_CARD_HOV, C_BORDER, C_MUTED, () -> {
                    this.podium.resetView();
                    playClick();
                });

        // Info Card
        int infoX = rightX + podiumW + 6;
        int infoW = rightW - podiumW - 6;
        g.fill(infoX, leftY, infoX + infoW, leftY + topH, C_BG_PANEL);
        drawBorder(g, infoX, leftY, infoW, topH, C_BORDER);

        if (selGun != null) {
            int iy = leftY + 8;
            int ix = infoX + 8;
            int iw = infoW - 16;
            int gunKills = ClientCS2Cache.getGunKills(selGun.gunId());

            g.drawString(this.font, trimToWidth(selGun.displayName(), iw), ix, iy, C_TEXT, false);
            iy += 12;
            g.drawString(this.font, "Киллов: §a" + gunKills, ix, iy, C_MUTED, false);
            iy += 13;

            for (SkinCatalog.KillSkinTier tier : selGun.killTiers()) {
                if (iy + 18 > leftY + topH - 72) break;
                boolean own = isSkinOwned(tier.id());
                String label = (own ? "§a✔ " : "§7▸ ") + shortFinish(tier.name()) + " §8" + Math.min(gunKills, tier.requiredKills()) + "/" + tier.requiredKills();
                g.drawString(this.font, trimToWidth(label, iw), ix, iy, C_TEXT, false);
                iy += 10;
                drawProgressBar(g, ix, iy, iw, 3, gunKills / (double) tier.requiredKills(), C_ACCENT);
                iy += 8;
            }

            g.fill(ix, iy + 2, ix + iw, iy + 3, C_BORDER);
            iy += 8;

            if (selSkin != null) {
                int rCol = SkinCatalog.rarityColor(selSkin.rarityId());
                g.fill(ix, iy, ix + 2, iy + 20, rCol);
                g.drawString(this.font, trimToWidth(shortFinish(selSkin.name()), iw - 6), ix + 6, iy, C_TEXT, false);
                g.drawString(this.font, trimToWidth(SkinCatalog.rarityLabelRu(selSkin.rarityId()), iw - 6), ix + 6, iy + 11, rCol, false);
                iy += 26;

                boolean owned = isSkinOwned(selSkin.id());
                String src = selSkin.isCs2()
                        ? (selSkin.requiredKills() > 0 ? "За " + selSkin.requiredKills() + " киллов" : "Кейс Exodus CS2")
                        : (selSkin.collection().isBlank() ? "Пак скинов" : selSkin.collection());
                g.drawString(this.font, trimToWidth(src, iw), ix, iy, C_MUTED, false);
                iy += 11;
                g.drawString(this.font, owned ? "§a✔ Открыт" : "§8✖ Закрыт", ix, iy, C_MUTED, false);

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
                            C_ACCENT_DARK, C_ACCENT_HOV, C_ACCENT, C_ACCENT_BRIGHT, () -> {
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
                    g.drawString(this.font, trimToWidth("§8Возьмите пушку в руку", iw), ix, btnY + 5, C_MUTED, false);
                } else {
                    drawButton(g, ix, btnY, iw, 18, selSkin.requiredKills() > 0 ? "За " + selSkin.requiredKills() + " киллов" : "В кейсы →",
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
                g.fill(cx, sy + sh - 2, cx + cardW, sy + sh, SkinCatalog.rarityColor(s.rarityId()));
                drawBorder(g, cx, sy, cardW, sh, sel ? C_ACCENT : C_BORDER);

                drawScaledItem(g, getSkinIcon(s.gunId(), s.id()), cx + (cardW - 28) / 2.0f, sy + 9.0f, 1.75f);
                g.drawString(this.font, owned ? "§a✔" : "§8✖", cx + cardW - 11, sy + 3, owned ? C_ACCENT_BRIGHT : C_DIM, false);
                g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 8), cx + 4, sy + sh - 14, owned ? C_TEXT : C_MUTED, false);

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
        this.searchBox.setY(y + 7);
        this.searchBox.setWidth(148);
        this.searchBox.setHeight(16);

        int cx = x + 164;
        String[] rNames = {"Все", "Тайное", "Epic", "Rare"};
        for (int i = 0; i < rNames.length; i++) {
            int ri = i;
            int cw = this.font.width(rNames[i]) + 12;
            boolean act = this.skinRarityFilter == i;
            drawButton(g, cx, y + 7, cw, 16, rNames[i], mx, my,
                    act ? C_BG_SELECTED : C_BG_CARD, C_BG_CARD_HOV,
                    act ? C_ACCENT : C_BORDER, act ? C_ACCENT_BRIGHT : C_MUTED, () -> {
                        this.skinRarityFilter = ri;
                        this.invGridScroll = 0;
                        playClick();
                    });
            cx += cw + 4;
        }

        String lockLabel = (this.showLockedSkins ? "§a✔ " : "§8○ ") + "Закрытые";
        int lw = this.font.width(lockLabel) + 12;
        drawButton(g, x + this.bodyW - lw - 8, y + 7, lw, 16, lockLabel, mx, my,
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
            g.fill(px, py + cardH - 2, px + cardW, py + cardH, rCol);
            drawBorder(g, px, py, cardW, cardH, hov ? C_ACCENT : C_BORDER);

            drawScaledItem(g, getSkinIcon(s.gunId(), s.id()), px + 5.0f, py + 4.0f, 1.5f);
            g.drawString(this.font, own ? "§a✔" : "§8✖", px + cardW - 12, py + 5, own ? C_ACCENT_BRIGHT : C_DIM, false);
            g.drawString(this.font, trimToWidth(shortGun(s.name()), cardW - 44), px + 32, py + 9, C_MUTED, false);
            g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 10), px + 6, py + 31, own ? C_TEXT : C_MUTED, false);
            g.drawString(this.font, s.requiredKills() > 0 ? s.requiredKills() + " киллов" : "Кейс CS2", px + 6, py + 42, C_DIM, false);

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
    // TAB 2: CASES (Roulette + Virtual Coin Wallet)
    // =========================================================================
    private void renderCasesTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        int stageH = 148;
        g.fill(x, y, x + w, y + stageH, C_BG_PANEL);
        drawBorder(g, x, y, w, stageH, C_BORDER);

        g.drawString(this.font, "Кейс Exodus CS2 • Тайное", x + 10, y + 7, C_TEXT, false);
        String balStr = "Баланс: §a" + ClientCS2Cache.cases + " " + PlayerCS2Data.pluralCases(ClientCS2Cache.cases);
        g.drawString(this.font, balStr, x + w - this.font.width(balStr) - 10, y + 7, C_MUTED, false);

        int reelX = x + 10;
        int reelY = y + 21;
        int reelW = w - 20;
        int reelH = 88;
        g.fill(reelX, reelY, reelX + reelW, reelY + reelH, 0xFF040608);
        drawBorder(g, reelX, reelY, reelW, reelH, C_BORDER_STRONG);

        if (!this.spinning && !this.multiWonSkins.isEmpty()) {
            // 5-case multi-open showcase inside viewport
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
                g.drawString(this.font, trimToWidth(shortGun(s.name()), cardW - 10), cx + 5, reelY + 54, C_MUTED, false);
                g.drawString(this.font, trimToWidth(shortFinish(s.name()), cardW - 10), cx + 5, reelY + 66, C_TEXT, false);
            }
            g.disableScissor();

            // Center emerald marker
            g.fill(centerPx, reelY, centerPx + 2, reelY + reelH, C_ACCENT);
            g.fill(centerPx - 3, reelY, centerPx + 5, reelY + 3, C_ACCENT);
            g.fill(centerPx - 3, reelY + reelH - 3, centerPx + 5, reelY + reelH, C_ACCENT);
        }

        int actY = y + 116;
        if (this.spinning || this.awaitingServerRoll) {
            String spinTxt = this.awaitingServerRoll ? "Запрос..." : "Крутится рулетка...";
            g.drawString(this.font, spinTxt, x + (w - this.font.width(spinTxt)) / 2, actY + 8, C_ACCENT_BRIGHT, false);
        } else {
            int multiCnt = Math.min(5, ClientCS2Cache.cases);
            boolean can1 = ClientCS2Cache.cases >= 1;
            boolean canMulti = ClientCS2Cache.cases >= 2;
            String multiLabel = multiCnt >= 2 ? "ОТКРЫТЬ ×" + multiCnt : "ОТКРЫТЬ ×5";

            if (!this.caseBannerMsg.isEmpty() && this.wonSkin != null && this.multiWonSkins.isEmpty()) {
                g.drawString(this.font, trimToWidth("§a★ " + this.caseBannerMsg, w - 316), x + 10, actY + 8, this.caseBannerColor, false);
                int rightBtnX = x + w - 10 - 90;
                String wg = this.wonSkin.gunId();
                String ws = this.wonSkin.id();
                drawButton(g, rightBtnX, actY + 2, 90, 22, "Осмотреть 3D", mx, my,
                        C_BG_CARD, C_BG_CARD_HOV, C_ACCENT, C_TEXT, () -> {
                            selectGun(wg, ws);
                            switchTab(0);
                        });
                drawButton(g, rightBtnX - 96, actY + 2, 90, 22, multiLabel, mx, my,
                        canMulti ? C_ACCENT_DARK : C_BG_CARD,
                        canMulti ? C_ACCENT_HOV : C_BG_CARD,
                        canMulti ? C_ACCENT : C_BORDER,
                        canMulti ? C_ACCENT_BRIGHT : C_DIM,
                        canMulti ? () -> requestOpenMultiCase(multiCnt) : null);
                drawButton(g, rightBtnX - 188, actY + 2, 86, 22, can1 ? "Открыть ×1" : "Нет кейсов", mx, my,
                        can1 ? C_BG_CARD : C_BG_CARD,
                        can1 ? C_BG_CARD_HOV : C_BG_CARD,
                        can1 ? C_ACCENT : C_BORDER,
                        can1 ? C_TEXT : C_DIM,
                        can1 ? this::requestOpenCase : null);
            } else {
                if (!this.caseBannerMsg.isEmpty()) {
                    g.drawString(this.font, trimToWidth("§a★ " + this.caseBannerMsg, w - 230), x + 10, actY + 8, this.caseBannerColor, false);
                    int rightX = x + w - 10;
                    drawButton(g, rightX - 96, actY + 2, 96, 22, multiLabel, mx, my,
                            canMulti ? C_ACCENT_DARK : C_BG_CARD,
                            canMulti ? C_ACCENT_HOV : C_BG_CARD,
                            canMulti ? C_ACCENT : C_BORDER,
                            canMulti ? C_ACCENT_BRIGHT : C_DIM,
                            canMulti ? () -> requestOpenMultiCase(multiCnt) : null);
                    drawButton(g, rightX - 196, actY + 2, 94, 22, can1 ? "ОТКРЫТЬ ×1" : "НЕТ КЕЙСОВ", mx, my,
                            can1 ? C_BG_CARD : C_BG_CARD,
                            can1 ? C_BG_CARD_HOV : C_BG_CARD,
                            can1 ? C_ACCENT : C_BORDER,
                            can1 ? C_TEXT : C_DIM,
                            can1 ? this::requestOpenCase : null);
                } else {
                    int b1W = 122;
                    int b5W = 122;
                    int totalBW = b1W + 8 + b5W;
                    int bx = x + (w - totalBW) / 2;
                    drawButton(g, bx, actY + 2, b1W, 22, can1 ? "ОТКРЫТЬ ×1" : "НЕТ КЕЙСОВ", mx, my,
                            can1 ? C_BG_CARD : C_BG_CARD,
                            can1 ? C_BG_CARD_HOV : C_BG_CARD,
                            can1 ? C_ACCENT : C_BORDER,
                            can1 ? C_TEXT : C_DIM,
                            can1 ? this::requestOpenCase : null);
                    drawButton(g, bx + b1W + 8, actY + 2, b5W, 22, multiLabel, mx, my,
                            canMulti ? C_ACCENT_DARK : C_BG_CARD,
                            canMulti ? C_ACCENT_HOV : C_BG_CARD,
                            canMulti ? C_ACCENT : C_BORDER,
                            canMulti ? C_ACCENT_BRIGHT : C_DIM,
                            canMulti ? () -> requestOpenMultiCase(multiCnt) : null);
                }
            }
        }

        // Bottom 2-column area: Virtual Coin Wallet + Recent Drops
        int botY = y + stageH + 8;
        int botH = this.bodyH - stageH - 8;
        int leftW = (int) (w * 0.58);

        g.fill(x, botY, x + leftW, botY + botH, C_BG_PANEL);
        drawBorder(g, x, botY, leftW, botH, C_BORDER);
        g.drawString(this.font, "Кошелёк монет", x + 10, botY + 8, C_TEXT, false);

        int invTotal = ClientCS2Cache.totalInventoryCoins();
        String depLabel = invTotal > 0 ? "+ Внести (" + invTotal + ")" : "Инв: 0";
        int depW = this.font.width(depLabel) + 14;
        drawButton(g, x + leftW - depW - 8, botY + 5, depW, 15, depLabel, mx, my,
                invTotal > 0 ? C_ACCENT_DARK : C_BG_CARD,
                invTotal > 0 ? C_ACCENT_HOV : C_BG_CARD,
                invTotal > 0 ? C_ACCENT : C_BORDER,
                invTotal > 0 ? C_ACCENT_BRIGHT : C_DIM,
                invTotal > 0 ? () -> {
                    PacketDistributor.sendToServer(new ModNetworking.C2SDepositCoinsPayload());
                    playClick();
                } : null);

        // Live virtual coin summary line
        String vLine = "§7Об: §f" + ClientCS2Cache.vCoinCommon
                + "   §aРед: §f" + ClientCS2Cache.vCoinRare
                + "   §dЛег: §f" + ClientCS2Cache.vCoinLegendary
                + "   §cМиф: §f" + ClientCS2Cache.vCoinMythic;
        g.drawString(this.font, vLine, x + 10, botY + 23, C_MUTED, false);

        // 4 compact exchange rows (spend virtual coins!)
        int[] vHave = {ClientCS2Cache.vCoinCommon, ClientCS2Cache.vCoinRare, ClientCS2Cache.vCoinLegendary, ClientCS2Cache.vCoinMythic};
        int[] costs = {4, 2, 1, 1};
        int[] rewards = {1, 3, 5, 10};
        String[] cNames = {"Обычн.", "Редк.", "Легенд.", "Мифич."};
        int[] cCols = {0xFFAAAAAA, C_ACCENT_BRIGHT, C_PINK, C_RED};
        int gridY = botY + 36;
        int cellGap = 5;
        int cellW = (leftW - 16 - cellGap) / 2;
        int cellH = 38;
        for (int i = 0; i < 4; i++) {
            int tier = i;
            int col = i % 2;
            int row = i / 2;
            int cx = x + 8 + col * (cellW + cellGap);
            int cy = gridY + row * (cellH + cellGap);
            if (cy + cellH > botY + botH - 4) break;
            boolean can = vHave[i] >= costs[i];
            g.fill(cx, cy, cx + cellW, cy + cellH, C_BG_CARD);
            drawBorder(g, cx, cy, cellW, cellH, C_BORDER);
            g.drawString(this.font, costs[i] + "× " + cNames[i], cx + 6, cy + 5, cCols[i], false);
            g.drawString(this.font, "§a+" + rewards[i] + " " + PlayerCS2Data.pluralCases(rewards[i]), cx + 6, cy + 17, C_MUTED, false);
            drawButton(g, cx + cellW - 50, cy + 11, 44, 16, "Обмен", mx, my,
                    can ? C_ACCENT_DARK : C_BG_PANEL, can ? C_ACCENT_HOV : C_BG_PANEL,
                    can ? C_ACCENT : C_BORDER, can ? C_ACCENT_BRIGHT : C_DIM, can ? () -> {
                        PacketDistributor.sendToServer(new ModNetworking.C2SExchangeCoinsPayload(tier));
                        playClick();
                    } : null);
        }

        // Recent Drops Panel
        int rx = x + leftW + 8;
        int rw = w - leftW - 8;
        g.fill(rx, botY, rx + rw, botY + botH, C_BG_PANEL);
        drawBorder(g, rx, botY, rw, botH, C_BORDER);
        g.drawString(this.font, "Последние дропы", rx + 10, botY + 8, C_TEXT, false);

        int maxShown = Math.max(1, (botH - 28) / 18);
        if (ClientCS2Cache.recentDrops.isEmpty()) {
            g.drawString(this.font, "Пока пусто", rx + 10, botY + 28, C_DIM, false);
        } else {
            for (int i = 0; i < Math.min(maxShown, ClientCS2Cache.recentDrops.size()); i++) {
                String sid = ClientCS2Cache.recentDrops.get(i);
                SkinCatalog.SkinInfo si = this.catalog.skinById().get(sid);
                if (si == null) continue;
                int ry = botY + 25 + i * 18;
                int rCol = SkinCatalog.rarityColor(si.rarityId());
                boolean hov = mx >= rx + 8 && mx < rx + rw - 8 && my >= ry && my < ry + 16;
                g.fill(rx + 8, ry, rx + rw - 8, ry + 16, hov ? C_BG_CARD_HOV : C_BG_CARD);
                g.fill(rx + 8, ry, rx + 10, ry + 16, rCol);
                g.drawString(this.font, trimToWidth(si.name(), rw - 30), rx + 15, ry + 4, C_TEXT, false);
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
    // TAB 3: STATISTICS
    // =========================================================================
    private void renderStatsTab(GuiGraphics g, int mx, int my) {
        int x = this.bodyX;
        int y = this.bodyY;
        int w = this.bodyW;

        int kpiH = 42;
        int kGap = 6;
        int kW = (w - 3 * kGap) / 4;
        int ownedCs2 = countOwnedCs2();
        int totalCs2 = Math.max(1, this.catalog.allCs2Skins().size());
        int hsPct = ClientCS2Cache.totalGunKills > 0
                ? (int) Math.round(100.0 * ClientCS2Cache.totalHeadshots / ClientCS2Cache.totalGunKills) : 0;

        renderKpiCard(g, x, y, kW, kpiH, "Киллы с оружия",
                String.valueOf(ClientCS2Cache.totalGunKills), "Хэдшоты: " + ClientCS2Cache.totalHeadshots + " (" + hsPct + "%)", C_ACCENT);
        renderKpiCard(g, x + (kW + kGap), y, kW, kpiH, "Коллекция CS2",
                ownedCs2 + " / " + totalCs2,
                "Тайное: " + countOwnedCs2ByRarity("legendary") + " | Epic: " + countOwnedCs2ByRarity("epic"), C_ACCENT);
        renderKpiCard(g, x + 2 * (kW + kGap), y, kW, kpiH, "Кейсы открыто",
                String.valueOf(ClientCS2Cache.casesOpened), "На балансе: " + ClientCS2Cache.cases, C_ACCENT);
        renderKpiCard(g, x + 3 * (kW + kGap), y, kW, kpiH, "Источники кейсов",
                "Статы: " + ClientCS2Cache.casesFromStats,
                "Боссы: " + ClientCS2Cache.casesFromBosses + " | Мобы: " + ClientCS2Cache.casesFromMobs, C_ACCENT);

        int topY = y + kpiH + 6;
        int topH = 36;
        g.fill(x, topY, x + w, topY + topH, C_BG_PANEL);
        drawBorder(g, x, topY, w, topH, C_BORDER);
        g.drawString(this.font, "Топ-5:", x + 8, topY + 14, C_ACCENT_BRIGHT, false);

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
                g.renderItem(getGunIcon(gi.gunId()), sx + 4, topY + 10);
                g.drawString(this.font, trimToWidth("#" + (i + 1) + " " + gi.displayName(), slotW - 26), sx + 22, topY + 7, C_TEXT, false);
                g.drawString(this.font, ClientCS2Cache.getGunKills(gi.gunId()) + " килл.", sx + 22, topY + 19, C_ACCENT_BRIGHT, false);
                String gid = gi.gunId();
                this.hits.add(new HitRect(sx, topY + 5, slotW, topH - 10, () -> {
                    selectGun(gid, null);
                    switchTab(0);
                }));
            } else {
                g.drawString(this.font, "—", sx + slotW / 2 - 2, topY + 14, C_DIM, false);
            }
        }

        int gridY = topY + topH + 6;
        int gridH = this.bodyH - (gridY - y);
        int cols = 2;
        int gap = 6;
        int cardW = (w - gap) / cols;
        int cardH = 54;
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

            g.drawString(this.font, cat.titleRu(), px + 8, py + 6, C_TEXT, false);
            String curStr = StatMilestones.formatValue(cat.formatType(), curVal);
            g.drawString(this.font, curStr, px + cardW - this.font.width(curStr) - 8, py + 6, C_ACCENT_BRIGHT, false);

            double ratio = 1.0;
            String nextTxt = "§aВсе вехи выполнены";
            if (nextTier != null) {
                long span = Math.max(1L, nextTier.target() - prevTarget);
                ratio = (curVal - prevTarget) / (double) span;
                nextTxt = "След: " + nextTier.shortLabel() + "  §a+" + nextTier.rewardCases() + " " + PlayerCS2Data.pluralCases(nextTier.rewardCases());
            }
            drawProgressBar(g, px + 8, py + 19, cardW - 16, 4, ratio, C_ACCENT);
            g.drawString(this.font, trimToWidth(nextTxt, cardW - 16), px + 8, py + 27, C_MUTED, false);

            int tx = px + 8;
            int ty = py + 39;
            for (StatMilestones.Tier t : cat.tiers()) {
                boolean done = ClientCS2Cache.claimedMilestones.contains(t.key()) || curVal >= t.target();
                String pl = t.shortLabel() + (done ? "✓" : "");
                int pw = this.font.width(pl) + 6;
                if (tx + pw > px + cardW - 6) break;
                g.fill(tx, ty, tx + pw, ty + 11, done ? C_ACCENT_DARK : C_BG_CARD);
                drawBorder(g, tx, ty, pw, 11, done ? C_ACCENT : C_BORDER);
                g.drawString(this.font, pl, tx + 3, ty + 2, done ? C_ACCENT_BRIGHT : C_DIM, false);
                tx += pw + 3;
            }
        }
        g.disableScissor();
    }

    private void renderKpiCard(GuiGraphics g, int x, int y, int w, int h, String label, String value, String sub, int accent) {
        g.fill(x, y, x + w, y + h, C_BG_PANEL);
        g.fill(x, y, x + w, y + 1, accent);
        drawBorder(g, x, y, w, h, C_BORDER);
        g.drawString(this.font, trimToWidth(label, w - 12), x + 6, y + 6, C_MUTED, false);
        g.drawString(this.font, trimToWidth(value, w - 12), x + 6, y + 18, C_TEXT, false);
        g.drawString(this.font, trimToWidth(sub, w - 12), x + 6, y + 30, C_DIM, false);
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
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (this.activeTab == 0) {
            if (this.podium.isInBounds(mx, my)) {
                this.podium.onMouseScrolled(scrollY);
                return true;
            }
            int leftW = Math.max(142, Math.min(182, (int) (this.bodyW * 0.30)));
            int stripY = this.bodyY + this.bodyH - 80;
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
