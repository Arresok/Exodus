package com.exodus.sigame;

import com.exodus.sigame.client.SiGameClient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ExodusSiGameMod.MOD_ID)
public final class ExodusSiGameMod {
    public static final String MOD_ID = "exodus_sigame";

    public ExodusSiGameMod(IEventBus modBus, ModContainer container) {
        modBus.addListener(SiGameNetworking::register);
        SiGameServerEvents.register(NeoForge.EVENT_BUS);
        if (FMLEnvironment.dist.isClient()) {
            SiGameClient.init(modBus);
        }
    }
}
