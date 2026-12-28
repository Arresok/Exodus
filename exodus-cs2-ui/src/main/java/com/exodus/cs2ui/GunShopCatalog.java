package com.exodus.cs2ui;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class GunShopCatalog {
    public record GunOffer(
            String gunId,
            WeaponClasses.WeaponClass weaponClass,
            String coinKey,
            int cost
    ) {
        public int classFilterIndex() {
            return switch (weaponClass) {
                case AR -> 1;
                case SR -> 2;
                case SMG -> 3;
                case PISTOL -> 4;
                case SHOTGUN -> 5;
                case LMG -> 6;
            };
        }
    }

    private GunShopCatalog() {}

    public static List<GunOffer> all() {
        return all(ExodusBalanceConfig.current());
    }

    public static List<GunOffer> all(ExodusBalanceConfig.BalanceData cfg) {
        List<GunOffer> list = new ArrayList<>();
        try {
            for (Map.Entry<ResourceLocation, CommonGunIndex> e : TimelessAPI.getAllCommonGunIndex()) {
                ResourceLocation id = e.getKey();
                if (id == null) continue;
                String gid = id.toString();
                WeaponClasses.WeaponClass wc = WeaponClasses.classify(gid);
                ExodusBalanceConfig.CoinCost p = ExodusBalanceConfig.priceForGun(cfg, id, wc);
                list.add(new GunOffer(gid, wc, p.coinKey(), p.amount()));
            }
        } catch (Throwable ignored) {
        }
        list.sort(Comparator
                .comparingInt(GunOffer::classFilterIndex)
                .thenComparingInt(o -> CoinShopCatalog.tierIndexFromKey(o.coinKey()))
                .thenComparingInt(GunOffer::cost)
                .thenComparing(GunOffer::gunId));
        return list;
    }

    public static GunOffer byId(String gunId) {
        if (gunId == null || gunId.isBlank()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(gunId);
        if (rl == null) return null;
        Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(rl);
        if (opt.isEmpty()) return null;
        WeaponClasses.WeaponClass wc = WeaponClasses.classify(rl.toString());
        ExodusBalanceConfig.CoinCost p = ExodusBalanceConfig.priceForGun(ExodusBalanceConfig.current(), rl, wc);
        return new GunOffer(rl.toString(), wc, p.coinKey(), p.amount());
    }

    public static ItemStack buildStack(String gunId) {
        ResourceLocation rl = ResourceLocation.tryParse(gunId);
        if (rl == null) return ItemStack.EMPTY;
        try {
            Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(rl);
            GunItemBuilder b = GunItemBuilder.create().setId(rl).setCount(1);
            if (opt.isPresent() && opt.get().getGunData() != null) {
                var gd = opt.get().getGunData();
                if (gd.getFireModeSet() != null && !gd.getFireModeSet().isEmpty()) {
                    FireMode first = gd.getFireModeSet().get(0);
                    if (first != null) b.setFireMode(first);
                }
                int mag = Math.max(0, gd.getAmmoAmount());
                b.setAmmoCount(mag);
                b.setAmmoInBarrel(mag > 0);
            }
            return b.build();
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }
}
