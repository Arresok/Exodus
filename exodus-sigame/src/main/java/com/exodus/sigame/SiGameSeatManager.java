package com.exodus.sigame;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SiGameSeatManager {
    public static final String TAG_SEAT = "exodus_sigame_seat";
    public static final String TAG_SLOT = "exodus_sigame_slot";

    // slot index -> active ArmorStand seat UUID
    private static final Map<Integer, UUID> ACTIVE_SEAT_BY_SLOT = new ConcurrentHashMap<>();
    // player UUID -> slot index currently seated on
    private static final Map<UUID, Integer> SEATED_SLOT_BY_PLAYER = new ConcurrentHashMap<>();

    private SiGameSeatManager() {}

    public static int getSeatedSlot(ServerPlayer sp) {
        if (sp == null) return -1;
        Entity veh = sp.getVehicle();
        if (veh instanceof ArmorStand stand && stand.getPersistentData().getBoolean(TAG_SEAT)) {
            return stand.getPersistentData().getInt(TAG_SLOT);
        }
        return -1;
    }

    public static boolean sitPlayer(ServerPlayer sp, SiGameArenaData arena, int slot) {
        if (sp == null || arena == null || slot < 0 || slot >= SiGameSession.MAX_SLOTS) return false;
        BlockPos seatPos = arena.getSeatPos(slot);
        if (seatPos == null) return false;
        ServerLevel level = sp.serverLevel();
        if (!arena.getDimension().equals(level.dimension())) return false;

        // Check if another player is actively sitting on this seat
        UUID existingId = ACTIVE_SEAT_BY_SLOT.get(slot);
        if (existingId != null) {
            Entity existing = level.getEntity(existingId);
            if (existing instanceof ArmorStand stand && stand.isAlive() && !stand.getPassengers().isEmpty()) {
                Entity passenger = stand.getFirstPassenger();
                if (passenger instanceof ServerPlayer other && !other.getUUID().equals(sp.getUUID())) {
                    sp.displayClientMessage(Component.literal(
                            "§c[SIGame] Трибуна #" + (slot + 1) + " уже занята: §e" + other.getGameProfile().getName()
                    ), true);
                    return false;
                }
                if (passenger != null && passenger.getUUID().equals(sp.getUUID())) {
                    return true; // already sitting on this exact seat
                }
            }
            if (existing != null && existing.isAlive()) existing.discard();
            ACTIVE_SEAT_BY_SLOT.remove(slot);
        }

        // Dismount from previous seat if any
        if (sp.isPassenger()) {
            Entity prevVeh = sp.getVehicle();
            sp.stopRiding();
            if (prevVeh instanceof ArmorStand prevStand && prevStand.getPersistentData().getBoolean(TAG_SEAT)) {
                ACTIVE_SEAT_BY_SLOT.remove(prevStand.getPersistentData().getInt(TAG_SLOT));
                prevStand.discard();
            }
        }

        ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        if (stand == null) return false;

        Direction lookDir = arena.getScreenFacing().getOpposite();
        float yaw = lookDir.toYRot();
        // Position nicely for stairs/slabs/blocks so player hips rest right on the seat
        double sx = seatPos.getX() + 0.5;
        double sy = seatPos.getY() + 0.35;
        double sz = seatPos.getZ() + 0.5;

        stand.moveTo(sx, sy, sz, yaw, 0.0f);
        stand.setYBodyRot(yaw);
        stand.setYHeadRot(yaw);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setSilent(true);
        stand.setInvulnerable(true);
        stand.setNoBasePlate(true);

        // Apply vanilla private Marker + Small flags cleanly via NBT load
        net.minecraft.nbt.CompoundTag nbt = stand.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        nbt.putBoolean("Marker", true);
        nbt.putBoolean("Small", true);
        stand.load(nbt);
        stand.getPersistentData().putBoolean(TAG_SEAT, true);
        stand.getPersistentData().putInt(TAG_SLOT, slot);

        level.addFreshEntity(stand);
        ACTIVE_SEAT_BY_SLOT.put(slot, stand.getUUID());
        SEATED_SLOT_BY_PLAYER.put(sp.getUUID(), slot);

        sp.setYRot(yaw);
        sp.setYHeadRot(yaw);
        sp.startRiding(stand, true);

        // Auto-assign player to this slot (replaces bot if present, keeps own score if re-sitting)
        SiGameSession session = SiGameManager.session();
        session.assignPlayer(slot, sp.getUUID(), sp.getGameProfile().getName(), false);
        session.setSlotSeated(slot, true);

        sp.displayClientMessage(Component.literal(
                "§b❄ [SIGame] §fТы сел за трибуну §e#" + (slot + 1)
                        + "§f! Жми §a[ПРОБЕЛ] §fчтобы ответить, §7[Shift] чтобы встать."
        ), true);
        return true;
    }

    public static boolean tickCleanup(MinecraftServer server) {
        boolean changed = false;
        SiGameArenaData arena = SiGameArenaData.get(server);
        ServerLevel level = server.getLevel(arena.getDimension());

        var it = ACTIVE_SEAT_BY_SLOT.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            int slot = entry.getKey();
            UUID standId = entry.getValue();
            Entity e = (level != null) ? level.getEntity(standId) : null;
            if (!(e instanceof ArmorStand stand) || !stand.isAlive() || stand.getPassengers().isEmpty()) {
                if (e != null && e.isAlive()) e.discard();
                it.remove();
                SiGameManager.session().setSlotSeated(slot, false);
                changed = true;
            }
        }

        // Clean SEATED_SLOT_BY_PLAYER map
        var pit = SEATED_SLOT_BY_PLAYER.entrySet().iterator();
        while (pit.hasNext()) {
            var pe = pit.next();
            ServerPlayer sp = server.getPlayerList().getPlayer(pe.getKey());
            if (sp == null || getSeatedSlot(sp) != pe.getValue()) {
                SiGameSession.SlotState s = SiGameManager.session().getSlot(pe.getValue());
                if (s != null && pe.getKey().equals(s.playerUuid) && s.seated) {
                    SiGameManager.session().setSlotSeated(pe.getValue(), false);
                    changed = true;
                }
                pit.remove();
            }
        }
        return changed;
    }

    public static void onPlayerLogout(ServerPlayer sp) {
        if (sp == null) return;
        Integer slot = SEATED_SLOT_BY_PLAYER.remove(sp.getUUID());
        if (slot != null) {
            UUID standId = ACTIVE_SEAT_BY_SLOT.remove(slot);
            if (standId != null) {
                Entity e = sp.serverLevel().getEntity(standId);
                if (e != null && e.isAlive()) e.discard();
            }
            SiGameManager.session().setSlotSeated(slot, false);
        }
        Entity veh = sp.getVehicle();
        if (veh instanceof ArmorStand stand && stand.getPersistentData().getBoolean(TAG_SEAT)) {
            stand.discard();
        }
    }

    public static void cleanupAll(MinecraftServer server) {
        SiGameArenaData arena = SiGameArenaData.get(server);
        ServerLevel level = server.getLevel(arena.getDimension());
        for (UUID standId : ACTIVE_SEAT_BY_SLOT.values()) {
            if (level != null) {
                Entity e = level.getEntity(standId);
                if (e != null && e.isAlive()) e.discard();
            }
        }
        ACTIVE_SEAT_BY_SLOT.clear();
        SEATED_SLOT_BY_PLAYER.clear();
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            SiGameManager.session().setSlotSeated(i, false);
        }
    }
}
