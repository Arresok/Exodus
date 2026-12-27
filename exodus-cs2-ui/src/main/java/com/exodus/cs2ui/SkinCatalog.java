package com.exodus.cs2ui;

import org.minechestplate.mcpskins.skin.SkinDataModels;
import org.minechestplate.mcpskins.skin.SkinManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SkinCatalog {
    public static final String CS2_COLLECTION = "Exodus CS2";
    private static final int[] KILL_THRESHOLDS = {50, 100, 175};

    public record KillSkinTier(String id, String gunId, String name, String rarityId, int requiredKills) {}

    public record SkinInfo(
            String id,
            String gunId,
            String name,
            String rarityId,
            String collection,
            int labelColor,
            boolean isCs2,
            int requiredKills
    ) {}

    public record GunInfo(
            String gunId,
            String displayName,
            List<KillSkinTier> killTiers,
            List<SkinInfo> allSkins
    ) {}

    public record Snapshot(
            List<GunInfo> guns,
            Map<String, GunInfo> gunById,
            Map<String, List<KillSkinTier>> killTiersByGun,
            List<SkinInfo> casePool,
            List<SkinInfo> allCs2Skins,
            List<SkinInfo> allWeaponSkins,
            Map<String, SkinInfo> skinById
    ) {}

    private SkinCatalog() {}

    public static String gunKey(String gunId) {
        return "cs2_k_" + String.valueOf(gunId).replaceAll("[^a-z0-9_]", "_");
    }

    public static boolean isCs2Collection(SkinDataModels.SkinEntry entry) {
        return entry != null && entry.collection() != null
                && CS2_COLLECTION.equalsIgnoreCase(entry.collection().trim());
    }

    public static int rarityRank(String rarityId) {
        if (rarityId == null) return 9;
        String r = rarityId.toLowerCase(Locale.ROOT);
        if (r.equals("legendary")) return 0;
        if (r.equals("epic")) return 1;
        if (r.equals("rare")) return 2;
        if (r.equals("uncommon")) return 3;
        return 4;
    }

    public static int rarityColor(String rarityId) {
        if (rarityId == null) return 0xFF8B949E;
        String r = rarityId.toLowerCase(Locale.ROOT);
        if (r.equals("legendary")) return 0xFFEB4B4B;
        if (r.equals("epic")) return 0xFFD32CE6;
        if (r.equals("rare")) return 0xFF8847FF;
        if (r.equals("uncommon")) return 0xFF4B69FF;
        return 0xFF6E7681;
    }

    public static String rarityLabelRu(String rarityId) {
        if (rarityId == null) return "Обычное";
        String r = rarityId.toLowerCase(Locale.ROOT);
        if (r.equals("legendary")) return "★ ТАЙНОЕ ★";
        if (r.equals("epic")) return "Засекреченное (Epic)";
        if (r.equals("rare")) return "Запрещённое (Rare)";
        if (r.equals("uncommon")) return "Армейское";
        return "Ширпотреб";
    }

    public static Snapshot snapshot() {
        Map<String, SkinDataModels.WeaponSkins> registry = SkinManager.INSTANCE.getRegistry();
        List<GunInfo> guns = new ArrayList<>();
        Map<String, GunInfo> gunById = new LinkedHashMap<>();
        Map<String, List<KillSkinTier>> killTiersByGun = new LinkedHashMap<>();
        List<SkinInfo> casePool = new ArrayList<>();
        List<SkinInfo> allCs2Skins = new ArrayList<>();
        List<SkinInfo> allWeaponSkins = new ArrayList<>();
        Map<String, SkinInfo> skinById = new LinkedHashMap<>();

        List<String> sortedGunIds = new ArrayList<>(registry.keySet());
        sortedGunIds.sort(String.CASE_INSENSITIVE_ORDER);

        for (String gunId : sortedGunIds) {
            SkinDataModels.WeaponSkins ws = registry.get(gunId);
            if (ws == null || ws.isAttachment() || ws.isAccessory()) continue;
            List<SkinDataModels.SkinEntry> rawSkins = ws.skins();
            if (rawSkins == null || rawSkins.isEmpty()) continue;

            List<SkinDataModels.SkinEntry> cs2KillRaw = new ArrayList<>();
            for (SkinDataModels.SkinEntry e : rawSkins) {
                if (e.isVariant()) continue;
                if (isCs2Collection(e)) {
                    String r = e.rarityId() == null ? "" : e.rarityId().toLowerCase(Locale.ROOT);
                    if (r.equals("rare") || r.equals("epic")) {
                        cs2KillRaw.add(e);
                    }
                }
            }
            cs2KillRaw.sort(Comparator
                    .comparingInt((SkinDataModels.SkinEntry e) -> {
                        String r = e.rarityId() == null ? "" : e.rarityId().toLowerCase(Locale.ROOT);
                        return r.equals("rare") ? 0 : 1;
                    })
                    .thenComparing(SkinDataModels.SkinEntry::id));

            List<KillSkinTier> tiers = new ArrayList<>();
            Map<String, Integer> reqKillsBySkinId = new LinkedHashMap<>();
            for (int i = 0; i < cs2KillRaw.size(); i++) {
                SkinDataModels.SkinEntry e = cs2KillRaw.get(i);
                int req = KILL_THRESHOLDS[Math.min(i, KILL_THRESHOLDS.length - 1)];
                tiers.add(new KillSkinTier(e.id(), gunId, e.name(), e.rarityId(), req));
                reqKillsBySkinId.put(e.id(), req);
            }

            List<SkinInfo> gunSkins = new ArrayList<>();
            String displayName = null;
            for (SkinDataModels.SkinEntry e : rawSkins) {
                if (e.isVariant()) continue;
                boolean cs2 = isCs2Collection(e);
                String name = (e.name() == null || e.name().isBlank()) ? e.id() : e.name();
                if (displayName == null && name.contains("|")) {
                    displayName = name.substring(0, name.indexOf('|')).trim();
                }
                int req = reqKillsBySkinId.getOrDefault(e.id(), 0);
                String rar = e.rarityId() == null ? "common" : e.rarityId().toLowerCase(Locale.ROOT);
                SkinInfo info = new SkinInfo(
                        e.id(),
                        gunId,
                        name,
                        rar,
                        e.collection() == null ? "" : e.collection(),
                        e.labelColor(),
                        cs2,
                        req
                );
                gunSkins.add(info);
                allWeaponSkins.add(info);
                skinById.put(info.id(), info);
                if (cs2) {
                    allCs2Skins.add(info);
                    if (rar.equals("legendary")) {
                        casePool.add(info);
                    }
                }
            }

            if (gunSkins.isEmpty()) continue;

            if (displayName == null || displayName.isBlank()) {
                String path = gunId.contains(":") ? gunId.substring(gunId.indexOf(':') + 1) : gunId;
                displayName = path.replace('_', ' ').toUpperCase(Locale.ROOT);
            }

            gunSkins.sort(Comparator
                    .comparing((SkinInfo s) -> !s.isCs2())
                    .thenComparingInt(s -> rarityRank(s.rarityId()))
                    .thenComparing(SkinInfo::name, String.CASE_INSENSITIVE_ORDER));

            GunInfo gi = new GunInfo(gunId, displayName, List.copyOf(tiers), List.copyOf(gunSkins));
            guns.add(gi);
            gunById.put(gunId, gi);
            if (!tiers.isEmpty()) {
                killTiersByGun.put(gunId, List.copyOf(tiers));
            }
        }

        guns.sort(Comparator.comparing(GunInfo::displayName, String.CASE_INSENSITIVE_ORDER));
        casePool.sort(Comparator.comparing(SkinInfo::id));
        allCs2Skins.sort(Comparator
                .comparingInt((SkinInfo s) -> rarityRank(s.rarityId()))
                .thenComparing(SkinInfo::name, String.CASE_INSENSITIVE_ORDER));
        allWeaponSkins.sort(Comparator
                .comparing((SkinInfo s) -> !s.isCs2())
                .thenComparingInt(s -> rarityRank(s.rarityId()))
                .thenComparing(SkinInfo::name, String.CASE_INSENSITIVE_ORDER));

        return new Snapshot(guns, gunById, killTiersByGun, casePool, allCs2Skins, allWeaponSkins, skinById);
    }
}
