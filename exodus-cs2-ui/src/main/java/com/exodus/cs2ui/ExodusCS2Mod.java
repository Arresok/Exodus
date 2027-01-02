package com.exodus.cs2ui;

import com.exodus.cs2ui.client.ExodusCS2Client;
import com.exodus.cs2ui.multitool.MultitoolEventHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

@Mod(ExodusCS2Mod.MOD_ID)
public final class ExodusCS2Mod {
    public static final String MOD_ID = "exodus_cs2_ui";

    public ExodusCS2Mod(IEventBus modBus, ModContainer container) {
        ExodusBalanceConfig.ensureLoaded();
        CoinShopCatalog.ensureLoaded();
        BuybackCatalog.ensureLoaded();
        ModDataComponents.DATA_COMPONENTS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModSounds.SOUND_EVENTS.register(modBus);
        ModMenus.MENUS.register(modBus);
        modBus.addListener(ModItems::onBuildCreativeTab);
        modBus.addListener(ModNetworking::register);
        ServerEventsHandler.register(NeoForge.EVENT_BUS);
        MultitoolEventHandler.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> BeaconShieldManager.clearAll());
        if (ModList.get().isLoaded("travelanchors")) {
            TravelStaffFix.register(NeoForge.EVENT_BUS);
        }
        if (FMLEnvironment.dist.isClient()) {
            ExodusCS2Client.init(modBus);
        }
    }
}
