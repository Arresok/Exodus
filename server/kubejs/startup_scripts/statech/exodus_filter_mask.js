// -----------------------------------------
// Exodus Filter Mask (kubejs:exodus_filter_mask)
// Equips into any Curios slot; clears & blocks Warp, screen-distorting debuffs, and acid rain.
// -----------------------------------------

StartupEvents.registry('item', (event) => {
    event
        .create('exodus_filter_mask')
        .maxStackSize(1)
        .rarity('Epic');
});
