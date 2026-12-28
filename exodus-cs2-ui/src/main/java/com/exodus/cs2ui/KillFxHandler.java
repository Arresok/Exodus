package com.exodus.cs2ui;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.minechestplate.mcpskins.skin.SkinDataModels;
import org.minechestplate.mcpskins.skin.SkinManager;
import org.minechestplate.mcpskins.skin.TACZSkinHelper;

import java.util.Locale;

public final class KillFxHandler {
    private static final double LONG_RANGE_SQ = 144.0 * 144.0;

    private record ThemeStyle(
            String labelRu,
            Vector3f color1,
            Vector3f color2,
            ParticleOptions primary,
            ParticleOptions secondary,
            SoundEvent burstSound,
            float burstPitch,
            SoundEvent chimeSound,
            float chimePitch
    ) {}

    private static final ThemeStyle FIRE_CRIMSON = new ThemeStyle(
            "Пламя",
            new Vector3f(1.0f, 0.20f, 0.14f),
            new Vector3f(1.0f, 0.72f, 0.18f),
            ParticleTypes.FLAME,
            ParticleTypes.LAVA,
            SoundEvents.FIRECHARGE_USE, 1.15f,
            SoundEvents.BLAZE_SHOOT, 1.35f
    );

    private static final ThemeStyle EMERALD_JADE = new ThemeStyle(
            "Изумруд",
            new Vector3f(0.14f, 0.96f, 0.44f),
            new Vector3f(0.95f, 0.56f, 0.24f),
            ParticleTypes.TOTEM_OF_UNDYING,
            ParticleTypes.HAPPY_VILLAGER,
            SoundEvents.AMETHYST_BLOCK_CHIME, 1.15f,
            SoundEvents.EXPERIENCE_ORB_PICKUP, 1.35f
    );

    private static final ThemeStyle NEON_SYNTH = new ThemeStyle(
            "Неон",
            new Vector3f(1.0f, 0.18f, 0.68f),
            new Vector3f(0.08f, 0.94f, 0.96f),
            ParticleTypes.DRAGON_BREATH,
            ParticleTypes.FIREWORK,
            SoundEvents.AMETHYST_CLUSTER_BREAK, 1.25f,
            SoundEvents.AMETHYST_BLOCK_CHIME, 1.55f
    );

    private static final ThemeStyle ICE_COBALT = new ThemeStyle(
            "Лёд",
            new Vector3f(0.28f, 0.72f, 1.0f),
            new Vector3f(0.92f, 0.97f, 1.0f),
            ParticleTypes.SNOWFLAKE,
            ParticleTypes.SOUL_FIRE_FLAME,
            SoundEvents.GLASS_BREAK, 1.35f,
            SoundEvents.AMETHYST_BLOCK_CHIME, 1.65f
    );

    private static final ThemeStyle PEARL_GOLD = new ThemeStyle(
            "Жемчуг",
            new Vector3f(0.98f, 0.98f, 1.0f),
            new Vector3f(1.0f, 0.55f, 0.18f),
            ParticleTypes.END_ROD,
            ParticleTypes.FIREWORK,
            SoundEvents.FIREWORK_ROCKET_BLAST, 1.35f,
            SoundEvents.EXPERIENCE_ORB_PICKUP, 1.50f
    );

    private static final ThemeStyle GOLD_CYBER = new ThemeStyle(
            "Индустрия",
            new Vector3f(1.0f, 0.82f, 0.12f),
            new Vector3f(0.92f, 0.94f, 0.98f),
            ParticleTypes.ELECTRIC_SPARK,
            ParticleTypes.FIREWORK,
            SoundEvents.FIREWORK_ROCKET_BLAST, 1.45f,
            SoundEvents.EXPERIENCE_ORB_PICKUP, 1.40f
    );

