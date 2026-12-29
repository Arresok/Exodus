// -----------------------------------------
// Portable Void Portal (kubejs:portable_void_portal)
// Recipe only — teleport & javd:portal_block guard live natively in exodus_cs2_ui (VoidPortalManager)
// -----------------------------------------

ServerEvents.recipes((event) => {
    event
        .shaped('kubejs:portable_void_portal', ['AEA', 'EPE', 'AEA'], {
            P: 'javd:portal_block',
            E: 'minecraft:ender_pearl',
            A: 'minecraft:amethyst_shard',
        })
        .id('kubejs:shaped/portable_void_portal');
});
