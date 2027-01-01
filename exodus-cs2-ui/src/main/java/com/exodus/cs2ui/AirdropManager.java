package com.exodus.cs2ui;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class AirdropManager {
    public static final String TAG_AIRDROP_GUARD = "exodus_airdrop_guard";
    public static final String TAG_AIRDROP_BOSS = "exodus_airdrop_boss";

    private static final int AUTO_INTERVAL_TICKS = 108_000; // 90 minutes (in server ticks)
    private static final long MANUAL_COOLDOWN_MS = 20L * 60L * 1000L; // 20 min
    private static final long LOCKED_LIFETIME_MS = 15L * 60L * 1000L; // 15 min
    private static final long UNLOCKED_LIFETIME_MS = 5L * 60L * 1000L; // 5 min

    private static final double LEASH_SOFT_DIST = 14.0;
    private static final double LEASH_HARD_DIST = 22.0;
    private static final double LEASH_MAX_Y_DIFF = 10.0;

    private static final class ActiveAirdrop {
        final ResourceKey<Level> dim;
        final BlockPos cratePos;
        final Set<BlockPos> protectedBlocks = new HashSet<>();
        final Map<BlockPos, BlockState> originalPadBlocks = new LinkedHashMap<>();
        final Set<UUID> guardIds = new HashSet<>();
        final Map<UUID, Integer> missingGuardTicks = new HashMap<>();
        final Set<UUID> participants = new HashSet<>();
        final ServerBossEvent bossBar;
        int wave = 1;
        int waveTotal = 6;
        boolean unlocked = false;
        boolean clearingStarted = false;
        long expiresAtMs;
        int tickCounter = 0;
        int bossVolleyCount = 0;

        ActiveAirdrop(ResourceKey<Level> dim, BlockPos cratePos, long expiresAtMs) {
            this.dim = dim;
            this.cratePos = cratePos;
            this.expiresAtMs = expiresAtMs;
            this.bossBar = new ServerBossEvent(
                    Component.literal("§c☢ Сброс груза • Волна 1/3"),
                    BossEvent.BossBarColor.RED,
                    BossEvent.BossBarOverlay.NOTCHED_10
            );
            this.bossBar.setDarkenScreen(false);
        }
    }

    private static volatile ActiveAirdrop active = null;
    private static long autoTicksAccum = 0L;
    private static long lastManualCallMs = 0L;
    private static final Map<UUID, Long> MELEE_WARN_THROTTLE = new ConcurrentHashMap<>();

    private AirdropManager() {}

    public static boolean isAirdropGuard(Entity entity) {
        return entity != null && entity.getPersistentData().getBoolean(TAG_AIRDROP_GUARD);
    }

    private static ServerPlayer resolvePlayerAttacker(DamageSource src, LivingEntity victim, boolean allowKillCredit) {
        if (src != null) {
            Entity direct = src.getEntity();
            if (direct instanceof ServerPlayer sp && !sp.isSpectator()) {
                return sp;
            }
            if (direct instanceof OwnableEntity own && own.getOwner() instanceof ServerPlayer owner && !owner.isSpectator()) {
                return owner;
            }
        }
        if (allowKillCredit && victim != null && victim.getKillCredit() instanceof ServerPlayer credit && !credit.isSpectator()) {
            return credit;
        }
        return null;
    }

    private static void markClearingStarted(ActiveAirdrop drop, MinecraftServer server) {
        if (drop == null || drop.unlocked || drop.clearingStarted) return;
        drop.clearingStarted = true;
        if (server != null) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "§6☢ [СБРОС ГРУЗА] §fНачата зачистка груза — таймер эвакуации отключён!"
            ), false);
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                ModNetworking.sendSync(sp, false, "");
            }
        }
    }

    public static void onGuardEngaged(ServerPlayer player, Entity target) {
        if (player == null || player.isSpectator() || target == null || !isAirdropGuard(target)) return;
        ActiveAirdrop drop = active;
        if (drop == null || drop.unlocked || !drop.guardIds.contains(target.getUUID())) return;
        drop.participants.add(player.getUUID());
        markClearingStarted(drop, player.getServer());
    }

    public static String callFromShop(ServerPlayer player) {
        if (player == null) return "ERROR:Игрок не найден";
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return "ERROR:Сброс груза доступен только в обычном мире (Overworld)!";
        }
        if (active != null) {
            BlockPos p = active.cratePos;
            return "ERROR:Сброс груза уже активен на [" + p.getX() + ", " + p.getY() + ", " + p.getZ() + "]!";
        }
        ExodusBalanceConfig.AirdropConfig ac = ExodusBalanceConfig.current().airdrop();
        long manualCdMs = ac.manualCooldownMin() * 60L * 1000L;
        long now = System.currentTimeMillis();
        long cdLeft = (lastManualCallMs + manualCdMs) - now;
        if (lastManualCallMs > 0L && cdLeft > 0L) {
            return "ERROR:Перезарядка вызова: " + formatMmSs((int) Math.ceil(cdLeft / 1000.0));
        }
        ExodusBalanceConfig.CoinCost callCost = ExodusBalanceConfig.current().economy().serviceAirdrop();
        if (!PlayerCS2Data.consumeVirtualCoin(player, callCost.coinKey(), callCost.amount())) {
            return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(callCost.coinKey(), callCost.amount());
        }
        String res = spawnAirdrop(level, player.blockPosition(), 120, 220, player.getGameProfile().getName());
        if (res.startsWith("ERROR:")) {
            // Refund on spawn failure
            PlayerCS2Data.addVirtualCoin(player, callCost.coinKey(), callCost.amount());
            return res;
        }
        lastManualCallMs = now;
        return res;
    }

    public static String spawnAirdrop(ServerLevel level, BlockPos anchor, int minDist, int maxDist, String callerLabel) {
        if (active != null) {
            BlockPos p = active.cratePos;
            return "ERROR:Сброс груза уже активен на [" + p.getX() + ", " + p.getY() + ", " + p.getZ() + "]!";
        }
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return "ERROR:Сброс груза доступен только в обычном мире (Overworld)!";
        }

        BlockPos spot = findSafeSpot(level, anchor, minDist, maxDist);
        if (spot == null) {
            return "ERROR:Не удалось найти сухую ровную площадку для сброса груза!";
        }

        long lockedMs = Math.max(1, ExodusBalanceConfig.current().airdrop().lockedLifetimeMin()) * 60L * 1000L;
        ActiveAirdrop drop = new ActiveAirdrop(level.dimension(), spot, System.currentTimeMillis() + lockedMs);

        // Build compact 3x3 reinforced pad at y-1 and EMPTY locked barrel at spot
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pad = spot.offset(dx, -1, dz);
                drop.originalPadBlocks.put(pad.immutable(), level.getBlockState(pad));
                level.setBlock(pad, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
                drop.protectedBlocks.add(pad.immutable());
            }
        }
        // Clear space above pad so crate is accessible
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 3; dy++) {
                    BlockPos clearPos = spot.offset(dx, dy, dz);
                    if (!clearPos.equals(spot) && !level.getBlockState(clearPos).isAir()) {
                        level.setBlock(clearPos, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }

        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        level.setBlock(spot, barrel, 3);
        drop.protectedBlocks.add(spot.immutable());

        active = drop;
        spawnWave(level, drop, 1);
        strikeVisualLightning(level, spot);

        level.playSound(null, spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5,
                SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3.0f, 0.75f);

        String who = (callerLabel == null || callerLabel.isBlank()) ? "Авто-сброс" : "Вызвал: " + callerLabel;
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                "§6☢ [СБРОС ГРУЗА] §fКонтейнер приземлился на §eX: " + spot.getX()
                        + " Y: " + spot.getY() + " Z: " + spot.getZ()
                        + " §7(" + who + ")§f! Зачистите §c3 волны охраны§f (огнестрел!), чтобы открыть лут!"
        ), false);

        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            sp.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.75f, 0.9f);
            ModNetworking.sendSync(sp, false, "");
        }

        return "Сброс груза высажен: [" + spot.getX() + ", " + spot.getY() + ", " + spot.getZ() + "]";
    }

    private static BlockPos findSafeSpot(ServerLevel level, BlockPos anchor, int minDist, int maxDist) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 40; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double dist = minDist + rng.nextDouble() * Math.max(1, maxDist - minDist);
            int cx = anchor.getX() + (int) Math.round(Math.cos(angle) * dist);
            int cz = anchor.getZ() + (int) Math.round(Math.sin(angle) * dist);

            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(cx, 0, cz));
            int y = surface.getY();
            if (y < 55 || y > 200) continue;

            BlockPos below = surface.below();
            BlockState belowState = level.getBlockState(below);
            if (!belowState.getFluidState().isEmpty()) continue;
            if (!belowState.isSolidRender(level, below) && belowState.isAir()) continue;
            if (!level.getBlockState(surface).getFluidState().isEmpty()) continue;

            return surface.immutable();
        }
        return null;
    }

    private static void spawnWave(ServerLevel level, ActiveAirdrop drop, int wave) {
        drop.wave = wave;
        if (wave > 1) {
            markClearingStarted(drop, level.getServer());
        }
        drop.guardIds.clear();
        drop.missingGuardTicks.clear();

        ExodusBalanceConfig.AirdropConfig ac = ExodusBalanceConfig.current().airdrop();
        if (wave == 1) {
            // 6 guards: 4 armored Pillagers + 2 heavy Wither Skeletons
            for (int i = 0; i < 4; i++) {
                Mob m = spawnGuard(level, drop.cratePos, EntityType.PILLAGER, ac.wave1GuardHp(), 12.0, 0.65, false, false, i, 6);
                if (m != null) drop.guardIds.add(m.getUUID());
            }
            for (int i = 0; i < 2; i++) {
                Mob m = spawnGuard(level, drop.cratePos, EntityType.WITHER_SKELETON, ac.wave1HeavyHp(), 14.0, 0.75, true, false, 4 + i, 6);
                if (m != null) drop.guardIds.add(m.getUUID());
            }
            drop.waveTotal = 6;
        } else if (wave == 2) {
            // 7 guards: 4 Elite Marksmen + 3 Heavy Shock Troopers
            for (int i = 0; i < 4; i++) {
                Mob m = spawnGuard(level, drop.cratePos, EntityType.SKELETON, ac.wave2MarksmanHp(), 15.0, 0.75, true, false, i, 7);
                if (m != null) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 900, 0, false, false));
                    drop.guardIds.add(m.getUUID());
                }
            }
            for (int i = 0; i < 3; i++) {
                Mob m = spawnGuard(level, drop.cratePos, EntityType.WITHER_SKELETON, ac.wave2HeavyHp(), 16.0, 0.85, true, false, 4 + i, 7);
                if (m != null) drop.guardIds.add(m.getUUID());
            }
            drop.waveTotal = 7;
        } else {
            // Wave 3 (Final): 1 Commander Boss + 4 Elite Guards
            Mob boss = spawnGuard(level, drop.cratePos, EntityType.WITHER_SKELETON, ac.wave3BossHp(), 20.0, 0.90, true, true, 0, 1);
            if (boss != null) {
                boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 900, 0, false, false));
                boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 0, false, false));
                boss.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 900, 0, false, false));
                drop.guardIds.add(boss.getUUID());
            }
            for (int i = 0; i < 4; i++) {
                Mob m = spawnGuard(level, drop.cratePos, EntityType.SKELETON, ac.wave3GuardHp(), 16.0, 0.80, true, false, i, 4);
                if (m != null) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 900, 0, false, false));
                    drop.guardIds.add(m.getUUID());
                }
            }
            drop.waveTotal = 5;
        }

        drop.bossBar.setName(Component.literal("§c☢ Сброс груза • Волна " + wave + "/3 • Охрана: " + drop.guardIds.size()));
        drop.bossBar.setProgress(1.0f);
    }

    private static boolean isSafeStandPos(ServerLevel level, Mob mob, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        if (floor.getCollisionShape(level, below).isEmpty() || !floor.getFluidState().isEmpty()) {
            return false;
        }
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos body = pos.above(dy);
            BlockState st = level.getBlockState(body);
            if (!st.getCollisionShape(level, body).isEmpty() || !st.getFluidState().isEmpty()) {
                return false;
            }
        }
        return level.noCollision(mob, mob.getType().getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
    }

    private static Vec3 findSafeGuardPos(ServerLevel level, BlockPos center, Mob mob,
                                         double preferredAngle, double minRad, double maxRad) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 24; attempt++) {
            double ang = (attempt == 0) ? preferredAngle : preferredAngle + (rng.nextDouble() - 0.5) * Math.PI * 2.0;
            double lo = (attempt < 8) ? minRad : 2.0;
            double rad = lo + rng.nextDouble() * Math.max(0.5, maxRad - lo);
            int bx = (int) Math.floor(center.getX() + 0.5 + Math.cos(ang) * rad);
            int bz = (int) Math.floor(center.getZ() + 0.5 + Math.sin(ang) * rad);

            int surfaceY = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(bx, 0, bz)).getY();
            if (Math.abs(surfaceY - center.getY()) <= 8) {
                BlockPos surfPos = new BlockPos(bx, surfaceY, bz);
                if (isSafeStandPos(level, mob, surfPos)) {
                    return new Vec3(bx + 0.5, surfaceY, bz + 0.5);
                }
            }
            for (int dy = -3; dy <= 5; dy++) {
                BlockPos cand = new BlockPos(bx, center.getY() + dy, bz);
                if (isSafeStandPos(level, mob, cand)) {
                    return new Vec3(bx + 0.5, center.getY() + dy, bz + 0.5);
                }
            }
        }

        // Fallback 1: cleared 3x3 pad ring around the barrel
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos padSpot = center.offset(dx, 0, dz);
                if (isSafeStandPos(level, mob, padSpot)) {
                    return new Vec3(padSpot.getX() + 0.5, padSpot.getY(), padSpot.getZ() + 0.5);
                }
            }
        }

        // Fallback 2: cleanly on top of the barrel
        return new Vec3(center.getX() + 0.5, center.getY() + 1.05, center.getZ() + 0.5);
    }

    private static Mob spawnGuard(ServerLevel level, BlockPos center, EntityType<? extends Mob> type,
                                  double maxHp, double armor, double kbRes, boolean netherite, boolean isBoss,
                                  int idx, int total) {
        Mob mob = type.create(level);
        if (mob == null) return null;

        double angle = (Math.PI * 2.0 * idx) / Math.max(1, total) + ThreadLocalRandom.current().nextDouble() * 0.35;
        Vec3 safePos = findSafeGuardPos(level, center, mob, angle, isBoss ? 2.0 : 4.0, isBoss ? 3.5 : 7.5);
        double sx = safePos.x;
        double sy = safePos.y;
        double sz = safePos.z;

        mob.moveTo(sx, sy, sz, (float) (ThreadLocalRandom.current().nextFloat() * 360.0f), 0.0f);
        mob.setPersistenceRequired();
        mob.getPersistentData().putBoolean(TAG_AIRDROP_GUARD, true);
        if (isBoss) {
            mob.getPersistentData().putBoolean(TAG_AIRDROP_BOSS, true);
        }

        setAttr(mob, Attributes.MAX_HEALTH, maxHp);
        setAttr(mob, Attributes.ARMOR, armor);
        setAttr(mob, Attributes.ARMOR_TOUGHNESS, isBoss ? 10.0 : 4.0);
        setAttr(mob, Attributes.KNOCKBACK_RESISTANCE, kbRes);
        setAttr(mob, Attributes.FOLLOW_RANGE, 40.0);
        mob.setHealth((float) maxHp);

        var enchReg = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> prot = enchReg.getHolderOrThrow(Enchantments.PROTECTION);
        Holder<Enchantment> power = enchReg.getHolderOrThrow(Enchantments.POWER);

        if (netherite) {
            mob.setItemSlot(EquipmentSlot.HEAD, enchant(new ItemStack(Items.NETHERITE_HELMET), prot, isBoss ? 3 : 1));
            mob.setItemSlot(EquipmentSlot.CHEST, enchant(new ItemStack(Items.NETHERITE_CHESTPLATE), prot, isBoss ? 3 : 1));
            mob.setItemSlot(EquipmentSlot.LEGS, enchant(new ItemStack(Items.NETHERITE_LEGGINGS), prot, isBoss ? 2 : 1));
            mob.setItemSlot(EquipmentSlot.FEET, enchant(new ItemStack(Items.NETHERITE_BOOTS), prot, isBoss ? 2 : 1));
        } else {
            mob.setItemSlot(EquipmentSlot.HEAD, enchant(new ItemStack(Items.DIAMOND_HELMET), prot, 1));
            mob.setItemSlot(EquipmentSlot.CHEST, enchant(new ItemStack(Items.DIAMOND_CHESTPLATE), prot, 1));
            mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        }

        if (isBoss) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(Items.CROSSBOW), power, 3));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.NETHERITE_SWORD));
            mob.setCustomName(Component.literal("§c☠ Командир груза §7[Сброс]"));
            mob.setCustomNameVisible(true);
        } else {
            Item weapon = (mob instanceof Pillager) ? Items.CROSSBOW : Items.BOW;
            mob.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(weapon), power, 2));
            mob.setCustomName(Component.literal("§eОхрана груза"));
        }

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setDropChance(slot, 0.0f);
        }

        level.addFreshEntity(mob);
        level.sendParticles(ParticleTypes.SMOKE, sx, sy + 1.0, sz, 12, 0.3, 0.5, 0.3, 0.03);
        return mob;
    }

    private static ItemStack enchant(ItemStack stack, Holder<Enchantment> ench, int lvl) {
        stack.enchant(ench, lvl);
        return stack;
    }

    private static void setAttr(Mob mob, Holder<Attribute> attr, double val) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(val);
    }

    private static void strikeVisualLightning(ServerLevel level, BlockPos pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (server == null) return;
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);

        // Auto-spawn timer (runs every 5 server ticks; 0 disables auto-spawn)
        ExodusBalanceConfig.AirdropConfig ac = ExodusBalanceConfig.current().airdrop();
        if (active == null) {
            int intervalMin = ac.autoIntervalMin();
            if (intervalMin > 0 && overworld != null && !overworld.players().isEmpty()) {
                long autoIntervalTicks = intervalMin * 1200L;
                autoTicksAccum += 5;
                if (autoTicksAccum >= autoIntervalTicks) {
                    autoTicksAccum = 0;
                    List<ServerPlayer> players = overworld.players();
                    ServerPlayer pick = players.get(ThreadLocalRandom.current().nextInt(players.size()));
                    spawnAirdrop(overworld, pick.blockPosition(), 150, 350, null);
                }
            }
            return;
        }

        ActiveAirdrop drop = active;
        ServerLevel level = server.getLevel(drop.dim);
        if (level == null) {
            cleanupActive(server, null);
            return;
        }

        long now = System.currentTimeMillis();
        boolean canExpire = drop.unlocked || !drop.clearingStarted;
        if (canExpire && now >= drop.expiresAtMs) {
            cleanupActive(server, "Время события «Сброс груза» истекло — контейнер эвакуирован.");
            return;
        }

        // Sync bossbar players within 96 blocks
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            boolean near = sp.level().dimension().equals(drop.dim)
                    && sp.blockPosition().distSqr(drop.cratePos) <= 96.0 * 96.0;
            if (near) {
                drop.bossBar.addPlayer(sp);
            } else {
                drop.bossBar.removePlayer(sp);
            }
        }

        drop.tickCounter++;

        // When airdrop chunk is unloaded / not entity-ticking, do not spawn particles,
        // do not treat unloaded guards as dead, and do not advance waves or unlock the crate.
        if (!level.isPositionEntityTicking(drop.cratePos)) {
            return;
        }

        // Tall vertical beacon smoke/spark column every 10 ticks (0.5s)
        if (drop.tickCounter % 2 == 0) {
            double bx = drop.cratePos.getX() + 0.5;
            double bz = drop.cratePos.getZ() + 0.5;
            double baseY = drop.cratePos.getY() + 1.0;
            for (int h = 0; h <= 42; h += 6) {
                level.sendParticles(drop.unlocked ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.END_ROD,
                        bx, baseY + h, bz, 2, 0.12, 1.5, 0.12, 0.01);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        bx, baseY + h, bz, 1, 0.15, 0.8, 0.15, 0.01);
            }
            level.sendParticles(drop.unlocked ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.FLAME,
                    bx, baseY + 0.2, bz, 4, 0.35, 0.15, 0.35, 0.02);
        }

        if (drop.unlocked) {
            int secLeft = (int) Math.max(0L, (drop.expiresAtMs - now) / 1000L);
            float unlockedTotalSec = Math.max(60.0f, ac.unlockedLifetimeMin() * 60.0f);
            drop.bossBar.setName(Component.literal("§a✔ Груз разблокирован! Забирайте лут §7(" + formatMmSs(secLeft) + ")"));
            drop.bossBar.setProgress(Math.max(0.0f, Math.min(1.0f, secLeft / unlockedTotalSec)));
            return;
        }

        // Strict leash & ranged volley AI for all living guards
        double cx = drop.cratePos.getX() + 0.5;
        double cy = drop.cratePos.getY();
        double cz = drop.cratePos.getZ() + 0.5;

        boolean playerNear = hasNearbyPlayer(level, drop.cratePos, 64.0);
        Iterator<UUID> it = drop.guardIds.iterator();
        while (it.hasNext()) {
            UUID gid = it.next();
            Entity raw = level.getEntity(gid);
            if (raw == null) {
                if (!playerNear) {
                    continue;
                }
                int missing = drop.missingGuardTicks.merge(gid, 1, Integer::sum);
                if (missing >= 40) {
                    // 40 * 5 ticks = 10s missing while chunk is ticking and player is nearby
                    it.remove();
                    drop.missingGuardTicks.remove(gid);
                }
                continue;
            }
            drop.missingGuardTicks.remove(gid);
            if (!(raw instanceof Mob mob) || !mob.isAlive()) {
                it.remove();
                continue;
            }

            // Anti-boat/minecart cheese
            if (mob.isPassenger()) {
                mob.stopRiding();
            }

            double dx = mob.getX() - cx;
            double dz = mob.getZ() - cz;
            double hDist = Math.sqrt(dx * dx + dz * dz);
            double yDiff = Math.abs(mob.getY() - cy);

            if (hDist > ac.leashHardDist() || yDiff > ac.leashMaxYDiff() || mob.isInWall()) {
                // Hard teleport back to a collision-free spot in the drop zone
                double ang = ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0;
                Vec3 safePos = findSafeGuardPos(level, drop.cratePos, mob, ang, 3.0, 6.5);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
                mob.teleportTo(safePos.x, safePos.y, safePos.z);
                mob.resetFallDistance();
                mob.setDeltaMovement(Vec3.ZERO);
                level.sendParticles(ParticleTypes.PORTAL, safePos.x, safePos.y + 1.2, safePos.z, 14, 0.3, 0.5, 0.3, 0.15);
            } else if (hDist > ac.leashSoftDist()) {
                // Soft leash: steer guard back toward the drop crate
                mob.getNavigation().moveTo(cx, cy, cz, 1.35);
            }

            // Ranged volley attack every ~2-3s
            boolean isBoss = mob.getPersistentData().getBoolean(TAG_AIRDROP_BOSS);
            int firePeriod = isBoss ? 10 : 14; // tickCounter increments every 5 ticks -> 2.5s / 3.5s
            if (drop.tickCounter % firePeriod == 0) {
                ServerPlayer target = findNearestPlayer(level, mob, 34.0);
                if (target != null && mob.hasLineOfSight(target)) {
                    mob.setTarget(target);
                    if (isBoss) {
                        drop.bossVolleyCount++;
                        fireGuardShot(level, mob, target, true, drop.bossVolleyCount % 3 == 0);
                    } else {
                        fireGuardShot(level, mob, target, false, false);
                    }
                }
            }
        }

        int alive = drop.guardIds.size();
        if (alive <= 0) {
            if (drop.wave < 3) {
                int nextWave = drop.wave + 1;
                spawnWave(level, drop, nextWave);
                strikeVisualLightning(level, drop.cratePos);
                level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                        "§6☢ [СБРОС ГРУЗА] §fВолна " + (nextWave - 1) + " зачищена! Прибыло подкрепление — §cВолна " + nextWave + "/3§f!"
                ), false);
            } else {
                unlockCrate(level, drop);
            }
            return;
        }

        if (drop.clearingStarted) {
            drop.bossBar.setName(Component.literal(
                    "§c☢ Сброс груза • Волна " + drop.wave + "/3 • Охрана: " + alive + " §a(Идёт зачистка)"
            ));
        } else {
            int secLeft = (int) Math.max(0L, (drop.expiresAtMs - now) / 1000L);
            drop.bossBar.setName(Component.literal(
                    "§c☢ Сброс груза • Волна " + drop.wave + "/3 • Охрана: " + alive + " §7(" + formatMmSs(secLeft) + ")"
            ));
        }
        drop.bossBar.setProgress(Math.max(0.0f, Math.min(1.0f, alive / (float) Math.max(1, drop.waveTotal))));
    }

    private static boolean hasNearbyPlayer(ServerLevel level, BlockPos center, double maxDist) {
        double maxSq = maxDist * maxDist;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            if (p.blockPosition().distSqr(center) <= maxSq) {
                return true;
            }
        }
        return false;
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) return;
        if (!isAirdropGuard(entity)) return;
        ActiveAirdrop drop = active;
        if (drop == null) return;
        UUID uid = entity.getUUID();
        boolean wasGuard = drop.guardIds.remove(uid);
        drop.missingGuardTicks.remove(uid);
        if (wasGuard && !drop.unlocked) {
            ServerPlayer killer = resolvePlayerAttacker(event.getSource(), entity, true);
            if (killer != null) {
                drop.participants.add(killer.getUUID());
                markClearingStarted(drop, killer.getServer());
            } else if (entity.level() instanceof ServerLevel sl && hasNearbyPlayer(sl, drop.cratePos, 96.0)) {
                markClearingStarted(drop, sl.getServer());
            }
        }
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.loadedFromDisk()) return;
        Entity entity = event.getEntity();
        if (!isAirdropGuard(entity)) return;
        ActiveAirdrop drop = active;
        if (drop == null || drop.unlocked || !drop.guardIds.contains(entity.getUUID())) {
            event.setCanceled(true);
        }
    }

    private static ServerPlayer findNearestPlayer(ServerLevel level, Mob mob, double maxDist) {
        ServerPlayer best = null;
        double bestSq = maxDist * maxDist;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) continue;
            double dSq = p.distanceToSqr(mob);
            if (dSq < bestSq) {
                bestSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private static void fireGuardShot(ServerLevel level, Mob mob, ServerPlayer target, boolean isBoss, boolean fireball) {
        double sx = mob.getX();
        double sy = mob.getEyeY() - 0.15;
        double sz = mob.getZ();
        double tx = target.getX();
        double ty = target.getY(0.65);
        double tz = target.getZ();

        double dx = tx - sx;
        double dy = ty - sy;
        double dz = tz - sz;
        double dist = Math.max(0.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double nx = dx / dist;
        double ny = dy / dist;
        double nz = dz / dist;

        int shots = isBoss ? 3 : 1;
        for (int i = 0; i < shots; i++) {
            double spread = isBoss ? (i - 1) * 0.065 : 0.03;
            SpectralArrow arrow = new SpectralArrow(level, mob, new ItemStack(Items.SPECTRAL_ARROW), null);
            arrow.setPos(sx, sy, sz);
            arrow.setBaseDamage(isBoss ? 5.5 : 3.5);
            arrow.setCritArrow(isBoss);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            arrow.shoot(nx + spread, ny + 0.03, nz - spread, isBoss ? 2.4f : 1.9f, isBoss ? 2.5f : 4.5f);
            level.addFreshEntity(arrow);
        }

        if (fireball) {
            Vec3 dir = new Vec3(nx, ny, nz).scale(0.9);
            SmallFireball fb = new SmallFireball(level, mob, dir);
            fb.setPos(sx, sy, sz);
            level.addFreshEntity(fb);
        }

        level.playSound(null, sx, sy, sz,
                fireball ? SoundEvents.BLAZE_SHOOT : SoundEvents.CROSSBOW_SHOOT,
                SoundSource.HOSTILE, 0.9f, isBoss ? 0.8f : 1.05f);
    }

    private static void unlockCrate(ServerLevel level, ActiveAirdrop drop) {
        ExodusBalanceConfig.AirdropConfig ac = ExodusBalanceConfig.current().airdrop();
        drop.unlocked = true;
        drop.expiresAtMs = System.currentTimeMillis() + Math.max(1, ac.unlockedLifetimeMin()) * 60L * 1000L;
        drop.bossBar.setColor(BossEvent.BossBarColor.GREEN);
        drop.bossBar.setName(Component.literal("§a✔ Груз разблокирован! Забирайте лут"));
        drop.bossBar.setProgress(1.0f);

        BlockEntity be = level.getBlockEntity(drop.cratePos);
        if (!(be instanceof BarrelBlockEntity barrel)) {
            level.setBlock(drop.cratePos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), 3);
            be = level.getBlockEntity(drop.cratePos);
        }

        if (be instanceof BarrelBlockEntity barrel) {
            List<ItemStack> loot = new ArrayList<>();
            loot.add(stackById(PlayerCS2Data.COIN_COMMON, 8));
            loot.add(stackById(PlayerCS2Data.COIN_RARE, 3));
            loot.add(stackById(PlayerCS2Data.COIN_LEGENDARY, 1));
            if (ThreadLocalRandom.current().nextDouble() < ac.mythicCoinChance()) {
                loot.add(stackById(PlayerCS2Data.COIN_MYTHIC, 1));
            }

            // Up to ac.maxAttachments() random Rare/Legendary TaCZ attachments
            int maxAtt = Math.max(0, ac.maxAttachments());
            if (maxAtt > 0) {
                List<AttachmentShopCatalog.AttachmentOffer> highAtts = new ArrayList<>();
                for (AttachmentShopCatalog.AttachmentOffer o : AttachmentShopCatalog.all()) {
                    if (!PlayerCS2Data.VCOIN_COMMON.equals(o.coinKey())) {
                        highAtts.add(o);
                    }
                }
                Collections.shuffle(highAtts, ThreadLocalRandom.current());
                for (int i = 0; i < Math.min(maxAtt, highAtts.size()); i++) {
                    ItemStack attStack = AttachmentShopCatalog.buildStack(highAtts.get(i).attachmentId(), 1);
                    if (!attStack.isEmpty()) loot.add(attStack);
                }
            }

            // High-value crafting & survival resources
            loot.add(stackById("ae2:certus_quartz_crystal", 24));
            loot.add(stackById("ae2:fluix_crystal", 12));
            loot.add(new ItemStack(Items.DIAMOND, 12));
            loot.add(new ItemStack(Items.NETHERITE_SCRAP, 3));
            loot.add(new ItemStack(Items.ANCIENT_DEBRIS, 2));
            loot.add(new ItemStack(Items.GOLDEN_APPLE, 6));
            loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 32));

            int slot = 0;
            for (ItemStack s : loot) {
                if (slot >= barrel.getContainerSize()) break;
                if (!s.isEmpty()) {
                    barrel.setItem(slot++, s);
                }
            }
            barrel.setChanged();
        }

        // Reward all participants (+ those within 48 blocks)
        Set<UUID> rewarded = new HashSet<>(drop.participants);
        for (ServerPlayer sp : level.players()) {
            if (sp.blockPosition().distSqr(drop.cratePos) <= 48.0 * 48.0) {
                rewarded.add(sp.getUUID());
            }
        }
        for (UUID uid : rewarded) {
            ServerPlayer sp = level.getServer().getPlayerList().getPlayer(uid);
            if (sp == null) continue;
            if (ac.participantCases() > 0) {
                PlayerCS2Data.addCases(sp, ac.participantCases(), "casesFromBosses");
            }
            if (ac.participantCoins() > 0) {
                PlayerCS2Data.addVirtualCoin(sp, ac.participantCoinKey(), ac.participantCoins());
            }
            sp.sendSystemMessage(Component.literal(
                    "§a★ [СБРОС ГРУЗА] §fЗа участие в зачистке начислено: §d+" + ac.participantCases()
                            + " " + PlayerCS2Data.pluralCases(ac.participantCases())
                            + " §fи §a+" + PlayerCS2Data.formatCoinsRu(ac.participantCoinKey(), ac.participantCoins()) + "§f!"
            ));
            ModNetworking.sendSync(sp, false, "");
        }

        level.playSound(null, drop.cratePos.getX() + 0.5, drop.cratePos.getY() + 0.5, drop.cratePos.getZ() + 0.5,
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.5f, 1.0f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                drop.cratePos.getX() + 0.5, drop.cratePos.getY() + 1.2, drop.cratePos.getZ() + 0.5,
                50, 0.8, 0.8, 0.8, 0.35);

        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                "§a☢ [СБРОС ГРУЗА] §fВся охрана уничтожена! Контейнер на §e["
                        + drop.cratePos.getX() + ", " + drop.cratePos.getY() + ", " + drop.cratePos.getZ()
                        + "] §fразблокирован на " + Math.max(1, ac.unlockedLifetimeMin()) + " мин.!"
        ), false);
    }

    private static ItemStack stackById(String id, int count) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return ItemStack.EMPTY;
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(rl);
        if (opt.isEmpty() || opt.get() == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(opt.get(), count);
    }

    public static String cancelAirdrop(MinecraftServer server) {
        if (active == null) return "ERROR:Активного сброса груза нет.";
        cleanupActive(server, "Событие «Сброс груза» отменено администратором.");
        return "Сброс груза отменён и очищен.";
    }

    public static String statusText() {
        ActiveAirdrop drop = active;
        if (drop == null) return "§7[Сброс груза] Не активен.";
        String suffix;
        if (!drop.unlocked && drop.clearingStarted) {
            suffix = " §a(идёт зачистка — без таймера)";
        } else {
            int sec = (int) Math.max(0L, (drop.expiresAtMs - System.currentTimeMillis()) / 1000L);
            suffix = " §7(" + formatMmSs(sec) + ")";
        }
        return "§6[Сброс груза] §f[" + drop.cratePos.getX() + ", " + drop.cratePos.getY() + ", " + drop.cratePos.getZ()
                + "] • Волна " + drop.wave + "/3 • "
                + (drop.unlocked ? "§aРАЗБЛОКИРОВАН" : "§cОхрана: " + drop.guardIds.size())
                + suffix;
    }

    public static void onServerStopping(MinecraftServer server) {
        if (active != null && server != null) {
            cleanupActive(server, null);
        }
    }

    private static void cleanupActive(MinecraftServer server, String msg) {
        ActiveAirdrop drop = active;
        active = null;
        if (drop == null) return;
        drop.bossBar.removeAllPlayers();

        ServerLevel level = server.getLevel(drop.dim);
        if (level != null) {
            // Ensure crate chunk is loaded so barrel & pad cleanup succeeds even if no player is nearby
            level.getChunk(drop.cratePos);
            for (UUID gid : drop.guardIds) {
                Entity e = level.getEntity(gid);
                if (e != null) e.discard();
            }
            // Clear leftover loot before removing the barrel so items don't burst out
            if (level.getBlockEntity(drop.cratePos) instanceof BarrelBlockEntity barrel) {
                barrel.clearContent();
                barrel.setChanged();
            }
            if (level.getBlockState(drop.cratePos).is(Blocks.BARREL)) {
                level.setBlock(drop.cratePos, Blocks.AIR.defaultBlockState(), 3);
            }
            // Restore the original 3x3 blocks under the drop pad
            for (Map.Entry<BlockPos, BlockState> entry : drop.originalPadBlocks.entrySet()) {
                if (level.getBlockState(entry.getKey()).is(Blocks.POLISHED_DEEPSLATE)) {
                    level.setBlock(entry.getKey(), entry.getValue(), 3);
                }
            }
            level.sendParticles(ParticleTypes.LARGE_SMOKE,
                    drop.cratePos.getX() + 0.5, drop.cratePos.getY() + 0.5, drop.cratePos.getZ() + 0.5,
                    18, 0.5, 0.4, 0.5, 0.03);
        }
        if (msg != null && !msg.isBlank()) {
            server.getPlayerList().broadcastSystemMessage(Component.literal("§7[Сброс груза] " + msg), false);
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ModNetworking.sendSync(sp, false, "");
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim == null || victim.level().isClientSide()) return;
        if (!isAirdropGuard(victim)) return;

        DamageSource src = event.getSource();
        if (src == null) return;

        // Immune to environmental cheese (suffocation, drowning, fall, fire, lava, cramming)
        if (src.is(DamageTypes.IN_WALL) || src.is(DamageTypes.DROWN) || src.is(DamageTypes.FALL)
                || src.is(DamageTypes.IN_FIRE) || src.is(DamageTypes.ON_FIRE)
                || src.is(DamageTypes.LAVA) || src.is(DamageTypes.HOT_FLOOR)
                || src.is(DamageTypes.CRAMMING)) {
            event.setCanceled(true);
            return;
        }

        ServerPlayer attacker = resolvePlayerAttacker(src, victim, false);
        if (attacker != null) {
            ActiveAirdrop drop = active;
            if (drop != null && !drop.unlocked && drop.guardIds.contains(victim.getUUID())) {
                drop.participants.add(attacker.getUUID());
                markClearingStarted(drop, attacker.getServer());
            }
        }

        if (src.getEntity() instanceof ServerPlayer sp) {
            ActiveAirdrop drop = active;
            if (drop != null) {
                drop.participants.add(sp.getUUID());
            }
            if (!BountyManager.isGunDamage(src)) {
                event.setAmount(event.getAmount() * ExodusBalanceConfig.current().airdrop().meleeDamageMultiplier());
                long now = System.currentTimeMillis();
                long last = MELEE_WARN_THROTTLE.getOrDefault(sp.getUUID(), 0L);
                if (now - last >= 2000L) {
                    MELEE_WARN_THROTTLE.put(sp.getUUID(), now);
                    sp.displayClientMessage(Component.literal("§e[Сброс груза] §7Броня охраны поглощает ближний бой — используйте огнестрел!"), true);
                }
            }
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ActiveAirdrop drop = active;
        if (drop == null || drop.unlocked) return;
        if (event.getLevel().isClientSide()) return;
        if (!event.getLevel().dimension().equals(drop.dim)) return;
        if (!event.getPos().equals(drop.cratePos)) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        Player p = event.getEntity();
        Vec3 push = p.position().subtract(Vec3.atCenterOf(drop.cratePos));
        Vec3 h = new Vec3(push.x, 0.0, push.z);
        if (h.lengthSqr() > 1e-4) {
            h = h.normalize().scale(0.45);
            p.setDeltaMovement(h.x, 0.2, h.z);
            p.hurtMarked = true;
        }
        event.getLevel().playSound(null, drop.cratePos.getX() + 0.5, drop.cratePos.getY() + 0.5, drop.cratePos.getZ() + 0.5,
                SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.9f, 0.7f);
        p.displayClientMessage(Component.literal(
                "§c✖ Контейнер заблокирован! Зачистите охрану (Волна " + drop.wave + "/3, осталось: " + drop.guardIds.size() + ")"
        ), true);
    }

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        ActiveAirdrop drop = active;
        if (drop == null) return;
        if (!(event.getLevel() instanceof Level lvl) || lvl.isClientSide()) return;
        if (!lvl.dimension().equals(drop.dim)) return;
        if (drop.protectedBlocks.contains(event.getPos())) {
            event.setCanceled(true);
            if (event.getPlayer() != null) {
                event.getPlayer().displayClientMessage(Component.literal("§c✖ Нельзя ломать контейнер сброса груза или его платформу!"), true);
            }
        }
    }

    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        ActiveAirdrop drop = active;
        if (drop == null) return;
        if (!event.getLevel().dimension().equals(drop.dim)) return;
        event.getAffectedBlocks().removeAll(drop.protectedBlocks);
    }

    public static JsonObject toJson() {
        JsonObject o = new JsonObject();
        ActiveAirdrop drop = active;
        if (drop != null) {
            int secLeft = (!drop.unlocked && drop.clearingStarted)
                    ? -1
                    : (int) Math.max(0L, (drop.expiresAtMs - System.currentTimeMillis()) / 1000L);
            o.addProperty("active", true);
            o.addProperty("x", drop.cratePos.getX());
            o.addProperty("y", drop.cratePos.getY());
            o.addProperty("z", drop.cratePos.getZ());
            o.addProperty("wave", drop.wave);
            o.addProperty("unlocked", drop.unlocked);
            o.addProperty("clearing", drop.clearingStarted);
            o.addProperty("guardsLeft", drop.guardIds.size());
            o.addProperty("secLeft", secLeft);
        } else {
            o.addProperty("active", false);
        }
        long manualCdMs = ExodusBalanceConfig.current().airdrop().manualCooldownMin() * 60L * 1000L;
        long cdLeft = (lastManualCallMs + manualCdMs) - System.currentTimeMillis();
        o.addProperty("callCooldownSec", (lastManualCallMs > 0L && cdLeft > 0L) ? (int) Math.ceil(cdLeft / 1000.0) : 0);
        return o;
    }

    private static String formatMmSs(int sec) {
        int m = Math.max(0, sec) / 60;
        int s = Math.max(0, sec) % 60;
        return m + ":" + (s < 10 ? "0" + s : String.valueOf(s));
    }
}
