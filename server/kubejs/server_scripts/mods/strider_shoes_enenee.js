// -----------------------------------------
// Strider Shoes speed boost on lava (ONLY for Enenee)
// Passes exact Item instance to kubejs_curios isCuriosEquipped(Item).
// Reload live with: reload
// -----------------------------------------

const STRIDER_SHOES_ITEM = Item.of('artifacts:strider_shoes').item;

PlayerEvents.tick((event) => {
    const player = event.player;
    if (player.level.isClientSide()) return;
    if (player.username !== 'Enenee') return;
    if (player.age % 5 !== 0) return;
    if (!player.crouching && !player.isShiftKeyDown()) return;

    const x = player.blockX;
    const y = player.blockY;
    const z = player.blockZ;
    const level = player.level;

    const onLava =
        level.getBlock(x, y, z).id === 'minecraft:lava' ||
        level.getBlock(x, y - 1, z).id === 'minecraft:lava' ||
        level.getBlock(x, y - 2, z).id === 'minecraft:lava';
    if (!onLava) return;

    const equipped =
        (player.feetArmorItem && player.feetArmorItem.id === 'artifacts:strider_shoes') ||
        player.isCuriosEquipped(STRIDER_SHOES_ITEM);

    if (equipped) {
        // Amplifier 6 = Speed VII (+140%) to counter crouch 0.3x slowdown
        player.potionEffects.add('minecraft:speed', 15, 6, true, false);
    }
});
