// -----------------------------------------
// CREATED BY STATIC FOR USE IN STATECH INDUSTRY 2
// GATED TO ENDGAME FOR CREATE TRAIN LOGISTICS BALANCE
// -----------------------------------------

ServerEvents.recipes((event) => {
    let st = (id) => `statech:enderstorage/${id}`;

    const ENDERSTORAGE_REMOVED_RECIPES = [
        es('ender_chest'),
        es('ender_tank'),
        es('ender_pouch'),
    ];
    ENDERSTORAGE_REMOVED_RECIPES.forEach((id) => event.remove({ id: id }));

    // -- ENDER CHEST (Endgame: Titanium + Desh + Digital Circuit) -- //
    assembler(
        event,
        st('ender_chest'),
        128,
        600,
        [
            { amount: 1, item: mi('configurable_chest') },
            { amount: 2, item: mi('digital_circuit') },
            { amount: 4, item: mi('titanium_ingot') },
            { amount: 4, item: mi('desh_ingot') },
            { amount: 2, item: mc('ender_eye') },
            { amount: 4, item: mc('obsidian') },
        ],
        [{ amount: 1, item: es('ender_chest') }],
        [{ amount: 1000, fluid: ei('blazing_essence') }]
    );

    // -- ENDER TANK (Endgame: Titanium + Desh + Digital Circuit) -- //
    assembler(
        event,
        st('ender_tank'),
        128,
        600,
        [
            { amount: 1, item: mi('configurable_tank') },
            { amount: 2, item: mi('digital_circuit') },
            { amount: 4, item: mi('titanium_ingot') },
            { amount: 4, item: mi('desh_ingot') },
            { amount: 2, item: mc('ender_eye') },
            { amount: 4, item: mc('obsidian') },
        ],
        [{ amount: 1, item: es('ender_tank') }],
        [{ amount: 1000, fluid: ei('blazing_essence') }]
    );

    // -- ENDER POUCH (Endgame) -- //
    assembler(
        event,
        st('ender_pouch'),
        128,
        600,
        [
            { amount: 1, item: es('ender_chest') },
            { amount: 1, item: mi('digital_circuit') },
            { amount: 4, item: mi('titanium_ingot') },
            { amount: 2, item: mc('ender_eye') },
            { amount: 4, item: mc('leather') },
        ],
        [{ amount: 1, item: es('ender_pouch') }],
        [{ amount: 500, fluid: ei('blazing_essence') }]
    );
});
