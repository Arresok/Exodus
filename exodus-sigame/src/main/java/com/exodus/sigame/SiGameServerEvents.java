package com.exodus.sigame;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SiGameServerEvents {
    private static int tickAccum = 0;

    private SiGameServerEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener((ServerStartedEvent e) -> SiGameManager.onServerStarted(e.getServer()));
        bus.addListener((ServerStoppingEvent e) -> SiGameManager.onServerStopped());
        bus.addListener(SiGameServerEvents::onServerTick);
        bus.addListener(SiGameServerEvents::onPlayerLogin);
        bus.addListener(SiGameServerEvents::onPlayerLogout);
        bus.addListener(SiGameServerEvents::onDimChange);
        bus.addListener(EventPriority.HIGH, SiGameServerEvents::onRightClickBlock);
        bus.addListener(EventPriority.HIGH, SiGameServerEvents::onBreakBlock);
        bus.addListener((RegisterCommandsEvent e) -> SiGameCommands.register(e.getDispatcher()));
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        // Drain paced audio chunk queue smoothly every tick (O(1) when empty)
        SiGameManager.flushAudioQueue(event.getServer());

        tickAccum++;
        if (tickAccum < 4) return; // 5 times/sec game logic check
        tickAccum = 0;
        SiGameManager.onServerTick(event.getServer());
    }

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SiGameManager.onPlayerJoin(sp);
        }
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SiGameManager.onPlayerLogout(sp);
        }
    }

    private static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SiGameManager.onPlayerJoin(sp);
        }
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        boolean handled = SiGameManager.onBlockRightClick(sp, event.getPos());
        if (handled) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static void onBreakBlock(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        if (sp.hasPermissions(2)) return;
        if (SiGameArenaData.get(sp.server).isProtectedArenaBlock(sp.serverLevel().dimension(), event.getPos())) {
            event.setCanceled(true);
            sp.displayClientMessage(Component.literal("§c[SIGame] Блоки арены защищены от разрушения!"), true);
        }
    }
}
