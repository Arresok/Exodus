// -----------------------------------------
// ARSENAL QUEST FILTERS (StaTech Industry 2: Exodus)
// Matches TaCZ guns, LR Tactical melee & throwables by ID inside
// minecraft:custom_data regardless of ammo, fire mode, attachments, or skin.
// -----------------------------------------

const DataComponents = Java.loadClass('net.minecraft.core.component.DataComponents');

function getCustomStr(stack, key) {
    const cd = stack.get(DataComponents.CUSTOM_DATA);
    if (!cd) return '';
    const tag = cd.copyTag();
    return tag ? String(tag.getString(key)) : '';
}

FTBFilterSystemEvents.customFilter('tacz_gun', (event) => {
    if (event.stack.id !== 'tacz:modern_kinetic_gun') return;
    if (getCustomStr(event.stack, 'GunId') === event.data) {
        event.success();
    }
});

FTBFilterSystemEvents.customFilter('lr_melee', (event) => {
    if (event.stack.id !== 'lrtactical:melee') return;
    if (getCustomStr(event.stack, 'MeleeWeaponId') === event.data) {
        event.success();
    }
});

FTBFilterSystemEvents.customFilter('lr_throwable', (event) => {
    if (event.stack.id !== 'lrtactical:throwable') return;
    if (getCustomStr(event.stack, 'ThrowableId') === event.data) {
        event.success();
    }
});
