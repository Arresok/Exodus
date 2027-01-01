package com.exodus.cs2ui.client;

import com.exodus.cs2ui.KillFxHandler;
import com.exodus.cs2ui.LoadoutManager;
import com.exodus.cs2ui.LoadoutState;
import com.exodus.cs2ui.ModMenus;
import com.exodus.cs2ui.ModNetworking;
import com.exodus.cs2ui.SkinCatalog;
import com.exodus.cs2ui.WeaponClasses;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.minechestplate.mcpskins.client.gui.SkinArmoryScreen;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ExodusCS2Client {
    private static final Logger LOGGER = LoggerFactory.getLogger("exodus_cs2_ui");
    public static boolean bypassIntercept = false;

    public static final KeyMapping KEY_DRAW_PRIMARY = new KeyMapping(
            "key.exodus_cs2.draw_primary", InputConstants.Type.KEYSYM, InputConstants.KEY_Z, "key.categories.exodus_cs2");
    public static final KeyMapping KEY_DRAW_PISTOL = new KeyMapping(
            "key.exodus_cs2.draw_pistol", InputConstants.Type.KEYSYM, InputConstants.KEY_X, "key.categories.exodus_cs2");
    public static final KeyMapping KEY_DRAW_KNIFE = new KeyMapping(
            "key.exodus_cs2.draw_knife", InputConstants.Type.KEYSYM, InputConstants.KEY_C, "key.categories.exodus_cs2");
    public static final KeyMapping KEY_HOLSTER = new KeyMapping(
            "key.exodus_cs2.holster", InputConstants.Type.KEYSYM, InputConstants.KEY_H, "key.categories.exodus_cs2");
    public static final KeyMapping KEY_OPEN_LOADOUT = new KeyMapping(
            "key.exodus_cs2.open_loadout", InputConstants.Type.KEYSYM, InputConstants.KEY_B, "key.categories.exodus_cs2");

    private ExodusCS2Client() {}

    public static void init(IEventBus modBus) {
        LoadoutManager.clientAutoHolsterCallback = () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                PacketDistributor.sendToServer(new ModNetworking.C2SLoadoutActionPayload(3));
            }
        };
        modBus.addListener(ExodusCS2Client::onRegisterKeys);
        modBus.addListener(ExodusCS2Client::onRegisterScreens);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ExodusCS2Client::onScreenInitPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ExodusCS2Client::onScreenRenderPre);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onClientTick);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onKeyInput);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onRenderHud);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientCS2Cache.voidPortalUnlocked = false);
        try {
            VoidSidebarIntegration.init();
            LOGGER.info("[ExodusCS2] VoidSidebarIntegration registered.");
        } catch (Throwable t) {
            LOGGER.error("[ExodusCS2] Failed to init VoidSidebarIntegration", t);
        }
        MultitoolClientHandler.init(modBus);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_DRAW_PRIMARY);
        event.register(KEY_DRAW_PISTOL);
        event.register(KEY_DRAW_KNIFE);
        event.register(KEY_HOLSTER);
        event.register(KEY_OPEN_LOADOUT);
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.LOADOUT_MENU.get(), LoadoutScreen::new);
    }

    public static String shortKey(KeyMapping km) {
        if (km == null) return "?";
        if (km.isUnbound()) return "—";
        InputConstants.Key key = km.getKey();
        if (key != null && key.getType() == InputConstants.Type.MOUSE) {
            return "M" + (key.getValue() + 1);
        }
        String s = km.getTranslatedKeyMessage().getString();
        if (s == null || s.isBlank()) return "?";
        s = s.trim();
        if (s.length() > 4) return s.substring(0, 4).toUpperCase();
        return s.toUpperCase();
    }

    private static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null && LoadoutManager.getState(mc.player).hasActiveWeapon()) {
            while (mc.options.keyDrop.consumeClick()) {}
            while (mc.options.keySwapOffhand.consumeClick()) {}
        }
    }

    private static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || mc.getConnection() == null) return;
        if (event.getAction() != InputConstants.PRESS) return;
        LoadoutState state = LoadoutManager.getState(mc.player);
        if (!state.hasActiveWeapon()) return;

        for (KeyMapping km : mc.options.keyHotbarSlots) {
            if (km.matches(event.getKey(), event.getScanCode())) {
                state.setActiveSlot(-1);
                ClientCS2Cache.loadoutDrawnSlot = -1;
                PacketDistributor.sendToServer(new ModNetworking.C2SLoadoutActionPayload(3));
                break;
            }
        }
    }

    private static void sendDrawAction(Minecraft mc, LoadoutState state, int action) {
        if (action == 3) {
            state.setActiveSlot(-1);
            ClientCS2Cache.loadoutDrawnSlot = -1;
        } else if (state.getActiveSlot() == action) {
            state.setActiveSlot(-1);
            ClientCS2Cache.loadoutDrawnSlot = -1;
        } else if (!state.getSlot(action).isEmpty()) {
            state.setActiveSlot(action);
            ClientCS2Cache.loadoutDrawnSlot = action;
        }
        PacketDistributor.sendToServer(new ModNetworking.C2SLoadoutActionPayload(action));
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        if (mc.screen != null) {
            while (KEY_DRAW_PRIMARY.consumeClick()) {}
            while (KEY_DRAW_PISTOL.consumeClick()) {}
            while (KEY_DRAW_KNIFE.consumeClick()) {}
            while (KEY_HOLSTER.consumeClick()) {}
            while (KEY_OPEN_LOADOUT.consumeClick()) {}
            return;
        }

        LoadoutState state = LoadoutManager.getState(mc.player);
        if (KEY_DRAW_PRIMARY.consumeClick()) {
            sendDrawAction(mc, state, 0);
        }
        if (KEY_DRAW_PISTOL.consumeClick()) {
            sendDrawAction(mc, state, 1);
        }
        if (KEY_DRAW_KNIFE.consumeClick()) {
            sendDrawAction(mc, state, 2);
        }
        if (KEY_HOLSTER.consumeClick()) {
            sendDrawAction(mc, state, 3);
        }
        if (KEY_OPEN_LOADOUT.consumeClick()) {
            PacketDistributor.sendToServer(new ModNetworking.C2SOpenLoadoutPayload());
        }
    }

    public static void handleLoadoutState(CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        LoadoutState state = LoadoutManager.getState(mc.player);
        state.applySync(tag, mc.player.registryAccess());
        ClientCS2Cache.loadoutDrawnSlot = state.getActiveSlot();
        ClientCS2Cache.loadoutHudEnabled = state.isHudEnabled();
        try {
            IClientPlayerGunOperator.fromLocalPlayer(mc.player).getDataHolder().resetAmmoCountCache();
        } catch (Throwable ignored) {
        }
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (bypassIntercept) {
            bypassIntercept = false;
            return;
        }
        Screen next = event.getNewScreen();
        if (next instanceof SkinArmoryScreen && !Screen.hasShiftDown()) {
            event.setNewScreen(new ExodusCS2Screen(0));
            if (Minecraft.getInstance().getConnection() != null) {
                PacketDistributor.sendToServer(new ModNetworking.C2SRequestSyncPayload(false, ""));
            }
        }
    }

    private static boolean rectsOverlap(int ax, int ay, int aw, int ah, int bx, int by, int bw, int bh, int pad) {
        return ax < bx + bw + pad && ax + aw + pad > bx && ay < by + bh + pad && ay + ah + pad > by;
    }

    private static void fixSableSubLevelButton(Screen screen) {
        if (!(screen instanceof OptionsScreen)) return;
        AbstractWidget subBtn = null;
        List<AbstractWidget> widgets = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget w) {
                widgets.add(w);
                if (subBtn == null) {
                    String msg = w.getMessage().getString();
                    if (msg != null && msg.contains("Sub-Level")) {
                        subBtn = w;
                    }
                }
            }
        }
        if (subBtn == null) return;

        int bw = subBtn.getWidth();
        int bh = subBtn.getHeight();
        int[][] candidates = {
                {screen.width - bw - 6, 6},
                {screen.width - bw - 6, screen.height - bh - 6},
                {6, 6}
        };

        int targetX = candidates[0][0];
        int targetY = candidates[0][1];
        for (int[] cand : candidates) {
            int cx = cand[0];
            int cy = cand[1];
            boolean hit = false;
            for (AbstractWidget w : widgets) {
                if (w == subBtn || !w.visible) continue;
                if (rectsOverlap(cx, cy, bw, bh, w.getX(), w.getY(), w.getWidth(), w.getHeight(), 2)) {
                    hit = true;
                    break;
                }
            }
            if (!hit) {
                targetX = cx;
                targetY = cy;
                break;
            }
        }

        if (subBtn.getX() != targetX || subBtn.getY() != targetY) {
            subBtn.setPosition(targetX, targetY);
        }
    }

    private static void onScreenInitPost(ScreenEvent.Init.Post event) {
        fixSableSubLevelButton(event.getScreen());
    }

    private static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        fixSableSubLevelButton(event.getScreen());
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        String gunId = TACZSkinHelper.getGunId(stack);
        if (gunId == null || gunId.isBlank()) return;

        int kills = ClientCS2Cache.getGunKills(gunId);
        int hs = ClientCS2Cache.getGunHeadshots(gunId);
        WeaponClasses.WeaponClass cls = WeaponClasses.classify(gunId);

        event.getToolTip().add(Component.literal(
                "§aStatTrak™ §7• Убийств: §f" + kills + " §8(§a" + hs + " 🎯§8)"
        ));
        event.getToolTip().add(Component.literal(
                "§8Класс: §7" + cls.nameRu()
        ));

        String skinId = TACZSkinHelper.getSkinId(stack);
        if (skinId != null && !skinId.isBlank()) {
            SkinCatalog.SkinInfo si = SkinCatalog.snapshot().skinById().get(skinId);
            String rarity = si != null && si.rarityId() != null ? si.rarityId().toLowerCase() : "rare";
            String theme = si != null ? KillFxHandler.fxLabelFor(si) : KillFxHandler.fxLabelFor(skinId);
            if (!ClientCS2Cache.killFxEnabled) {
                event.getToolTip().add(Component.literal("§8★ Kill-FX выкл."));
            } else if ("legendary".equals(rarity)) {
                event.getToolTip().add(Component.literal("§c★ Kill-FX (Тайное): §f" + theme));
            } else if ("epic".equals(rarity)) {
                event.getToolTip().add(Component.literal("§d★ Kill-FX (Epic): §f" + theme));
            } else {
                event.getToolTip().add(Component.literal("§9✦ Kill-FX: §f" + theme));
            }
        }
    }

    public static boolean isLoadoutHudVisible() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui) return false;
        LoadoutState state = LoadoutManager.getState(mc.player);
        return state.isHudEnabled() && ClientCS2Cache.loadoutHudEnabled;
    }

    private record GunAmmoRow(ItemStack stack, boolean active, String keyBadge, String loadedStr, int loadedCol, String reserveStr, int reserveCol, int width) {}

    private static GunAmmoRow buildGunAmmoRow(Minecraft mc, ItemStack gunStack, boolean active, String keyBadge) {
        IGun igun = IGun.getIGunOrNull(gunStack);
        if (igun == null) return null;

        boolean useInvAmmo = gunStack.getItem() instanceof AbstractGunItem agi && agi.useInventoryAmmo(gunStack);
        int totalReserve = active
                ? ClientAmmoCount.getCached(mc.player, gunStack, igun)
                : ClientAmmoCount.get(mc.player, gunStack, igun);
        int loaded = useInvAmmo
                ? totalReserve
                : (igun.getCurrentAmmoCount(gunStack) + (igun.hasBulletInBarrel(gunStack) ? 1 : 0));
        int maxMag = 30;
        try {
            ResourceLocation gid = igun.getGunId(gunStack);
            if (gid != null) {
                Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(gid);
                if (opt.isPresent() && opt.get().getGunData() != null) {
                    maxMag = Math.max(1, AttachmentDataUtils.getAmmoCountWithAttachment(gunStack, opt.get().getGunData()));
                }
            }
        } catch (Throwable ignored) {
        }

        String loadedStr = (useInvAmmo && loaded >= ClientAmmoCount.MAX_DISPLAY_COUNT)
                ? "∞"
                : String.valueOf(Math.max(0, loaded));
        String sepStr = " / ";
        String reserveStr = totalReserve >= ClientAmmoCount.MAX_DISPLAY_COUNT
                ? "∞"
                : String.valueOf(Math.max(0, totalReserve));

        int loadedCol = loaded <= 0
                ? 0xFFEF4444
                : (!useInvAmmo && maxMag > 0 && loaded * 4 <= maxMag ? 0xFFFACC15 : 0xFFF3F6F9);
        int reserveCol = totalReserve > 0 ? 0xFF4ADE80 : 0xFFEF4444;

        int rowW = 3 + 16 + 4 + mc.font.width(loadedStr) + mc.font.width(sepStr) + mc.font.width(reserveStr) + 6;
        return new GunAmmoRow(gunStack, active, keyBadge == null ? "" : keyBadge, loadedStr, loadedCol, reserveStr, reserveCol, rowW);
    }

    private static void onRenderHud(RenderGuiEvent.Post event) {
        if (!isLoadoutHudVisible()) return;
        Minecraft mc = Minecraft.getInstance();
        LoadoutState state = LoadoutManager.getState(mc.player);

        // Horizontal Weapon & Ammo strip directly to the left of the vanilla hotbar
        int activeSlot = state.getActiveSlot();
        ItemStack held = mc.player.getMainHandItem();
        List<GunAmmoRow> rows = new ArrayList<>(3);

        GunAmmoRow primaryRow = buildGunAmmoRow(mc, state.getSlot(0), activeSlot == 0, shortKey(KEY_DRAW_PRIMARY));
        if (primaryRow != null) rows.add(primaryRow);
        GunAmmoRow pistolRow = buildGunAmmoRow(mc, state.getSlot(1), activeSlot == 1, shortKey(KEY_DRAW_PISTOL));
        if (pistolRow != null) rows.add(pistolRow);
        if (activeSlot < 0 && IGun.getIGunOrNull(held) != null) {
            GunAmmoRow heldRow = buildGunAmmoRow(mc, held, true, "");
            if (heldRow != null) rows.add(heldRow);
        }
        if (rows.isEmpty()) return;

        GuiGraphics g = event.getGuiGraphics();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        int cardH = 22;
        int cardGap = 4;
        int totalStripW = 0;
        for (int i = 0; i < rows.size(); i++) {
            totalStripW += rows.get(i).width();
            if (i > 0) totalStripW += cardGap;
        }
        boolean leftOffhand = !mc.player.getOffhandItem().isEmpty() && mc.player.getMainArm() == HumanoidArm.RIGHT;
        int rightEdge = sw / 2 - 91 - (leftOffhand ? 29 : 0) - 6;
        int cx = Math.max(4, rightEdge - totalStripW);
        int y = sh - cardH;
        String sepStr = " / ";
        int wSep = mc.font.width(sepStr);

        for (GunAmmoRow r : rows) {
            int cw = r.width();
            if (r.active()) {
                g.fill(cx + 2, y + cardH - 1, cx + cw - 2, y + cardH, 0xFF22C55E);
            }

            g.renderItem(r.stack(), cx + 3, y + 3);
            if (!r.keyBadge().isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(cx + 2, y + 2, 200.0f);
                g.pose().scale(0.55f, 0.55f, 1.0f);
                g.drawString(mc.font, r.keyBadge(), 0, 0, r.active() ? 0xFF4ADE80 : 0xFF94A3B4, true);
                g.pose().popPose();
            }

            int tx = cx + 23;
            int ty = y + (cardH - mc.font.lineHeight) / 2 + 1;
            int wLoaded = mc.font.width(r.loadedStr());
            g.drawString(mc.font, r.loadedStr(), tx, ty, r.loadedCol(), true);
            g.drawString(mc.font, sepStr, tx + wLoaded, ty, 0xFF94A3B4, true);
            g.drawString(mc.font, r.reserveStr(), tx + wLoaded + wSep, ty, r.reserveCol(), true);

            cx += cw + cardGap;
        }
    }

    public static int tabIndexOf(String tab) {
        if (tab == null) return 0;
        return switch (tab) {
            case "skins" -> 1;
            case "cases" -> 2;
            case "contracts", "bounty" -> 3;
            case "shop", "market" -> 4;
            case "stats", "overview" -> 5;
            default -> 0;
        };
    }

    public static void handleSync(String json, boolean openScreen, String openTab) {
        ClientCS2Cache.updateFromJson(json);
        Minecraft mc = Minecraft.getInstance();
        if (openScreen) {
            int tabIdx = tabIndexOf(openTab);
            if (mc.screen instanceof ExodusCS2Screen cs2) {
                cs2.switchTab(tabIdx);
                cs2.onDataSynced();
            } else {
                mc.setScreen(new ExodusCS2Screen(tabIdx));
            }
        } else if (mc.screen instanceof ExodusCS2Screen cs2) {
            cs2.onDataSynced();
        }
    }

    public static void handleCaseResult(String winnerSkinId, boolean allOwned, String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ExodusCS2Screen cs2) {
            cs2.onCaseResult(winnerSkinId, allOwned, message);
        }
    }

    public static void handleMultiCaseResult(String winnerIdsCsv, int compCount, String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ExodusCS2Screen cs2) {
            cs2.onMultiCaseResult(winnerIdsCsv, compCount, message);
        }
    }

    public static void handleActionFeedback(String message, boolean error) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ExodusCS2Screen cs2) {
            cs2.onActionFeedback(message, error);
        }
    }
}
