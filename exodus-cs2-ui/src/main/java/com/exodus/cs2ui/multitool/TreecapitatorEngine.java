package com.exodus.cs2ui.multitool;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public final class TreecapitatorEngine {
    private static final int MAX_LEAVES = 320;
    private static final int LEAF_RANGE_FROM_LOG = 4;
    private static final int MIN_FOLIAGE_FOR_TREE = 2;

    private static final Map<Block, Item> VANILLA_SAPLINGS = Map.ofEntries(
            Map.entry(Blocks.OAK_LOG, Items.OAK_SAPLING),
            Map.entry(Blocks.OAK_WOOD, Items.OAK_SAPLING),
            Map.entry(Blocks.SPRUCE_LOG, Items.SPRUCE_SAPLING),
            Map.entry(Blocks.SPRUCE_WOOD, Items.SPRUCE_SAPLING),
            Map.entry(Blocks.BIRCH_LOG, Items.BIRCH_SAPLING),
            Map.entry(Blocks.BIRCH_WOOD, Items.BIRCH_SAPLING),
            Map.entry(Blocks.JUNGLE_LOG, Items.JUNGLE_SAPLING),
            Map.entry(Blocks.JUNGLE_WOOD, Items.JUNGLE_SAPLING),
            Map.entry(Blocks.ACACIA_LOG, Items.ACACIA_SAPLING),
            Map.entry(Blocks.ACACIA_WOOD, Items.ACACIA_SAPLING),
            Map.entry(Blocks.DARK_OAK_LOG, Items.DARK_OAK_SAPLING),
            Map.entry(Blocks.DARK_OAK_WOOD, Items.DARK_OAK_SAPLING),
            Map.entry(Blocks.CHERRY_LOG, Items.CHERRY_SAPLING),
            Map.entry(Blocks.CHERRY_WOOD, Items.CHERRY_SAPLING),
            Map.entry(Blocks.MANGROVE_LOG, Items.MANGROVE_PROPAGULE),
            Map.entry(Blocks.MANGROVE_WOOD, Items.MANGROVE_PROPAGULE),
            Map.entry(Blocks.CRIMSON_STEM, Items.CRIMSON_FUNGUS),
            Map.entry(Blocks.CRIMSON_HYPHAE, Items.CRIMSON_FUNGUS),
            Map.entry(Blocks.WARPED_STEM, Items.WARPED_FUNGUS),
            Map.entry(Blocks.WARPED_HYPHAE, Items.WARPED_FUNGUS)
    );

    public record TreeScanResult(
            boolean isValidTree,
            List<BlockPos> logs,
            List<BlockPos> leaves,
            List<BlockPos> basePositions,
            Block logBlock
    ) {
        public static final TreeScanResult EMPTY = new TreeScanResult(false, List.of(), List.of(), List.of(), Blocks.AIR);
    }

    private record PendingReplant(
            ResourceKey<Level> dimension,
            UUID playerId,
            Block logBlock,
            List<BlockPos> basePositions,
            AABB searchBox,
            boolean creative,
            int ticksLeft
    ) {}

    private static final List<PendingReplant> PENDING_REPLANTS = new ArrayList<>();

    private TreecapitatorEngine() {}

    public static boolean isLog(BlockState state) {
        return state.is(BlockTags.LOGS);
    }

    public static boolean isTreeFoliage(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.WART_BLOCKS)
                || state.is(Blocks.SHROOMLIGHT);
    }

    public static boolean isValidSoil(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.MUD)
                || state.is(Blocks.CRIMSON_NYLIUM)
                || state.is(Blocks.WARPED_NYLIUM)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.GRASS_BLOCK);
    }

    private static boolean isSameTreeLog(Block originBlock, boolean mangrove, BlockState state) {
        Block block = state.getBlock();
        if (block == originBlock) {
            return true;
        }
        return mangrove && (block == Blocks.MANGROVE_ROOTS || block == Blocks.MUDDY_MANGROVE_ROOTS);
    }

    public static TreeScanResult scanTree(
            Level level,
            BlockPos origin,
            BlockState originState,
            MultitoolConfig cfg,
            boolean includeLeaves
    ) {
        if (!isLog(originState)) {
            return TreeScanResult.EMPTY;
        }

        Block originBlock = originState.getBlock();
        boolean mangrove = originState.is(BlockTags.MANGROVE_LOGS);
        int maxLogs = Math.max(1, cfg.maxLogs());
        int minY = cfg.chopWholeTree() ? Integer.MIN_VALUE : origin.getY();

        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> logSet = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();

        BlockPos originImm = origin.immutable();
        queue.add(originImm);
        logSet.add(originImm);
        logs.add(originImm);

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && logs.size() < maxLogs) {
            BlockPos current = queue.poll();
            for (int dy = -1; dy <= 1; dy++) {
                int ny = current.getY() + dy;
                if (ny < minY) {
                    continue;
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        cursor.set(current.getX() + dx, ny, current.getZ() + dz);
                        if (logSet.contains(cursor)) {
                            continue;
                        }
                        BlockState neighbor = level.getBlockState(cursor);
                        if (isSameTreeLog(originBlock, mangrove, neighbor)) {
                            BlockPos next = cursor.immutable();
                            logSet.add(next);
                            logs.add(next);
                            queue.add(next);
                            if (logs.size() >= maxLogs) {
                                break;
                            }
                        }
                    }
                    if (logs.size() >= maxLogs) {
                        break;
                    }
                }
                if (logs.size() >= maxLogs) {
                    break;
                }
            }
        }

        // Natural-tree safety check: require nearby foliage so wooden houses are never torn down
        int foliageFound = 0;
        Set<BlockPos> seenFoliage = new HashSet<>();
        List<BlockPos> leafSeeds = includeLeaves ? new ArrayList<>() : null;
        for (BlockPos logPos : logs) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && Math.abs(dz) <= 1 && dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        cursor.set(logPos.getX() + dx, logPos.getY() + dy, logPos.getZ() + dz);
                        if (logSet.contains(cursor) || seenFoliage.contains(cursor)) {
                            continue;
                        }
                        BlockState state = level.getBlockState(cursor);
                        if (isTreeFoliage(state)) {
                            BlockPos leafPos = cursor.immutable();
                            seenFoliage.add(leafPos);
                            foliageFound++;
                            if (leafSeeds != null) {
                                leafSeeds.add(leafPos);
                            }
                            if (!includeLeaves && foliageFound >= MIN_FOLIAGE_FOR_TREE) {
                                break;
                            }
                        }
                    }
                    if (!includeLeaves && foliageFound >= MIN_FOLIAGE_FOR_TREE) {
                        break;
                    }
                }
                if (!includeLeaves && foliageFound >= MIN_FOLIAGE_FOR_TREE) {
                    break;
                }
            }
            if (!includeLeaves && foliageFound >= MIN_FOLIAGE_FOR_TREE) {
                break;
            }
        }

        if (foliageFound < MIN_FOLIAGE_FOR_TREE) {
            return TreeScanResult.EMPTY;
        }

        // Base positions for auto-replanting (lowest logs on valid soil)
        int lowestY = Integer.MAX_VALUE;
        List<BlockPos> basePositions = new ArrayList<>();
        for (BlockPos logPos : logs) {
            BlockState logState = level.getBlockState(logPos);
            if (logState.getBlock() != originBlock) {
                continue;
            }
            cursor.set(logPos.getX(), logPos.getY() - 1, logPos.getZ());
            if (isValidSoil(level.getBlockState(cursor))) {
                if (logPos.getY() < lowestY) {
                    lowestY = logPos.getY();
                    basePositions.clear();
                    basePositions.add(logPos);
                } else if (logPos.getY() == lowestY) {
                    basePositions.add(logPos);
                }
            }
        }

        List<BlockPos> leaves = new ArrayList<>();
        if (includeLeaves && leafSeeds != null && !leafSeeds.isEmpty()) {
            Set<BlockPos> visitedLeaves = new HashSet<>();
            Queue<BlockPos> leafQueue = new ArrayDeque<>();
            for (BlockPos seed : leafSeeds) {
                if (visitedLeaves.add(seed)) {
                    leafQueue.add(seed);
                    leaves.add(seed);
                    if (leaves.size() >= MAX_LEAVES) {
                        break;
                    }
                }
            }
            while (!leafQueue.isEmpty() && leaves.size() < MAX_LEAVES) {
                BlockPos current = leafQueue.poll();
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dy == 0 && dz == 0) {
                                continue;
                            }
                            cursor.set(current.getX() + dx, current.getY() + dy, current.getZ() + dz);
                            if (visitedLeaves.contains(cursor) || logSet.contains(cursor)) {
                                continue;
                            }
                            if (!isNearAnyLog(cursor, logSet, LEAF_RANGE_FROM_LOG)) {
                                continue;
                            }
                            BlockState state = level.getBlockState(cursor);
                            if (isTreeFoliage(state)) {
                                BlockPos nextLeaf = cursor.immutable();
                                visitedLeaves.add(nextLeaf);
                                leaves.add(nextLeaf);
                                leafQueue.add(nextLeaf);
                                if (leaves.size() >= MAX_LEAVES) {
                                    break;
                                }
                            }
                        }
                        if (leaves.size() >= MAX_LEAVES) {
                            break;
                        }
                    }
                    if (leaves.size() >= MAX_LEAVES) {
                        break;
                    }
                }
            }
        }

        // Break top-down so falling feels crisp and avoids floating remnants
        logs.sort((a, b) -> Integer.compare(b.getY(), a.getY()));

        return new TreeScanResult(true, logs, leaves, basePositions, originBlock);
    }

    private static boolean isNearAnyLog(BlockPos pos, Set<BlockPos> logSet, int maxDist) {
        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();
        for (BlockPos log : logSet) {
            if (Math.abs(log.getX() - px) <= maxDist
                    && Math.abs(log.getY() - py) <= maxDist
                    && Math.abs(log.getZ() - pz) <= maxDist) {
                return true;
            }
        }
        return false;
    }

    public static Item resolveSapling(Block logBlock) {
        Item vanilla = VANILLA_SAPLINGS.get(logBlock);
        if (vanilla != null && vanilla != Items.AIR) {
            return vanilla;
        }
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(logBlock);
        if (key == null) {
            return null;
        }
        String ns = key.getNamespace();
        String path = key.getPath();
        String base = path;
        if (base.endsWith("_log")) {
            base = base.substring(0, base.length() - 4);
        } else if (base.endsWith("_stem")) {
            base = base.substring(0, base.length() - 5);
        } else if (base.endsWith("_wood")) {
            base = base.substring(0, base.length() - 5);
        } else if (base.endsWith("_hyphae")) {
            base = base.substring(0, base.length() - 7);
        }
        String[] candidates = {base + "_sapling", base + "_propagule", base + "_fungus"};
        for (String c : candidates) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ns, c);
            if (BuiltInRegistries.ITEM.containsKey(id)) {
                Item candidate = BuiltInRegistries.ITEM.get(id);
                if (candidate instanceof BlockItem) {
                    return candidate;
                }
            }
        }
        return null;
    }

    public static void enqueueReplant(ServerLevel level, ServerPlayer player, TreeScanResult scan) {
        if (scan.basePositions().isEmpty()) {
            return;
        }
        Item sapling = resolveSapling(scan.logBlock());
        if (!(sapling instanceof BlockItem)) {
            return;
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : scan.logs()) {
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        AABB box = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(3.5);
        PENDING_REPLANTS.add(new PendingReplant(
                level.dimension(),
                player.getUUID(),
                scan.logBlock(),
                List.copyOf(scan.basePositions()),
                box,
                player.isCreative(),
                1
        ));
    }

    public static void tickPendingReplants(MinecraftServer server) {
        if (PENDING_REPLANTS.isEmpty()) {
            return;
        }
        java.util.ListIterator<PendingReplant> it = PENDING_REPLANTS.listIterator();
        while (it.hasNext()) {
            PendingReplant task = it.next();
            if (task.ticksLeft > 0) {
                it.set(new PendingReplant(
                        task.dimension, task.playerId, task.logBlock, task.basePositions,
                        task.searchBox, task.creative, task.ticksLeft - 1
                ));
                continue;
            }
            it.remove();
            ServerLevel level = server.getLevel(task.dimension);
            if (level == null) {
                continue;
            }
            Item saplingItem = resolveSapling(task.logBlock);
            if (!(saplingItem instanceof BlockItem blockItem)) {
                continue;
            }
            BlockState saplingState = blockItem.getBlock().defaultBlockState();
            ServerPlayer player = server.getPlayerList().getPlayer(task.playerId);

            boolean playedSound = false;
            for (BlockPos basePos : task.basePositions) {
                if (!level.getBlockState(basePos).canBeReplaced()) {
                    continue;
                }
                if (!isValidSoil(level.getBlockState(basePos.below()))) {
                    continue;
                }
                if (!saplingState.canSurvive(level, basePos)) {
                    continue;
                }
                if (task.creative || consumeSapling(level, task.searchBox, player, saplingItem)) {
                    level.setBlock(basePos, saplingState, 3);
                    if (!playedSound) {
                        level.playSound(null, basePos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.7f, 1.0f);
                        playedSound = true;
                    }
                }
            }
        }
    }

    private static boolean consumeSapling(ServerLevel level, AABB box, ServerPlayer player, Item saplingItem) {
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, box,
                e -> e.isAlive() && !e.getItem().isEmpty() && e.getItem().is(saplingItem));
        for (ItemEntity entity : drops) {
            ItemStack st = entity.getItem();
            if (st.getCount() > 0) {
                st.shrink(1);
                if (st.isEmpty()) {
                    entity.discard();
                } else {
                    entity.setItem(st);
                }
                return true;
            }
        }
        if (player != null) {
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (!st.isEmpty() && st.is(saplingItem)) {
                    st.shrink(1);
                    return true;
                }
            }
        }
        return false;
    }
}
