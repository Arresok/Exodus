// -----------------------------------------
// Custom TaCZ Gun Enchantment: Зажигательные (exodus:incendiary)
// Ignites entities hit by TaCZ bullets (4s at level I, 8s at level II).
// Runs in EntityHurtByGunEvent$Pre at LOWEST priority so canceled hits
// do not ignite, and lethal hits drop cooked meat like vanilla Flame/Fire Aspect.
// -----------------------------------------

const $TaczIncendiaryPriority = Java.loadClass('net.neoforged.bus.api.EventPriority');
const $TaczEntityHurtByGunPre = Java.loadClass('com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre');

function getIncendiaryLevel(stack) {
    if (!stack || stack.isEmpty()) return 0;
    const enchs = stack.enchantments;
    if (!enchs || enchs.isEmpty()) return 0;
    for (const holder of enchs.keySet()) {
        const keyOpt = holder.unwrapKey();
        if (keyOpt.isPresent() && String(keyOpt.get().location()) === 'exodus:incendiary') {
            return enchs.getLevel(holder);
        }
    }
    return 0;
}

NativeEvents.onEvent($TaczIncendiaryPriority.LOWEST, $TaczEntityHurtByGunPre, (event) => {
    if (!event.getLogicalSide().isServer()) return;
    if (event.isCanceled()) return;

    const target = event.getHurtEntity();
    const attacker = event.getAttacker();
    if (!target || !attacker || target === attacker) return;

    let lvl = getIncendiaryLevel(attacker.mainHandItem);
    if (lvl <= 0) {
        lvl = getIncendiaryLevel(attacker.offHandItem);
    }
    if (lvl <= 0) return;

    target.igniteForSeconds(lvl * 4.0);
});
