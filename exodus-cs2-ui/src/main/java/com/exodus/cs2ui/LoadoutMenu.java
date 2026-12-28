package com.exodus.cs2ui;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class LoadoutMenu extends AbstractContainerMenu {
    private final Container loadout;

    public LoadoutMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, new SimpleContainer(LoadoutManager.TOTAL_SLOTS));
    }

    public LoadoutMenu(int containerId, Inventory playerInv, Container loadout) {
        super(ModMenus.LOADOUT_MENU.get(), containerId);
        this.loadout = loadout;
        this.loadout.startOpen(playerInv.player);

        // 3 Tactical Weapon Slots (0=Primary, 1=Pistol, 2=Knife)
        int[] wx = {28, 80, 132};
        for (int i = 0; i < 3; i++) {
            final int slotIdx = i;
            this.addSlot(new Slot(loadout, i, wx[i], 30) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return LoadoutManager.isValidForSlot(slotIdx, stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        // 18 Ammo Box Slots (2 rows x 9 cols)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                final int slotIdx = LoadoutManager.AMMO_START + row * 9 + col;
                this.addSlot(new Slot(loadout, slotIdx, 8 + col * 18, 70 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return LoadoutManager.isValidForSlot(slotIdx, stack);
                    }
                });
            }
        }

        // Player Main Inventory (3 rows x 9 cols)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 124 + row * 18));
            }
        }

        // Player Hotbar (9 slots)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 182));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.loadout.stopOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        copy = stack.copy();

        if (index < LoadoutManager.TOTAL_SLOTS) {
            if (!this.moveItemStackTo(stack, LoadoutManager.TOTAL_SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            if (LoadoutManager.isValidForSlot(LoadoutManager.SLOT_PRIMARY, stack)) {
                moved = this.moveItemStackTo(stack, LoadoutManager.SLOT_PRIMARY, LoadoutManager.SLOT_PRIMARY + 1, false);
            } else if (LoadoutManager.isValidForSlot(LoadoutManager.SLOT_PISTOL, stack)) {
                moved = this.moveItemStackTo(stack, LoadoutManager.SLOT_PISTOL, LoadoutManager.SLOT_PISTOL + 1, false);
            } else if (LoadoutManager.isValidForSlot(LoadoutManager.SLOT_KNIFE, stack)) {
                moved = this.moveItemStackTo(stack, LoadoutManager.SLOT_KNIFE, LoadoutManager.SLOT_KNIFE + 1, false);
            } else if (LoadoutManager.isValidForSlot(LoadoutManager.AMMO_START, stack)) {
                moved = this.moveItemStackTo(stack, LoadoutManager.AMMO_START, LoadoutManager.TOTAL_SLOTS, false);
            }
            if (!moved) return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }
}
