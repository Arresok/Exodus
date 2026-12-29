package com.exodus.cs2ui;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoidPortalManager {
    public static final ResourceKey<Level> JAVD_VOID_KEY =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("javd", "void"));
    public static final ResourceLocation JAVD_PORTAL_BLOCK_ID =
            ResourceLocation.fromNamespaceAndPath("javd", "portal_block");
    public static final ResourceLocation PORTABLE_VOID_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath("kubejs", "portable_void_portal");

    private static final String TAG_UNLOCKED = "voidPortalUnlocked";
    private static final long COOLDOWN_MS = 2000L;
    private static final Map<UUID, Long> LAST_USE_MS = new ConcurrentHashMap<>();

    private VoidPortalManager() {}

    public static boolean isUnlocked(ServerPlayer player) {
        return PlayerCS2Data.getOrCreate(player).getBoolean(TAG_UNLOCKED);
    }

    private static boolean hasItemInInventory(ServerPlayer player, ResourceLocation itemId) {
        Inventory inv = player.getInventory();
        for (ItemStack s : inv.items) {
            if (!s.isEmpty() && itemId.equals(BuiltInRegistries.ITEM.getKey(s.getItem()))) return true;
        }
        for (ItemStack s : inv.offhand) {
            if (!s.isEmpty() && itemId.equals(BuiltInRegistries.ITEM.getKey(s.getItem()))) return true;
        }
        for (ItemStack s : inv.armor) {
            if (!s.isEmpty() && itemId.equals(BuiltInRegistries.ITEM.getKey(s.getItem()))) return true;
        }
        return false;
    }

    private static CompoundTag readKubeJSPersistentData(ServerPlayer player) {
        try {
            Object raw = player.getClass().getMethod("kjs$getRawPersistentData").invoke(player);
            if (raw instanceof CompoundTag ct) {
                return ct;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean migrateLegacyKubeJSData(ServerPlayer player) {
        CompoundTag kjs = readKubeJSPersistentData(player);
        if (kjs == null || !kjs.getBoolean("pvp_void_set")) {
            return false;
        }
        CompoundTag target = player.getPersistentData();
        if (!target.getBoolean("pvp_void_set")) {
            target.putBoolean("pvp_void_set", true);
            target.putDouble("pvp_void_x", kjs.getDouble("pvp_void_x"));
            target.putDouble("pvp_void_y", kjs.getDouble("pvp_void_y"));
            target.putDouble("pvp_void_z", kjs.getDouble("pvp_void_z"));
            target.putFloat("pvp_void_yaw", kjs.getFloat("pvp_void_yaw"));
            target.putFloat("pvp_void_pitch", kjs.getFloat("pvp_void_pitch"));
        }
        if (kjs.getBoolean("pvp_ret_set") && !target.getBoolean("pvp_ret_set")) {
            target.putBoolean("pvp_ret_set", true);
            target.putString("pvp_ret_dim", kjs.getString("pvp_ret_dim"));
            target.putDouble("pvp_ret_x", kjs.getDouble("pvp_ret_x"));
            target.putDouble("pvp_ret_y", kjs.getDouble("pvp_ret_y"));
            target.putDouble("pvp_ret_z", kjs.getDouble("pvp_ret_z"));
            target.putFloat("pvp_ret_yaw", kjs.getFloat("pvp_ret_yaw"));
            target.putFloat("pvp_ret_pitch", kjs.getFloat("pvp_ret_pitch"));
        }
        return true;
    }

    public static boolean checkAndSyncUnlock(ServerPlayer player, boolean announce) {
        boolean migratedLegacy = migrateLegacyKubeJSData(player);
        if (isUnlocked(player)) return false;

        boolean unlockedNow = hasItemInInventory(player, PORTABLE_VOID_ITEM_ID);
        if (!unlockedNow) {
            Item pvpItem = BuiltInRegistries.ITEM.getOptional(PORTABLE_VOID_ITEM_ID).orElse(null);
            if (pvpItem != null && player.getStats().getValue(Stats.ITEM_CRAFTED.get(pvpItem)) > 0) {
                unlockedNow = true;
            }
        }
        if (!unlockedNow && (migratedLegacy || player.getPersistentData().getBoolean("pvp_void_set"))) {
            unlockedNow = true;
        }
        if (!unlockedNow && player.serverLevel().dimension().equals(JAVD_VOID_KEY)) {
            unlockedNow = true;
        }

        if (unlockedNow) {
            PlayerCS2Data.getOrCreate(player).putBoolean(TAG_UNLOCKED, true);
            if (announce) {
                player.sendSystemMessage(Component.literal("§d✦ [Void] §fПортал в Пустоту добавлен в левое меню инвентаря!"));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.15f);
            }
            return true;
        }
        return false;
    }

    public static void unlockDirectly(ServerPlayer player, boolean announce) {
        boolean wasUnlocked = isUnlocked(player);
        PlayerCS2Data.getOrCreate(player).putBoolean(TAG_UNLOCKED, true);
        if (!wasUnlocked && announce) {
            player.sendSystemMessage(Component.literal("§d✦ [Void] §fПортал в Пустоту добавлен в левое меню инвентаря!"));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.15f);
        }
        if (!wasUnlocked) {
            ModNetworking.sendSync(player, false, "");
        }
    }

    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack crafted = event.getCrafting();
        if (crafted.isEmpty()) return;
        if (PORTABLE_VOID_ITEM_ID.equals(BuiltInRegistries.ITEM.getKey(crafted.getItem()))) {
            unlockDirectly(sp, true);
        }
    }

    public static void onEntityPlaceBlock(BlockEvent.EntityPlaceEvent event) {
        Block placed = event.getPlacedBlock().getBlock();
        if (JAVD_PORTAL_BLOCK_ID.equals(BuiltInRegistries.BLOCK.getKey(placed))) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.literal("§cУстановка портального блока отключена! Скрафтите из него Портативный портал в Пустоту."),
                        true
                );
            }
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack held = event.getItemStack();
        if (!held.isEmpty() && JAVD_PORTAL_BLOCK_ID.equals(BuiltInRegistries.ITEM.getKey(held.getItem()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            if (event.getEntity() instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.literal("§cУстановка портального блока отключена! Скрафтите из него Портативный портал в Пустоту."),
                        true
                );
            }
            return;
        }

        Block clicked = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (JAVD_PORTAL_BLOCK_ID.equals(BuiltInRegistries.BLOCK.getKey(clicked))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getLevel() instanceof ServerLevel sl && event.getEntity() instanceof ServerPlayer sp) {
                if (sl.dimension().equals(JAVD_VOID_KEY)) {
                    sl.setBlockAndUpdate(event.getPos(), Blocks.SMOOTH_STONE.defaultBlockState());
                } else {
                    sl.setBlockAndUpdate(event.getPos(), Blocks.AIR.defaultBlockState());
                    Item portalItem = BuiltInRegistries.ITEM.getOptional(JAVD_PORTAL_BLOCK_ID).orElse(null);
                    if (portalItem != null) {
                        ItemStack drop = new ItemStack(portalItem, 1);
                        if (!sp.getInventory().add(drop)) {
                            sp.drop(drop, false);
                        }
                    }
                }
                sp.displayClientMessage(
                        Component.literal("§d[Void] §fПортальный блок удалён. Используйте Портативный портал или кнопку в левом меню."),
                        true
                );
            }
        }
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        if (PORTABLE_VOID_ITEM_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getEntity() instanceof ServerPlayer sp) {
                unlockDirectly(sp, false);
                handlePortalAction(sp, sp.isCrouching());
            }
        }
    }

    public static void copyOnClone(ServerPlayer oldSp, ServerPlayer newSp) {
        CompoundTag oldP = oldSp.getPersistentData();
        CompoundTag newP = newSp.getPersistentData();

        if (oldP.getBoolean("pvp_void_set")) {
            newP.putBoolean("pvp_void_set", true);
            newP.putDouble("pvp_void_x", oldP.getDouble("pvp_void_x"));
            newP.putDouble("pvp_void_y", oldP.getDouble("pvp_void_y"));
            newP.putDouble("pvp_void_z", oldP.getDouble("pvp_void_z"));
            newP.putFloat("pvp_void_yaw", oldP.getFloat("pvp_void_yaw"));
            newP.putFloat("pvp_void_pitch", oldP.getFloat("pvp_void_pitch"));
        }
        if (oldP.getBoolean("pvp_ret_set")) {
            newP.putBoolean("pvp_ret_set", true);
            newP.putString("pvp_ret_dim", oldP.getString("pvp_ret_dim"));
            newP.putDouble("pvp_ret_x", oldP.getDouble("pvp_ret_x"));
            newP.putDouble("pvp_ret_y", oldP.getDouble("pvp_ret_y"));
            newP.putDouble("pvp_ret_z", oldP.getDouble("pvp_ret_z"));
            newP.putFloat("pvp_ret_yaw", oldP.getFloat("pvp_ret_yaw"));
            newP.putFloat("pvp_ret_pitch", oldP.getFloat("pvp_ret_pitch"));
        }
        if (isUnlocked(oldSp)) {
            PlayerCS2Data.getOrCreate(newSp).putBoolean(TAG_UNLOCKED, true);
        }
    }

    public static void onPlayerLogout(ServerPlayer sp) {
        LAST_USE_MS.remove(sp.getUUID());
    }

    public static void handlePortalAction(ServerPlayer sp, boolean bindAnchor) {
        long now = System.currentTimeMillis();
        Long last = LAST_USE_MS.get(sp.getUUID());
        if (last != null && now - last < COOLDOWN_MS) {
            return;
        }
        if (!isUnlocked(sp) && !checkAndSyncUnlock(sp, false)) {
            sp.displayClientMessage(Component.literal("§cСначала скрафтите Портативный портал в Пустоту!"), true);
            return;
        }
        LAST_USE_MS.put(sp.getUUID(), now);

        CompoundTag data = sp.getPersistentData();
        boolean inVoid = sp.serverLevel().dimension().equals(JAVD_VOID_KEY);

        // Case A: Inside Void + bind anchor (Shift+click)
        if (inVoid && bindAnchor) {
            double px = sp.getX();
            double py = sp.getY();
            double pz = sp.getZ();
            data.putBoolean("pvp_void_set", true);
            data.putDouble("pvp_void_x", px);
            data.putDouble("pvp_void_y", py);
            data.putDouble("pvp_void_z", pz);
            data.putFloat("pvp_void_yaw", sp.getYRot());
            data.putFloat("pvp_void_pitch", sp.getXRot());
            sp.serverLevel().playSound(null, px, py, pz,
                    SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.8f, 1.2f);
            sp.displayClientMessage(Component.literal(
                    "§dТочка прибытия в Пустоте сохранена (" + (int) Math.floor(px) + ", " + (int) Math.floor(py) + ", " + (int) Math.floor(pz) + ")"
            ), true);
            return;
        }

        // Case B: Inside Void -> Return back
        if (inVoid) {
            sp.stopRiding();
            if (data.getBoolean("pvp_ret_set")) {
                ResourceLocation dimRl = ResourceLocation.tryParse(data.getString("pvp_ret_dim"));
                if (dimRl != null) {
                    ServerLevel retLevel = sp.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimRl));
                    if (retLevel != null) {
                        double rx = data.getDouble("pvp_ret_x");
                        double ry = data.getDouble("pvp_ret_y");
                        double rz = data.getDouble("pvp_ret_z");
                        float ryaw = data.getFloat("pvp_ret_yaw");
                        float rpitch = data.getFloat("pvp_ret_pitch");
                        if (ry >= retLevel.getMinBuildHeight() + 1) {
                            sp.teleportTo(retLevel, rx, ry, rz, ryaw, rpitch);
                            sp.resetFallDistance();
                            playFx(sp);
                            sp.displayClientMessage(Component.literal("§bВозврат из Пустоты..."), true);
                            return;
                        }
                    }
                }
            }
            // Safe fallback to Overworld spawn surface
            ServerLevel ow = sp.server.overworld();
            BlockPos spawn = ow.getSharedSpawnPos();
            ow.getChunk(spawn.getX() >> 4, spawn.getZ() >> 4);
            int y = Math.max(ow.getMinBuildHeight() + 5,
                    ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()));
            BlockPos floor = new BlockPos(spawn.getX(), y - 1, spawn.getZ());
            if (ow.getBlockState(floor).isAir()) {
                ow.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            }
            sp.teleportTo(ow, spawn.getX() + 0.5, y + 0.1, spawn.getZ() + 0.5, sp.getYRot(), sp.getXRot());
            sp.resetFallDistance();
            playFx(sp);
            sp.displayClientMessage(Component.literal("§bВозврат на спавн Обычного мира..."), true);
            return;
        }

        // Case C: Outside Void -> Save return point & teleport to Void
        ServerLevel voidLevel = sp.server.getLevel(JAVD_VOID_KEY);
        if (voidLevel == null) {
            sp.displayClientMessage(Component.literal("§cИзмерение Пустоты недоступно!"), true);
            return;
        }

        sp.stopRiding();
        data.putBoolean("pvp_ret_set", true);
        data.putString("pvp_ret_dim", sp.serverLevel().dimension().location().toString());
        data.putDouble("pvp_ret_x", sp.getX());
        data.putDouble("pvp_ret_y", sp.getY());
        data.putDouble("pvp_ret_z", sp.getZ());
        data.putFloat("pvp_ret_yaw", sp.getYRot());
        data.putFloat("pvp_ret_pitch", sp.getXRot());

        double vx;
        double vy;
        double vz;
        float vyaw;
        float vpitch;

        if (data.getBoolean("pvp_void_set")) {
            vx = data.getDouble("pvp_void_x");
            vy = data.getDouble("pvp_void_y");
            vz = data.getDouble("pvp_void_z");
            vyaw = data.getFloat("pvp_void_yaw");
            vpitch = data.getFloat("pvp_void_pitch");

            int fx = (int) Math.floor(vx);
            int fy = (int) Math.floor(vy);
            int fz = (int) Math.floor(vz);
            voidLevel.getChunk(fx >> 4, fz >> 4);
            BlockPos floorPos = new BlockPos(fx, fy - 1, fz);
            if (voidLevel.getBlockState(floorPos).isAir() && voidLevel.getBlockState(floorPos.below()).isAir()) {
                voidLevel.setBlockAndUpdate(floorPos, Blocks.SMOOTH_STONE.defaultBlockState());
            }
        } else {
            int tx = sp.getBlockX();
            int ty = 64;
            int tz = sp.getBlockZ();
            voidLevel.getChunk(tx >> 4, tz >> 4);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = new BlockPos(tx + dx, ty - 1, tz + dz);
                    if (voidLevel.getBlockState(p).isAir()) {
                        voidLevel.setBlockAndUpdate(p, Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                }
            }
            BlockPos head1 = new BlockPos(tx, ty, tz);
            BlockPos head2 = new BlockPos(tx, ty + 1, tz);
            if (!voidLevel.getBlockState(head1).isAir()) {
                voidLevel.setBlockAndUpdate(head1, Blocks.AIR.defaultBlockState());
            }
            if (!voidLevel.getBlockState(head2).isAir()) {
                voidLevel.setBlockAndUpdate(head2, Blocks.AIR.defaultBlockState());
            }

            vx = tx + 0.5;
            vy = ty + 0.05;
            vz = tz + 0.5;
            vyaw = sp.getYRot();
            vpitch = sp.getXRot();

            data.putBoolean("pvp_void_set", true);
            data.putDouble("pvp_void_x", vx);
            data.putDouble("pvp_void_y", vy);
            data.putDouble("pvp_void_z", vz);
            data.putFloat("pvp_void_yaw", vyaw);
            data.putFloat("pvp_void_pitch", vpitch);
        }

        // Remove any pre-existing buggy javd:portal_block near the arrival platform
        int cx = (int) Math.floor(vx);
        int cy = (int) Math.floor(vy);
        int cz = (int) Math.floor(vz);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos check = new BlockPos(cx + dx, cy + dy, cz + dz);
                    if (JAVD_PORTAL_BLOCK_ID.equals(BuiltInRegistries.BLOCK.getKey(voidLevel.getBlockState(check).getBlock()))) {
                        voidLevel.setBlockAndUpdate(check, Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                }
            }
        }

        sp.teleportTo(voidLevel, vx, vy, vz, vyaw, vpitch);
        sp.resetFallDistance();
        playFx(sp);
        sp.displayClientMessage(
                Component.literal("§dТелепортация в Пустоту... §7(Shift+клик в Пустоте — задать точку входа)"),
                true
        );
    }

    private static void playFx(ServerPlayer sp) {
        ServerLevel lvl = sp.serverLevel();
        lvl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9f, 1.1f);
        lvl.sendParticles(ParticleTypes.PORTAL,
                sp.getX(), sp.getY() + 1.0, sp.getZ(), 30, 0.4, 0.7, 0.4, 0.1);
    }
}
