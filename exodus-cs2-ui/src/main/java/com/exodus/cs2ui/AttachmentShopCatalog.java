package com.exodus.cs2ui;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class AttachmentShopCatalog {
    public record AttachmentOffer(
            String attachmentId,
            AttachmentType type,
            String coinKey,
            int cost
    ) {
        public int typeFilterIndex() {
            return switch (type) {
                case SCOPE -> 1;
                case MUZZLE -> 2;
                case EXTENDED_MAG -> 3;
                case GRIP -> 4;
                case LASER -> 5;
                case STOCK -> 6;
                default -> 0;
            };
        }
    }

    private AttachmentShopCatalog() {}

    public static List<AttachmentOffer> all() {
        return all(ExodusBalanceConfig.current());
    }

    public static List<AttachmentOffer> all(ExodusBalanceConfig.BalanceData cfg) {
        List<AttachmentOffer> list = new ArrayList<>();
        try {
            for (Map.Entry<ResourceLocation, CommonAttachmentIndex> e : TimelessAPI.getAllCommonAttachmentIndex()) {
                CommonAttachmentIndex idx = e.getValue();
                if (idx == null || idx.getType() == null || idx.getType() == AttachmentType.NONE) continue;
                ResourceLocation id = e.getKey();
                AttachmentType type = idx.getType();
                ExodusBalanceConfig.CoinCost p = ExodusBalanceConfig.priceForAttachment(cfg, id, type);
                list.add(new AttachmentOffer(id.toString(), type, p.coinKey(), p.amount()));
            }
        } catch (Throwable ignored) {
        }
        list.sort(Comparator
                .comparingInt((AttachmentOffer o) -> o.typeFilterIndex())
                .thenComparingInt(o -> CoinShopCatalog.tierIndexFromKey(o.coinKey()))
                .thenComparingInt(AttachmentOffer::cost)
                .thenComparing(AttachmentOffer::attachmentId));
        return list;
    }

    public static AttachmentOffer byId(String attachmentId) {
        if (attachmentId == null || attachmentId.isBlank()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(attachmentId);
        if (rl == null) return null;
        Optional<CommonAttachmentIndex> opt = TimelessAPI.getCommonAttachmentIndex(rl);
        if (opt.isEmpty() || opt.get().getType() == null || opt.get().getType() == AttachmentType.NONE) return null;
        AttachmentType type = opt.get().getType();
        ExodusBalanceConfig.CoinCost p = ExodusBalanceConfig.priceForAttachment(ExodusBalanceConfig.current(), rl, type);
        return new AttachmentOffer(rl.toString(), type, p.coinKey(), p.amount());
    }

    public static ItemStack buildStack(String attachmentId, int count) {
        ResourceLocation rl = ResourceLocation.tryParse(attachmentId);
        if (rl == null) return ItemStack.EMPTY;
        return AttachmentItemBuilder.create().setId(rl).setCount(Math.max(1, count)).build();
    }
}
