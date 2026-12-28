package com.exodus.cs2ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class LoadoutManager {
    public static final int SLOT_PRIMARY = 0;
    public static final int SLOT_PISTOL = 1;
    public static final int SLOT_KNIFE = 2;
    public static final int AMMO_START = 3;
    public static final int AMMO_SLOTS = 18;
    public static final int TOTAL_SLOTS = AMMO_START + AMMO_SLOTS; // 21

    private static final String TAG_LOADOUT = "loadout";

    /**
     * Client-safe callback registered by ExodusCS2Client so common mixins
     * can notify the server on auto-holster (scroll wheel / pick block) without
     * referencing any client-only classes.
     */
    public static volatile Runnable clientAutoHolsterCallback = null;

    private LoadoutManager() {}

    public static boolean isValidForSlot(int slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (slot == SLOT_PRIMARY) {
            IGun igun = IGun.getIGunOrNull(stack);
            if (igun == null) return false;
            ResourceLocation gid = igun.getGunId(stack);
            return gid != null && WeaponClasses.classify(gid.toString()) != WeaponClasses.WeaponClass.PISTOL;
        }
        if (slot == SLOT_PISTOL) {
            IGun igun = IGun.getIGunOrNull(stack);
            if (igun == null) return false;
            ResourceLocation gid = igun.getGunId(stack);
            return gid != null && WeaponClasses.classify(gid.toString()) == WeaponClasses.WeaponClass.PISTOL;
        }
        if (slot == SLOT_KNIFE) {
            if (IGun.getIGunOrNull(stack) != null || item instanceof IAmmo || item instanceof IAmmoBox) {
                return false;
            }
            if (item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem || item instanceof MaceItem) {
                return true;
            }
            ResourceLocation rl = BuiltInRegistries.ITEM.getKey(item);
            String path = rl == null ? "" : rl.getPath().toLowerCase(Locale.ROOT);
            return path.contains("knife") || path.contains("dagger") || path.contains("blade")
                    || path.contains("katana") || path.contains("bayonet") || path.contains("machete")
                    || path.contains("sword") || path.contains("scythe") || path.contains("karambit")
                    || path.contains("kukri");
        }
        if (slot >= AMMO_START && slot < TOTAL_SLOTS) {
            return item instanceof IAmmo || item instanceof IAmmoBox;
        }
        return false;
    }

    private static CompoundTag getRoot(ServerPlayer player) {
        CompoundTag data = PlayerCS2Data.getOrCreate(player);
        if (!data.contains(TAG_LOADOUT, Tag.TAG_COMPOUND)) {
            CompoundTag t = new CompoundTag();
            t.putInt("activeSlot", -1);
            data.put(TAG_LOADOUT, t);
        }
        return data.getCompound(TAG_LOADOUT);
    }

    public static LoadoutState getState(Player player) {
        LoadoutState state = ((LoadoutHolder) player).exodus$getLoadout();
        if (player instanceof ServerPlayer sp && !state.isLoadedFromNbt()) {
            CompoundTag root = getRoot(sp);
            HolderLookup.Provider lookup = sp.registryAccess();
            for (int i = 0; i < TOTAL_SLOTS; i++) {
                state.setSlot(i, ItemStack.EMPTY);
            }
            if (root.contains("slots", Tag.TAG_LIST)) {
                ListTag list = root.getList("slots", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag entry = list.getCompound(i);
                    int slot = entry.getInt("slot");
                    if (slot < 0 || slot >= TOTAL_SLOTS) continue;
                    state.setSlot(slot, ItemStack.parseOptional(lookup, entry.getCompound("stack")));
                }
            }
            state.setHudEnabled(!root.getBoolean("hudDisabled"));
            int savedActive = -1;
            if (root.contains("activeSlot")) {
                savedActive = root.getInt("activeSlot");
            }
            state.setActiveSlot(savedActive);
            state.setLastSyncedActive(state.getActiveStack().copy());
            state.markLoadedFromNbt();
        }
        return state;
    }

    public static void saveToNbt(ServerPlayer player) {
        LoadoutState state = ((LoadoutHolder) player).exodus$getLoadout();
        if (!state.isLoadedFromNbt()) return;
        CompoundTag root = getRoot(player);
        HolderLookup.Provider lookup = player.registryAccess();
        ListTag list = new ListTag();
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            ItemStack st = state.getSlot(i);
            if (st.isEmpty()) continue;
            Tag saved = st.saveOptional(lookup);
            if (saved instanceof CompoundTag ct) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("slot", i);
                entry.put("stack", ct);
                list.add(entry);
            }
        }
        root.put("slots", list);
        root.putBoolean("hudDisabled", !state.isHudEnabled());
        root.putInt("activeSlot", state.getActiveSlot());
        // Remove legacy keys from older hotbar-swapping system
        root.remove("drawnSlot");
        root.remove("drawnHotbarIdx");
    }

    public static void syncToClient(ServerPlayer player) {
        if (player == null) return;
        LoadoutState state = getState(player);
        ModNetworking.sendLoadoutSync(player, state.serializeForSync(player.registryAccess()));
        state.setLastSyncedActive(state.getActiveStack().copy());
    }

    public static boolean isHudEnabled(ServerPlayer player) {
        return getState(player).isHudEnabled();
    }

    public static void setHudEnabled(ServerPlayer player, boolean enabled) {
        getState(player).setHudEnabled(enabled);
        saveToNbt(player);
        syncToClient(player);
    }

    public static void openMenu(ServerPlayer player) {
        if (player == null) return;
        LoadoutState state = getState(player);
        Container live = state.createMenuContainer(
                () -> {
                    saveToNbt(player);
                    syncToClient(player);
                },
                p -> {
                    if (p instanceof ServerPlayer sp) {
                        saveToNbt(sp);
                        syncToClient(sp);
                        ModNetworking.sendSync(sp, false, "");
                    }
                }
        );
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new LoadoutMenu(id, inv, live),
                Component.literal("Exodus • Снаряжение")
        ));
    }

    /**
     * action: 0=Primary, 1=Pistol, 2=Knife, 3=Holster
     */
    public static void handleSlotAction(ServerPlayer player, int action) {
        if (player == null || player.isDeadOrDying()) return;
        LoadoutState state = getState(player);

        if (action == 3) {
            if (state.getActiveSlot() >= 0) {
                state.setActiveSlot(-1);
                saveToNbt(player);
                syncToClient(player);
                triggerServerDraw(player);
                playSwapSound(player, 0.85f);
                player.displayClientMessage(Component.literal("§7Оружие убрано"), true);
            } else {
                syncToClient(player);
            }
            return;
        }
        if (action < 0 || action > 2) return;

        // Pressing the currently active slot key again holsters it
        if (state.getActiveSlot() == action) {
            state.setActiveSlot(-1);
            saveToNbt(player);
            syncToClient(player);
            triggerServerDraw(player);
            playSwapSound(player, 0.85f);
            player.displayClientMessage(Component.literal("§7" + slotNameRu(action) + " убрано"), true);
            return;
        }

        ItemStack wanted = state.getSlot(action);
        if (wanted.isEmpty()) {
            player.displayClientMessage(Component.literal("§7Слот «" + slotNameRu(action) + "» пуст §8(открой [B])"), true);
            syncToClient(player);
            return;
        }

        state.setActiveSlot(action);
        saveToNbt(player);
        syncToClient(player);
        triggerServerDraw(player);
        playSwapSound(player, 1.15f);
        player.displayClientMessage(Component.literal("§a▸ " + slotNameRu(action) + ": §f" + wanted.getHoverName().getString()), true);
    }

    public static void holsterSilent(ServerPlayer player) {
        if (player == null) return;
        LoadoutState state = getState(player);
        if (!state.hasActiveWeapon()) return;
        state.setActiveSlot(-1);
        saveToNbt(player);
        syncToClient(player);
        triggerServerDraw(player);
    }

    private static void triggerServerDraw(ServerPlayer player) {
        try {
            IGunOperator.fromLivingEntity(player).draw(player::getMainHandItem);
        } catch (Throwable ignored) {
        }
    }

    public static IItemHandler wrapEntityItemHandler(LivingEntity entity, IItemHandler base) {
        if (!(entity instanceof Player player)) return base;
        LoadoutState state = getState(player);
        IItemHandlerModifiable ammoHandler = state.createAmmoItemHandler(() -> {
            if (player instanceof ServerPlayer sp) {
                onAmmoConsumed(sp);
            }
        });
        if (base instanceof IItemHandlerModifiable modBase) {
            return new CombinedInvWrapper(ammoHandler, modBase);
        }
        if (base == null) {
            return ammoHandler;
        }
        final int ammoSlots = ammoHandler.getSlots();
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return ammoSlots + base.getSlots();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return slot < ammoSlots ? ammoHandler.getStackInSlot(slot) : base.getStackInSlot(slot - ammoSlots);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return slot < ammoSlots
                        ? ammoHandler.insertItem(slot, stack, simulate)
                        : base.insertItem(slot - ammoSlots, stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot < ammoSlots
                        ? ammoHandler.extractItem(slot, amount, simulate)
                        : base.extractItem(slot - ammoSlots, amount, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot < ammoSlots ? ammoHandler.getSlotLimit(slot) : base.getSlotLimit(slot - ammoSlots);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot < ammoSlots
                        ? ammoHandler.isItemValid(slot, stack)
                        : base.isItemValid(slot - ammoSlots, stack);
            }
        };
    }

    public static void onAmmoConsumed(ServerPlayer player) {
        if (player == null) return;
        saveToNbt(player);
        syncToClient(player);
    }

    public static int countMatchingAmmo(Player player, ItemStack gunStack) {
        if (player == null) return 0;
        return getState(player).countMatchingAmmo(gunStack);
    }

    public static void tickPlayer(ServerPlayer player) {
        if (player == null) return;
        LoadoutState state = getState(player);
        if (state.getActiveSlot() >= 0) {
            ItemStack cur = state.getActiveStack();
            if (!ItemStack.matches(state.getLastSyncedActive(), cur)) {
                if (cur.isEmpty()) {
                    state.setActiveSlot(-1);
                }
                saveToNbt(player);
                syncToClient(player);
            }
        }
    }

    private static void playSwapSound(ServerPlayer player, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7f, pitch);
    }

    public static String slotNameRu(int slot) {
        return switch (slot) {
            case SLOT_PRIMARY -> "Основное";
            case SLOT_PISTOL -> "Пистолет";
            case SLOT_KNIFE -> "Нож";
            default -> "Слот";
        };
    }

    // ==================== SYNC JSON ====================

    public static JsonObject toSyncJson(ServerPlayer player) {
        LoadoutState state = getState(player);

        JsonObject o = new JsonObject();
        o.addProperty("drawnSlot", state.getActiveSlot());
        o.addProperty("hudEnabled", state.isHudEnabled());

        JsonArray slotsArr = new JsonArray();
        for (int i = 0; i < 3; i++) {
            JsonObject so = new JsonObject();
            ItemStack st = state.getSlot(i);
            if (st.isEmpty()) {
                so.addProperty("empty", true);
            } else {
                so.addProperty("empty", false);
                so.addProperty("drawn", state.getActiveSlot() == i);
                ResourceLocation itemRl = BuiltInRegistries.ITEM.getKey(st.getItem());
                so.addProperty("itemId", itemRl != null ? itemRl.toString() : "");
                String gid = TACZSkinHelper.getGunId(st);
                String sid = TACZSkinHelper.getSkinId(st);
                so.addProperty("gunId", gid == null ? "" : gid);
                so.addProperty("skinId", sid == null ? "" : sid);
                so.addProperty("name", st.getHoverName().getString());
            }
            slotsArr.add(so);
        }
        o.add("slots", slotsArr);

        Map<String, Integer> ammoMap = new HashMap<>();
        boolean allCreative = false;
        for (int i = AMMO_START; i < TOTAL_SLOTS; i++) {
            ItemStack st = state.getSlot(i);
            if (st.isEmpty()) continue;
            if (st.getItem() instanceof IAmmo ia) {
                ResourceLocation aid = ia.getAmmoId(st);
                if (aid != null) {
                    ammoMap.merge(aid.toString(), st.getCount(), Integer::sum);
                }
            } else if (st.getItem() instanceof IAmmoBox box) {
                if (box.isAllTypeCreative(st)) {
                    allCreative = true;
                } else {
                    ResourceLocation aid = box.getAmmoId(st);
                    if (aid != null) {
                        int val = box.isCreative(st) ? 9999 : Math.max(0, box.getAmmoCount(st));
                        ammoMap.merge(aid.toString(), val, (a, b) -> Math.min(9999, a + b));
                    }
                }
            }
        }
        o.addProperty("allCreativeAmmo", allCreative);
        JsonObject ammoObj = new JsonObject();
        ammoMap.forEach(ammoObj::addProperty);
        o.add("ammoCounts", ammoObj);
        return o;
    }

    public static void copyOnClone(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
        if (oldPlayer == null || newPlayer == null) return;
        CompoundTag oldRoot = oldPlayer.getPersistentData();
        CompoundTag newRoot = newPlayer.getPersistentData();
        if (oldRoot.contains(PlayerCS2Data.ROOT_TAG, Tag.TAG_COMPOUND)
                && !newRoot.contains(PlayerCS2Data.ROOT_TAG, Tag.TAG_COMPOUND)) {
            newRoot.put(PlayerCS2Data.ROOT_TAG, oldRoot.getCompound(PlayerCS2Data.ROOT_TAG).copy());
        } else if (oldRoot.contains(PlayerCS2Data.ROOT_TAG, Tag.TAG_COMPOUND)
                && newRoot.contains(PlayerCS2Data.ROOT_TAG, Tag.TAG_COMPOUND)) {
            CompoundTag oldCs2 = oldRoot.getCompound(PlayerCS2Data.ROOT_TAG);
            CompoundTag newCs2 = newRoot.getCompound(PlayerCS2Data.ROOT_TAG);
            if (oldCs2.contains(TAG_LOADOUT, Tag.TAG_COMPOUND) && !newCs2.contains(TAG_LOADOUT, Tag.TAG_COMPOUND)) {
                newCs2.put(TAG_LOADOUT, oldCs2.getCompound(TAG_LOADOUT).copy());
            }
        }
        LoadoutState oldState = getState(oldPlayer);
        LoadoutState newState = ((LoadoutHolder) newPlayer).exodus$getLoadout();
        newState.copyFrom(oldState);
        saveToNbt(newPlayer);
    }
}
