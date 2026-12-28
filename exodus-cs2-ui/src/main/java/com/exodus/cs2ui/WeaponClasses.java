package com.exodus.cs2ui;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class WeaponClasses {
    public enum WeaponClass {
        AR("AR", "Штурмовые", "ШВ", 0xFF4ADE80),
        SR("SR", "Снайперские", "СВ", 0xFF60A5FA),
        SMG("SMG", "Пистолеты-пулемёты", "ПП", 0xFFFBBF24),
        PISTOL("PISTOL", "Пистолеты", "Пист.", 0xFFC084FC),
        SHOTGUN("SHOTGUN", "Дробовики", "Дроб.", 0xFFFB923C),
        LMG("LMG", "Пулемёты", "Пул.", 0xFFF87171);

        private final String id;
        private final String nameRu;
        private final String shortRu;
        private final int color;

        WeaponClass(String id, String nameRu, String shortRu, int color) {
            this.id = id;
            this.nameRu = nameRu;
            this.shortRu = shortRu;
            this.color = color;
        }

        public String id() { return id; }
        public String nameRu() { return nameRu; }
        public String shortRu() { return shortRu; }
        public int color() { return color; }

        public static WeaponClass byId(String id) {
            if (id == null) return AR;
            String up = id.trim().toUpperCase(Locale.ROOT);
            for (WeaponClass wc : values()) {
                if (wc.id.equals(up)) return wc;
            }
            return AR;
        }
    }

    private static final Map<String, WeaponClass> EXPLICIT = Map.ofEntries(
            // AR (26)
            Map.entry("suffuse:aks74u", WeaponClass.AR),
            Map.entry("suffuse:an94", WeaponClass.AR),
            Map.entry("suffuse:ash12", WeaponClass.AR),
            Map.entry("suffuse:famas", WeaponClass.AR),
            Map.entry("suffuse:l119a2", WeaponClass.AR),
            Map.entry("suffuse:mk47", WeaponClass.AR),
            Map.entry("suffuse:n4", WeaponClass.AR),
            Map.entry("suffuse:qbz191", WeaponClass.AR),
            Map.entry("suffuse:qbz192", WeaponClass.AR),
            Map.entry("suffuse:qbz951", WeaponClass.AR),
            Map.entry("suffuse:rm277", WeaponClass.AR),
            Map.entry("suffuse:xm7", WeaponClass.AR),
            Map.entry("tacz:ak47", WeaponClass.AR),
            Map.entry("tacz:aug", WeaponClass.AR),
            Map.entry("tacz:fn_fal", WeaponClass.AR),
            Map.entry("tacz:g36k", WeaponClass.AR),
            Map.entry("tacz:hk416d", WeaponClass.AR),
            Map.entry("tacz:hk_g3", WeaponClass.AR),
            Map.entry("tacz:m16a1", WeaponClass.AR),
            Map.entry("tacz:m16a4", WeaponClass.AR),
            Map.entry("tacz:m4a1", WeaponClass.AR),
            Map.entry("tacz:qbz_191", WeaponClass.AR),
            Map.entry("tacz:qbz_95", WeaponClass.AR),
            Map.entry("tacz:scar_h", WeaponClass.AR),
            Map.entry("tacz:scar_l", WeaponClass.AR),
            Map.entry("tacz:type_81", WeaponClass.AR),

            // SR (16)
            Map.entry("suffuse:aw50", WeaponClass.SR),
            Map.entry("suffuse:axmc", WeaponClass.SR),
            Map.entry("suffuse:axsr", WeaponClass.SR),
            Map.entry("suffuse:dvl10", WeaponClass.SR),
            Map.entry("suffuse:gm6", WeaponClass.SR),
            Map.entry("suffuse:l115a3", WeaponClass.SR),
            Map.entry("suffuse:m200", WeaponClass.SR),
            Map.entry("suffuse:svd", WeaponClass.SR),
            Map.entry("tacz:ai_awp", WeaponClass.SR),
            Map.entry("tacz:kar98", WeaponClass.SR),
            Map.entry("tacz:m107", WeaponClass.SR),
            Map.entry("tacz:m700", WeaponClass.SR),
            Map.entry("tacz:m95", WeaponClass.SR),
            Map.entry("tacz:mk14", WeaponClass.SR),
            Map.entry("tacz:sks_tactical", WeaponClass.SR),
            Map.entry("tacz:spr15hb", WeaponClass.SR),

            // SMG (11)
            Map.entry("suffuse:ar57", WeaponClass.SMG),
            Map.entry("suffuse:gepardpdw", WeaponClass.SMG),
            Map.entry("suffuse:kacpdw", WeaponClass.SMG),
            Map.entry("suffuse:mpdr", WeaponClass.SMG),
            Map.entry("suffuse:pp19", WeaponClass.SMG),
            Map.entry("suffuse:ump45", WeaponClass.SMG),
            Map.entry("tacz:hk_mp5a5", WeaponClass.SMG),
            Map.entry("tacz:p90", WeaponClass.SMG),
            Map.entry("tacz:ump45", WeaponClass.SMG),
            Map.entry("tacz:uzi", WeaponClass.SMG),
            Map.entry("tacz:vector45", WeaponClass.SMG),

            // PISTOL (18)
            Map.entry("suffuse:python", WeaponClass.PISTOL),
            Map.entry("suffuse:qsz92g", WeaponClass.PISTOL),
            Map.entry("suffuse:sw_686", WeaponClass.PISTOL),
            Map.entry("suffuse:tec9", WeaponClass.PISTOL),
            Map.entry("suffuse:tt33", WeaponClass.PISTOL),
            Map.entry("suffuse:tti2011", WeaponClass.PISTOL),
            Map.entry("suffuse:usp45", WeaponClass.PISTOL),
            Map.entry("suffuse:viper2011", WeaponClass.PISTOL),
            Map.entry("tacz:b93r", WeaponClass.PISTOL),
            Map.entry("tacz:cz75", WeaponClass.PISTOL),
            Map.entry("tacz:deagle", WeaponClass.PISTOL),
            Map.entry("tacz:glock_17", WeaponClass.PISTOL),
            Map.entry("tacz:hk_mk23", WeaponClass.PISTOL),
            Map.entry("tacz:m1911", WeaponClass.PISTOL),
            Map.entry("tacz:m9a4", WeaponClass.PISTOL),
            Map.entry("tacz:p320", WeaponClass.PISTOL),
            Map.entry("tacz:rhino357", WeaponClass.PISTOL),
            Map.entry("tacz:taurus500", WeaponClass.PISTOL),

            // SHOTGUN (7)
            Map.entry("suffuse:gen12", WeaponClass.SHOTGUN),
            Map.entry("suffuse:ks23m", WeaponClass.SHOTGUN),
            Map.entry("suffuse:spas12", WeaponClass.SHOTGUN),
            Map.entry("tacz:aa12", WeaponClass.SHOTGUN),
            Map.entry("tacz:m1014", WeaponClass.SHOTGUN),
            Map.entry("tacz:m870", WeaponClass.SHOTGUN),
            Map.entry("tacz:spas_12", WeaponClass.SHOTGUN),

            // LMG (5)
            Map.entry("suffuse:mg338", WeaponClass.LMG),
            Map.entry("suffuse:pkp", WeaponClass.LMG),
            Map.entry("tacz:fn_evolys", WeaponClass.LMG),
            Map.entry("tacz:m249", WeaponClass.LMG),
            Map.entry("tacz:rpk", WeaponClass.LMG)
    );

    private WeaponClasses() {}

    public static Map<String, WeaponClass> explicitMap() {
        return EXPLICIT;
    }

    public static WeaponClass classify(String gunId) {
        if (gunId == null || gunId.isBlank()) return WeaponClass.AR;
        String key = gunId.trim().toLowerCase(Locale.ROOT);
        WeaponClass found = EXPLICIT.get(key);
        if (found != null) return found;

        try {
            ResourceLocation rl = ResourceLocation.tryParse(key);
            if (rl != null) {
                Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(rl);
                if (opt.isPresent()) {
                    String type = opt.get().getType();
                    if (type != null) {
                        return switch (type.toLowerCase(Locale.ROOT)) {
                            case "sniper" -> WeaponClass.SR;
                            case "smg" -> WeaponClass.SMG;
                            case "pistol" -> WeaponClass.PISTOL;
                            case "shotgun" -> WeaponClass.SHOTGUN;
                            case "mg" -> WeaponClass.LMG;
                            default -> WeaponClass.AR;
                        };
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return WeaponClass.AR;
    }
}
