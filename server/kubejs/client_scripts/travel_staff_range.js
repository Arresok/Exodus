// -----------------------------------------
// Client mirror for Travel Staff short-range teleport (Shift + RMB)
// scaling with travelanchors:teleportation_range (+6 blocks per level).
// -----------------------------------------
const $TAClientPriority = Java.loadClass('net.neoforged.bus.api.EventPriority');
const $TAClientRightClick = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$RightClickItem');
const $TAClientConfig = Java.loadClass('com.deos.travel_anchors.config.Config');
const $TAClientTeleportHandler = Java.loadClass('com.deos.travel_anchors.TeleportHandler');
const $TAClientInteractionResult = Java.loadClass('net.minecraft.world.InteractionResult');

function getClientTravelRangeLevel(stack) {
    if (!stack || stack.isEmpty()) return 0;
    const enchs = stack.enchantments;
    if (!enchs || enchs.isEmpty()) return 0;
    for (const holder of enchs.keySet()) {
        const keyOpt = holder.unwrapKey();
        if (keyOpt.isPresent() && String(keyOpt.get().location()) === 'travelanchors:teleportation_range') {
            return enchs.getLevel(holder);
        }
    }
    return 0;
}

NativeEvents.onEvent($TAClientPriority.HIGH, $TAClientRightClick, (event) => {
    const level = event.getLevel();
    if (!level.isClientSide) return;

    const player = event.getEntity();
    if (!player || !player.isShiftKeyDown()) return;

    const stack = event.getItemStack();
    if (!stack || stack.isEmpty() || String(stack.id) !== 'travelanchors:travel_staff') return;
    if (player.cooldowns.isOnCooldown(stack.item)) return;

    const rangeLvl = Math.max(
        getClientTravelRangeLevel(player.mainHandItem),
        getClientTravelRangeLevel(player.offHandItem)
    );
    if (rangeLvl <= 0) return;

    const hand = event.getHand();
    const origDist = $TAClientConfig.max_short_tp_distance;
    let ok = false;
    try {
        $TAClientConfig.max_short_tp_distance = origDist + rangeLvl * 6.0;
        ok = $TAClientTeleportHandler.shortTeleport(level, player, hand);
    } finally {
        $TAClientConfig.max_short_tp_distance = origDist;
    }

    event.setCanceled(true);
    if (ok) {
        event.setCancellationResult($TAClientInteractionResult.sidedSuccess(true));
        player.cooldowns.addCooldown(stack.item, $TAClientConfig.short_tp_delay_ticks);
    } else {
        event.setCancellationResult($TAClientInteractionResult.PASS);
    }
});
