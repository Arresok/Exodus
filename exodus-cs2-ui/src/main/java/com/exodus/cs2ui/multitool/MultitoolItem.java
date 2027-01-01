package com.exodus.cs2ui.multitool;

import com.exodus.cs2ui.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class MultitoolItem extends TieredItem {
    public static volatile Consumer<ItemStack> clientOpenSettingsCallback = null;

    private static final Set<ItemAbility> SUPPORTED_ABILITIES = Set.of(
            ItemAbilities.PICKAXE_DIG,
            ItemAbilities.AXE_DIG,
            ItemAbilities.SHOVEL_DIG,
            ItemAbilities.HOE_DIG,
            ItemAbilities.AXE_STRIP,
            ItemAbilities.AXE_SCRAPE,
            ItemAbilities.AXE_WAX_OFF,
            ItemAbilities.SHOVEL_FLATTEN,
            ItemAbilities.SHOVEL_DOUSE
    );

    private final MultitoolTier multitoolTier;

    public MultitoolItem(MultitoolTier tier) {
        super(tier, createProperties(tier));
        this.multitoolTier = tier;
    }

    private static Item.Properties createProperties(MultitoolTier tier) {
        Item.Properties props = new Item.Properties()
                .stacksTo(1)
                .durability(tier.getUses())
                .attributes(DiggerItem.createAttributes(tier, 1.0f, -2.8f))
                .component(DataComponents.TOOL, createPaxelTool(tier))
                .component(ModDataComponents.MULTITOOL_CONFIG.get(), MultitoolConfig.defaultFor(tier));
        if (tier.isFireResistant()) {
            props.fireResistant();
        }
        return props;
    }

    private static Tool createPaxelTool(MultitoolTier tier) {
        return new Tool(
                List.of(
                        Tool.Rule.deniesDrops(tier.getIncorrectBlocksForDrops()),
                        Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_PICKAXE, tier.getSpeed()),
                        Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_AXE, tier.getSpeed()),
                        Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_SHOVEL, tier.getSpeed()),
                        Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_HOE, tier.getSpeed()),
                        Tool.Rule.minesAndDrops(BlockTags.WOOL, tier.getSpeed()),
                        Tool.Rule.minesAndDrops(BlockTags.SWORD_EFFICIENT, tier.getSpeed())
                ),
                1.0f,
                1
        );
    }

    public MultitoolTier getMultitoolTier() {
        return multitoolTier;
    }

    public MultitoolConfig getConfig(ItemStack stack) {
        MultitoolConfig cfg = stack.get(ModDataComponents.MULTITOOL_CONFIG.get());
        if (cfg == null) {
            return MultitoolConfig.defaultFor(multitoolTier);
        }
        return cfg.clampedFor(multitoolTier);
    }

    public static MultitoolConfig getConfigOrDefault(ItemStack stack) {
        if (stack.getItem() instanceof MultitoolItem tool) {
            return tool.getConfig(stack);
        }
        return MultitoolConfig.defaultFor(MultitoolTier.IRON);
    }

    public static boolean isBroken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return SUPPORTED_ABILITIES.contains(ability);
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        MultitoolConfig cfg = getConfig(stack);
        if (enchantment.is(Enchantments.SILK_TOUCH)) {
            return cfg.silkTouchEnabled() ? Math.max(1, super.getEnchantmentLevel(stack, enchantment)) : 0;
        }
        if (cfg.silkTouchEnabled() && enchantment.is(Enchantments.FORTUNE)) {
            return 0;
        }
        return super.getEnchantmentLevel(stack, enchantment);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        ItemEnchantments base = super.getAllEnchantments(stack, lookup);
        MultitoolConfig cfg = getConfig(stack);
        ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(base);
        if (cfg.silkTouchEnabled()) {
            lookup.get(Enchantments.SILK_TOUCH).ifPresent(h -> {
                if (mut.getLevel(h) < 1) {
                    mut.set(h, 1);
                }
            });
            lookup.get(Enchantments.FORTUNE).ifPresent(h -> mut.set(h, 0));
        } else {
            lookup.get(Enchantments.SILK_TOUCH).ifPresent(h -> mut.set(h, 0));
        }
        return mut.toImmutable();
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<Item> onBroken) {
        if (amount <= 0) {
            return 0;
        }
        int maxAllowed = Math.max(0, (stack.getMaxDamage() - 1) - stack.getDamageValue());
        return Math.min(amount, maxAllowed);
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return multitoolTier.getRepairIngredient().test(repair);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (isBroken(stack)) {
            return 0.0f;
        }
        return super.getDestroySpeed(stack, state);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();

        if (!isBroken(stack)) {
            BlockState state = level.getBlockState(pos);
            BlockState modified = null;
            int levelEventId = -1;

            BlockState stripped = state.getToolModifiedState(ctx, ItemAbilities.AXE_STRIP, false);
            if (stripped != null) {
                modified = stripped;
                level.playSound(player, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0f, 1.0f);
            } else {
                BlockState scraped = state.getToolModifiedState(ctx, ItemAbilities.AXE_SCRAPE, false);
                if (scraped != null) {
                    modified = scraped;
                    levelEventId = 3005;
                    level.playSound(player, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1.0f, 1.0f);
                } else {
                    BlockState waxedOff = state.getToolModifiedState(ctx, ItemAbilities.AXE_WAX_OFF, false);
                    if (waxedOff != null) {
                        modified = waxedOff;
                        levelEventId = 3004;
                        level.playSound(player, pos, SoundEvents.AXE_WAX_OFF, SoundSource.BLOCKS, 1.0f, 1.0f);
                    } else if (ctx.getClickedFace() != Direction.DOWN && level.getBlockState(pos.above()).isAir()) {
                        BlockState flattened = state.getToolModifiedState(ctx, ItemAbilities.SHOVEL_FLATTEN, false);
                        if (flattened != null) {
                            modified = flattened;
                            level.playSound(player, pos, SoundEvents.SHOVEL_FLATTEN, SoundSource.BLOCKS, 1.0f, 1.0f);
                        }
                    }
                }
            }

            if (modified == null) {
                BlockState doused = state.getToolModifiedState(ctx, ItemAbilities.SHOVEL_DOUSE, false);
                if (doused != null) {
                    modified = doused;
                    levelEventId = 1009;
                }
            }

            if (modified != null) {
                if (levelEventId >= 0) {
                    level.levelEvent(player, levelEventId, pos, 0);
                }
                if (!level.isClientSide) {
                    level.setBlock(pos, modified, 11);
                    level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, modified));
                    if (player != null) {
                        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(ctx.getHand()));
                    }
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        if (player != null && player.isShiftKeyDown()) {
            if (level.isClientSide) {
                Consumer<ItemStack> cb = clientOpenSettingsCallback;
                if (cb != null) {
                    cb.accept(stack);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (isBroken(stack) && player != null && !level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.exodus_cs2_ui.multitool.broken"), true);
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (level.isClientSide) {
                Consumer<ItemStack> cb = clientOpenSettingsCallback;
                if (cb != null) {
                    cb.accept(stack);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MultitoolConfig cfg = getConfig(stack);

        if (isBroken(stack)) {
            tooltip.add(Component.translatable("tooltip.exodus_cs2_ui.multitool.broken")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }

        Component align = Component.translatable(
                cfg.bottomAligned()
                        ? "tooltip.exodus_cs2_ui.multitool.align_bottom"
                        : "tooltip.exodus_cs2_ui.multitool.align_center"
        );
        tooltip.add(Component.translatable(
                "tooltip.exodus_cs2_ui.multitool.area",
                Component.literal(cfg.width() + "×" + cfg.height() + "×" + cfg.depth()).withStyle(ChatFormatting.AQUA),
                Component.literal(multitoolTier.maxAreaLabel()).withStyle(ChatFormatting.DARK_GRAY),
                align
        ).withStyle(ChatFormatting.GRAY));

        Component treeState = Component.translatable(
                cfg.treecapitatorEnabled()
                        ? "tooltip.exodus_cs2_ui.multitool.on"
                        : "tooltip.exodus_cs2_ui.multitool.off"
        ).withStyle(cfg.treecapitatorEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED);
        tooltip.add(Component.translatable("tooltip.exodus_cs2_ui.multitool.treecapitator", treeState)
                .withStyle(ChatFormatting.GRAY));

        Component silkState = Component.translatable(
                cfg.silkTouchEnabled()
                        ? "tooltip.exodus_cs2_ui.multitool.on"
                        : "tooltip.exodus_cs2_ui.multitool.off"
        ).withStyle(cfg.silkTouchEnabled() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_GRAY);
        tooltip.add(Component.translatable("tooltip.exodus_cs2_ui.multitool.silk", silkState)
                .withStyle(ChatFormatting.GRAY));

        if (cfg.directPickupEnabled()) {
            tooltip.add(Component.translatable("tooltip.exodus_cs2_ui.multitool.pickup_on")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (multitoolTier == MultitoolTier.NETHERITE && cfg.autoSmeltEnabled() && !cfg.silkTouchEnabled()) {
            tooltip.add(Component.translatable("tooltip.exodus_cs2_ui.multitool.smelt_on")
                    .withStyle(ChatFormatting.GOLD));
        }
        if (cfg.trashFilterEnabled() && cfg.trashMask() != 0) {
            tooltip.add(Component.translatable(
                    "tooltip.exodus_cs2_ui.multitool.trash_on",
                    MultitoolTrashFilter.countEnabled(cfg.trashMask())
            ).withStyle(ChatFormatting.RED));
        }

        if (cfg.treecapitatorEnabled()) {
            Component mode = Component.translatable(
                    cfg.chopWholeTree()
                            ? "tooltip.exodus_cs2_ui.multitool.mode_whole"
                            : "tooltip.exodus_cs2_ui.multitool.mode_above"
            ).withStyle(ChatFormatting.YELLOW);
            Component leaves = Component.translatable(
                    cfg.breakLeaves()
                            ? "tooltip.exodus_cs2_ui.multitool.on"
                            : "tooltip.exodus_cs2_ui.multitool.off"
            ).withStyle(cfg.breakLeaves() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
            Component replant = Component.translatable(
                    cfg.autoReplant()
                            ? "tooltip.exodus_cs2_ui.multitool.on"
                            : "tooltip.exodus_cs2_ui.multitool.off"
            ).withStyle(cfg.autoReplant() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
            tooltip.add(Component.translatable(
                    "tooltip.exodus_cs2_ui.multitool.tree_details",
                    mode,
                    Component.literal(String.valueOf(cfg.maxLogs())).withStyle(ChatFormatting.WHITE),
                    leaves,
                    replant
            ).withStyle(ChatFormatting.DARK_GRAY));
        }

        tooltip.add(Component.translatable("tooltip.exodus_cs2_ui.multitool.controls")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
