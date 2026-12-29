// -----------------------------------------
// Exodus Filter Mask (kubejs:exodus_filter_mask)
// Equips in any Curios slot. Clears & wards against Thaumaturge warp,
// screen-distorting debuffs, and cancels acid rain damage.
// -----------------------------------------

const $EFM_CuriosApi = Java.loadClass('top.theillusivec4.curios.api.CuriosApi');
const $EFM_BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries');
const $EFM_ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation');
const $EFM_MobEffectInstance = Java.loadClass('net.minecraft.world.effect.MobEffectInstance');

const EFM_ITEM_ID = 'kubejs:exodus_filter_mask';

const EFM_BLOCKED_EFFECTS = [
    'thaumaturge:sun_scorned',
    'thaumaturge:death_gaze',
    'thaumaturge:unnatural_hunger',
    'thaumaturge:blurred_vision',
    'thaumaturge:thaumarhia',
    'thaumaturge:vis_exhaust',
    'thaumaturge:infectious_vis_exhaust',
    'thaumaturge:flux_taint',
    'minecraft:nausea',
    'minecraft:blindness',
    'minecraft:darkness',
];

let efmEffectHolders = null;
let efmWarpWardHolder = null;
let efmHoldersInit = false;

function efmInitHolders() {
    if (efmHoldersInit) return;
    efmHoldersInit = true;
    efmEffectHolders = [];
    for (let i = 0; i < EFM_BLOCKED_EFFECTS.length; i++) {
        let rl = $EFM_ResourceLocation.parse(EFM_BLOCKED_EFFECTS[i]);
        let opt = $EFM_BuiltInRegistries.MOB_EFFECT.getHolder(rl);
        if (opt.isPresent()) {
            efmEffectHolders.push(opt.get());
        }
    }
    let wardOpt = $EFM_BuiltInRegistries.MOB_EFFECT.getHolder($EFM_ResourceLocation.parse('thaumaturge:warp_ward'));
    if (wardOpt.isPresent()) {
        efmWarpWardHolder = wardOpt.get();
    }
}

let efmMaskItem = null;

function efmHasMaskEquipped(player) {
    try {
        if (efmMaskItem === null) {
            efmMaskItem = $EFM_BuiltInRegistries.ITEM.get($EFM_ResourceLocation.parse(EFM_ITEM_ID));
        }
        let invOpt = $EFM_CuriosApi.getCuriosInventory(player);
        if (!invOpt || !invOpt.isPresent()) return false;
        let equipped = invOpt.get().getEquippedCurios();
        if (!equipped) return false;
        let count = equipped.getSlots();
        for (let i = 0; i < count; i++) {
            let stack = equipped.getStackInSlot(i);
            if (stack && !stack.isEmpty() && stack.getItem() == efmMaskItem) {
                return true;
            }
        }
        return false;
    } catch (e) {
        return false;
    }
}

ServerEvents.recipes((event) => {
    event
        .shaped(EFM_ITEM_ID, ['LIL', 'GAG', 'ICI'], {
            L: 'minecraft:leather',
            I: 'minecraft:iron_ingot',
            G: 'minecraft:glass',
            A: 'minecraft:amethyst_shard',
            C: '#minecraft:coals',
        })
        .id('kubejs:shaped/exodus_filter_mask');
});

PlayerEvents.tick((event) => {
    let player = event.player;
    if (!player || player.level.isClientSide() || !player.isAlive()) return;
    if ((player.tickCount % 10) !== 0) return;

    if (!efmHasMaskEquipped(player)) return;

    efmInitHolders();

    for (let i = 0; i < efmEffectHolders.length; i++) {
        let holder = efmEffectHolders[i];
        if (player.hasEffect(holder)) {
            player.removeEffect(holder);
        }
    }

    if (efmWarpWardHolder !== null) {
        let cur = player.getEffect(efmWarpWardHolder);
        if (!cur || cur.getDuration() < 40) {
            player.addEffect(new $EFM_MobEffectInstance(efmWarpWardHolder, 100, 0, true, false, false));
        }
    }
});

EntityEvents.beforeHurt('minecraft:player', (event) => {
    let player = event.entity;
    if (!player || !player.isPlayer() || !player.isAlive()) return;

    let src = event.source;
    if (!src) return;
    let msgId = '';
    let typeKey = '';
    try {
        if (src.type && src.type()) {
            msgId = String(src.type().msgId() || '').toLowerCase();
        }
    } catch (e) {}
    if (!msgId) {
        try {
            msgId = String(src).toLowerCase();
        } catch (e) {}
    }
    try {
        let holder = src.typeHolder();
        if (holder && holder.unwrapKey().isPresent()) {
            typeKey = String(holder.unwrapKey().get().location()).toLowerCase();
        }
    } catch (e) {}

    if (msgId.indexOf('acid_rain') === -1 && typeKey.indexOf('acid_rain') === -1) return;

    if (efmHasMaskEquipped(player)) {
        event.cancel();
    }
});
