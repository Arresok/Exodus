// -----------------------------------------
// Exodus Coin Trades — moved to Exodus UI ([K] -> Магазин -> Ресурсы)
// Removes old shaped crafting-table coin recipes (keeps shapeless coin upgrade/downgrade).
// Marks coins and all purchasable resources cleanly in EMI.
// Zero top-level constants to avoid KubeJS 7 global-scope collisions.
// -----------------------------------------

ServerEvents.recipes((event) => {
    event.remove({ input: 'kubejs:coin_common', type: 'minecraft:crafting_shaped' });
    event.remove({ input: 'kubejs:coin_rare', type: 'minecraft:crafting_shaped' });
    event.remove({ input: 'kubejs:coin_legendary', type: 'minecraft:crafting_shaped' });
    event.remove({ input: 'kubejs:coin_mythic', type: 'minecraft:crafting_shaped' });
});

RecipeViewerEvents.addInformation('item', (event) => {
    event.add(
        [
            'kubejs:coin_common',
            'kubejs:coin_rare',
            'kubejs:coin_legendary',
            'kubejs:coin_mythic',
        ],
        [
            'Все крафты и обмены за монеты перенесены в меню Exodus:',
            '[K] → Магазин → Ресурсы',
            'Клик по балансу монет в шапке меню [K] вносит монеты из инвентаря в кошелёк.',
        ]
    );

    event.add('minecraft:quartz', ['Доступно в меню [K] → Магазин → Ресурсы: 16× за 1 Обычную монету.']);
    event.add('minecraft:copper_ingot', ['Доступно в меню [K] → Магазин → Ресурсы: 16× за 1 Обычную монету.']);
    event.add('minecraft:coal', ['Доступно в меню [K] → Магазин → Ресурсы: 16× за 1 Обычную монету.']);
    event.add('minecraft:redstone', ['Доступно в меню [K] → Магазин → Ресурсы: 16× за 1 Обычную монету.']);
    event.add('minecraft:andesite', ['Доступно в меню [K] → Магазин → Ресурсы: 16× за 2 Обычные монеты.']);
    event.add('minecraft:amethyst_shard', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 3 Обычные монеты.']);
    event.add('spectrum:topaz_shard', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 3 Обычные монеты.']);
    event.add('spectrum:citrine_shard', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 3 Обычные монеты.']);
    event.add('create:zinc_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Обычные монеты.']);
    event.add('modern_industrialization:salt_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Обычные монеты.']);
    event.add('minecraft:coal_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 12× за 5 Обычных монет.']);
    event.add('modern_industrialization:lignite_coal_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 12× за 5 Обычных монет.']);
    event.add('minecraft:iron_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 6 Обычных монет.']);
    event.add('modern_industrialization:tin_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 6 Обычных монет.']);
    event.add('minecraft:copper_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 12× за 7 Обычных монет.']);

    event.add('minecraft:diamond', ['Доступно в меню [K] → Магазин → Ресурсы: 2× за 1 Редкую монету.']);
    event.add('minecraft:netherite_scrap', ['Доступно в меню [K] → Магазин → Ресурсы: 1× за 1 Редкую монету.']);
    event.add('ae2:certus_quartz_crystal', ['Доступно в меню [K] → Магазин → Ресурсы: 4× за 1 Редкую монету.']);
    event.add('ae2:fluix_crystal', ['Доступно в меню [K] → Магазин → Ресурсы: 4× за 1 Редкую монету.']);
    event.add('ae2:flawless_budding_quartz', ['Доступно в меню [K] → Магазин → Ресурсы: 1× за 2 Редкие монеты (бесконечный блок истинного кварца).']);
    event.add('modern_industrialization:antimony_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 3 Редкие монеты.']);
    event.add('minecraft:diamond_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 3 Редкие монеты.']);
    event.add('minecraft:gold_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 16× за 4 Редкие монеты.']);
    event.add('minecraft:redstone_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Редкие монеты.']);
    event.add('modern_industrialization:lead_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Редкие монеты.']);
    event.add('modern_industrialization:nickel_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Редкие монеты.']);
    event.add('modern_industrialization:bauxite_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Редких монет.']);
    event.add('modern_industrialization:fluorite_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Редких монет.']);
    event.add('modern_industrialization:quartz_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Редких монет.']);
    event.add('modern_industrialization:ruby_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Редких монет.']);
    event.add('modern_industrialization:sapphire_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 6 Редких монет.']);
    event.add('modern_industrialization:kernite_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 7 Редких монет.']);

    event.add('minecraft:netherite_ingot', ['Доступно в меню [K] → Магазин → Ресурсы: 1× за 1 Легендарную монету.']);
    event.add('minecraft:nether_star', ['Доступно в меню [K] → Магазин → Ресурсы: 1× за 1 Легендарную монету.']);
    event.add('minecraft:heavy_core', ['Доступно в меню [K] → Магазин → Ресурсы: 1× за 1 Легендарную монету.']);
    event.add('minecraft:ancient_debris', ['Доступно в меню [K] → Магазин → Ресурсы: 2× за 4 Легендарные монеты.']);
    event.add('modern_industrialization:tungsten_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Легендарные монеты.']);
    event.add('modern_industrialization:monazite_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 4 Легендарные монеты.']);
    event.add('modern_industrialization:moon_ice_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Легендарных монет.']);
    event.add('modern_industrialization:peridot_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Легендарных монет.']);
    event.add('minecraft:emerald_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 5 Легендарных монет.']);
    event.add('modern_industrialization:desh_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 6 Легендарных монет.']);
    event.add('modern_industrialization:uranium_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 7 Легендарных монет.']);
    event.add('modern_industrialization:titanium_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 7 Легендарных монет.']);
    event.add('modern_industrialization:platinum_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 7 Легендарных монет.']);
    event.add('modern_industrialization:ostrum_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 9 Легендарных монет.']);

    event.add('modern_industrialization:calorite_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 7 Мифических монет.']);
    event.add('modern_industrialization:iridium_ore', ['Доступно в меню [K] → Магазин → Ресурсы: 8× за 7 Мифических монет.']);
    event.add('minecraft:enchanted_book', ['Починка I и Привязка души I доступны в меню [K] → Магазин → Ресурсы за 4 Мифические монеты.']);
});
