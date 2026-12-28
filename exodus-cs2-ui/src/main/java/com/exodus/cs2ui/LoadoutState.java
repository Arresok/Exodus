package com.exodus.cs2ui;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.function.Consumer;

public final class LoadoutState {
    private final NonNullList<ItemStack> items = NonNullList.withSize(LoadoutManager.TOTAL_SLOTS, ItemStack.EMPTY);
    private int activeSlot = -1;
    private boolean hudEnabled = true;
    private boolean loadedFromNbt = false;
    private ItemStack lastSyncedActive = ItemStack.EMPTY;

    public int getActiveSlot() {
        return this.activeSlot;
    }

    public void setActiveSlot(int slot) {
        if (slot >= 0 && slot <= 2 && !this.items.get(slot).isEmpty()) {
            this.activeSlot = slot;
        } else {
            this.activeSlot = -1;
        }
    }

    public boolean hasActiveWeapon() {
        return this.activeSlot >= 0 && this.activeSlot <= 2 && !this.items.get(this.activeSlot).isEmpty();
    }

    public ItemStack getActiveStack() {
        return hasActiveWeapon() ? this.items.get(this.activeSlot) : ItemStack.EMPTY;
    }

    public ItemStack getSlot(int idx) {
        if (idx < 0 || idx >= LoadoutManager.TOTAL_SLOTS) return ItemStack.EMPTY;
        return this.items.get(idx);
    }

    public void setSlot(int idx, ItemStack stack) {
        if (idx < 0 || idx >= LoadoutManager.TOTAL_SLOTS) return;
        ItemStack val = stack == null ? ItemStack.EMPTY : stack;
        this.items.set(idx, val);
        if (idx == this.activeSlot && val.isEmpty()) {
            this.activeSlot = -1;
        }
    }

    public boolean isHudEnabled() {
        return this.hudEnabled;
    }

    public void setHudEnabled(boolean enabled) {
        this.hudEnabled = enabled;
    }

    public boolean isLoadedFromNbt() {
        return this.loadedFromNbt;
    }

    public void markLoadedFromNbt() {
        this.loadedFromNbt = true;
    }

    public ItemStack getLastSyncedActive() {
        return this.lastSyncedActive;
    }

