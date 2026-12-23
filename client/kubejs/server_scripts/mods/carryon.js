// -----------------------------------------
// CARRY ON BLACKLIST (StaTech Industry 2: Exodus)
// Adds tech machines, multiblocks, storage, TaCZ benches and bosses
// to Carry On's official tags (#carryon:block_blacklist, #carryon:entity_blacklist)
// without overriding Carry On's built-in defaults.
// -----------------------------------------

ServerEvents.tags('block', (event) => {
    const blacklistedBlockMods = [
        // Modern Industrialization & addons
        'modern_industrialization',
        'extended_industrialization',
        'yet_another_industrialization',
        'industrialization_overdrive',
        'mi_utilities',
        'moderndynamics',
        // AE2 & addons
        'ae2',
        'extendedae',
        'megacells',
        'bigger_ae2',
        'merequester',
        'thaumicenergistics_ce',
        // Weapons & storage (prevent NBT loss / dupes / logistics bypass)
        'tacz',
        'tacz_turrets',
        'sophisticatedbackpacks',
        'bankstorage',
        'tankstorage',
        // Create addons
        'createoreexcavation',
        'createrailwaysnavigator',
        'railways',
        'create_train_parts',
        // Space, computers, loot, decor & misc
        'ad_astra',
        'ad_astra_giselle_addon',
        'adastraplanets',
        'computercraft',
        'advancedperipherals',
        'lootr',
        'scannable',
        'spectrum',
        'thaumaturge',
        'tobacconistmod',
    ];

    for (const mod of blacklistedBlockMods) {
        event.add('carryon:block_blacklist', new RegExp(`^${mod}:.*`));
    }
});

ServerEvents.tags('entity_type', (event) => {
    const blacklistedEntityMods = [
        'cataclysm',
        'mowziesmobs',
        'born_in_chaos_v1',
    ];

    for (const mod of blacklistedEntityMods) {
        event.add('carryon:entity_blacklist', new RegExp(`^${mod}:.*`));
    }
});
