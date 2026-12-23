// -----------------------------------------
// Strider Shoes speed boost on lava (ONLY for Enenee)
// Uses pure KubeJS BlockContainerJS API + kubejs_curios isCuriosEquipped.
// Reload live with: /kubejs reload server_scripts
// -----------------------------------------

PlayerEvents.tick((event) => {
    const player = event.player;
    if (player.level.isClientSide()) return;
    if (player.username !== 'Enenee') return;
    if (player.age % 5 !== 0) return;
    if (!player.crouching) return;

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
        player.feetArmorItem.id === 'artifacts:strider_shoes' ||
        player.isCuriosEquipped('artifacts:strider_shoes');

    if (equipped) {
        // Amplifier 6 = Speed VII (+140%) to counter crouch slowdown
        player.potionEffects.add('minecraft:speed', 15, 6, true, false);
    }
});
