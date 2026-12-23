// -----------------------------------------
// ENHANCED AI MINER BLACKLIST (StaTech Industry 2: Exodus)
// Zombies/mobs can still mine dirt, wood, stone, etc. to breach bases,
// but cannot break expensive factory, rail, storage, or defense blocks.
// -----------------------------------------

ServerEvents.tags('block', (event) => {
    const protectedMods = [
        'modern_industrialization',
        'extended_industrialization',
        'yet_another_industrialization',
        'industrialization_overdrive',
        'mi_utilities',
        'moderndynamics',
        'ae2',
        'extendedae',
        'megacells',
        'bigger_ae2',
        'merequester',
        'thaumicenergistics_ce',
        'create',
        'copycats',
        'createoreexcavation',
        'createrailwaysnavigator',
        'railways',
        'create_train_parts',
        'createaddition',
        'tacz',
        'tacz_turrets',
        'sophisticatedstorage',
        'sophisticatedbackpacks',
        'functionalstorage',
        'enderstorage',
        'waystones',
        'yigd',
    ];

    for (const mod of protectedMods) {
        event.add('enhancedai:miner_blacklist', new RegExp(`^${mod}:.*`));
    }
});
