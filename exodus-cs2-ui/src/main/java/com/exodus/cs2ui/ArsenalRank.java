package com.exodus.cs2ui;

import net.minecraft.server.level.ServerPlayer;
import org.minechestplate.mcpskins.skin.SkinAttachment;

import java.util.List;

public final class ArsenalRank {
    public record Rank(
            int level,
            String nameRu,
            int minSkins,
            int dmgPct,
            int ammoSavePct,
            float hsHeal,
            int xpPct,
            int color
    ) {
        public String perksSummary() {
            if (level == 0) return "Без бонусов (собери 20 CS2 скинов)";
            StringBuilder sb = new StringBuilder();
            sb.append("+").append(dmgPct).append("% урон");
            if (ammoSavePct > 0) sb.append(" • ").append(ammoSavePct).append("% эконом.");
            if (hsHeal > 0) sb.append(" • +").append(hsHeal == (int) hsHeal ? (int) hsHeal : hsHeal).append(" HP ХШ");
            if (xpPct > 0) sb.append(" • +").append(xpPct).append("% XP");
            return sb.toString();
        }
    }

    public static final List<Rank> RANKS = List.of(
            new Rank(0, "Новобранец", 0, 0, 0, 0.0f, 0, 0xFF9EAAB8),
            new Rank(1, "Стрелок", 20, 3, 0, 0.0f, 0, 0xFF60A5FA),
            new Rank(2, "Оперативник", 50, 6, 0, 0.0f, 15, 0xFF4ADE80),
            new Rank(3, "Ветеран", 100, 9, 8, 0.0f, 25, 0xFFA855F7),
            new Rank(4, "Элита", 160, 12, 12, 1.0f, 35, 0xFFD32CE6),
            new Rank(5, "Легенда Exodus", 220, 15, 16, 2.0f, 50, 0xFFEB4B4B)
    );

    private ArsenalRank() {}

    public static Rank forSkinCount(int ownedCs2Skins) {
        Rank best = RANKS.get(0);
        for (Rank r : RANKS) {
            if (ownedCs2Skins >= r.minSkins()) {
                best = r;
            }
        }
        return best;
    }

    public static Rank nextRank(int ownedCs2Skins) {
        for (Rank r : RANKS) {
            if (ownedCs2Skins < r.minSkins()) {
                return r;
            }
        }
        return null;
    }

    public static int countOwnedCs2Skins(ServerPlayer player) {
        int count = 0;
        for (SkinCatalog.SkinInfo s : SkinCatalog.snapshot().allCs2Skins()) {
            if (SkinAttachment.hasSkin(player, s.id())) {
                count++;
            }
        }
        return count;
    }

    public static Rank forPlayer(ServerPlayer player) {
        return forSkinCount(countOwnedCs2Skins(player));
    }
}
