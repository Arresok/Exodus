package com.exodus.cs2ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class BountyManager {
    public static final String TAG_BOUNTY = "exodus_bounty";
    public static final String TAG_BOUNTY_GUARD = "exodus_bounty_guard";
    public static final String TAG_OWNER = "exodus_bounty_owner";
    public static final String TAG_TIER = "exodus_bounty_tier";
    public static final String TAG_MUTATOR = "exodus_bounty_mutator";
    public static final String TAG_PROJ = "exodus_bounty_proj";

    private static final long BOUNTY_TIMEOUT_MS = 8L * 60L * 1000L; // 8 minutes
    private static final ThreadLocal<Boolean> APPLYING_CHIP_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public enum Mutator {
        BERSERK("Берсерк", "§c", "Скорость II и Сила I ниже 50% HP"),
        VAMPIRIC("Вампир", "§5", "Лечит 6 HP при ударе по игроку"),
        CRYO("Крио-щит", "§b", "Замедляет игроков в радиусе 4.5м"),
        PYRO("Пироман", "§6", "Поджигает игрока при ударе");

        private final String nameRu;
        private final String colorCode;
        private final String descRu;

        Mutator(String nameRu, String colorCode, String descRu) {
            this.nameRu = nameRu;
            this.colorCode = colorCode;
            this.descRu = descRu;
        }

        public String nameRu() { return nameRu; }
        public String colorCode() { return colorCode; }
        public String descRu() { return descRu; }

        public static Mutator byName(String name) {
            if (name == null) return BERSERK;
            for (Mutator m : values()) {
                if (m.name().equalsIgnoreCase(name)) return m;
            }
            return BERSERK;
        }
    }

    public record TierSpec(
            int tier,
            String nameRu,
            int cooldownSec,
            String bypassCoinKey,
            int bypassCost,
            double maxHp,
            double armor,
            double toughness,
            double attackDamage,
            double moveSpeed,
            int guardCount,
            double guardHp,
            int burstShots,
            int shootCooldownTicks,
            double arrowDamage,
            float chipDamage,
            float shockwaveDamage,
            int rewardCases,
            String rewardCoinKey,
            int rewardCoins,
            int rewardXp,
            BossEvent.BossBarColor barColor
    ) {}

    public static TierSpec getSpec(int tier) {
        if (tier < 1 || tier > 3) return null;
        ExodusBalanceConfig.BountyTierConfig tc = ExodusBalanceConfig.current().bounty().tiers().get(tier - 1);
        BossEvent.BossBarColor col = switch (tier) {
            case 1 -> BossEvent.BossBarColor.GREEN;
            case 2 -> BossEvent.BossBarColor.YELLOW;
            default -> BossEvent.BossBarColor.RED;
        };
        return new TierSpec(
                tc.tier(), tc.nameRu(), tc.cooldownSec(), tc.bypassCoinKey(), tc.bypassCost(),
                tc.maxHp(), tc.armor(), tc.toughness(), tc.attackDamage(), tc.moveSpeed(),
                tc.guardCount(), tc.guardHp(), tc.burstShots(), tc.shootCooldownTicks(),
                tc.arrowDamage(), tc.chipDamage(), tc.shockwaveDamage(),
                tc.rewardCases(), tc.rewardCoinKey(), tc.rewardCoins(), tc.rewardXp(), col
        );
    }

    private static final class ActiveBounty {
        final UUID playerId;
        final UUID entityId;
        final List<UUID> guardIds;
        final TierSpec spec;
        final Mutator mutator;
        final String targetName;
        final long expireAtMs;
        final ServerBossEvent bossBar;
        final ResourceKey<Level> dimension;
        int tickCounter = 0;
        int shootCooldownTicks = 4;
        int burstRemaining = 0;
        int volleyCount = 0;
        int leapCooldownTicks = 12;
        int shockwaveCooldownTicks = 8;
        boolean reinforcementsSpawned = false;

        ActiveBounty(UUID playerId, UUID entityId, List<UUID> guardIds, TierSpec spec,
                     Mutator mutator, String targetName, long expireAtMs,
                     ServerBossEvent bossBar, ResourceKey<Level> dimension) {
            this.playerId = playerId;
            this.entityId = entityId;
            this.guardIds = guardIds;
            this.spec = spec;
            this.mutator = mutator;
            this.targetName = targetName;
            this.expireAtMs = expireAtMs;
            this.bossBar = bossBar;
            this.dimension = dimension;
        }
    }

    private static final Map<UUID, ActiveBounty> ACTIVE_BY_PLAYER = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveBounty> ACTIVE_BY_ENTITY = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> MELEE_WARN_THROTTLE = new ConcurrentHashMap<>();

    private BountyManager() {}

    public static String startBounty(ServerPlayer player, int tier, boolean payBypass) {
        TierSpec spec = getSpec(tier);
        if (spec == null) return "ERROR:Неверный тир охоты";

        if (ACTIVE_BY_PLAYER.containsKey(player.getUUID())) {
            return "ERROR:У вас уже активна цель Охоты! Завершите или отмените её.";
        }

        int cdLeft = PlayerCS2Data.getBountyCooldownSec(player, tier);
        if (cdLeft > 0) {
            if (!payBypass) {
                return "ERROR:Перезарядка: " + formatMmSs(cdLeft) + " (можно сбросить за монеты)";
            }
            if (!PlayerCS2Data.consumeVirtualCoin(player, spec.bypassCoinKey(), spec.bypassCost())) {
                return "ERROR:Нужно " + PlayerCS2Data.formatCoinsRu(spec.bypassCoinKey(), spec.bypassCost())
                        + " для мгновенного запуска";
            }
        }

        ServerLevel level = player.serverLevel();
        BlockPos spawnPos = findSpawnPos(level, player);
        Mutator mutator = Mutator.values()[ThreadLocalRandom.current().nextInt(Mutator.values().length)];

        Mob boss = spawnBountyEntity(level, spawnPos, spec, mutator, player);
        if (boss == null) {
            return "ERROR:Не удалось заспавнить цель рядом";
        }

        List<UUID> guardIds = new ArrayList<>();
        for (int i = 0; i < spec.guardCount(); i++) {
            BlockPos gPos = spawnPos.offset(i == 0 ? 2 : -2, 0, i == 0 ? 1 : -1);
            Mob guard = spawnGuard(level, gPos, spec, player);
            if (guard != null) {
                guardIds.add(guard.getUUID());
            }
        }

        String title = "☠ [Тир " + roman(spec.tier()) + "] " + spec.nameRu();
        ServerBossEvent bar = new ServerBossEvent(
                Component.literal(title + " • " + mutator.colorCode() + mutator.nameRu()),
                spec.barColor(),
                BossEvent.BossBarOverlay.NOTCHED_10
        );
        bar.setProgress(1.0f);
        bar.addPlayer(player);

        long timeoutMs = Math.max(30, ExodusBalanceConfig.current().bounty().timeoutSec()) * 1000L;
        ActiveBounty ab = new ActiveBounty(
                player.getUUID(), boss.getUUID(), guardIds, spec, mutator,
                spec.nameRu(), System.currentTimeMillis() + timeoutMs,
                bar, level.dimension()
        );
        ACTIVE_BY_PLAYER.put(player.getUUID(), ab);
        ACTIVE_BY_ENTITY.put(boss.getUUID(), ab);
        PlayerCS2Data.setBountyCooldownSec(player, tier, spec.cooldownSec());

        int dist = (int) Math.round(boss.position().distanceTo(player.position()));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.7f, 1.0f);
        player.sendSystemMessage(Component.literal(
                "§c☠ [Охота] §fЦель §e" + spec.nameRu() + " §f(Тир " + roman(spec.tier()) + ") замечена в §a"
                        + dist + "м§f! Мутатор: " + mutator.colorCode() + mutator.nameRu()
                        + " §7(" + mutator.descRu() + "). §eБлижний бой -75% — бей из огнестрела!"
        ));
        return "Цель «" + spec.nameRu() + "» (" + mutator.nameRu() + ") появилась в " + dist + "м!";
    }

    public static String cancelBounty(ServerPlayer player) {
        ActiveBounty ab = ACTIVE_BY_PLAYER.remove(player.getUUID());
        if (ab == null) return "ERROR:Нет активной охоты";
        ACTIVE_BY_ENTITY.remove(ab.entityId);
        ab.bossBar.removeAllPlayers();

        ServerLevel level = player.server.getLevel(ab.dimension);
        if (level != null) {
            discardIfAlive(level, ab.entityId);
            for (UUID gid : ab.guardIds) {
                discardIfAlive(level, gid);
            }
        }
        return "Охота отменена.";
    }

    public static void onPlayerLogout(ServerPlayer player) {
        ActiveBounty ab = ACTIVE_BY_PLAYER.remove(player.getUUID());
        if (ab == null) return;
        ACTIVE_BY_ENTITY.remove(ab.entityId);
        ab.bossBar.removeAllPlayers();
        ServerLevel level = player.server.getLevel(ab.dimension);
        if (level != null) {
            discardIfAlive(level, ab.entityId);
            for (UUID gid : ab.guardIds) {
                discardIfAlive(level, gid);
            }
        }
    }

    private static void discardIfAlive(ServerLevel level, UUID uuid) {
        Entity e = level.getEntity(uuid);
        if (e != null && e.isAlive()) {
            e.discard();
        }
    }

    private static Mob spawnBountyEntity(ServerLevel level, BlockPos pos, TierSpec spec, Mutator mutator, ServerPlayer owner) {
        EntityType<? extends Mob> type;
        int roll = ThreadLocalRandom.current().nextInt(3);
        if (spec.tier() == 1) {
            type = switch (roll) {
                case 0 -> EntityType.WITHER_SKELETON;
                case 1 -> EntityType.VINDICATOR;
                default -> EntityType.PILLAGER;
            };
        } else if (spec.tier() == 2) {
            type = switch (roll) {
                case 0 -> EntityType.PIGLIN_BRUTE;
                case 1 -> EntityType.VINDICATOR;
                default -> EntityType.WITHER_SKELETON;
            };
        } else {
            type = (roll == 0) ? EntityType.PIGLIN_BRUTE : EntityType.WITHER_SKELETON;
        }

        Mob mob = type.create(level);
        if (mob == null) return null;

        mob.moveTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5,
                ThreadLocalRandom.current().nextFloat() * 360.0f, 0.0f);
        mob.setPersistenceRequired();
        if (mob instanceof AbstractPiglin piglin) {
            piglin.setImmuneToZombification(true);
        }

        setAttr(mob, Attributes.MAX_HEALTH, spec.maxHp());
        mob.setHealth((float) spec.maxHp());
        setAttr(mob, Attributes.ARMOR, spec.armor());
        setAttr(mob, Attributes.ARMOR_TOUGHNESS, spec.toughness());
        setAttr(mob, Attributes.ATTACK_DAMAGE, spec.attackDamage());
        setAttr(mob, Attributes.MOVEMENT_SPEED, spec.moveSpeed());
        setAttr(mob, Attributes.FOLLOW_RANGE, 64.0);
        setAttr(mob, Attributes.KNOCKBACK_RESISTANCE, spec.tier() == 3 ? 0.9 : (spec.tier() == 2 ? 0.65 : 0.45));

        equipArmorAndWeapon(level, mob, spec.tier());

        mob.setCustomName(Component.literal("§c☠ " + spec.nameRu() + " §7[" + mutator.colorCode() + mutator.nameRu() + "§7]"));
        mob.setCustomNameVisible(true);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 600, 0, false, false));
        if (spec.tier() >= 2) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 600, 0, false, false));
        }

        mob.getPersistentData().putBoolean(TAG_BOUNTY, true);
        mob.getPersistentData().putUUID(TAG_OWNER, owner.getUUID());
        mob.getPersistentData().putInt(TAG_TIER, spec.tier());
        mob.getPersistentData().putString(TAG_MUTATOR, mutator.name());

        mob.setTarget(owner);
        level.addFreshEntity(mob);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 20, 0.5, 0.8, 0.5, 0.05);
        return mob;
    }

    private static Mob spawnGuard(ServerLevel level, BlockPos pos, TierSpec spec, ServerPlayer owner) {
        EntityType<? extends Mob> type = ThreadLocalRandom.current().nextBoolean()
                ? EntityType.PILLAGER : EntityType.SKELETON;
        Mob guard = type.create(level);
        if (guard == null) return null;

        guard.moveTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 0.0f, 0.0f);
        guard.setPersistenceRequired();
        guard.getPersistentData().putBoolean(TAG_BOUNTY_GUARD, true);
        guard.getPersistentData().putInt(TAG_TIER, spec.tier());
        setAttr(guard, Attributes.MAX_HEALTH, spec.guardHp());
        guard.setHealth((float) spec.guardHp());
        setAttr(guard, Attributes.ARMOR, spec.tier() == 3 ? 12.0 : (spec.tier() == 2 ? 8.0 : 5.0));
        setAttr(guard, Attributes.KNOCKBACK_RESISTANCE, spec.tier() >= 2 ? 0.5 : 0.25);
        setAttr(guard, Attributes.FOLLOW_RANGE, 56.0);

        Holder<Enchantment> power = level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.POWER);

        if (type == EntityType.PILLAGER) {
            guard.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(Items.CROSSBOW), power, spec.tier() == 3 ? 3 : 2));
        } else {
            guard.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(Items.BOW), power, spec.tier() == 3 ? 3 : 2));
        }
        guard.setItemSlot(EquipmentSlot.HEAD, new ItemStack(spec.tier() >= 2 ? Items.DIAMOND_HELMET : Items.IRON_HELMET));
        guard.setItemSlot(EquipmentSlot.CHEST, new ItemStack(spec.tier() == 3 ? Items.DIAMOND_CHESTPLATE : Items.IRON_CHESTPLATE));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            guard.setDropChance(slot, 0.0f);
        }

        guard.setCustomName(Component.literal("§7Охрана цели"));
        guard.setTarget(owner);
        level.addFreshEntity(guard);
        return guard;
    }

    private static void equipArmorAndWeapon(ServerLevel level, Mob mob, int tier) {
        var enchReg = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> prot = enchReg.getHolderOrThrow(Enchantments.PROTECTION);
        Holder<Enchantment> sharp = enchReg.getHolderOrThrow(Enchantments.SHARPNESS);

        if (tier == 1) {
            mob.setItemSlot(EquipmentSlot.HEAD, enchant(new ItemStack(Items.DIAMOND_HELMET), prot, 1));
            mob.setItemSlot(EquipmentSlot.CHEST, enchant(new ItemStack(Items.DIAMOND_CHESTPLATE), prot, 1));
            mob.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(Items.IRON_SWORD), sharp, 2));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CROSSBOW));
        } else if (tier == 2) {
            mob.setItemSlot(EquipmentSlot.HEAD, enchant(new ItemStack(Items.DIAMOND_HELMET), prot, 2));
            mob.setItemSlot(EquipmentSlot.CHEST, enchant(new ItemStack(Items.NETHERITE_CHESTPLATE), prot, 2));
            mob.setItemSlot(EquipmentSlot.LEGS, enchant(new ItemStack(Items.DIAMOND_LEGGINGS), prot, 1));
            mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            mob.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(Items.DIAMOND_AXE), sharp, 3));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CROSSBOW));
        } else {
            mob.setItemSlot(EquipmentSlot.HEAD, enchant(new ItemStack(Items.NETHERITE_HELMET), prot, 3));
            mob.setItemSlot(EquipmentSlot.CHEST, enchant(new ItemStack(Items.NETHERITE_CHESTPLATE), prot, 3));
            mob.setItemSlot(EquipmentSlot.LEGS, enchant(new ItemStack(Items.NETHERITE_LEGGINGS), prot, 2));
            mob.setItemSlot(EquipmentSlot.FEET, enchant(new ItemStack(Items.NETHERITE_BOOTS), prot, 2));
            mob.setItemSlot(EquipmentSlot.MAINHAND, enchant(new ItemStack(Items.NETHERITE_AXE), sharp, 4));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CROSSBOW));
        }

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setDropChance(slot, 0.0f);
        }
    }

    private static ItemStack enchant(ItemStack stack, Holder<Enchantment> ench, int lvl) {
        stack.enchant(ench, lvl);
        return stack;
    }

    private static void setAttr(Mob mob, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double val) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(val);
    }

    public static boolean isBountyEntity(Entity entity) {
        return entity != null && (entity.getPersistentData().getBoolean(TAG_BOUNTY)
                || entity.getPersistentData().getBoolean(TAG_BOUNTY_GUARD));
    }

    public static boolean isGunDamage(DamageSource source) {
        if (source == null) return false;
        Entity direct = source.getDirectEntity();
        if (direct != null) {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType());
            if (key != null && "tacz".equalsIgnoreCase(key.getNamespace())) return true;
        }
        String msgId = source.getMsgId();
        if (msgId != null) {
            String low = msgId.toLowerCase(Locale.ROOT);
            return low.contains("tacz") || low.contains("bullet");
        }
        return false;
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (Boolean.TRUE.equals(APPLYING_CHIP_DAMAGE.get())) return;
        LivingEntity victim = event.getEntity();
        if (victim == null || victim.level().isClientSide()) return;
        DamageSource source = event.getSource();
        if (source == null) return;

        // 1. Anti-Cheese + Anti-Melee Armor on Bounty Targets & Guards
        if (isBountyEntity(victim)) {
            if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.FALL)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR)
                    || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)) {
                event.setCanceled(true);
                return;
            }
            if (!isGunDamage(source) && source.getEntity() instanceof ServerPlayer sp) {
                event.setAmount(event.getAmount() * ExodusBalanceConfig.current().bounty().meleeDamageMultiplier());
                long now = System.currentTimeMillis();
                long last = MELEE_WARN_THROTTLE.getOrDefault(sp.getUUID(), 0L);
                if (now - last >= 2000L) {
                    MELEE_WARN_THROTTLE.put(sp.getUUID(), now);
                    sp.displayClientMessage(Component.literal("§c[Броня от ближнего боя!] §fИспользуй огнестрел!"), true);
                }
            }
        }

        // 2. Bounty Mutator & Armor-Piercing Chip Damage on-hit against player
        if (victim instanceof ServerPlayer targetPlayer) {
            Entity direct = source.getDirectEntity();
            if (direct != null && direct.getPersistentData().getBoolean(TAG_PROJ)) {
                Mutator pm = Mutator.byName(direct.getPersistentData().getString(TAG_MUTATOR));
                int projTier = direct.getPersistentData().getInt(TAG_TIER);
                if (pm == Mutator.CRYO) {
                    targetPlayer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 0, false, true));
                } else if (pm == Mutator.PYRO) {
                    targetPlayer.igniteForSeconds(4.0f);
                } else if (pm == Mutator.VAMPIRIC && source.getEntity() instanceof LivingEntity boss && boss.isAlive()) {
                    boss.heal(5.0f);
                }
                if (projTier >= 3) {
                    targetPlayer.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0, false, true));
                }
                if (direct instanceof AbstractArrow && targetPlayer.level() instanceof ServerLevel sl) {
                    String dmgId = source.type() != null ? source.type().msgId() : "";
                    if (!"magic".equals(dmgId) && !"indirectMagic".equals(dmgId)) {
                        TierSpec ts = getSpec(projTier);
                        float chip = ts != null ? ts.chipDamage() : (projTier == 3 ? 5.0f : (projTier == 2 ? 3.5f : 2.0f));
                        if (chip > 0.0f) {
                            APPLYING_CHIP_DAMAGE.set(Boolean.TRUE);
                            try {
                                targetPlayer.hurt(sl.damageSources().magic(), chip);
                            } finally {
                                APPLYING_CHIP_DAMAGE.set(Boolean.FALSE);
                            }
                        }
                    }
                }
            }
            if (source.getEntity() instanceof LivingEntity attacker && isBountyEntity(attacker)
                    && (direct == null || !direct.getPersistentData().getBoolean(TAG_PROJ))) {
                Mutator m = Mutator.byName(attacker.getPersistentData().getString(TAG_MUTATOR));
                if (m == Mutator.VAMPIRIC) {
                    attacker.heal(6.0f);
                    if (attacker.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.WITCH, attacker.getX(), attacker.getY() + 1.2, attacker.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
                    }
                } else if (m == Mutator.PYRO) {
                    targetPlayer.igniteForSeconds(4.0f);
                    if (attacker.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.FLAME, targetPlayer.getX(), targetPlayer.getY() + 1.0, targetPlayer.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
                    }
                }
            }
        }
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) return;

        ActiveBounty ab = ACTIVE_BY_ENTITY.remove(entity.getUUID());
        if (ab == null) return;

        ACTIVE_BY_PLAYER.remove(ab.playerId);
        ab.bossBar.removeAllPlayers();

        ServerLevel level = entity.level() instanceof ServerLevel sl ? sl : null;
        if (level != null) {
            for (UUID gid : ab.guardIds) {
                discardIfAlive(level, gid);
            }
        }

        ServerPlayer owner = null;
        if (entity.getServer() != null) {
            owner = entity.getServer().getPlayerList().getPlayer(ab.playerId);
        }
        if (owner == null && event.getSource() != null && event.getSource().getEntity() instanceof ServerPlayer sp) {
            owner = sp;
        }
        if (owner == null) return;

        TierSpec spec = ab.spec;
        PlayerCS2Data.addCases(owner, spec.rewardCases(), "casesFromBounties");
        PlayerCS2Data.addVirtualCoin(owner, spec.rewardCoinKey(), spec.rewardCoins());
        owner.giveExperiencePoints(spec.rewardXp());
        PlayerCS2Data.incrementCounter(owner, "bountiesCompleted", 1);

        String itemSummary;
        if (spec.tier() == 1) {
            PlayerCS2Data.giveOrDrop(owner, new ItemStack(Items.DIAMOND, 2));
            itemSummary = "2× Алмаз";
        } else if (spec.tier() == 2) {
            PlayerCS2Data.giveOrDrop(owner, new ItemStack(Items.NETHERITE_SCRAP, 1));
            PlayerCS2Data.giveOrDrop(owner, new ItemStack(Items.EMERALD, 4));
            itemSummary = "1× Незерит. лом, 4× Изумруд";
        } else {
            PlayerCS2Data.giveOrDrop(owner, new ItemStack(Items.NETHERITE_INGOT, 1));
            itemSummary = "1× Незерит. слиток";
        }

        ContractManager.onBountyKill(owner);

        owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
        if (owner.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                    entity.getX(), entity.getY() + 1.0, entity.getZ(), 36, 0.5, 0.7, 0.5, 0.25);
        }
        owner.sendSystemMessage(Component.literal(
                "§a★ [Охота выполнена!] §fЦель «" + spec.nameRu() + "» устранена! Награда: §a+"
                        + spec.rewardCases() + " " + PlayerCS2Data.pluralCases(spec.rewardCases())
                        + "§f, §e+" + PlayerCS2Data.formatCoinsRu(spec.rewardCoinKey(), spec.rewardCoins())
                        + "§f, §b+" + spec.rewardXp() + " XP§f, §d" + itemSummary
        ));
        ModNetworking.sendSync(owner, false, "");
    }

    public static void tickServer(MinecraftServer server) {
        if (ACTIVE_BY_PLAYER.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, ActiveBounty>> it = ACTIVE_BY_PLAYER.entrySet().iterator();

        while (it.hasNext()) {
            ActiveBounty ab = it.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(ab.playerId);
            ServerLevel level = server.getLevel(ab.dimension);
            if (player == null || level == null) {
                cleanupEntry(it, ab, level);
                continue;
            }
            if (now >= ab.expireAtMs) {
                player.sendSystemMessage(Component.literal("§7[Охота] Время вышло — цель «" + ab.targetName + "» скрылась."));
                cleanupEntry(it, ab, level);
                continue;
            }
            Entity raw = level.getEntity(ab.entityId);
            if (!(raw instanceof LivingEntity mob) || !mob.isAlive()) {
                cleanupEntry(it, ab, level);
                continue;
            }

            if (!mob.hasEffect(MobEffects.GLOWING)) {
                mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 120, 0, false, false));
            }

            ab.bossBar.setProgress(Math.max(0.0f, Math.min(1.0f, mob.getHealth() / mob.getMaxHealth())));
            int dist = (int) Math.round(mob.position().distanceTo(player.position()));
            int secLeft = (int) Math.max(0L, (ab.expireAtMs - now) / 1000L);
            ab.bossBar.setName(Component.literal(
                    "§c☠ [Тир " + roman(ab.spec.tier()) + "] " + ab.targetName
                            + " • " + ab.mutator.colorCode() + ab.mutator.nameRu()
                            + " §7(" + dist + "м • " + formatMmSs(secLeft) + ")"
            ));

            // Dismount anti-cheese
            if (mob.isPassenger()) mob.stopRiding();

            ab.tickCounter++;
            // Tier 3 50% HP Emergency Reinforcements (once)
            if (ab.spec.tier() == 3 && !ab.reinforcementsSpawned && mob.getHealth() <= mob.getMaxHealth() * 0.5f) {
                ab.reinforcementsSpawned = true;
                for (int i = 0; i < 2; i++) {
                    BlockPos gp = mob.blockPosition().offset(i == 0 ? 3 : -3, 0, i == 0 ? 2 : -2);
                    Mob gMob = spawnGuard(level, gp, ab.spec, player);
                    if (gMob != null) ab.guardIds.add(gMob.getUUID());
                }
                player.displayClientMessage(Component.literal("§c☠ Босс вызвал подкрепление!"), true);
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.9f, 1.0f);
            }

            // Mutator passive tick effects (called every 5 ticks = 0.25s)
            if (ab.mutator == Mutator.BERSERK && mob.getHealth() <= mob.getMaxHealth() * 0.5f) {
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1, false, false));
                if (ab.tickCounter % 2 == 0) {
                    level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY() + 1.8, mob.getZ(), 2, 0.3, 0.2, 0.3, 0.02);
                }
            } else if (ab.mutator == Mutator.CRYO && ab.tickCounter % 8 == 0) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY() + 0.8, mob.getZ(), 14, 1.8, 0.5, 1.8, 0.02);
                for (Player p : level.players()) {
                    if (p.distanceToSqr(mob) <= 4.5 * 4.5 && !p.isCreative()) {
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true));
                    }
                }
            } else if (ab.mutator == Mutator.PYRO && ab.tickCounter % 4 == 0) {
                level.sendParticles(ParticleTypes.FLAME, mob.getX(), mob.getY() + 1.0, mob.getZ(), 4, 0.35, 0.5, 0.35, 0.02);
            } else if (ab.mutator == Mutator.VAMPIRIC && ab.tickCounter % 6 == 0) {
                level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + 1.2, mob.getZ(), 3, 0.3, 0.4, 0.3, 0.02);
            }

            // Close-Range Shockwave Counter (anti face-tank)
            if (ab.shockwaveCooldownTicks > 0) ab.shockwaveCooldownTicks--;
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()
                    && dist < 3.8 && ab.shockwaveCooldownTicks <= 0) {
                ab.shockwaveCooldownTicks = 20; // 5s
                Vec3 push = player.position().subtract(mob.position());
                Vec3 h = new Vec3(push.x, 0.0, push.z);
                if (h.lengthSqr() > 1e-4) {
                    h = h.normalize().scale(0.85);
                    player.setDeltaMovement(h.x, 0.35, h.z);
                    player.hurtMarked = true;
                }
                float swDmg = ab.spec.shockwaveDamage();
                if (swDmg > 0.0f) {
                    player.hurt(level.damageSources().indirectMagic(mob, mob), swDmg);
                }
                level.sendParticles(ParticleTypes.EXPLOSION, mob.getX(), mob.getY() + 0.8, mob.getZ(), 2, 0.3, 0.2, 0.3, 0.0);
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.75f, 1.1f);
            }

            // Tactical Leap / Gap-Closer (Tier 2 & 3)
            if (ab.leapCooldownTicks > 0) ab.leapCooldownTicks--;
            if (ab.spec.tier() >= 2 && player.isAlive() && !player.isCreative() && !player.isSpectator()
                    && dist >= 7 && dist <= 26 && ab.leapCooldownTicks <= 0 && mob.hasLineOfSight(player)) {
                ab.leapCooldownTicks = 24; // 6s
                Vec3 dir = player.position().subtract(mob.position());
                Vec3 h = new Vec3(dir.x, 0.0, dir.z);
                if (h.lengthSqr() > 1e-4) {
                    h = h.normalize().scale(0.95);
                    mob.setDeltaMovement(h.x, 0.55, h.z);
                    mob.hurtMarked = true;
                }
                level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.4, mob.getZ(), 10, 0.4, 0.2, 0.4, 0.05);
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 0.8f, 1.25f);
                if (dist <= 4.5) {
                    player.hurt(level.damageSources().mobAttack(mob), ab.spec.tier() == 3 ? 9.0f : 6.0f);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, true));
                }
            }

            // Aggressive Ranged Burst Fire AI with Predictive Lead
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()
                    && dist >= 2.0 && dist <= 48.0 && mob.hasLineOfSight(player)) {
                if (ab.burstRemaining > 0) {
                    fireBossShot(level, mob, player, ab.spec, ab.mutator, false);
                    ab.burstRemaining--;
                } else {
                    ab.shootCooldownTicks--;
                    if (ab.shootCooldownTicks <= 0) {
                        int burst = Math.max(1, ab.spec.burstShots());
                        int cd = Math.max(2, ab.spec.shootCooldownTicks());
                        if (ab.mutator == Mutator.BERSERK && mob.getHealth() <= mob.getMaxHealth() * 0.5f) {
                            cd = Math.max(3, (int) (cd * 0.65));
                        }
                        ab.volleyCount++;
                        boolean bonusFireball = (ab.spec.tier() == 2 && ab.volleyCount % 3 == 0)
                                || (ab.spec.tier() == 3 && ab.volleyCount % 2 == 0);
                        fireBossShot(level, mob, player, ab.spec, ab.mutator, bonusFireball);
                        ab.burstRemaining = burst - 1;
                        ab.shootCooldownTicks = cd;
                    }
                }
            } else if (ab.shootCooldownTicks > 0) {
                ab.shootCooldownTicks--;
            }

            // Bounty Guard Suppressing Fire every 16 ticks (4s)
            if (ab.tickCounter % 16 == 0 && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                for (UUID gid : ab.guardIds) {
                    Entity ge = level.getEntity(gid);
                    if (ge instanceof Mob gMob && gMob.isAlive()) {
                        if (gMob.isPassenger()) gMob.stopRiding();
                        if (gMob.distanceToSqr(player) <= 36.0 * 36.0 && gMob.hasLineOfSight(player)) {
                            fireGuardShot(level, gMob, player, ab.spec.tier());
                        }
                    }
                }
            }
        }
    }

    private static void fireBossShot(ServerLevel level, LivingEntity mob, ServerPlayer target,
                                     TierSpec spec, Mutator mutator, boolean bonusFireball) {
        double sx = mob.getX();
        double sy = mob.getEyeY() - 0.15;
        double sz = mob.getZ();
        float speed = switch (spec.tier()) {
            case 1 -> 2.65f;
            case 2 -> 2.95f;
            default -> 3.30f;
        };
        double dmg = spec.arrowDamage();
        float spread = switch (spec.tier()) {
            case 1 -> 1.5f;
            case 2 -> 1.0f;
            default -> 0.7f;
        };
        double horizDist = Math.sqrt(Math.pow(target.getX() - sx, 2) + Math.pow(target.getZ() - sz, 2));
        Vec3 lead = target.getDeltaMovement().scale((horizDist / speed) * 0.65);
        double dx = (target.getX() + lead.x) - sx;
        double dy = (target.getY() + target.getBbHeight() * 0.55) - sy;
        double dz = (target.getZ() + lead.z) - sz;
        dy += horizDist * 0.04;

        SpectralArrow arrow = new SpectralArrow(level, mob, new ItemStack(Items.SPECTRAL_ARROW), new ItemStack(Items.CROSSBOW));
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setPos(sx, sy, sz);
        arrow.setBaseDamage(dmg);
        if (spec.tier() >= 2) arrow.setCritArrow(true);
        if (mutator == Mutator.PYRO) arrow.igniteForSeconds(5.0f);
        arrow.getPersistentData().putBoolean(TAG_PROJ, true);
        arrow.getPersistentData().putInt(TAG_TIER, spec.tier());
        arrow.getPersistentData().putString(TAG_MUTATOR, mutator.name());
        arrow.shoot(dx, dy, dz, speed, spread);
        level.addFreshEntity(arrow);

        Vec3 lookDir = new Vec3(dx, dy, dz).normalize();
        level.sendParticles(ParticleTypes.SMOKE, sx + lookDir.x * 0.7, sy + lookDir.y * 0.7, sz + lookDir.z * 0.7, 5, 0.08, 0.08, 0.08, 0.02);
        level.sendParticles(ParticleTypes.FLAME, sx + lookDir.x * 0.7, sy + lookDir.y * 0.7, sz + lookDir.z * 0.7, 3, 0.05, 0.05, 0.05, 0.02);
        level.playSound(null, sx, sy, sz, SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 0.95f, spec.tier() == 3 ? 0.85f : 1.0f);
        if (spec.tier() >= 2) {
            level.playSound(null, sx, sy, sz, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 0.45f, 1.35f);
        }

        if (bonusFireball) {
            Vec3 fbVel = lookDir.scale(0.92);
            SmallFireball fb = new SmallFireball(level, mob, fbVel);
            fb.setPos(sx + lookDir.x * 0.8, sy + lookDir.y * 0.8, sz + lookDir.z * 0.8);
            fb.getPersistentData().putBoolean(TAG_PROJ, true);
            fb.getPersistentData().putInt(TAG_TIER, spec.tier());
            fb.getPersistentData().putString(TAG_MUTATOR, Mutator.PYRO.name());
            level.addFreshEntity(fb);
            level.playSound(null, sx, sy, sz, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0f, 0.8f);
        }
    }

    private static void fireGuardShot(ServerLevel level, LivingEntity mob, ServerPlayer target, int tier) {
        double sx = mob.getX();
        double sy = mob.getEyeY() - 0.15;
        double sz = mob.getZ();
        double dx = target.getX() - sx;
        double dy = (target.getY() + target.getBbHeight() * 0.55) - sy;
        double dz = target.getZ() - sz;
        SpectralArrow arrow = new SpectralArrow(level, mob, new ItemStack(Items.SPECTRAL_ARROW), new ItemStack(Items.BOW));
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setPos(sx, sy, sz);
        arrow.setBaseDamage(tier == 3 ? 5.0 : 3.5);
        arrow.getPersistentData().putBoolean(TAG_PROJ, true);
        arrow.getPersistentData().putInt(TAG_TIER, tier);
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.04, dz, 2.2f, 2.4f);
        level.addFreshEntity(arrow);
        level.playSound(null, sx, sy, sz, SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 0.65f, 1.15f);
    }

    private static void cleanupEntry(Iterator<Map.Entry<UUID, ActiveBounty>> it, ActiveBounty ab, ServerLevel level) {
        it.remove();
        ACTIVE_BY_ENTITY.remove(ab.entityId);
        ab.bossBar.removeAllPlayers();
        if (level != null) {
            discardIfAlive(level, ab.entityId);
            for (UUID gid : ab.guardIds) {
                discardIfAlive(level, gid);
            }
        }
    }

    private static BlockPos findSpawnPos(ServerLevel level, ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        boolean skyOpen = level.canSeeSky(origin);
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        for (int attempt = 0; attempt < 28; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double dist = 18.0 + rng.nextDouble() * 12.0;
            int x = origin.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = origin.getZ() + (int) Math.round(Math.sin(angle) * dist);

            if (skyOpen) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - origin.getY()) <= 14) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (isSafeStanding(level, pos)) return pos;
                }
            } else {
                for (int dy = 0; dy <= 8; dy++) {
                    for (int sign : (dy == 0 ? new int[]{0} : new int[]{1, -1})) {
                        BlockPos pos = new BlockPos(x, origin.getY() + dy * sign, z);
                        if (isSafeStanding(level, pos)) return pos;
                    }
                }
            }
        }

        // Safe fallback in front of player
        double yaw = Math.toRadians(player.getYRot());
        int fx = origin.getX() + (int) Math.round(-Math.sin(yaw) * 10.0);
        int fz = origin.getZ() + (int) Math.round(Math.cos(yaw) * 10.0);
        int fy = skyOpen ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fx, fz) : origin.getY();
        BlockPos fallback = new BlockPos(fx, fy, fz);
        return isSafeStanding(level, fallback) ? fallback : origin.offset(6, 0, 6);
    }

    private static boolean isSafeStanding(ServerLevel level, BlockPos pos) {
        if (pos.getY() <= level.getMinBuildHeight() + 2 || pos.getY() >= level.getMaxBuildHeight() - 3) return false;
        BlockPos below = pos.below();
        var belowState = level.getBlockState(below);
        if (!belowState.blocksMotion() || !belowState.getFluidState().isEmpty()) return false;
        var feet = level.getBlockState(pos);
        var head = level.getBlockState(pos.above());
        return !feet.blocksMotion() && feet.getFluidState().isEmpty()
                && !head.blocksMotion() && head.getFluidState().isEmpty();
    }

    private static String roman(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> String.valueOf(tier);
        };
    }

    public static String formatMmSs(int sec) {
        int m = Math.max(0, sec) / 60;
        int s = Math.max(0, sec) % 60;
        return m + ":" + (s < 10 ? "0" + s : String.valueOf(s));
    }

    public static JsonObject toJson(ServerPlayer player) {
        JsonObject o = new JsonObject();
        ActiveBounty ab = ACTIVE_BY_PLAYER.get(player.getUUID());
        o.addProperty("active", ab != null);
        if (ab != null) {
            o.addProperty("tier", ab.spec.tier());
            o.addProperty("name", ab.targetName);
            o.addProperty("mutator", ab.mutator.nameRu());
            o.addProperty("secLeft", (int) Math.max(0L, (ab.expireAtMs - System.currentTimeMillis()) / 1000L));
        } else {
            o.addProperty("tier", 0);
            o.addProperty("name", "");
            o.addProperty("mutator", "");
            o.addProperty("secLeft", 0);
        }
        JsonArray cds = new JsonArray();
        cds.add(PlayerCS2Data.getBountyCooldownSec(player, 1));
        cds.add(PlayerCS2Data.getBountyCooldownSec(player, 2));
        cds.add(PlayerCS2Data.getBountyCooldownSec(player, 3));
        o.add("cooldowns", cds);
        return o;
    }
}
