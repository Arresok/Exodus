package com.exodus.cs2ui.multitool;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.ItemStack;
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
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

public final class MultitoolEventHandler {
    private static final ThreadLocal<Boolean> BREAKING_EXTRA = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final int MAX_BLOCK_PARTICLE_SAMPLES = 4;
    private static final int MAX_LEAF_PARTICLE_SAMPLES = 3;
    private static final int PARTICLES_PER_SAMPLE = 2;

    private record BrokenBlock(BlockPos pos, BlockState state) {}

    private MultitoolEventHandler() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, MultitoolEventHandler::onBreakSpeed);
        bus.addListener(EventPriority.LOW, MultitoolEventHandler::onBlockBreak);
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
                        if (quietDestroyBlock(level, sp, stack, logPos, true)) {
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
                            Block.dropResources(leafState, level, leafPos, level.getBlockEntity(leafPos), sp, stack);
                            level.removeBlock(leafPos, false);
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
                        if (quietDestroyBlock(level, sp, stack, pos, true)) {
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
                block.playerDestroy(level, sp, pos, state, be, toolCopy);
                int exp = state.getExpDrop(level, pos, be, sp, toolCopy);
                if (exp > 0) {
                    block.popExperience(level, pos, exp);
                }
            }
        }
        return true;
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
