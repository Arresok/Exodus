package com.exodus.cs2ui.client;

import com.exodus.cs2ui.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.minechestplate.mcpskins.client.gui.SkinArmoryScreen;

public final class ExodusCS2Client {
    public static boolean bypassIntercept = false;

    private ExodusCS2Client() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ExodusCS2Client::onScreenOpening);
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

    public static int tabIndexOf(String tab) {
        if (tab == null) return 0;
        return switch (tab) {
            case "skins" -> 1;
            case "cases" -> 2;
            case "stats", "overview" -> 3;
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
}
