package com.exodus.cs2ui.multitool;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

public final class MultitoolEventHandler {
    private static final ThreadLocal<Boolean> BREAKING_EXTRA = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> SMELT_CHECK =
            RecipeManager.createCheck(RecipeType.SMELTING);

    private static final int MAX_BLOCK_PARTICLE_SAMPLES = 4;
    private static final int MAX_LEAF_PARTICLE_SAMPLES = 3;
    private static final int PARTICLES_PER_SAMPLE = 2;

    private record BrokenBlock(BlockPos pos, BlockState state) {}

    private MultitoolEventHandler() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, MultitoolEventHandler::onBreakSpeed);
        bus.addListener(EventPriority.LOW, MultitoolEventHandler::onBlockBreak);
        bus.addListener(EventPriority.LOW, MultitoolEventHandler::onBlockDrops);
        bus.addListener(MultitoolEventHandler::onServerTickPost);
    }

    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        var player = event.getEntity();
        if (player == null || player.isCreative()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof MultitoolItem && MultitoolItem.isBroken(stack)) {
            event.setNewSpeed(0.0f);
        }
    }

    private static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer sp)) {
            return;
        }
        ItemStack toolStack = event.getTool();
        if (!(toolStack.getItem() instanceof MultitoolItem tool)) {
            return;
        }
        MultitoolConfig cfg = tool.getConfig(toolStack);
        boolean doSmelt = shouldAutoSmelt(tool, cfg);
        boolean doTrash = cfg.trashFilterEnabled() && cfg.trashMask() != 0;
        boolean doPickup = cfg.directPickupEnabled();
        if (!doSmelt && !doTrash && !doPickup) {
            return;
        }

        ServerLevel level = event.getLevel();
        float extraSmeltXp = 0.0f;

        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemEntity entity = it.next();
            ItemStack item = entity.getItem();
            if (item.isEmpty()) {
                it.remove();
                continue;
            }

            if (doSmelt) {
                SmeltResult smelted = trySmelt(level, item);
                if (smelted != null) {
                    item = smelted.stack;
                    entity.setItem(item);
                    extraSmeltXp += smelted.xp;
                }
            }

            if (doTrash && MultitoolTrashFilter.isTrashed(item, cfg.trashMask())) {
                it.remove();
                continue;
            }

            if (doPickup) {
                ItemStack remaining = item.copy();
                sp.getInventory().add(remaining);
                if (remaining.isEmpty()) {
                    it.remove();
                } else {
                    entity.setItem(remaining);
                    entity.setPos(sp.getX(), sp.getY() + 0.3, sp.getZ());
                    entity.setNoPickUpDelay();
                }
            }
        }

        int totalXp = event.getDroppedExperience() + roundFractionalXp(level, extraSmeltXp);
        if (doPickup && totalXp > 0) {
            int remainingXp = applyMendingAndGiveXp(level, sp, totalXp);
            if (remainingXp > 0) {
                sp.giveExperiencePoints(remainingXp);
            }
            event.setDroppedExperience(0);
        } else {
            event.setDroppedExperience(totalXp);
        }
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (Boolean.TRUE.equals(BREAKING_EXTRA.get())) {
            return;
        }
        if (!(event.getPlayer() instanceof ServerPlayer sp)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        ItemStack stack = sp.getMainHandItem();
        if (!(stack.getItem() instanceof MultitoolItem tool)) {
            return;
        }

        if (!sp.isCreative() && MultitoolItem.isBroken(stack)) {
            event.setCanceled(true);
            sp.displayClientMessage(Component.translatable("message.exodus_cs2_ui.multitool.broken"), true);
            return;
        }

        // Shift temporarily bypasses AoE and Treecapitator
        if (sp.isShiftKeyDown()) {
            return;
        }

        BlockPos origin = event.getPos();
        BlockState originState = event.getState();
        MultitoolConfig cfg = tool.getConfig(stack);

        // Branch 1: Configurable Treecapitator
        if (cfg.treecapitatorEnabled() && originState.is(BlockTags.LOGS)) {
            TreecapitatorEngine.TreeScanResult scan =
                    TreecapitatorEngine.scanTree(level, origin, originState, cfg, cfg.breakLeaves());
            if (scan.isValidTree()) {
                List<BrokenBlock> brokenLogs = new ArrayList<>();
                List<BrokenBlock> brokenLeaves = new ArrayList<>();
                BREAKING_EXTRA.set(Boolean.TRUE);
                try {
                    for (BlockPos logPos : scan.logs()) {
                        if (logPos.equals(origin)) {
                            continue;
                        }
                        if (!sp.isCreative() && MultitoolItem.isBroken(stack)) {
                            break;
                        }
                        BlockState logState = level.getBlockState(logPos);
                        if (quietDestroyBlock(level, sp, stack, tool, cfg, logPos, true)) {
                            brokenLogs.add(new BrokenBlock(logPos, logState));
                        }
                    }

                    if (cfg.breakLeaves() && !scan.leaves().isEmpty()) {
                        for (BlockPos leafPos : scan.leaves()) {
                            BlockState leafState = level.getBlockState(leafPos);
                            if (!TreecapitatorEngine.isTreeFoliage(leafState)) {
                                continue;
                            }
                            BlockEvent.BreakEvent claimCheck = new BlockEvent.BreakEvent(level, leafPos, leafState, sp);
                            NeoForge.EVENT_BUS.post(claimCheck);
                            if (claimCheck.isCanceled()) {
                                continue;
                            }
                            BlockEntity leafBe = level.getBlockEntity(leafPos);
                            List<ItemStack> drops = Block.getDrops(leafState, level, leafPos, leafBe, sp, stack);
                            level.removeBlock(leafPos, false);
                            emitProcessedDrops(level, leafPos, sp, tool, cfg, drops, 0);
                            brokenLeaves.add(new BrokenBlock(leafPos, leafState));
                        }
                    }
                } finally {
                    BREAKING_EXTRA.set(Boolean.FALSE);
                }

                spawnSampledParticles(level, brokenLogs, MAX_BLOCK_PARTICLE_SAMPLES);
                spawnSampledParticles(level, brokenLeaves, MAX_LEAF_PARTICLE_SAMPLES);

                if (cfg.autoReplant() && !scan.basePositions().isEmpty()) {
                    TreecapitatorEngine.enqueueReplant(level, sp, scan);
                }
                return;
            }
        }

        // Branch 2: Area of Effect Mining (W x H x D)
        if (!cfg.isSingleBlock()) {
            Direction hitFace = MultitoolAreaCalculator.resolveHitFace(sp, origin);
            List<BlockPos> targets = MultitoolAreaCalculator.computeArea(
                    origin, hitFace, sp.getDirection(), sp.blockPosition().getY(), cfg, false
            );
            List<BrokenBlock> brokenBlocks = new ArrayList<>();
            BREAKING_EXTRA.set(Boolean.TRUE);
            try {
                for (BlockPos pos : targets) {
                    if (pos.equals(origin)) {
                        continue;
                    }
                    if (!sp.isCreative() && MultitoolItem.isBroken(stack)) {
                        break;
                    }
                    BlockState targetState = level.getBlockState(pos);
                    if (MultitoolAreaCalculator.canAoEMine(level, stack, origin, originState, pos, targetState)) {
                        if (quietDestroyBlock(level, sp, stack, tool, cfg, pos, true)) {
                            brokenBlocks.add(new BrokenBlock(pos, targetState));
                        }
                    }
                }
            } finally {
                BREAKING_EXTRA.set(Boolean.FALSE);
            }
            spawnSampledParticles(level, brokenBlocks, MAX_BLOCK_PARTICLE_SAMPLES);
        }
    }

    private static boolean quietDestroyBlock(
            ServerLevel level,
            ServerPlayer sp,
            ItemStack stack,
            MultitoolItem tool,
            MultitoolConfig cfg,
            BlockPos pos,
            boolean damageTool
    ) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        if (!stack.getItem().canAttackBlock(state, level, pos, sp)) {
            return false;
        }
        Block block = state.getBlock();
        if (block instanceof GameMasterBlock && !sp.canUseGameMasterBlocks()) {
            return false;
        }
        GameType gameType = sp.gameMode.getGameModeForPlayer();
        if (sp.blockActionRestricted(level, pos, gameType)) {
            return false;
        }

        BlockEvent.BreakEvent breakEvent = CommonHooks.fireBlockBreak(level, gameType, sp, pos, state);
        if (breakEvent.isCanceled()) {
            return false;
        }

        BlockEntity be = level.getBlockEntity(pos);
        boolean canHarvest = !sp.isCreative() && state.canHarvestBlock(level, pos, sp);

        // Remove silently (skips playerWillDestroy -> avoids levelEvent(2001) burst particles & sound spam)
        boolean removed = level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), 3);
        if (!removed) {
            return false;
        }
        block.destroy(level, pos, state);
        if (state.is(BlockTags.GUARDED_BY_PIGLINS)) {
            PiglinAi.angerNearbyPiglins(sp, false);
        }

        if (!sp.isCreative()) {
            ItemStack toolCopy = stack.copy();
            if (damageTool) {
                stack.mineBlock(level, state, pos, sp);
            }
            if (canHarvest) {
                sp.awardStat(Stats.BLOCK_MINED.get(block));
                sp.causeFoodExhaustion(0.005f);
                List<ItemStack> drops = Block.getDrops(state, level, pos, be, sp, toolCopy);
                int exp = state.getExpDrop(level, pos, be, sp, toolCopy);
                emitProcessedDrops(level, pos, sp, tool, cfg, drops, exp);
            }
        }
        return true;
    }

    private static void emitProcessedDrops(
            ServerLevel level,
            BlockPos pos,
            ServerPlayer sp,
            MultitoolItem tool,
            MultitoolConfig cfg,
            List<ItemStack> rawDrops,
            int baseXp
    ) {
        boolean doSmelt = shouldAutoSmelt(tool, cfg);
        boolean doTrash = cfg.trashFilterEnabled() && cfg.trashMask() != 0;
        boolean doPickup = cfg.directPickupEnabled();
        float extraSmeltXp = 0.0f;

        for (ItemStack raw : rawDrops) {
            if (raw.isEmpty()) {
                continue;
            }
            ItemStack item = raw;
            if (doSmelt) {
                SmeltResult smelted = trySmelt(level, item);
                if (smelted != null) {
                    item = smelted.stack;
                    extraSmeltXp += smelted.xp;
                }
            }
            if (doTrash && MultitoolTrashFilter.isTrashed(item, cfg.trashMask())) {
                continue;
            }
            if (doPickup) {
                ItemStack remaining = item.copy();
                sp.getInventory().add(remaining);
                if (!remaining.isEmpty()) {
                    Block.popResource(level, sp.blockPosition(), remaining);
                }
            } else {
                Block.popResource(level, pos, item);
            }
        }

        int totalXp = baseXp + roundFractionalXp(level, extraSmeltXp);
        if (totalXp > 0) {
            if (doPickup) {
                int remainingXp = applyMendingAndGiveXp(level, sp, totalXp);
                if (remainingXp > 0) {
                    sp.giveExperiencePoints(remainingXp);
                }
            } else {
                level.getBlockState(pos).getBlock().popExperience(level, pos, totalXp);
            }
        }
    }

    private static boolean shouldAutoSmelt(MultitoolItem tool, MultitoolConfig cfg) {
        return cfg.autoSmeltEnabled()
                && tool.getMultitoolTier() == MultitoolTier.NETHERITE
                && !cfg.silkTouchEnabled();
    }

    private record SmeltResult(ItemStack stack, float xp) {}

    private static SmeltResult trySmelt(ServerLevel level, ItemStack inputStack) {
        SingleRecipeInput input = new SingleRecipeInput(inputStack);
        Optional<RecipeHolder<SmeltingRecipe>> opt = SMELT_CHECK.getRecipeFor(input, level);
        if (opt.isEmpty()) {
            return null;
        }
        SmeltingRecipe recipe = opt.get().value();
        ItemStack result = recipe.assemble(input, level.registryAccess());
        if (result.isEmpty()) {
            return null;
        }
        result.setCount(result.getCount() * inputStack.getCount());
        return new SmeltResult(result, recipe.getExperience() * inputStack.getCount());
    }

    private static int roundFractionalXp(ServerLevel level, float xp) {
        if (xp <= 0.0f) {
            return 0;
        }
        int whole = (int) xp;
        if (level.random.nextFloat() < (xp - whole)) {
            whole++;
        }
        return whole;
    }

    private static int applyMendingAndGiveXp(ServerLevel level, ServerPlayer sp, int xp) {
        ItemStack liveTool = sp.getMainHandItem();
        if (xp > 0 && liveTool.getItem() instanceof MultitoolItem && liveTool.isDamaged()) {
            var mendingOpt = level.registryAccess()
                    .lookup(Registries.ENCHANTMENT)
                    .flatMap(reg -> reg.get(Enchantments.MENDING));
            if (mendingOpt.isPresent() && liveTool.getEnchantmentLevel(mendingOpt.get()) > 0) {
                int toRepair = Math.min(xp * 2, liveTool.getDamageValue());
                liveTool.setDamageValue(liveTool.getDamageValue() - toRepair);
                int xpUsed = (toRepair + 1) / 2;
                return Math.max(0, xp - xpUsed);
            }
        }
        return xp;
    }

    private static void spawnSampledParticles(ServerLevel level, List<BrokenBlock> blocks, int maxSamples) {
        int total = blocks.size();
        if (total == 0 || maxSamples <= 0) {
            return;
        }
        int samples = Math.min(total, maxSamples);
        for (int i = 0; i < samples; i++) {
            int idx = samples == 1 ? total / 2 : (i * (total - 1)) / (samples - 1);
            BrokenBlock entry = blocks.get(idx);
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, entry.state),
                    entry.pos.getX() + 0.5,
                    entry.pos.getY() + 0.5,
                    entry.pos.getZ() + 0.5,
                    PARTICLES_PER_SAMPLE,
                    0.2,
                    0.2,
                    0.2,
                    0.03
            );
        }
    }

    private static void onServerTickPost(ServerTickEvent.Post event) {
        TreecapitatorEngine.tickPendingReplants(event.getServer());
    }
}
