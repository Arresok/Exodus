// -----------------------------------------
// EXODUS MULTITOOLS (PAXELS)
// Classic paxel crafting + smithing upgrades
// -----------------------------------------

ServerEvents.recipes((event) => {
    const ex = (id) => `exodus_cs2_ui:${id}`;
    const recipeId = (id) => `exodus:multitools/${id}`;

    // -- SHAPED PAXEL RECIPES (Iron, Bronze, Steel) -- //
    const baseTiers = [
        {
            material: 'iron',
            pickaxe: 'minecraft:iron_pickaxe',
            axe: 'minecraft:iron_axe',
            shovel: 'minecraft:iron_shovel',
        },
        {
            material: 'bronze',
            pickaxe: 'kubejs:bronze_pickaxe',
            axe: 'kubejs:bronze_axe',
            shovel: 'kubejs:bronze_shovel',
        },
        {
            material: 'steel',
            pickaxe: 'kubejs:steel_pickaxe',
            axe: 'kubejs:steel_axe',
            shovel: 'kubejs:steel_shovel',
        },
    ];

    baseTiers.forEach((tier) => {
        event
            .shaped(Item.of(ex(`${tier.material}_multitool`)), [
                'PAS',
                'MBM',
                ' R ',
            ], {
                P: tier.pickaxe,
                A: tier.axe,
                S: tier.shovel,
                M: `#c:plates/${tier.material}`,
                B: `#c:storage_blocks/${tier.material}`,
                R: '#c:rods/wooden',
            })
            .id(recipeId(`${tier.material}_multitool`));
    });

    // -- SMITHING UPGRADES (preserve enchantments & MULTITOOL_CONFIG) -- //
    event
        .smithing(
            ex('diamond_multitool'),
            'kubejs:diamond_upgrade_smithing_template',
            ex('steel_multitool'),
            'minecraft:diamond_block'
        )
        .id(recipeId('diamond_multitool'));

    event
        .smithing(
            ex('netherite_multitool'),
            'minecraft:netherite_upgrade_smithing_template',
            ex('diamond_multitool'),
            'minecraft:netherite_ingot'
        )
        .id(recipeId('netherite_multitool'));
});
