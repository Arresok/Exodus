// -----------------------------------------
// LESRAISINS TACTICAL EQUIPEMENTS REBALANCE (StaTech Industry 2: Exodus)
// Aligns tactical workbench, throwables, melee, and shield with MI progression.
// Medical consumables remain untouched.
// -----------------------------------------

ServerEvents.recipes((event) => {
    const mi = (id) => `modern_industrialization:${id}`;
    const lr = (id) => `lrtactical:${id}`;

    // 1. Tactical Workbench (Early Iron/Bronze tier, matching TaCZ tables)
    event.remove({ id: lr('smith_table') });
    event
        .shaped(
            Item.of('tacz:workbench_b', 1).set(
                'minecraft:custom_data',
                '{BlockId:"lrtactical:smith_table"}'
            ),
            ['IPI', 'FBC', 'L L'],
            {
                I: mi('iron_plate'),
                P: mi('bronze_plate'),
                F: 'minecraft:blast_furnace',
                B: 'minecraft:barrel',
                C: 'minecraft:crafting_table',
                L: '#minecraft:logs',
            }
        )
        .id('statech:lrtactical/smith_table');

    // Helper for gun_smith_table_crafting recipes
    const lrRecipe = (origId, newId, materials, resultObj) => {
        event.remove({ id: lr(origId) });
        event
            .custom({
                type: 'tacz:gun_smith_table_crafting',
                materials: materials.map(([count, spec]) => ({
                    item: spec.startsWith('#') ? { tag: spec.slice(1) } : { item: spec },
                    count: count,
                })),
                result: resultObj,
            })
            .id(`statech:lrtactical/${newId}`);
    };

    // 2. Throwables (Iron/Steel plate + sensible Molotov without Dragon's Breath)
    lrRecipe(
        'throwable/smoke_grenade',
        'smoke_grenade',
        [
            [2, mi('iron_plate')],
            [3, 'minecraft:sugar'],
            [3, 'minecraft:flint'],
            [2, '#c:gems/quartz'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:throwable',
            item: {
                id: 'lrtactical:throwable',
                count: 2,
                components: { 'minecraft:custom_data': { ThrowableId: 'lrtactical:smoke_grenade' } },
            },
        }
    );

    lrRecipe(
        'throwable/flash_grenade',
        'flash_grenade',
        [
            [2, mi('iron_plate')],
            [3, '#c:dusts/glowstone'],
            [1, '#c:gems/quartz'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:throwable',
            item: {
                id: 'lrtactical:throwable',
                count: 2,
                components: { 'minecraft:custom_data': { ThrowableId: 'lrtactical:flash_grenade' } },
            },
        }
    );

    lrRecipe(
        'throwable/molotov',
        'molotov',
        [
            [2, 'minecraft:glass_bottle'],
            [3, 'minecraft:blaze_powder'],
            [2, 'minecraft:coal'],
            [2, 'minecraft:string'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:throwable',
            item: {
                id: 'lrtactical:throwable',
                count: 3,
                components: { 'minecraft:custom_data': { ThrowableId: 'lrtactical:molotov' } },
            },
        }
    );

    lrRecipe(
        'throwable/m67',
        'm67',
        [
            [3, mi('steel_plate')],
            [6, '#c:gunpowders'],
            [1, '#c:gems/quartz'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:throwable',
            item: {
                id: 'lrtactical:throwable',
                count: 2,
                components: { 'minecraft:custom_data': { ThrowableId: 'lrtactical:m67' } },
            },
        }
    );

    lrRecipe(
        'throwable/rgn',
        'rgn',
        [
            [3, mi('steel_plate')],
            [6, '#c:gunpowders'],
            [2, 'minecraft:tripwire_hook'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:throwable',
            item: {
                id: 'lrtactical:throwable',
                count: 2,
                components: { 'minecraft:custom_data': { ThrowableId: 'lrtactical:rgn' } },
            },
        }
    );

    // 3. Melee weapons (Iron / Steel plates)
    lrRecipe(
        'melee/baseball_bat',
        'baseball_bat',
        [
            [2, mi('iron_plate')],
            [1, '#c:leathers'],
            [6, '#minecraft:planks'],
            [1, '#c:gems/quartz'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:melee',
            item: {
                id: 'lrtactical:melee',
                count: 1,
                components: { 'minecraft:custom_data': { MeleeWeaponId: 'lrtactical:baseball_bat' } },
            },
        }
    );

    lrRecipe(
        'melee/dagger',
        'dagger',
        [
            [4, mi('steel_plate')],
            [2, '#c:leathers'],
            [1, '#minecraft:logs'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:melee',
            item: {
                id: 'lrtactical:melee',
                count: 1,
                components: { 'minecraft:custom_data': { MeleeWeaponId: 'lrtactical:dagger' } },
            },
        }
    );

    lrRecipe(
        'melee/karambit',
        'karambit',
        [
            [4, mi('steel_plate')],
            [2, '#c:leathers'],
            [2, '#c:gems/lapis'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:melee',
            item: {
                id: 'lrtactical:melee',
                count: 1,
                components: { 'minecraft:custom_data': { MeleeWeaponId: 'lrtactical:karambit' } },
            },
        }
    );

    // 4. Flash Shield (Steel + Analog Circuit tier)
    lrRecipe(
        'flash_shield',
        'flash_shield',
        [
            [8, mi('steel_plate')],
            [2, mi('analog_circuit')],
            [1, 'minecraft:redstone_lamp'],
            [2, '#c:rods/blaze'],
        ],
        {
            type: 'custom',
            group: 'lrtactical:misc',
            item: {
                id: 'lrtactical:flash_shield',
                count: 1,
            },
        }
    );
});
