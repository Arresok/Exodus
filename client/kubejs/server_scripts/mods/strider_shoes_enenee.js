// -----------------------------------------
// Strider Shoes speed boost on lava (ONLY for Enenee)
// Uses vanilla /effect command via server.runCommandSilent (zero chat/particles).
// Reload live with: reload
// -----------------------------------------

const STRIDER_SHOES_ITEM = Item.of('artifacts:strider_shoes').item;

PlayerEvents.tick((event) => {
    const player = event.player;
    if (player.level.isClientSide()) return;
    if (player.username !== 'Enenee') return;
    if (player.age % 5 !== 0) return;

    const crouching = Boolean(player.crouching || player.isShiftKeyDown());
    if (!crouching) return;

    const x = Math.floor(player.x);
    const y = Math.floor(player.y);
    const z = Math.floor(player.z);
    const level = player.level;

    const b0 = String(level.getBlock(x, y, z).id);
    const b1 = String(level.getBlock(x, y - 1, z).id);
    const b2 = String(level.getBlock(x, y - 2, z).id);
    const onLava = b0 === 'minecraft:lava' || b1 === 'minecraft:lava' || b2 === 'minecraft:lava';

    let equipped = false;
    try {
        equipped =
            (player.feetArmorItem && String(player.feetArmorItem.id) === 'artifacts:strider_shoes') ||
            Boolean(player.isCuriosEquipped(STRIDER_SHOES_ITEM));
    } catch (e) {
        console.error('[strider_shoes_enenee] curios check error: ' + e);
    }

    if (player.age % 40 === 0) {
        console.info(`[strider_shoes_enenee] y=${y} b0=${b0} b1=${b1} b2=${b2} onLava=${onLava} equipped=${equipped}`);
    }

    if (onLava && equipped) {
        event.server.runCommandSilent('effect give Enenee minecraft:speed 2 6 true');
    }
});
