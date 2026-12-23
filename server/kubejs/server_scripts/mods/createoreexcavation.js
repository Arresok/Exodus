// -----------------------------------------
// CREATE ORE EXCAVATION TWEAKS (StaTech Industry 2: Exodus)
// Makes the Ore Vein Finder craftable early game by replacing
// Ender Eye with Compass.
// -----------------------------------------

ServerEvents.recipes((event) => {
    event.replaceInput(
        { id: 'createoreexcavation:vein_finder' },
        'minecraft:ender_eye',
        'minecraft:compass'
    );
});
