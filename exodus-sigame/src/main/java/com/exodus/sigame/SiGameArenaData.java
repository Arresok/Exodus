package com.exodus.sigame;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SiGameArenaData extends SavedData {
    private static final String DATA_NAME = "exodus_sigame_arena";

    private boolean screenConfigured = false;
    private ResourceKey<Level> dimension = Level.OVERWORLD;
    private BlockPos screenPos1 = BlockPos.ZERO;
    private BlockPos screenPos2 = BlockPos.ZERO;
    private Direction screenFacing = Direction.SOUTH;
    private final BlockPos[] buttonPositions = new BlockPos[SiGameSession.MAX_SLOTS];
    private final BlockPos[] lampPositions = new BlockPos[SiGameSession.MAX_SLOTS];
    private final BlockPos[] seatPositions = new BlockPos[SiGameSession.MAX_SLOTS];
    private BlockPos hostPos = null;
    private final Map<UUID, Long> rewardCooldowns = new ConcurrentHashMap<>();
    private transient int lastLitMask = -1;
    private transient long revision = 1L;

    public SiGameArenaData() {}

    public long getRevision() { return revision; }

    public static SiGameArenaData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(SiGameArenaData::new, SiGameArenaData::load, null),
                DATA_NAME
        );
    }

    private static SiGameArenaData load(CompoundTag tag, HolderLookup.Provider registries) {
        SiGameArenaData data = new SiGameArenaData();
        data.screenConfigured = tag.getBoolean("screenConfigured");
        String dimStr = tag.getString("dimension");
        if (!dimStr.isBlank()) {
            ResourceLocation rl = ResourceLocation.tryParse(dimStr);
            if (rl != null) {
                data.dimension = ResourceKey.create(Registries.DIMENSION, rl);
            }
        }
        NbtUtils.readBlockPos(tag, "screenPos1").ifPresent(p -> data.screenPos1 = p);
        NbtUtils.readBlockPos(tag, "screenPos2").ifPresent(p -> data.screenPos2 = p);
        String face = tag.getString("screenFacing");
        Direction d = Direction.byName(face);
        if (d != null && d.getAxis().isHorizontal()) {
            data.screenFacing = d;
        }
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            final int slot = i;
            if (tag.contains("btn_" + i, Tag.TAG_INT_ARRAY)) {
                NbtUtils.readBlockPos(tag, "btn_" + i).ifPresent(p -> data.buttonPositions[slot] = p);
            }
            if (tag.contains("lamp_" + i, Tag.TAG_INT_ARRAY)) {
                NbtUtils.readBlockPos(tag, "lamp_" + i).ifPresent(p -> data.lampPositions[slot] = p);
            }
            if (tag.contains("seat_" + i, Tag.TAG_INT_ARRAY)) {
                NbtUtils.readBlockPos(tag, "seat_" + i).ifPresent(p -> data.seatPositions[slot] = p);
            }
        }
        if (tag.contains("hostPos", Tag.TAG_INT_ARRAY)) {
            NbtUtils.readBlockPos(tag, "hostPos").ifPresent(p -> data.hostPos = p);
        }
        if (tag.contains("rewardCooldowns", Tag.TAG_COMPOUND)) {
            CompoundTag cdTag = tag.getCompound("rewardCooldowns");
            for (String key : cdTag.getAllKeys()) {
                try {
                    UUID uuid = UUID.fromString(key);
                    data.rewardCooldowns.put(uuid, cdTag.getLong(key));
                } catch (Throwable ignored) {}
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("screenConfigured", screenConfigured);
        tag.putString("dimension", dimension.location().toString());
        tag.put("screenPos1", NbtUtils.writeBlockPos(screenPos1));
        tag.put("screenPos2", NbtUtils.writeBlockPos(screenPos2));
        tag.putString("screenFacing", screenFacing.getName());
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            if (buttonPositions[i] != null) tag.put("btn_" + i, NbtUtils.writeBlockPos(buttonPositions[i]));
            if (lampPositions[i] != null) tag.put("lamp_" + i, NbtUtils.writeBlockPos(lampPositions[i]));
            if (seatPositions[i] != null) tag.put("seat_" + i, NbtUtils.writeBlockPos(seatPositions[i]));
        }
        if (hostPos != null) tag.put("hostPos", NbtUtils.writeBlockPos(hostPos));
        CompoundTag cdTag = new CompoundTag();
        for (Map.Entry<UUID, Long> e : rewardCooldowns.entrySet()) {
            cdTag.putLong(e.getKey().toString(), e.getValue());
        }
        tag.put("rewardCooldowns", cdTag);
        return tag;
    }

    public boolean isScreenConfigured() { return screenConfigured; }
    public ResourceKey<Level> getDimension() { return dimension; }
    public BlockPos getScreenPos1() { return screenPos1; }
    public BlockPos getScreenPos2() { return screenPos2; }
    public Direction getScreenFacing() { return screenFacing; }
    public BlockPos getHostPos() { return hostPos; }
    public BlockPos getButtonPos(int slot) { return (slot >= 0 && slot < SiGameSession.MAX_SLOTS) ? buttonPositions[slot] : null; }
    public BlockPos getLampPos(int slot) { return (slot >= 0 && slot < SiGameSession.MAX_SLOTS) ? lampPositions[slot] : null; }
    public BlockPos getSeatPos(int slot) { return (slot >= 0 && slot < SiGameSession.MAX_SLOTS) ? seatPositions[slot] : null; }

    public void setScreenPos1(ResourceKey<Level> dim, BlockPos pos) {
        this.dimension = dim;
        this.screenPos1 = pos.immutable();
        if (!screenPos2.equals(BlockPos.ZERO) || screenConfigured) {
            this.screenConfigured = true;
        }
        revision++;
        setDirty();
    }

    public void setScreenPos2(ResourceKey<Level> dim, BlockPos pos) {
        this.dimension = dim;
        this.screenPos2 = pos.immutable();
        this.screenConfigured = true;
        revision++;
        setDirty();
    }

    public void setScreenFacing(Direction facing) {
        if (facing != null && facing.getAxis().isHorizontal()) {
            this.screenFacing = facing;
            revision++;
            setDirty();
        }
    }

    public void setScreen(ResourceKey<Level> dim, BlockPos p1, BlockPos p2, Direction facing) {
        this.dimension = dim;
        this.screenPos1 = p1.immutable();
        this.screenPos2 = p2.immutable();
        if (facing != null && facing.getAxis().isHorizontal()) {
            this.screenFacing = facing;
        }
        this.screenConfigured = true;
        revision++;
        setDirty();
    }

    public void setButtonPos(int slot, BlockPos pos) {
        if (slot < 0 || slot >= SiGameSession.MAX_SLOTS) return;
        this.buttonPositions[slot] = pos == null ? null : pos.immutable();
        revision++;
        setDirty();
    }

    public void setLampPos(int slot, BlockPos pos) {
        if (slot < 0 || slot >= SiGameSession.MAX_SLOTS) return;
        this.lampPositions[slot] = pos == null ? null : pos.immutable();
        this.lastLitMask = -1;
        revision++;
        setDirty();
    }

    public void setSeatPos(int slot, BlockPos pos) {
        if (slot < 0 || slot >= SiGameSession.MAX_SLOTS) return;
        this.seatPositions[slot] = pos == null ? null : pos.immutable();
        revision++;
        setDirty();
    }

    public void setHostPos(BlockPos pos) {
        this.hostPos = pos == null ? null : pos.immutable();
        revision++;
        setDirty();
    }

    public long getLastRewardMs(UUID uuid) {
        if (uuid == null) return 0L;
        return rewardCooldowns.getOrDefault(uuid, 0L);
    }

    public void recordRewardNow(UUID uuid, long nowMs) {
        if (uuid == null) return;
        rewardCooldowns.put(uuid, nowMs);
        setDirty();
    }

    public int findButtonSlot(ResourceKey<Level> dim, BlockPos clickedPos) {
        if (clickedPos == null || !dimension.equals(dim)) return -1;
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            if (clickedPos.equals(buttonPositions[i])) return i;
        }
        return -1;
    }

    public int findSeatSlot(ResourceKey<Level> dim, BlockPos clickedPos) {
        if (clickedPos == null || !dimension.equals(dim)) return -1;
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            if (clickedPos.equals(seatPositions[i])) return i;
        }
        return -1;
    }

    public boolean isProtectedArenaBlock(ResourceKey<Level> dim, BlockPos pos) {
        if (pos == null || !dimension.equals(dim)) return false;
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            if (pos.equals(buttonPositions[i]) || pos.equals(lampPositions[i]) || pos.equals(seatPositions[i])) {
                return true;
            }
        }
        if (screenConfigured) {
            int minX = Math.min(screenPos1.getX(), screenPos2.getX());
            int maxX = Math.max(screenPos1.getX(), screenPos2.getX());
            int minY = Math.min(screenPos1.getY(), screenPos2.getY());
            int maxY = Math.max(screenPos1.getY(), screenPos2.getY());
            int minZ = Math.min(screenPos1.getZ(), screenPos2.getZ());
            int maxZ = Math.max(screenPos1.getZ(), screenPos2.getZ());
            if (pos.getX() >= minX && pos.getX() <= maxX
                    && pos.getY() >= minY && pos.getY() <= maxY
                    && pos.getZ() >= minZ && pos.getZ() <= maxZ) {
                return true;
            }
        }
        return false;
    }

    public void updateLamps(MinecraftServer server, int activeBuzzerSlot, boolean allLitOnPodium) {
        int desiredMask = allLitOnPodium
                ? ((1 << SiGameSession.MAX_SLOTS) - 1)
                : ((activeBuzzerSlot >= 0 && activeBuzzerSlot < SiGameSession.MAX_SLOTS) ? (1 << activeBuzzerSlot) : 0);
        if (desiredMask == lastLitMask) return;
        ServerLevel level = server.getLevel(dimension);
        if (level == null) return;
        boolean allLoaded = true;
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            BlockPos lp = lampPositions[i];
            if (lp == null) continue;
            if (!level.isLoaded(lp)) {
                allLoaded = false;
                continue;
            }
            BlockState st = level.getBlockState(lp);
            if (st.hasProperty(BlockStateProperties.LIT)) {
                boolean shouldLit = (desiredMask & (1 << i)) != 0;
                if (st.getValue(BlockStateProperties.LIT) != shouldLit) {
                    level.setBlock(lp, st.setValue(BlockStateProperties.LIT, shouldLit), 3);
                }
            }
        }
        if (allLoaded) {
            lastLitMask = desiredMask;
        }
    }

    public BlockPos getScreenCenter() {
        int cx = (screenPos1.getX() + screenPos2.getX()) / 2;
        int cy = (screenPos1.getY() + screenPos2.getY()) / 2;
        int cz = (screenPos1.getZ() + screenPos2.getZ()) / 2;
        return new BlockPos(cx, cy, cz);
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("configured", screenConfigured);
        o.addProperty("dim", dimension.location().toString());
        o.addProperty("x1", Math.min(screenPos1.getX(), screenPos2.getX()));
        o.addProperty("y1", Math.min(screenPos1.getY(), screenPos2.getY()));
        o.addProperty("z1", Math.min(screenPos1.getZ(), screenPos2.getZ()));
        o.addProperty("x2", Math.max(screenPos1.getX(), screenPos2.getX()));
        o.addProperty("y2", Math.max(screenPos1.getY(), screenPos2.getY()));
        o.addProperty("z2", Math.max(screenPos1.getZ(), screenPos2.getZ()));
        o.addProperty("facing", screenFacing.getName());

        JsonArray btns = new JsonArray();
        JsonArray lamps = new JsonArray();
        JsonArray seats = new JsonArray();
        for (int i = 0; i < SiGameSession.MAX_SLOTS; i++) {
            btns.add(buttonPositions[i] == null ? "" : formatPos(buttonPositions[i]));
            lamps.add(lampPositions[i] == null ? "" : formatPos(lampPositions[i]));
            seats.add(seatPositions[i] == null ? "" : formatPos(seatPositions[i]));
        }
        o.add("buttons", btns);
        o.add("lamps", lamps);
        o.add("seats", seats);
        return o;
    }

    private static String formatPos(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }
}
