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
        boolean autoReplant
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
            Codec.BOOL.optionalFieldOf("auto_replant", true).forGetter(MultitoolConfig::autoReplant)
    ).apply(instance, MultitoolConfig::new));

    public static final StreamCodec<ByteBuf, MultitoolConfig> STREAM_CODEC = StreamCodec.of(
            (buf, cfg) -> {
                VarInt.write(buf, cfg.width);
                VarInt.write(buf, cfg.height);
                VarInt.write(buf, cfg.depth);
                VarInt.write(buf, cfg.maxLogs);
                int flags = 0;
                if (cfg.bottomAligned) flags |= 1;
                if (cfg.treecapitatorEnabled) flags |= 1 << 1;
                if (cfg.breakLeaves) flags |= 1 << 2;
                if (cfg.chopWholeTree) flags |= 1 << 3;
                if (cfg.autoReplant) flags |= 1 << 4;
                buf.writeByte(flags);
            },
            buf -> {
                int width = VarInt.read(buf);
                int height = VarInt.read(buf);
                int depth = VarInt.read(buf);
                int maxLogs = VarInt.read(buf);
                int flags = buf.readUnsignedByte();
                return new MultitoolConfig(
                        width,
                        height,
                        depth,
                        (flags & 1) != 0,
                        (flags & (1 << 1)) != 0,
                        (flags & (1 << 2)) != 0,
                        (flags & (1 << 3)) != 0,
                        maxLogs,
                        (flags & (1 << 4)) != 0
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
                true
        );
    }

    public MultitoolConfig clampedFor(MultitoolTier tier) {
        int w = clamp(width, 1, tier.getMaxWidth());
        int h = clamp(height, 1, tier.getMaxHeight());
        int d = clamp(depth, 1, tier.getMaxDepth());
        int logs = clamp(maxLogs, 16, Math.max(16, tier.getMaxTreeLogs()));
        return new MultitoolConfig(
                w, h, d,
                bottomAligned,
                treecapitatorEnabled,
                breakLeaves,
                chopWholeTree,
                logs,
                autoReplant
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
        return new MultitoolConfig(w, h, d, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant);
    }

    public MultitoolConfig withPreset(AreaPreset preset) {
        return withArea(preset.width, preset.height, preset.depth);
    }

    public MultitoolConfig withBottomAligned(boolean value) {
        return new MultitoolConfig(width, height, depth, value, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, autoReplant);
    }

    public MultitoolConfig withTreecapitatorEnabled(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, value, breakLeaves, chopWholeTree, maxLogs, autoReplant);
    }

    public MultitoolConfig withBreakLeaves(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, value, chopWholeTree, maxLogs, autoReplant);
    }

    public MultitoolConfig withChopWholeTree(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, value, maxLogs, autoReplant);
    }

    public MultitoolConfig withMaxLogs(int value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, value, autoReplant);
    }

    public MultitoolConfig withAutoReplant(boolean value) {
        return new MultitoolConfig(width, height, depth, bottomAligned, treecapitatorEnabled, breakLeaves, chopWholeTree, maxLogs, value);
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
