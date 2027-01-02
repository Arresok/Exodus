package com.exodus.cs2ui;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active Level-4 beacons with an unobstructed beam so Collapse hazards
 * (meteors, tremors, lightning, sandstorm slowness, crop blight) can check
 * shield protection without scanning chunks. Server/common safe (no client imports).
 */
public final class BeaconShieldManager {
    public static final double SHIELD_RADIUS = 50.0;
    private static final long HEARTBEAT_TTL_TICKS = 200L;

    private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> ACTIVE_BEACONS = new ConcurrentHashMap<>();

    private BeaconShieldManager() {}

    public static void heartbeat(Level level, BlockPos pos) {
        if (level == null || pos == null || level.isClientSide) return;
        Map<BlockPos, Long> byDim = ACTIVE_BEACONS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        byDim.put(pos.immutable(), level.getGameTime());
    }

    public static void remove(Level level, BlockPos pos) {
        if (level == null || pos == null || level.isClientSide) return;
        Map<BlockPos, Long> byDim = ACTIVE_BEACONS.get(level.dimension());
        if (byDim != null) {
            byDim.remove(pos);
            if (byDim.isEmpty()) {
                ACTIVE_BEACONS.remove(level.dimension(), byDim);
            }
        }
    }

    public static void clearAll() {
        ACTIVE_BEACONS.clear();
    }

    public static BlockPos findProtectingBeacon(Level level, double x, double z) {
        if (level == null || level.isClientSide) return null;
        Map<BlockPos, Long> byDim = ACTIVE_BEACONS.get(level.dimension());
        if (byDim == null || byDim.isEmpty()) return null;

        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Long>> it = byDim.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> entry = it.next();
            long lastTick = entry.getValue();
            if (now < lastTick || (now - lastTick) > HEARTBEAT_TTL_TICKS) {
                it.remove();
                continue;
            }
            BlockPos bp = entry.getKey();
            if (Math.abs(x - (bp.getX() + 0.5)) <= SHIELD_RADIUS
                    && Math.abs(z - (bp.getZ() + 0.5)) <= SHIELD_RADIUS) {
                return bp;
            }
        }
        return null;
    }

    public static boolean isProtected(Level level, double x, double z) {
        return findProtectingBeacon(level, x, z) != null;
    }
}
