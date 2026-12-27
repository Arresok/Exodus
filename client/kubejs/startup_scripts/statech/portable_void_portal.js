// -----------------------------------------
// Portable Void Portal (kubejs:portable_void_portal)
// Handheld right-click version of javd:portal_block
// -----------------------------------------

StartupEvents.registry('item', (event) => {
    event
        .create('portable_void_portal')
        .maxStackSize(1)
        .rarity('Rare')
        .glow(true);
});
