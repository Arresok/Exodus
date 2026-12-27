// -----------------------------------------
// CREATED BY STATIC FOR USE IN
// STATECH INDUSTRY 2
// -----------------------------------------

ServerEvents.recipes((event) => {
    // -- MOD NAMESPACE UTILITY FUNCTIONS -- //
    let st = (id) => `statech:travelanchors${id}`;

    // -- STAFF OF TRAVELING REMOVED RECIPES -- //
    const REMOVED_RECIPES = [ta('travel_anchor'), ta('travel_staff')];
    REMOVED_RECIPES.forEach((id) => event.remove({ id: id }));

    // -- TRAVEL ANCHOR -- //
    event
        .shaped(ta('travel_anchor'), ['LIL', 'IPI', 'LIL'], {
            L: '#c:large_plates/steel',
            I: '#c:plates/steel',
            P: '#c:ender_pearls',
        })
        .id(st('travel_anchor'));

    // -- TRAVEL STAFF -- //
    event
        .shaped(ta('travel_staff'), [' PE', ' RP', 'R  '], {
            R: '#c:rods/steel',
            E: '#c:gems/emerald',
            P: '#c:ender_pearls',
        })
        .id(st('travel_staff'));
});

// -----------------------------------------
// Scale Travel Staff short-range teleport (Shift + RMB)
// with travelanchors:teleportation_range (+6 blocks per level).
// -----------------------------------------
const $TAEventPriority = Java.loadClass('net.neoforged.bus.api.EventPriority');
const $TARightClickItem = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$RightClickItem');
const $TAConfig = Java.loadClass('com.deos.travel_anchors.config.Config');
const $TATeleportHandler = Java.loadClass('com.deos.travel_anchors.TeleportHandler');
const $TAInteractionResult = Java.loadClass('net.minecraft.world.InteractionResult');

function getTravelRangeLevel(stack) {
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

NativeEvents.onEvent($TAEventPriority.HIGH, $TARightClickItem, (event) => {
    const level = event.getLevel();
    if (level.isClientSide) return;

    const player = event.getEntity();
    if (!player || !player.isShiftKeyDown()) return;

    const stack = event.getItemStack();
    if (!stack || stack.isEmpty() || String(stack.id) !== 'travelanchors:travel_staff') return;
    if (player.cooldowns.isOnCooldown(stack.item)) return;

    const rangeLvl = Math.max(
        getTravelRangeLevel(player.mainHandItem),
        getTravelRangeLevel(player.offHandItem)
    );
    if (rangeLvl <= 0) return;

    const hand = event.getHand();
    const origDist = $TAConfig.max_short_tp_distance;
    let ok = false;
    try {
        $TAConfig.max_short_tp_distance = origDist + rangeLvl * 6.0;
        ok = $TATeleportHandler.shortTeleport(level, player, hand);
    } finally {
        $TAConfig.max_short_tp_distance = origDist;
    }

    event.setCanceled(true);
    if (ok) {
        event.setCancellationResult($TAInteractionResult.sidedSuccess(false));
        player.cooldowns.addCooldown(stack.item, $TAConfig.short_tp_delay_ticks);
    } else {
        event.setCancellationResult($TAInteractionResult.PASS);
    }
});