    public void setLastSyncedActive(ItemStack stack) {
        this.lastSyncedActive = (stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack;
    }

    public int countMatchingAmmo(ItemStack gunStack) {
        if (gunStack == null || gunStack.isEmpty()) return 0;
        int total = 0;
        for (int i = LoadoutManager.AMMO_START; i < LoadoutManager.TOTAL_SLOTS; i++) {
            ItemStack st = this.items.get(i);
            if (st.isEmpty()) continue;
            if (st.getItem() instanceof IAmmo ia && ia.isAmmoOfGun(gunStack, st)) {
                total = Math.min(9999, total + st.getCount());
            } else if (st.getItem() instanceof IAmmoBox box && box.isAmmoBoxOfGun(gunStack, st)) {
                if (box.isCreative(st) || box.isAllTypeCreative(st)) {
                    return 9999;
                }
                total = Math.min(9999, total + Math.max(0, box.getAmmoCount(st)));
            }
            if (total >= 9999) return 9999;
        }
        return total;
    }

    public CompoundTag serializeForSync(HolderLookup.Provider lookup) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("activeSlot", this.activeSlot);
        tag.putBoolean("hudEnabled", this.hudEnabled);
        ListTag list = new ListTag();
        for (int i = 0; i < LoadoutManager.TOTAL_SLOTS; i++) {
            ItemStack st = this.items.get(i);
            if (st.isEmpty()) continue;
            Tag saved = st.saveOptional(lookup);
            if (saved instanceof CompoundTag ct) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("slot", i);
                entry.put("stack", ct);
                list.add(entry);
            }
        }
        tag.put("slots", list);
        return tag;
    }

    public void applySync(CompoundTag tag, HolderLookup.Provider lookup) {
        for (int i = 0; i < LoadoutManager.TOTAL_SLOTS; i++) {
            this.items.set(i, ItemStack.EMPTY);
        }
        if (tag != null) {
            if (tag.contains("slots", Tag.TAG_LIST)) {
                ListTag list = tag.getList("slots", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag entry = list.getCompound(i);
                    int slot = entry.getInt("slot");
                    if (slot < 0 || slot >= LoadoutManager.TOTAL_SLOTS) continue;
                    this.items.set(slot, ItemStack.parseOptional(lookup, entry.getCompound("stack")));
                }
            }
            this.hudEnabled = !tag.contains("hudEnabled") || tag.getBoolean("hudEnabled");
            setActiveSlot(tag.contains("activeSlot") ? tag.getInt("activeSlot") : -1);
        } else {
            this.activeSlot = -1;
        }
        this.loadedFromNbt = true;
    }

    public void copyFrom(LoadoutState other) {
        for (int i = 0; i < LoadoutManager.TOTAL_SLOTS; i++) {
            ItemStack st = other.items.get(i);
            this.items.set(i, st.isEmpty() ? ItemStack.EMPTY : st.copy());
        }
        this.hudEnabled = other.hudEnabled;
        this.activeSlot = -1;
        this.lastSyncedActive = ItemStack.EMPTY;
        this.loadedFromNbt = true;
    }

    public Container createMenuContainer(Runnable onChange, Consumer<Player> onClose) {
        LoadoutState self = this;
        return new Container() {
            @Override
            public int getContainerSize() {
                return LoadoutManager.TOTAL_SLOTS;
            }

            @Override
            public boolean isEmpty() {
                for (int i = 0; i < LoadoutManager.TOTAL_SLOTS; i++) {
                    if (!self.items.get(i).isEmpty()) return false;
                }
                return true;
            }

            @Override
            public ItemStack getItem(int slot) {
                return self.getSlot(slot);
            }

            @Override
            public ItemStack removeItem(int slot, int amount) {
                ItemStack res = ContainerHelper.removeItem(self.items, slot, amount);
                if (!res.isEmpty()) {
                    if (slot == self.activeSlot && self.items.get(slot).isEmpty()) {
                        self.activeSlot = -1;
                    }
                    setChanged();
                }
                return res;
            }

            @Override
            public ItemStack removeItemNoUpdate(int slot) {
                if (slot < 0 || slot >= LoadoutManager.TOTAL_SLOTS) return ItemStack.EMPTY;
                ItemStack prev = self.items.get(slot);
                self.items.set(slot, ItemStack.EMPTY);
                if (slot == self.activeSlot) {
                    self.activeSlot = -1;
                }
                return prev;
            }

            @Override
            public void setItem(int slot, ItemStack stack) {
                self.setSlot(slot, stack);
                if (slot >= 0 && slot < LoadoutManager.TOTAL_SLOTS) {
                    ItemStack cur = self.items.get(slot);
                    if (!cur.isEmpty() && cur.getCount() > getMaxStackSize()) {
                        cur.setCount(getMaxStackSize());
                    }
                }
                setChanged();
            }

            @Override
            public void setChanged() {
                if (onChange != null) onChange.run();
            }

            @Override
            public boolean stillValid(Player player) {
                return true;
            }

            @Override
            public void stopOpen(Player player) {
                if (onClose != null) onClose.accept(player);
            }

            @Override
            public void clearContent() {
                for (int i = 0; i < LoadoutManager.TOTAL_SLOTS; i++) {
                    self.items.set(i, ItemStack.EMPTY);
                }
                self.activeSlot = -1;
                setChanged();
            }
        };
    }

    public IItemHandlerModifiable createAmmoItemHandler(Runnable onMutated) {
        LoadoutState self = this;
        return new IItemHandlerModifiable() {
            private void validateSlot(int slot) {
                if (slot < 0 || slot >= LoadoutManager.AMMO_SLOTS) {
                    throw new RuntimeException("Ammo slot " + slot + " not in valid range [0," + LoadoutManager.AMMO_SLOTS + ")");
                }
            }

            @Override
            public int getSlots() {
                return LoadoutManager.AMMO_SLOTS;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                if (slot < 0 || slot >= LoadoutManager.AMMO_SLOTS) return ItemStack.EMPTY;
                return self.items.get(LoadoutManager.AMMO_START + slot);
            }

            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                validateSlot(slot);
                self.items.set(LoadoutManager.AMMO_START + slot, stack == null ? ItemStack.EMPTY : stack);
                if (onMutated != null) onMutated.run();
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack == null || stack.isEmpty()) return ItemStack.EMPTY;
                if (!isItemValid(slot, stack)) return stack;
                validateSlot(slot);

                int idx = LoadoutManager.AMMO_START + slot;
                ItemStack existing = self.items.get(idx);
                int limit = Math.min(getSlotLimit(slot), stack.getMaxStackSize());

                if (!existing.isEmpty()) {
                    if (!ItemStack.isSameItemSameComponents(stack, existing)) return stack;
                    limit -= existing.getCount();
                }
                if (limit <= 0) return stack;

                boolean reachedLimit = stack.getCount() > limit;
                if (!simulate) {
                    if (existing.isEmpty()) {
                        self.items.set(idx, reachedLimit ? stack.copyWithCount(limit) : stack.copy());
                    } else {
                        existing.grow(reachedLimit ? limit : stack.getCount());
                    }
                    if (onMutated != null) onMutated.run();
                }
                return reachedLimit ? stack.copyWithCount(stack.getCount() - limit) : ItemStack.EMPTY;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (amount <= 0) return ItemStack.EMPTY;
                validateSlot(slot);

                int idx = LoadoutManager.AMMO_START + slot;
                ItemStack existing = self.items.get(idx);
                if (existing.isEmpty()) return ItemStack.EMPTY;

                int toExtract = Math.min(amount, existing.getMaxStackSize());
                if (existing.getCount() <= toExtract) {
                    if (!simulate) {
                        self.items.set(idx, ItemStack.EMPTY);
                        if (onMutated != null) onMutated.run();
                        return existing;
                    } else {
                        return existing.copy();
                    }
                } else {
                    if (!simulate) {
                        self.items.set(idx, existing.copyWithCount(existing.getCount() - toExtract));
                        if (onMutated != null) onMutated.run();
                    }
                    return existing.copyWithCount(toExtract);
                }
            }

            @Override
            public int getSlotLimit(int slot) {
                return 64;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (slot < 0 || slot >= LoadoutManager.AMMO_SLOTS) return false;
                return LoadoutManager.isValidForSlot(LoadoutManager.AMMO_START + slot, stack);
            }
        };
    }
}