    private static final ThemeStyle CASE_HARDENED = new ThemeStyle(
            "Закалка",
            new Vector3f(0.22f, 0.60f, 1.0f),
            new Vector3f(0.92f, 0.72f, 0.28f),
            ParticleTypes.ELECTRIC_SPARK,
            ParticleTypes.SOUL_FIRE_FLAME,
            SoundEvents.AMETHYST_BLOCK_CHIME, 1.30f,
            SoundEvents.EXPERIENCE_ORB_PICKUP, 1.45f
    );

    private static final ThemeStyle DEFAULT_WHITE = new ThemeStyle(
            "Искра",
            new Vector3f(0.92f, 0.95f, 1.0f),
            new Vector3f(0.25f, 0.88f, 0.52f),
            ParticleTypes.END_ROD,
            ParticleTypes.ELECTRIC_SPARK,
            SoundEvents.FIREWORK_ROCKET_BLAST, 1.30f,
            SoundEvents.EXPERIENCE_ORB_PICKUP, 1.45f
    );

    private KillFxHandler() {}

    public static String fxLabelFor(SkinCatalog.SkinInfo info) {
        if (info == null) return "";
        return resolveStyle(info.name()).labelRu();
    }

    public static String fxLabelFor(String skinName) {
        return resolveStyle(skinName).labelRu();
    }

    private static ThemeStyle resolveStyle(String fullName) {
        if (fullName == null) return DEFAULT_WHITE;
        int pipe = fullName.indexOf('|');
        String finish = (pipe >= 0 ? fullName.substring(pipe + 1) : fullName).trim().toLowerCase(Locale.ROOT);
        return switch (finish) {
            case "dragon lore", "bloodsport", "kill confirmed", "the empress",
                 "crimson web", "blaze", "redline" -> FIRE_CRIMSON;
            case "gamma emerald", "wild lotus" -> EMERALD_JADE;
            case "neon rider", "hyper beast", "fade", "neo-noir" -> NEON_SYNTH;
            case "gungnir", "doppler sapphire", "vulcan" -> ICE_COBALT;
            case "case hardened" -> CASE_HARDENED;
            case "fuel injector" -> GOLD_CYBER;
            case "printstream", "asiimov", "cyrex" -> PEARL_GOLD;
            default -> DEFAULT_WHITE;
        };
    }

