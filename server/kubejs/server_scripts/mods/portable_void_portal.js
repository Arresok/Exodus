// -----------------------------------------
// Portable Void Portal (kubejs:portable_void_portal)
// Handheld right-click version of javd:portal_block
// -----------------------------------------

const $PVP_TelerportUtils = Java.loadClass('com.unrealdinnerbone.javd.util.TelerportUtils');
const $PVP_JAVDKeys = Java.loadClass('com.unrealdinnerbone.javd.JAVDRegistry$Keys');
const $PVP_Level = Java.loadClass('net.minecraft.world.level.Level');
const $PVP_BlockPos = Java.loadClass('net.minecraft.core.BlockPos');
const $PVP_Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks');

const PORTABLE_VOID_DIM = 'javd:void';

function getLevelById(server, dimId) {
    let found = null;
    server.getAllLevels().forEach((lvl) => {
        if (String(lvl.dimension) === dimId) found = lvl;
    });
    return found;
}

function playVoidPortalFx(server, playerName) {
    server.runCommandSilent(
        `execute as ${playerName} at @s run playsound minecraft:entity.enderman.teleport player @s ~ ~ ~ 0.9 1.1`
    );
    server.runCommandSilent(
        `execute as ${playerName} at @s run particle minecraft:portal ~ ~1 ~ 0.4 0.7 0.4 0.1 30`
    );
}

ServerEvents.recipes((event) => {
    event
        .shaped('kubejs:portable_void_portal', ['AEA', 'EPE', 'AEA'], {
            P: 'javd:portal_block',
            E: 'minecraft:ender_pearl',
            A: 'minecraft:amethyst_shard',
        })
        .id('kubejs:shaped/portable_void_portal');
});

ItemEvents.rightClicked('kubejs:portable_void_portal', (event) => {
    const player = event.player;
    const server = event.server;
    if (!player || !server) return;
    if (player.cooldowns.isOnCooldown(event.item.item)) return;

    const curDim = String(event.level.dimension);
    const data = player.persistentData;
    const name = player.username;

    // Case A — Inside javd:void + Crouching: bind/update arrival point
    if (curDim === PORTABLE_VOID_DIM && player.isCrouching()) {
        const px = Number(player.getX());
        const py = Number(player.getY());
        const pz = Number(player.getZ());
        data.putBoolean('pvp_void_set', true);
        data.putDouble('pvp_void_x', px);
        data.putDouble('pvp_void_y', py);
        data.putDouble('pvp_void_z', pz);
        data.putFloat('pvp_void_yaw', Number(player.getYRot()));
        data.putFloat('pvp_void_pitch', Number(player.getXRot()));
        player.displayClientMessage(
            Text.lightPurple(
                `Точка прибытия в Пустоте сохранена (${Math.floor(px)}, ${Math.floor(py)}, ${Math.floor(pz)})`
            ),
            true
        );
        server.runCommandSilent(
            `execute as ${name} at @s run playsound minecraft:block.respawn_anchor.set_spawn player @s ~ ~ ~ 0.8 1.2`
        );
        player.addItemCooldown('kubejs:portable_void_portal', 20);
        event.cancel();
        return;
    }

    // Case B — Inside javd:void (normal right-click): return back
    if (curDim === PORTABLE_VOID_DIM) {
        player.stopRiding();
        if (data.getBoolean('pvp_ret_set')) {
            const retDim = String(data.getString('pvp_ret_dim'));
            const rx = data.getDouble('pvp_ret_x');
            const ry = data.getDouble('pvp_ret_y');
            const rz = data.getDouble('pvp_ret_z');
            const ryaw = data.getFloat('pvp_ret_yaw');
            const rpitch = data.getFloat('pvp_ret_pitch');
            if (getLevelById(server, retDim)) {
                server.runCommandSilent(
                    `execute in ${retDim} run tp ${name} ${rx.toFixed(3)} ${ry.toFixed(3)} ${rz.toFixed(3)} ${ryaw.toFixed(1)} ${rpitch.toFixed(1)}`
                );
                player.resetFallDistance();
                playVoidPortalFx(server, name);
                player.displayClientMessage(Text.aqua('Возврат из Пустоты...'), true);
                player.addItemCooldown('kubejs:portable_void_portal', 40);
                event.cancel();
                return;
            }
        }
        // Fallback when no saved return point exists
        $PVP_TelerportUtils.teleport(player, $PVP_Level.OVERWORLD, player.blockPosition(), false);
        player.resetFallDistance();
        playVoidPortalFx(server, name);
        player.displayClientMessage(Text.aqua('Возврат в Обычный мир...'), true);
        player.addItemCooldown('kubejs:portable_void_portal', 40);
        event.cancel();
        return;
    }

    // Case C — Outside javd:void: save return point and teleport to Void
    player.stopRiding();
    data.putBoolean('pvp_ret_set', true);
    data.putString('pvp_ret_dim', curDim);
    data.putDouble('pvp_ret_x', Number(player.getX()));
    data.putDouble('pvp_ret_y', Number(player.getY()));
    data.putDouble('pvp_ret_z', Number(player.getZ()));
    data.putFloat('pvp_ret_yaw', Number(player.getYRot()));
    data.putFloat('pvp_ret_pitch', Number(player.getXRot()));

    if (data.getBoolean('pvp_void_set')) {
        const voidLevel = getLevelById(server, PORTABLE_VOID_DIM);
        if (voidLevel) {
            const vx = data.getDouble('pvp_void_x');
            const vy = data.getDouble('pvp_void_y');
            const vz = data.getDouble('pvp_void_z');
            const vyaw = data.getFloat('pvp_void_yaw');
            const vpitch = data.getFloat('pvp_void_pitch');

            // Safety floor check
            const floorPos = new $PVP_BlockPos(Math.floor(vx), Math.floor(vy) - 1, Math.floor(vz));
            if (
                voidLevel.getBlockState(floorPos).isAir() &&
                voidLevel.getBlockState(floorPos.below()).isAir()
            ) {
                voidLevel.setBlockAndUpdate(floorPos, $PVP_Blocks.STONE.defaultBlockState());
            }

            server.runCommandSilent(
                `execute in ${PORTABLE_VOID_DIM} run tp ${name} ${vx.toFixed(3)} ${vy.toFixed(3)} ${vz.toFixed(3)} ${vyaw.toFixed(1)} ${vpitch.toFixed(1)}`
            );
            player.resetFallDistance();
            playVoidPortalFx(server, name);
            player.displayClientMessage(Text.lightPurple('Телепортация в Пустоту...'), true);
            player.addItemCooldown('kubejs:portable_void_portal', 40);
            event.cancel();
            return;
        }
    }

    // First time (no saved Void anchor yet)
    $PVP_TelerportUtils.teleport(player, $PVP_JAVDKeys.LEVEL, player.blockPosition(), true);
    if (String(player.level.dimension) === PORTABLE_VOID_DIM) {
        data.putBoolean('pvp_void_set', true);
        data.putDouble('pvp_void_x', Number(player.getX()));
        data.putDouble('pvp_void_y', Number(player.getY()));
        data.putDouble('pvp_void_z', Number(player.getZ()));
        data.putFloat('pvp_void_yaw', Number(player.getYRot()));
        data.putFloat('pvp_void_pitch', Number(player.getXRot()));
    }
    player.resetFallDistance();
    playVoidPortalFx(server, name);
    player.displayClientMessage(
        Text.lightPurple('Телепортация в Пустоту... (Shift+ПКМ здесь — задать точку входа)'),
        true
    );
    player.addItemCooldown('kubejs:portable_void_portal', 40);
    event.cancel();
});
