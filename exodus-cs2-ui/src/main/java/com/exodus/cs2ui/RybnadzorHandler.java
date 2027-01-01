package com.exodus.cs2ui;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RybnadzorHandler {
    public static final ResourceLocation RYBNADZOR_ID =
            ResourceLocation.fromNamespaceAndPath("exodus", "rybnadzor");
    private static final String TAG_RESPAWN = "rybnadzor_respawn";
    private static final String TAG_LEGIT_TOSS = "rybnadzor_legit_toss";
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final class InterceptedDrop {
        final boolean isOffhand;
        final ItemStack droppedCopy;
        final double x, y, z;
        final double vx, vy, vz;
        final boolean isExactMatch;
        final boolean fromLoadout;

        InterceptedDrop(boolean isOffhand, ItemStack droppedCopy,
                        double x, double y, double z,
                        double vx, double vy, double vz,
                        boolean isExactMatch, boolean fromLoadout) {
            this.isOffhand = isOffhand;
            this.droppedCopy = droppedCopy;
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.isExactMatch = isExactMatch;
            this.fromLoadout = fromLoadout;
        }
    }

    private static final class PlayerGuard {
        ServerPlayer player;
        ItemStack snapMain = ItemStack.EMPTY;
        ItemStack snapOff = ItemStack.EMPTY;
        int selectedSlot = 0;
        int loadoutActiveSlot = -1;
        ItemStack snapLoadout = ItemStack.EMPTY;
        long lastHurtTick = -100L;
        LivingEntity lastAttacker = null;
        long lastLegitTossTick = -100L;
        final List<InterceptedDrop> intercepted = new ArrayList<>();

        PlayerGuard(ServerPlayer player) {
            this.player = player;
        }

        void snapshot(ServerPlayer sp) {
            this.player = sp;
            this.selectedSlot = sp.getInventory().selected;
            this.snapMain = sp.getMainHandItem().copy();
            this.snapOff = sp.getOffhandItem().copy();
            LoadoutState ls = LoadoutManager.getState(sp);
            this.loadoutActiveSlot = ls.getActiveSlot();
            if (this.loadoutActiveSlot >= 0) {
                this.snapLoadout = ls.getSlot(this.loadoutActiveSlot).copy();
            } else {
                this.snapLoadout = ItemStack.EMPTY;
            }
        }
    }

    private static final Map<UUID, PlayerGuard> GUARDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_NOTIFY_TICK = new ConcurrentHashMap<>();

    private RybnadzorHandler() {}

    private static boolean containsRybnadzor(ItemEnchantments enchs) {
        if (enchs == null || enchs.isEmpty()) return false;
        for (Holder<Enchantment> holder : enchs.keySet()) {
            Optional<net.minecraft.resources.ResourceKey<Enchantment>> keyOpt = holder.unwrapKey();
            if (keyOpt.isPresent() && RYBNADZOR_ID.equals(keyOpt.get().location())) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasRybnadzor(ServerPlayer player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armor = player.getItemBySlot(slot);
            if (armor.isEmpty()) continue;
            if (containsRybnadzor(armor.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY))) {
                return true;
            }
            if (containsRybnadzor(armor.getTagEnchantments())) {
                return true;
            }
        }
        return false;
    }

    public static void notifyProtected(ServerPlayer sp) {
        long tick = sp.server.getTickCount();
        UUID uuid = sp.getUUID();
        long last = LAST_NOTIFY_TICK.getOrDefault(uuid, -100L);
        if (tick - last >= 20L) {
            LAST_NOTIFY_TICK.put(uuid, tick);
            sp.displayClientMessage(Component.literal("§b✦ Рыбнадзор защитил предмет в руках!"), true);
            sp.serverLevel().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.25f);
        }
    }

    private static boolean hasHostileMobNear(ServerLevel level, ServerPlayer sp, double radius) {
        AABB box = sp.getBoundingBox().inflate(radius, 4.0, radius);
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != sp && e instanceof Enemy);
        return !list.isEmpty();
    }

    private static int countMissing(ItemStack snap, ItemStack cur) {
        if (snap.isEmpty()) return 0;
        if (cur.isEmpty()) return snap.getCount();
        if (ItemStack.isSameItemSameComponents(snap, cur) || ItemStack.isSameItem(snap, cur)) {
            return Math.max(0, snap.getCount() - cur.getCount());
        }
        return 0;
    }

    private static void respawnItem(ServerLevel level, InterceptedDrop d) {
        ItemEntity ie = new ItemEntity(level, d.x, d.y, d.z, d.droppedCopy.copy());
        ie.setDeltaMovement(d.vx, d.vy, d.vz);
        ie.setDefaultPickUpDelay();
        ie.getPersistentData().putBoolean(TAG_RESPAWN, true);
        level.addFreshEntity(ie);
    }

    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        UUID id = sp.getUUID();
        if (!sp.isAlive() || !hasRybnadzor(sp)) {
            GUARDS.remove(id);
            return;
        }
        PlayerGuard guard = GUARDS.computeIfAbsent(id, k -> new PlayerGuard(sp));
        guard.snapshot(sp);
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!sp.isAlive() || !hasRybnadzor(sp)) return;

        Entity atk = event.getSource().getEntity();
        if (atk == null) atk = event.getSource().getDirectEntity();
        if (atk == null || atk == sp) return;

        PlayerGuard guard = GUARDS.computeIfAbsent(sp.getUUID(), k -> new PlayerGuard(sp));
        guard.snapshot(sp);
        guard.lastHurtTick = sp.server.getTickCount();
        guard.lastAttacker = (atk instanceof LivingEntity le) ? le : null;
    }

    public static void onItemToss(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        event.getEntity().getPersistentData().putBoolean(TAG_LEGIT_TOSS, true);
        PlayerGuard guard = GUARDS.get(sp.getUUID());
        if (guard != null) {
            guard.lastLegitTossTick = sp.server.getTickCount();
            guard.snapshot(sp);
        }
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ItemEntity ie)) return;
        if (GUARDS.isEmpty()) return;

        ItemStack dropped = ie.getItem();
        if (dropped.isEmpty()) return;
        if (ie.getPersistentData().getBoolean(TAG_RESPAWN)) return;
        if (ie.getPersistentData().getBoolean(TAG_LEGIT_TOSS)) return;

        Entity owner = ie.getOwner();
        long tick = sl.getServer().getTickCount();
        for (PlayerGuard guard : GUARDS.values()) {
            ServerPlayer sp = guard.player;
            if (sp == null || !sp.isAlive() || sp.isDeadOrDying() || sp.isRemoved()) continue;
            if (sp.serverLevel() != sl) continue;
            if (owner != null && owner != sp) continue;
            if (guard.lastLegitTossTick == tick) continue;

            double dx = ie.getX() - sp.getX();
            double dz = ie.getZ() - sp.getZ();
            double xzDistSq = dx * dx + dz * dz;
            double dy = Math.abs(ie.getY() - sp.getY());
            if (dy > 3.0) continue;

            boolean hurtRecent = (tick - guard.lastHurtTick <= 2L) && (xzDistSq <= 25.0);
            boolean spawnedAtPlayer = (xzDistSq <= 1.0) && (dy <= 2.6);
            if (!hurtRecent && !spawnedAtPlayer) continue;

            // Priority 1: offhand (matches Koboleton steal priority)
            if (matchesSnapshot(dropped, guard.snapOff, hurtRecent, xzDistSq)) {
                boolean exact = ItemStack.isSameItemSameComponents(dropped, guard.snapOff);
                var vel = ie.getDeltaMovement();
                guard.intercepted.add(new InterceptedDrop(
                        true, dropped.copy(),
                        ie.getX(), ie.getY(), ie.getZ(),
                        vel.x, vel.y, vel.z,
                        exact, false
                ));
                event.setCanceled(true);
                return;
            }

            // Priority 2: mainhand (including active Tactical Loadout weapon)
            ItemStack mainSnap = (guard.loadoutActiveSlot >= 0 && !guard.snapLoadout.isEmpty())
                    ? guard.snapLoadout : guard.snapMain;
            if (matchesSnapshot(dropped, mainSnap, hurtRecent, xzDistSq)) {
                boolean exact = ItemStack.isSameItemSameComponents(dropped, mainSnap);
                var vel = ie.getDeltaMovement();
                guard.intercepted.add(new InterceptedDrop(
                        false, dropped.copy(),
                        ie.getX(), ie.getY(), ie.getZ(),
                        vel.x, vel.y, vel.z,
                        exact, guard.loadoutActiveSlot >= 0 && !guard.snapLoadout.isEmpty()
                ));
                event.setCanceled(true);
                return;
            }
        }
    }

    private static boolean matchesSnapshot(ItemStack dropped, ItemStack snap, boolean hurtRecent, double xzDistSq) {
        if (snap.isEmpty() || dropped.getCount() > snap.getCount()) return false;
        if (ItemStack.isSameItemSameComponents(dropped, snap)) return true;
        if (ItemStack.isSameItem(dropped, snap)) {
            return snap.isDamageableItem() || snap.getMaxStackSize() == 1 || (hurtRecent && xzDistSq <= 0.45);
        }
        return false;
    }

    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (GUARDS.isEmpty()) return;
        long tick = event.getServer().getTickCount();

        Iterator<Map.Entry<UUID, PlayerGuard>> it = GUARDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PlayerGuard> entry = it.next();
            UUID uuid = entry.getKey();
            PlayerGuard guard = entry.getValue();
            ServerPlayer sp = guard.player;
            if (sp == null || !sp.isAlive() || sp.isRemoved()) {
                guard.intercepted.clear();
                it.remove();
                continue;
            }

            boolean triggered = false;
            boolean loadoutTouched = false;
            ServerLevel sl = sp.serverLevel();

            // Case 1: Process intercepted ground drops
            if (!guard.intercepted.isEmpty()) {
                List<InterceptedDrop> offDrops = new ArrayList<>();
                List<InterceptedDrop> mainDrops = new ArrayList<>();
                for (InterceptedDrop d : guard.intercepted) {
                    if (d.isOffhand) offDrops.add(d);
                    else mainDrops.add(d);
                }
                guard.intercepted.clear();

                if (!offDrops.isEmpty()) {
                    ItemStack curOff = sp.getOffhandItem();
                    int missing = countMissing(guard.snapOff, curOff);
                    for (InterceptedDrop d : offDrops) {
                        if (missing > 0 && d.droppedCopy.getCount() <= missing) {
                            if (curOff.isEmpty()) {
                                curOff = d.droppedCopy.copy();
                            } else {
                                curOff = curOff.copyWithCount(Math.min(guard.snapOff.getCount(), curOff.getCount() + d.droppedCopy.getCount()));
                            }
                            sp.setItemSlot(EquipmentSlot.OFFHAND, curOff);
                            missing -= d.droppedCopy.getCount();
                            triggered = true;
                        } else if (missing > 0) {
                            int take = missing;
                            if (curOff.isEmpty()) {
                                curOff = d.droppedCopy.copyWithCount(take);
                            } else {
                                curOff = curOff.copyWithCount(Math.min(guard.snapOff.getCount(), curOff.getCount() + take));
                            }
                            sp.setItemSlot(EquipmentSlot.OFFHAND, curOff);
                            missing = 0;
                            triggered = true;
                            ItemStack rem = d.droppedCopy.copyWithCount(d.droppedCopy.getCount() - take);
                            if (!rem.isEmpty()) {
                                respawnItem(sl, new InterceptedDrop(true, rem, d.x, d.y, d.z, d.vx, d.vy, d.vz, d.isExactMatch, false));
                            }
                        } else {
                            // Player didn't lose anything — false positive, respawn safely
                            respawnItem(sl, d);
                        }
                    }
                }

                if (!mainDrops.isEmpty()) {
                    LoadoutState ls = LoadoutManager.getState(sp);
                    if (guard.loadoutActiveSlot >= 0 && !guard.snapLoadout.isEmpty()) {
                        ItemStack curSlot = ls.getSlot(guard.loadoutActiveSlot);
                        boolean restored = false;
                        for (InterceptedDrop d : mainDrops) {
                            if (!restored && curSlot.isEmpty()) {
                                ls.setSlot(guard.loadoutActiveSlot, d.droppedCopy.copy());
                                ls.setActiveSlot(guard.loadoutActiveSlot);
                                restored = true;
                                triggered = true;
                                loadoutTouched = true;
                            } else {
                                respawnItem(sl, d);
                            }
                        }
                    } else {
                        ItemStack curMain = sp.getInventory().getItem(guard.selectedSlot);
                        int missing = countMissing(guard.snapMain, curMain);
                        for (InterceptedDrop d : mainDrops) {
                            if (missing > 0 && d.droppedCopy.getCount() <= missing) {
                                if (curMain.isEmpty()) {
                                    curMain = d.droppedCopy.copy();
                                } else {
                                    curMain = curMain.copyWithCount(Math.min(guard.snapMain.getCount(), curMain.getCount() + d.droppedCopy.getCount()));
                                }
                                sp.getInventory().setItem(guard.selectedSlot, curMain);
                                missing -= d.droppedCopy.getCount();
                                triggered = true;
                            } else if (missing > 0) {
                                int take = missing;
                                if (curMain.isEmpty()) {
                                    curMain = d.droppedCopy.copyWithCount(take);
                                } else {
                                    curMain = curMain.copyWithCount(Math.min(guard.snapMain.getCount(), curMain.getCount() + take));
                                }
                                sp.getInventory().setItem(guard.selectedSlot, curMain);
                                missing = 0;
                                triggered = true;
                                ItemStack rem = d.droppedCopy.copyWithCount(d.droppedCopy.getCount() - take);
                                if (!rem.isEmpty()) {
                                    respawnItem(sl, new InterceptedDrop(false, rem, d.x, d.y, d.z, d.vx, d.vy, d.vz, d.isExactMatch, false));
                                }
                            } else {
                                respawnItem(sl, d);
                            }
                        }
                    }
                }
            }

            // Case 2: Direct steal into attacker's own hand
            if ((tick - guard.lastHurtTick <= 1L) && guard.lastAttacker != null && guard.lastAttacker.isAlive()) {
                LivingEntity atk = guard.lastAttacker;

                // Mainhand / Loadout weapon
                if (guard.loadoutActiveSlot >= 0 && !guard.snapLoadout.isEmpty()) {
                    LoadoutState ls = LoadoutManager.getState(sp);
                    if (ls.getSlot(guard.loadoutActiveSlot).isEmpty()) {
                        if (ItemStack.isSameItem(atk.getMainHandItem(), guard.snapLoadout)) {
                            ItemStack stolen = atk.getMainHandItem().copy();
                            atk.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                            ls.setSlot(guard.loadoutActiveSlot, stolen);
                            ls.setActiveSlot(guard.loadoutActiveSlot);
                            triggered = true;
                            loadoutTouched = true;
                        } else if (ItemStack.isSameItem(atk.getOffhandItem(), guard.snapLoadout)) {
                            ItemStack stolen = atk.getOffhandItem().copy();
                            atk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                            ls.setSlot(guard.loadoutActiveSlot, stolen);
                            ls.setActiveSlot(guard.loadoutActiveSlot);
                            triggered = true;
                            loadoutTouched = true;
                        }
                    }
                } else if (!guard.snapMain.isEmpty() && sp.getInventory().getItem(guard.selectedSlot).isEmpty()) {
                    if (ItemStack.isSameItem(atk.getMainHandItem(), guard.snapMain)) {
                        ItemStack stolen = atk.getMainHandItem().copy();
                        atk.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                        sp.getInventory().setItem(guard.selectedSlot, stolen);
                        triggered = true;
                    } else if (ItemStack.isSameItem(atk.getOffhandItem(), guard.snapMain)) {
                        ItemStack stolen = atk.getOffhandItem().copy();
                        atk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                        sp.getInventory().setItem(guard.selectedSlot, stolen);
                        triggered = true;
                    }
                }

                // Offhand
                if (!guard.snapOff.isEmpty() && sp.getOffhandItem().isEmpty()) {
                    if (ItemStack.isSameItem(atk.getMainHandItem(), guard.snapOff)) {
                        ItemStack stolen = atk.getMainHandItem().copy();
                        atk.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                        sp.setItemSlot(EquipmentSlot.OFFHAND, stolen);
                        triggered = true;
                    } else if (ItemStack.isSameItem(atk.getOffhandItem(), guard.snapOff)) {
                        ItemStack stolen = atk.getOffhandItem().copy();
                        atk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                        sp.setItemSlot(EquipmentSlot.OFFHAND, stolen);
                        triggered = true;
                    }
                }
            }

            if (triggered) {
                sp.inventoryMenu.broadcastChanges();
                if (loadoutTouched) {
                    LoadoutManager.syncToClient(sp);
                }
                guard.snapshot(sp);
                notifyProtected(sp);
            }
        }
    }

    public static void onPlayerLogout(ServerPlayer sp) {
        GUARDS.remove(sp.getUUID());
        LAST_NOTIFY_TICK.remove(sp.getUUID());
    }
}
