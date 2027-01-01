package com.exodus.cs2ui.multitool;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Set;

public final class MultitoolTrashFilter {
    public enum Category {
        COBBLE(0, "screen.exodus_cs2_ui.multitool.trash.cobble", Set.of(
                Items.COBBLESTONE,
                Items.STONE,
                Items.MOSSY_COBBLESTONE
        )),
        DEEPSLATE(1, "screen.exodus_cs2_ui.multitool.trash.deepslate", Set.of(
                Items.COBBLED_DEEPSLATE,
                Items.DEEPSLATE
        )),
        DIRT(2, "screen.exodus_cs2_ui.multitool.trash.dirt", Set.of(
                Items.DIRT,
                Items.COARSE_DIRT,
                Items.ROOTED_DIRT,
                Items.GRASS_BLOCK,
                Items.PODZOL,
                Items.MUD
        )),
        GRAVEL(3, "screen.exodus_cs2_ui.multitool.trash.gravel", Set.of(
                Items.GRAVEL,
                Items.FLINT
        )),
        IGNEOUS(4, "screen.exodus_cs2_ui.multitool.trash.igneous", Set.of(
                Items.ANDESITE,
                Items.DIORITE,
                Items.GRANITE
        )),
        TUFF(5, "screen.exodus_cs2_ui.multitool.trash.tuff", Set.of(
                Items.TUFF,
                Items.CALCITE,
                Items.DRIPSTONE_BLOCK
        )),
        NETHER(6, "screen.exodus_cs2_ui.multitool.trash.nether", Set.of(
                Items.NETHERRACK,
                Items.BASALT,
                Items.BLACKSTONE,
                Items.SOUL_SAND,
                Items.SOUL_SOIL,
                Items.END_STONE
        )),
        SAND(7, "screen.exodus_cs2_ui.multitool.trash.sand", Set.of(
                Items.SAND,
                Items.RED_SAND,
                Items.SANDSTONE,
                Items.RED_SANDSTONE
        ));

        public final int bit;
        public final String langKey;
        private final Set<Item> items;

        Category(int bit, String langKey, Set<Item> items) {
            this.bit = bit;
            this.langKey = langKey;
            this.items = items;
        }

        public boolean isEnabled(int mask) {
            return (mask & (1 << bit)) != 0;
        }

        public boolean matches(Item item) {
            return items.contains(item);
        }
    }

    private MultitoolTrashFilter() {}

    public static boolean isTrashed(ItemStack stack, int trashMask) {
        if (trashMask == 0 || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        for (Category cat : Category.values()) {
            if (cat.isEnabled(trashMask) && cat.matches(item)) {
                return true;
            }
        }
        return false;
    }

    public static int countEnabled(int trashMask) {
        return Integer.bitCount(trashMask & 0xFF);
    }
}
