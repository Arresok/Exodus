// -----------------------------------------
// Fast lava-sneak boost (ONLY for Enenee)
// Runs on ServerEvents.tick every 4 ticks; zero chat spam, zero particles.
// -----------------------------------------

ServerEvents.tick((event) => {
    const server = event.server;
    if (server.tickCount % 4 !== 0) return;

    const player = server.playerList.getPlayerByName('Enenee');
    if (!player) return;

    if (!player.isCrouching() && !player.isShiftKeyDown()) return;

    const x = Math.floor(player.x);
    const y = Math.floor(player.y);
    const z = Math.floor(player.z);
    const level = player.level;

    const onLava =
        String(level.getBlock(x, y, z).id) === 'minecraft:lava' ||
        String(level.getBlock(x, y - 1, z).id) === 'minecraft:lava' ||
        String(level.getBlock(x, y - 2, z).id) === 'minecraft:lava';
    if (!onLava) return;

    server.runCommandSilent('effect give Enenee minecraft:speed 2 6 true');
});
