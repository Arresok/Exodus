// -----------------------------------------
// Custom Enchantment: Рыбнадзор (exodus:rybnadzor)
// Chestplate enchantment (max level 1) that protects both hands from being
// knocked out or stolen by mobs (e.g., cataclysm:koboleton).
// -----------------------------------------

const $ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack');
const $EquipmentSlot = Java.loadClass('net.minecraft.world.entity.EquipmentSlot');

const RYBNADZOR_GUARD = new Map();
const RYBNADZOR_LAST_NOTIFY = new Map();

function hasRybnadzor(stack) {
    if (!stack || stack.isEmpty()) return false;
    const enchs = stack.enchantments;
    if (!enchs || enchs.isEmpty()) return false;
    for (const holder of enchs.keySet()) {
        const keyOpt = holder.unwrapKey();
        if (keyOpt.isPresent() && String(keyOpt.get().location()) === 'exodus:rybnadzor') {
            return true;
        }
    }
    return false;
}

EntityEvents.beforeHurt('minecraft:player', (event) => {
    const player = event.entity;
    if (!player || !player.isPlayer() || !player.isAlive()) return;

    const attacker = event.source.actual || event.source.immediate;
    if (!attacker || attacker === player) return;

    if (!hasRybnadzor(player.getItemBySlot($EquipmentSlot.CHEST))) return;

    RYBNADZOR_GUARD.set(String(player.stringUuid), {
        tick: event.server.tickCount,
        player: player,
        main: player.mainHandItem.copy(),
        off: player.offHandItem.copy(),
        attacker: attacker,
        stolenMain: 0,
        stolenOff: 0,
        blocked: false,
    });
});

EntityEvents.spawned('minecraft:item', (event) => {
    if (RYBNADZOR_GUARD.size === 0) return;

    const itemEntity = event.entity;
    const dropped = itemEntity.getItem();
    if (!dropped || dropped.isEmpty()) return;

    const tick = event.server.tickCount;

    for (const entry of RYBNADZOR_GUARD.values()) {
        if (entry.tick !== tick) continue;
        const p = entry.player;
        if (!p || !p.isAlive() || p.isRemoved()) continue;
        if (p.level !== itemEntity.level) continue;
        if (p.distanceToEntity(itemEntity) > 4.5) continue;

        // Check offhand first (matches Koboleton priority)
        if (
            !entry.off.isEmpty() &&
            $ItemStack.isSameItemSameComponents(dropped, entry.off) &&
            entry.stolenOff + dropped.count <= entry.off.count
        ) {
            entry.stolenOff += dropped.count;
            entry.blocked = true;
            event.cancel();
            return;
        }

        if (
            !entry.main.isEmpty() &&
            $ItemStack.isSameItemSameComponents(dropped, entry.main) &&
            entry.stolenMain + dropped.count <= entry.main.count
        ) {
            entry.stolenMain += dropped.count;
            entry.blocked = true;
            event.cancel();
            return;
        }
    }
});

ServerEvents.tick((event) => {
    if (RYBNADZOR_GUARD.size === 0) return;

    const server = event.server;
    const tick = server.tickCount;
    const toDelete = [];

    for (const [uuid, entry] of RYBNADZOR_GUARD.entries()) {
        if (tick < entry.tick) continue;
        toDelete.push(uuid);

        const p = entry.player;
        if (!p || !p.isAlive() || p.isRemoved()) continue;

        let triggered = false;

        // Case 1: Cancelled dropped ItemEntity (e.g. Koboleton koboletonstealdrop)
        if (entry.blocked) {
            if (entry.stolenOff > 0) {
                const curOff = p.offHandItem;
                if (
                    curOff.isEmpty() ||
                    ($ItemStack.isSameItemSameComponents(curOff, entry.off) && curOff.count < entry.off.count)
                ) {
                    p.setItemSlot($EquipmentSlot.OFFHAND, entry.off.copy());
                    triggered = true;
                }
            }
            if (entry.stolenMain > 0) {
                const curMain = p.mainHandItem;
                if (
                    curMain.isEmpty() ||
                    ($ItemStack.isSameItemSameComponents(curMain, entry.main) && curMain.count < entry.main.count)
                ) {
                    p.setItemSlot($EquipmentSlot.MAINHAND, entry.main.copy());
                    triggered = true;
                }
            }
        } else if (entry.attacker && entry.attacker.isAlive() && entry.attacker.isLiving()) {
            // Case 2: Fallback for mobs that move a held item directly into their own hand
            const atk = entry.attacker;
            if (!entry.main.isEmpty() && p.mainHandItem.isEmpty()) {
                if ($ItemStack.isSameItemSameComponents(atk.mainHandItem, entry.main)) {
                    atk.setItemSlot($EquipmentSlot.MAINHAND, $ItemStack.EMPTY);
                    p.setItemSlot($EquipmentSlot.MAINHAND, entry.main.copy());
                    triggered = true;
                } else if ($ItemStack.isSameItemSameComponents(atk.offHandItem, entry.main)) {
                    atk.setItemSlot($EquipmentSlot.OFFHAND, $ItemStack.EMPTY);
                    p.setItemSlot($EquipmentSlot.MAINHAND, entry.main.copy());
                    triggered = true;
                }
            }
            if (!entry.off.isEmpty() && p.offHandItem.isEmpty()) {
                if ($ItemStack.isSameItemSameComponents(atk.mainHandItem, entry.off)) {
                    atk.setItemSlot($EquipmentSlot.MAINHAND, $ItemStack.EMPTY);
                    p.setItemSlot($EquipmentSlot.OFFHAND, entry.off.copy());
                    triggered = true;
                } else if ($ItemStack.isSameItemSameComponents(atk.offHandItem, entry.off)) {
                    atk.setItemSlot($EquipmentSlot.OFFHAND, $ItemStack.EMPTY);
                    p.setItemSlot($EquipmentSlot.OFFHAND, entry.off.copy());
                    triggered = true;
                }
            }
        }

        if (triggered) {
            p.inventoryMenu.broadcastChanges();
            const last = RYBNADZOR_LAST_NOTIFY.get(uuid) ?? -100;
            if (tick - last >= 20) {
                RYBNADZOR_LAST_NOTIFY.set(uuid, tick);
                p.setStatusMessage(Text.aqua('Рыбнадзор защитил предмет в руках!'));
                server.runCommandSilent(
                    `playsound minecraft:item.shield.block player ${p.username} ${p.x.toFixed(2)} ${p.y.toFixed(2)} ${p.z.toFixed(2)} 0.8 1.25`
                );
            }
        }
    }

    for (const uuid of toDelete) {
        RYBNADZOR_GUARD.delete(uuid);
    }
});

PlayerEvents.loggedOut((event) => {
    const uuid = String(event.player.stringUuid);
    RYBNADZOR_GUARD.delete(uuid);
    RYBNADZOR_LAST_NOTIFY.delete(uuid);
});
