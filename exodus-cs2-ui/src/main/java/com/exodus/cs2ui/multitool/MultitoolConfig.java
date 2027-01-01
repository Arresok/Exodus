package com.exodus.cs2ui.multitool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;

public record MultitoolConfig(
        int width,
        int height,
        int depth,
        boolean bottomAligned,
        boolean treecapitatorEnabled,
        boolean breakLeaves,
        boolean chopWholeTree,
        int maxLogs,
        boolean autoReplant,
        boolean silkTouchEnabled,
        boolean directPickupEnabled,
        boolean autoSmeltEnabled,
        boolean trashFilterEnabled,
        int trashMask
) {
    public enum AreaPreset {
        ONE_BY_ONE(1, 1, 1, "1×1"),
        ONE_BY_TWO(1, 2, 1, "1×2"),
        THREE_BY_THREE(3, 3, 1, "3×3"),
        THREE_CUBE(3, 3, 3, "3×3×3"),
        FIVE_BY_FIVE(5, 5, 1, "5×5"),
        FIVE_BY_FIVE_BY_THREE(5, 5, 3, "5×5×3"),
        FIVE_CUBE(5, 5, 5, "5×5×5");

        public final int width;
        public final int height;
        public final int depth;
        public final String label;

        AreaPreset(int width, int height, int depth, String label) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.label = label;
        }

        public boolean fitsTier(MultitoolTier tier) {
            return width <= tier.getMaxWidth()
                    && height <= tier.getMaxHeight()
                    && depth <= tier.getMaxDepth();
        }

        public boolean matches(MultitoolConfig cfg) {
            return cfg.width == width && cfg.height == height && cfg.depth == depth;
        }
    }

    public static final Codec<MultitoolConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("width", 1).forGetter(MultitoolConfig::width),
            Codec.INT.optionalFieldOf("height", 1).forGetter(MultitoolConfig::height),
            Codec.INT.optionalFieldOf("depth", 1).forGetter(MultitoolConfig::depth),
            Codec.BOOL.optionalFieldOf("bottom_aligned", true).forGetter(MultitoolConfig::bottomAligned),
            Codec.BOOL.optionalFieldOf("treecapitator_enabled", true).forGetter(MultitoolConfig::treecapitatorEnabled),
            Codec.BOOL.optionalFieldOf("break_leaves", true).forGetter(MultitoolConfig::breakLeaves),
            Codec.BOOL.optionalFieldOf("chop_whole_tree", true).forGetter(MultitoolConfig::chopWholeTree),
            Codec.INT.optionalFieldOf("max_logs", 64).forGetter(MultitoolConfig::maxLogs),
            Codec.BOOL.optionalFieldOf("auto_replant", true).forGetter(MultitoolConfig::autoReplant),
            Codec.BOOL.optionalFieldOf("silk_touch", false).forGetter(MultitoolConfig::silkTouchEnabled),
            Codec.BOOL.optionalFieldOf("direct_pickup", false).forGetter(MultitoolConfig::directPickupEnabled),
            Codec.BOOL.optionalFieldOf("auto_smelt", false).forGetter(MultitoolConfig::autoSmeltEnabled),
            Codec.BOOL.optionalFieldOf("trash_filter_enabled", false).forGetter(MultitoolConfig::trashFilterEnabled),
            Codec.INT.optionalFieldOf("trash_mask", 0).forGetter(MultitoolConfig::trashMask)
    ).apply(instance, MultitoolConfig::new));

    public static final StreamCodec<ByteBuf, MultitoolConfig> STREAM_CODEC = StreamCodec.of(
            (buf, cfg) -> {
                VarInt.write(buf, cfg.width);
                VarInt.write(buf, cfg.height);
                VarInt.write(buf, cfg.depth);
                VarInt.write(buf, cfg.maxLogs);
                VarInt.write(buf, cfg.trashMask);
                int flags = 0;
                if (cfg.bottomAligned) flags |= 1;
                if (cfg.treecapitatorEnabled) flags |= 1 << 1;
                if (cfg.breakLeaves) flags |= 1 << 2;
                if (cfg.chopWholeTree) flags |= 1 << 3;
                if (cfg.autoReplant) flags |= 1 << 4;
                if (cfg.silkTouchEnabled) flags |= 1 << 5;
                if (cfg.directPickupEnabled) flags |= 1 << 6;
                if (cfg.autoSmeltEnabled) flags |= 1 << 7;
                if (cfg.trashFilterEnabled) flags |= 1 << 8;
                buf.writeShort(flags);
            },
            buf -> {
                int width = VarInt.read(buf);
                int height = VarInt.read(buf);
                int depth = VarInt.read(buf);
                int maxLogs = VarInt.read(buf);
                int trashMask = VarInt.read(buf);
                int flags = buf.readUnsignedShort();
                return new MultitoolConfig(
                        width,
                        height,
                        depth,
                        (flags & 1) != 0,
                        (flags & (1 << 1)) != 0,
                        (flags & (1 << 2)) != 0,
                        (flags & (1 << 3)) != 0,
                        maxLogs,
                        (flags & (1 << 4)) != 0,
                        (flags & (1 << 5)) != 0,
                        (flags & (1 << 6)) != 0,
                        (flags & (1 << 7)) != 0,
                        (flags & (1 << 8)) != 0,
                        trashMask
                );
            }
    );

    public static MultitoolConfig defaultFor(MultitoolTier tier) {
        return new MultitoolConfig(
                1, 1, 1,
                true,
                true,
                true,
                true,
                tier.getMaxTreeLogs(),
                true,
                false,
                false,
                false,
                false,
                0
        );
    }

    public MultitoolConfig clampedFor(MultitoolTier tier) {
        int w = clamp(width, 1, tier.getMaxWidth());
        int h = clamp(height, 1, tier.getMaxHeight());
        int d = clamp(depth, 1, tier.getMaxDepth());
        int logs = clamp(maxLogs, 16, Math.max(16, tier.getMaxTreeLogs()));
        boolean safeAutoSmelt = autoSmeltEnabled && tier == MultitoolTier.NETHERITE && !silkTouchEnabled;
        int safeTrashMask = trashMask & 0xFF;
        return new MultitoolConfig(
                w, h, d,
                bottomAligned,
                treecapitatorEnabled,
                breakLeaves,
                chopWholeTree,
                logs,
                autoReplant,
                silkTouchEnabled,
                directPickupEnabled,
                safeAutoSmelt,
                trashFilterEnabled,
                safeTrashMask
        );
    }

    public boolean isSingleBlock() {
        return width <= 1 && height <= 1 && depth <= 1;
    }

    public String areaLabel() {
        if (depth == 1 && (width == 1 || width == height)) {
            return width + "×" + height;
        }
        return width + "×" + height + "×" + depth;
    }

    public MultitoolConfig withArea(int w, int h, int d) {
        return new MultitoolConfig(w, h, d, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withPreset(AreaPreset preset) {
        return withArea(preset.width, preset.height, preset.depth);
    }

    public MultitoolConfig withBottomAligned(boolean value) {
        return new MultitoolConfig(width, height, depth, value, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withTreecapitatorEnabled(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, value, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withBreakLeaves(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, value, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withChopWholeTree(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, value, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withMaxLogs(int value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, value, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withAutoReplant(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, value,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withSilkTouchEnabled(boolean value) {
        boolean nextSmelt = value ? false : autoSmeltEnabled;
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                value, directPickupEnabled, nextSmelt, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withDirectPickupEnabled(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, value, autoSmeltEnabled, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withAutoSmeltEnabled(boolean value) {
        boolean nextSilk = value ? false : silkTouchEnabled;
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                nextSilk, directPickupEnabled, value, trashFilterEnabled, trashMask);
    }

    public MultitoolConfig withTrashFilterEnabled(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, value, trashMask);
    }

    public MultitoolConfig withTrashMask(int mask) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant,
                silkTouchEnabled, directPickupEnabled, autoSmeltEnabled, trashFilterEnabled, mask & 0xFF);
    }

    public MultitoolConfig toggleTrashBit(int bit) {
        return withTrashMask(trashMask ^ (1 << bit));
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