    public static void onGunKill(ServerPlayer sp, LivingEntity killed) {
        if (sp == null || killed == null || !PlayerCS2Data.isKillFxEnabled(sp)) return;
        if (!(killed.level() instanceof ServerLevel sl)) return;

        String skinId = getEquippedSkinId(sp);
        if (skinId == null || skinId.isBlank()) return;

        String skinName = null;
        String rarity = "rare";
        SkinCatalog.SkinInfo info = SkinCatalog.snapshot().skinById().get(skinId);
        if (info != null) {
            skinName = info.name();
            rarity = info.rarityId() == null ? "rare" : info.rarityId().toLowerCase(Locale.ROOT);
        } else {
            SkinDataModels.SkinLookupResult raw = SkinManager.INSTANCE.findSkinRaw(skinId);
            if (raw != null && raw.skin() != null) {
                skinName = raw.skin().name();
                rarity = raw.skin().rarityId() == null ? "rare" : raw.skin().rarityId().toLowerCase(Locale.ROOT);
            } else {
                return;
            }
        }

        ThemeStyle st = resolveStyle(skinName);
        double x = killed.getX();
        double y = killed.getY();
        double midY = y + Math.max(0.8, killed.getBbHeight() * 0.55);
        double z = killed.getZ();

        boolean isCovert = "legendary".equals(rarity);
        boolean isEpic = "epic".equals(rarity);

        if (isCovert) {
            // Full Covert Finisher: Flash + double-color ring + vertical pillar + rich themed burst
            sendLongRange(sl, ParticleTypes.FLASH, x, midY, z, 1, 0.0, 0.0, 0.0, 0.0);
            spawnRing(sl, new DustParticleOptions(st.color1(), 2.1f), x, midY, z, 28, 1.35);
            spawnRing(sl, new DustParticleOptions(st.color2(), 1.9f), x, midY + 0.35, z, 20, 0.85);
            spawnPillar(sl, st.color1(), st.color2(), x, y + 0.2, z, 2.8, 20, 1.8f);
            sendLongRange(sl, st.primary(), x, midY, z, 34, 0.55, 0.65, 0.55, 0.14);
            sendLongRange(sl, st.secondary(), x, midY, z, 24, 0.45, 0.55, 0.45, 0.16);
            sl.playSound(null, x, midY, z, st.burstSound(), SoundSource.PLAYERS, 1.15f, st.burstPitch());
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), st.chimeSound(), SoundSource.PLAYERS, 0.60f, st.chimePitch());
        } else if (isEpic) {
            // Epic: Colored ring + themed burst + dual sound
            spawnRing(sl, new DustParticleOptions(st.color1(), 1.85f), x, midY, z, 20, 1.05);
            sendLongRange(sl, st.primary(), x, midY, z, 22, 0.45, 0.55, 0.45, 0.12);
            sendLongRange(sl, new DustParticleOptions(st.color2(), 1.6f), x, midY + 0.2, z, 14, 0.4, 0.55, 0.4, 0.05);
            sl.playSound(null, x, midY, z, st.burstSound(), SoundSource.PLAYERS, 0.95f, st.burstPitch());
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), st.chimeSound(), SoundSource.PLAYERS, 0.45f, st.chimePitch());
        } else {
            // Rare / other equipped skin: crisp accent burst + subtle chime
            spawnRing(sl, new DustParticleOptions(st.color1(), 1.65f), x, midY, z, 14, 0.80);
            sendLongRange(sl, st.primary(), x, midY, z, 14, 0.35, 0.45, 0.35, 0.09);
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), st.chimeSound(), SoundSource.PLAYERS, 0.38f, st.chimePitch());
        }
    }

    private static void spawnRing(ServerLevel sl, ParticleOptions particle, double cx, double cy, double cz, int points, double radius) {
        for (int i = 0; i < points; i++) {
            double ang = (Math.PI * 2.0 * i) / points;
            double px = cx + Math.cos(ang) * radius;
            double pz = cz + Math.sin(ang) * radius;
            sendLongRange(sl, particle, px, cy, pz, 1, 0.03, 0.05, 0.03, 0.02);
        }
    }

    private static void spawnPillar(ServerLevel sl, Vector3f c1, Vector3f c2, double cx, double baseY, double cz,
                                    double height, int steps, float scale) {
        DustParticleOptions p1 = new DustParticleOptions(c1, scale);
        DustParticleOptions p2 = new DustParticleOptions(c2, scale * 0.9f);
        for (int i = 0; i < steps; i++) {
            double t = i / (double) Math.max(1, steps - 1);
            double ang = t * Math.PI * 4.0;
            double r = 0.25 + (1.0 - t) * 0.25;
            double py = baseY + t * height;
            sendLongRange(sl, (i % 2 == 0) ? p1 : p2,
                    cx + Math.cos(ang) * r, py, cz + Math.sin(ang) * r,
                    1, 0.04, 0.04, 0.04, 0.01);
        }
    }

    private static void sendLongRange(ServerLevel sl, ParticleOptions particle, double x, double y, double z,
                                      int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayer viewer : sl.players()) {
            if (viewer.distanceToSqr(x, y, z) <= LONG_RANGE_SQ) {
                sl.sendParticles(viewer, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    private static String getEquippedSkinId(ServerPlayer sp) {
        ItemStack main = sp.getMainHandItem();
        if (!main.isEmpty()) {
            String sid = TACZSkinHelper.getSkinId(main);
            if (sid != null && !sid.isBlank()) return sid;
        }
        ItemStack off = sp.getOffhandItem();
        if (!off.isEmpty()) {
            String sid = TACZSkinHelper.getSkinId(off);
            if (sid != null && !sid.isBlank()) return sid;
        }
        return null;
    }
}
