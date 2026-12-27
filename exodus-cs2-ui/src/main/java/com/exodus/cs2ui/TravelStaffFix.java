package com.exodus.cs2ui;

import com.deos.travel_anchors.TeleportHandler;
import com.deos.travel_anchors.config.Config;
import com.deos.travel_anchors.enchantment.ModEnchantments;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

public final class TravelStaffFix {
    private static final double BONUS_PER_LEVEL = 6.0;

    private TravelStaffFix() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, TravelStaffFix::onRightClickItem);
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.isCanceled()) return;

        Player player = event.getEntity();
        if (player == null || !player.isShiftKeyDown()) return;

        ItemStack stack = event.getItemStack();
        if (stack == null || stack.isEmpty()) return;

        InteractionHand hand = event.getHand();
        if (!TeleportHandler.canPlayerTeleport(player, hand) || !TeleportHandler.canItemTeleport(player, hand)) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) return;

        Optional<Holder.Reference<Enchantment>> holderOpt = player.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(ModEnchantments.TELEPORTATION_RANGE);
        if (holderOpt.isEmpty()) return;

        Holder<Enchantment> holder = holderOpt.get();
        int lvl = Math.max(
                player.getItemInHand(InteractionHand.MAIN_HAND).getEnchantmentLevel(holder),
                player.getItemInHand(InteractionHand.OFF_HAND).getEnchantmentLevel(holder)
        );
        if (lvl <= 0) return;

        boolean ok;
        synchronized (Config.class) {
            double orig = Config.max_short_tp_distance;
            try {
                Config.max_short_tp_distance = orig + lvl * BONUS_PER_LEVEL;
                ok = TeleportHandler.shortTeleport(event.getLevel(), player, hand);
            } finally {
                Config.max_short_tp_distance = orig;
            }
        }

        if (ok) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            player.getCooldowns().addCooldown(stack.getItem(), Config.short_tp_delay_ticks);
        }
    }
}
