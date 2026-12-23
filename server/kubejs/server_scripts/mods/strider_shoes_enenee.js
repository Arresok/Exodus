// -----------------------------------------
// Strider Shoes speed boost on lava (ONLY for Enenee)
// Gives Speed IV while sneaking on/above lava wearing artifacts:strider_shoes.
// Reloads live with /reload (no server restart required).
// -----------------------------------------

PlayerEvents.tick((event) => {
    const player = event.player;
    if (player.level.isClientSide()) return;
    if (player.username !== 'Enenee') return;
    if (player.age % 5 !== 0) return;
    if (!player.crouching) return;

    const belowPos = player.blockPosition().below();
    const atPos = player.blockPosition();
    const onLava =
        player.level.getBlockState(belowPos).is('minecraft:lava') ||
        player.level.getBlockState(atPos).is('minecraft:lava');
    if (!onLava) return;

    let equipped = false;
    try {
        if (player.feetArmorItem && player.feetArmorItem.id === 'artifacts:strider_shoes') {
            equipped = true;
        }
    } catch (e) {}

    if (!equipped) {
        try {
            const found = player.findFirstCurio('artifacts:strider_shoes');
            if (found && found.isPresent && found.isPresent()) {
                equipped = true;
            } else if (found && !found.isEmpty) {
                equipped = true;
            }
        } catch (e) {}
    }

    if (equipped) {
        player.potionEffects.add('minecraft:speed', 15, 3, true, false);
    }
});
