// -----------------------------------------
// MODIFIED FOR CREATE TRAIN LOGISTICS BALANCE
// Bank Storage & Tank Storage crafting disabled so players use Create Trains
// (Jars remain installed to avoid breaking existing saves / quest item references)
// -----------------------------------------
ServerEvents.recipes((event) => {
    event.remove({ mod: 'bankstorage' });
    event.remove({ mod: 'tankstorage' });
});
