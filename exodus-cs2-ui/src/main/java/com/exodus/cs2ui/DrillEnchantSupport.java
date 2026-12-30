package com.exodus.cs2ui;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class DrillEnchantSupport {
    private DrillEnchantSupport() {
    }

    public static ItemEnchantments mergeStoredEnchantments(ItemStack stack, ItemEnchantments current) {
        ItemEnchantments stored = stack.getTagEnchantments();
        if (stored.isEmpty()) {
            return current;
        }
        ItemEnchantments.Mutable merged = null;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : stored.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int storedLevel = entry.getIntValue();
            if (storedLevel > current.getLevel(holder)) {
                if (merged == null) {
                    merged = new ItemEnchantments.Mutable(current);
                }
                merged.set(holder, storedLevel);
            }
        }
        return merged != null ? merged.toImmutable() : current;
    }
}
