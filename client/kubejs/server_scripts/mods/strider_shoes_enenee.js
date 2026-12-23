// -----------------------------------------
// Strider Shoes speed boost on lava (ONLY for Enenee)
// Uses kubejs_curios player.isCuriosEquipped(...) and gives Speed VII
// while sneaking on/above lava (counters vanilla 0.3x sneak multiplier).
// Reloads live with /reload (no server restart required).
// -----------------------------------------

PlayerEvents.tick((event) => {
    const player = event.player;
    if (player.level.isClientSide()) return;
    if (player.username !== 'Enenee') return;
    if (player.age % 5 !== 0) return;
    if (!player.crouching) return;

    const atPos = player.blockPosition();
    const belowPos = atPos.below();
    const below2Pos = belowPos.below();

    const isLavaAt = (pos) => {
        const bs = player.level.getBlockState(pos);
        return bs.is('minecraft:lava') || bs.getFluidState().is('minecraft:lava');
    };

    if (!isLavaAt(atPos) && !isLavaAt(belowPos) && !isLavaAt(below2Pos)) return;

    let equipped = false;
    if (player.feetArmorItem && player.feetArmorItem.id === 'artifacts:strider_shoes') {
        equipped = true;
    } else if (typeof player.isCuriosEquipped === 'function') {
        equipped = player.isCuriosEquipped('artifacts:strider_shoes');
    }

    if (equipped) {
        // Amplifier 6 = Speed VII (+140%), compensates for crouch 0.3x slowdown
        player.potionEffects.add('minecraft:speed', 15, 6, true, false);
    }
});
