package com.exodus.cs2ui.multitool;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public enum MultitoolTier implements Tier {
    IRON(
            "iron_multitool",
            BlockTags.INCORRECT_FOR_IRON_TOOL,
            1500,
            6.0f,
            2.0f,
            14,
            "c", "ingots/iron",
            3, 3, 1,
            64,
            false,
            0xFFD8D8D8
    ),
    BRONZE(
            "bronze_multitool",
            BlockTags.INCORRECT_FOR_IRON_TOOL,
            2400,
            6.5f,
            2.0f,
            20,
            "c", "ingots/bronze",
            3, 3, 2,
            96,
            false,
            0xFFE09F54
    ),
    STEEL(
            "steel_multitool",
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            6000,
            7.5f,
            2.5f,
            15,
            "c", "ingots/steel",
            3, 3, 3,
            128,
            false,
            0xFF9EB0C2
    ),
    DIAMOND(
            "diamond_multitool",
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            10000,
            8.5f,
            3.0f,
            12,
            "c", "gems/diamond",
            5, 5, 3,
            192,
            false,
            0xFF4AE8E0
    ),
    NETHERITE(
            "netherite_multitool",
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            18000,
            9.5f,
            3.5f,
            15,
            "c", "ingots/netherite",
            5, 5, 5,
            256,
            true,
            0xFF9B76B8
    );

    private final String id;
    private final TagKey<Block> incorrectBlocksForDrops;
    private final int uses;
    private final float speed;
    private final float attackDamageBonus;
    private final int enchantmentValue;
    private final TagKey<Item> repairTag;
    private final int maxWidth;
    private final int maxHeight;
    private final int maxDepth;
    private final int maxTreeLogs;
    private final boolean fireResistant;
    private final int accentColor;
    private final List<MultitoolConfig.AreaPreset> unlockedPresets;

    MultitoolTier(
            String id,
            TagKey<Block> incorrectBlocksForDrops,
            int uses,
            float speed,
            float attackDamageBonus,
            int enchantmentValue,
            String repairNamespace,
            String repairPath,
            int maxWidth,
            int maxHeight,
            int maxDepth,
            int maxTreeLogs,
            boolean fireResistant,
            int accentColor
    ) {
        this.id = id;
        this.incorrectBlocksForDrops = incorrectBlocksForDrops;
        this.uses = uses;
        this.speed = speed;
        this.attackDamageBonus = attackDamageBonus;
        this.enchantmentValue = enchantmentValue;
        this.repairTag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(repairNamespace, repairPath));
        this.maxWidth = maxWidth;
        this.maxHeight = maxHeight;
        this.maxDepth = maxDepth;
        this.maxTreeLogs = maxTreeLogs;
        this.fireResistant = fireResistant;
        this.accentColor = accentColor;
        List<MultitoolConfig.AreaPreset> list = new ArrayList<>();
        for (MultitoolConfig.AreaPreset preset : MultitoolConfig.AreaPreset.values()) {
            if (preset.fitsTier(this)) {
                list.add(preset);
            }
        }
        this.unlockedPresets = Collections.unmodifiableList(list);
    }

    public String getId() {
        return id;
    }

    @Override
    public int getUses() {
        return uses;
    }

    @Override
    public float getSpeed() {
        return speed;
    }

    @Override
    public float getAttackDamageBonus() {
        return attackDamageBonus;
    }

    @Override
    public TagKey<Block> getIncorrectBlocksForDrops() {
        return incorrectBlocksForDrops;
    }

    @Override
    public int getEnchantmentValue() {
        return enchantmentValue;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(repairTag);
    }

    public int getMaxWidth() {
        return maxWidth;
    }

    public int getMaxHeight() {
        return maxHeight;
    }

    public int getMaxDepth() {
        return maxDepth;
    }

    public int getMaxTreeLogs() {
        return maxTreeLogs;
    }

    public boolean isFireResistant() {
        return fireResistant;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public String maxAreaLabel() {
        return maxWidth + "×" + maxHeight + "×" + maxDepth;
    }

    public List<MultitoolConfig.AreaPreset> unlockedPresets() {
        return unlockedPresets;
    }
}
