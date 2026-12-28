package com.exodus.cs2ui.client;

import com.exodus.cs2ui.KillFxHandler;
import com.exodus.cs2ui.ModNetworking;
import com.exodus.cs2ui.SkinCatalog;
import com.exodus.cs2ui.WeaponClasses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.minechestplate.mcpskins.client.gui.SkinArmoryScreen;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;

public final class ExodusCS2Client {
    public static boolean bypassIntercept = false;

    private ExodusCS2Client() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onItemTooltip);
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
