// -----------------------------------------
// TACZ TURRETS REBALANCE (StaTech Industry 2: Exodus)
// Replaces trivial vanilla turret recipes with MI + Create progression.
// Camo recipes from tacz_turrets remain untouched.
// -----------------------------------------

ServerEvents.recipes((event) => {
    const mi = (id) => `modern_industrialization:${id}`;
    const tt = (id) => `tacz_turrets:${id}`;

    // Remove default turret + workbench recipes
    const toRemove = [
        tt('turret_workbench'),
        tt('scrap_turret'),
        tt('modern_turret'),
        tt('brass_turret'),
        tt('industrial_turret'),
        tt('tactical_turret'),
    ];
    toRemove.forEach((id) => event.remove({ id: id }));

    // Helper for Turret Workbench (tacz:gun_smith_table_crafting)
    const turretRecipe = (id, outputItem, materials) => {
        event.custom({
            type: 'tacz:gun_smith_table_crafting',
            materials: materials.map(([count, item]) => ({
                item: { item: item },
                count: count,
            })),
            result: {
                type: 'custom',
                group: 'tacz_turrets:turrets',
                item: {
                    id: outputItem,
                },
            },
        }).id(`statech:tacz_turrets/${id}`);
    };

    // Turret Workbench (Steel / Analog Circuit tier)
    event.shaped(
        Item.of('tacz:workbench_b', 1).set(
            'minecraft:custom_data',
            '{BlockId:"tacz_turrets:turret_workbench"}'
        ),
        [
            'BBB',
            'PCP',
            'SAS',
        ],
        {
            B: 'minecraft:iron_bars',
            P: mi('steel_plate'),
            C: 'minecraft:crafting_table',
            S: mi('steel_plate'),
            A: mi('analog_circuit'),
        }
    ).id('statech:tacz_turrets/turret_workbench');

    // Tier 1: Scrap Turret (Early Steel / Analog Circuit)
    turretRecipe('scrap_turret', tt('scrap_turret'), [
        [12, mi('iron_plate')],
        [8, mi('bronze_plate')],
        [6, mi('copper_plate')],
        [2, mi('analog_circuit')],
        [1, mi('steel_machine_casing')],
    ]);

    // Tier 2: Modern Turret (LV / Electronic Circuit)
    turretRecipe('modern_turret', tt('modern_turret'), [
        [1, tt('scrap_turret')],
        [12, mi('steel_plate')],
        [6, mi('steel_rod')],
        [2, mi('electronic_circuit')],
        [1, mi('basic_machine_hull')],
    ]);

    // Branch: Brass Turret (Create rotational power)
    turretRecipe('brass_turret', tt('brass_turret'), [
        [16, 'create:brass_ingot'],
        [4, 'create:brass_casing'],
        [3, 'create:precision_mechanism'],
        [8, mi('steel_plate')],
        [2, mi('electronic_circuit')],
    ]);

    // Tier 3: Industrial Turret (Heavy Armored / MV)
    turretRecipe('industrial_turret', tt('industrial_turret'), [
        [1, tt('modern_turret')],
        [8, mi('steel_large_plate')],
        [12, mi('aluminum_plate')],
        [8, mi('invar_plate')],
        [1, mi('advanced_machine_hull')],
    ]);

    // Tier 4: Tactical Turret (Endgame Titanium / Digital Circuit)
    turretRecipe('tactical_turret', tt('tactical_turret'), [
        [1, tt('industrial_turret')],
        [12, mi('titanium_plate')],
        [8, mi('diamond_plate')],
        [6, mi('polytetrafluoroethylene_plate')],
        [2, mi('digital_circuit')],
    ]);
});
