// -----------------------------------------
// Exodus CS2 Case (kubejs:cs2_case)
// Opens an animated roulette for Covert CS2 skins
// -----------------------------------------

StartupEvents.registry('item', (event) => {
    event
        .create('cs2_case')
        .maxStackSize(16)
        .rarity('Epic')
        .glow(true);
});
