package com.exodus.cs2ui.multitool;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class MultitoolAreaCalculator {
    private MultitoolAreaCalculator() {}

    public static List<BlockPos> computeArea(
            BlockPos origin,
            Direction hitFace,
            Direction playerHorizontalFacing,
            int playerFeetY,
            MultitoolConfig cfg,
            boolean sneaking
    ) {
        if (sneaking || cfg.isSingleBlock()) {
            return List.of(origin);
        }

        int w = Math.max(1, cfg.width());
        int h = Math.max(1, cfg.height());
        int depth = Math.max(1, cfg.depth());

        Direction rightDir;
        Direction upDir;
        Direction depthDir = hitFace.getOpposite();

        int wStart = -(w / 2);
        int wEnd = wStart + w - 1;
        int hStart;
        int hEnd;

        if (hitFace.getAxis().isHorizontal()) {
            rightDir = hitFace.getClockWise();
            upDir = Direction.UP;
            if (h == 2) {
                if (origin.getY() > playerFeetY) {
                    hStart = -1;
                    hEnd = 0;
                } else {
                    hStart = 0;
                    hEnd = 1;
                }
            } else if (h >= 3 && cfg.bottomAligned()) {
                if (origin.getY() >= playerFeetY && origin.getY() < playerFeetY + h) {
                    hStart = playerFeetY - origin.getY();
                } else {
                    hStart = -1;
                }
                hEnd = hStart + h - 1;
            } else {
                hStart = -(h / 2);
                hEnd = hStart + h - 1;
            }
        } else {
            Direction facing = playerHorizontalFacing.getAxis().isHorizontal() ? playerHorizontalFacing : Direction.NORTH;
            rightDir = facing.getClockWise();
            upDir = facing;
            hStart = -(h / 2);
            hEnd = hStart + h - 1;
        }

        List<BlockPos> result = new ArrayList<>(w * h * depth);
        for (int d = 0; d < depth; d++) {
            for (int dy = hStart; dy <= hEnd; dy++) {
                for (int dx = wStart; dx <= wEnd; dx++) {
                    BlockPos pos = origin
                            .relative(depthDir, d)
                            .relative(rightDir, dx)
                            .relative(upDir, dy);
                    result.add(pos);
                }
            }
        }
        return result;
    }

    public static boolean canAoEMine(
            Level level,
            ItemStack stack,
            BlockPos origin,
            BlockState originState,
            BlockPos targetPos,
            BlockState targetState
    ) {
        if (targetState.isAir()) {
            return false;
        }
        float targetHardness = targetState.getDestroySpeed(level, targetPos);
        if (targetHardness < 0.0f) {
            return false;
        }
        if (!targetState.getFluidState().isEmpty() && targetHardness == 0.0f) {
            return false;
        }
        if (!(targetState.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || targetState.is(BlockTags.MINEABLE_WITH_AXE)
                || targetState.is(BlockTags.MINEABLE_WITH_SHOVEL))) {
            return false;
        }
        if (!stack.isCorrectToolForDrops(targetState)) {
            return false;
        }
        float originHardness = Math.max(0.5f, originState.getDestroySpeed(level, origin));
        float maxAllowedHardness = Math.max(originHardness * 4.0f, 5.0f);
        return targetHardness <= maxAllowedHardness;
    }

    public static Direction resolveHitFace(Player player, BlockPos pos) {
        Vec3 start = player.getEyePosition();
        double reach = player.blockInteractionRange() + 1.5;
        Vec3 end = start.add(player.getLookAngle().scale(reach));
        ClipContext ctx = new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
        BlockHitResult hit = player.level().clip(ctx);
        if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
            return hit.getDirection();
        }
        return Direction.orderedByNearest(player)[0].getOpposite();
    }
}
