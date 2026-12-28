package com.exodus.cs2ui;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class KillstreakManager {
    private static final long WINDOW_MS = 15_000L;

    private static final class StreakState {
        int count;
        long lastKillMs;
    }

    private static final Map<UUID, StreakState> STATES = new ConcurrentHashMap<>();

    private KillstreakManager() {}

    private static long windowMs() {
        return Math.max(3, ExodusBalanceConfig.current().killstreak().windowSec()) * 1000L;
    }

    public static int getActiveStreak(ServerPlayer player) {
        if (player == null) return 0;
        StreakState st = STATES.get(player.getUUID());
        if (st == null) return 0;
        if (System.currentTimeMillis() - st.lastKillMs > windowMs()) {
            return 0;
        }
        return st.count;
    }

    public static float getDamageMultiplier(ServerPlayer player) {
        ExodusBalanceConfig.KillstreakConfig kc = ExodusBalanceConfig.current().killstreak();
        int s = getActiveStreak(player);
        if (s >= 20) return kc.dmgMult20();
        if (s >= 10) return kc.dmgMult10();
        if (s >= 5) return kc.dmgMult5();
        return 1.0f;
    }

    public static double getCaseDropMultiplier(ServerPlayer player) {
        return getActiveStreak(player) >= 20 ? ExodusBalanceConfig.current().killstreak().caseDropMult20() : 1.0;
    }

    public static boolean onGunKill(ServerPlayer player) {
        if (player == null) return false;
        ExodusBalanceConfig.KillstreakConfig kc = ExodusBalanceConfig.current().killstreak();
        long now = System.currentTimeMillis();
        StreakState st = STATES.computeIfAbsent(player.getUUID(), k -> new StreakState());
        if (now - st.lastKillMs <= windowMs()) {
            st.count++;
        } else {
            st.count = 1;
        }
        st.lastKillMs = now;

        int c = st.count;
        if (c >= 20) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400, 1, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 400, 1, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 400, 0, true, false));
        } else if (c >= 10) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 360, 1, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 360, 0, true, false));
        } else if (c >= 5) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 320, 0, true, false));
        }

        boolean syncNeeded = false;
        if (c == 5) {
            int dmgPct = (int) Math.round((kc.dmgMult5() - 1.0f) * 100.0f);
            player.displayClientMessage(Component.literal("§a⚡ СЕРИЯ ×5! §fСкорость I • +" + dmgPct + "% урон пулями"), true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.2f);
        } else if (c == 10) {
            int dmgPct = (int) Math.round((kc.dmgMult10() - 1.0f) * 100.0f);
            int chPct = (int) Math.round(kc.coinChance10() * 100.0);
            PlayerCS2Data.addVirtualCoin(player, PlayerCS2Data.VCOIN_COMMON, 1);
            syncNeeded = true;
            player.displayClientMessage(Component.literal("§6⚡⚡ СЕРИЯ ×10! §f+" + dmgPct + "% урон • " + chPct + "% шанс монеты (+1 Обычная)"), true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75f, 1.3f);
        } else if (c >= 20 && c % 20 == 0) {
            int dmgPct = (int) Math.round((kc.dmgMult20() - 1.0f) * 100.0f);
            PlayerCS2Data.addVirtualCoin(player, PlayerCS2Data.VCOIN_RARE, 1);
            syncNeeded = true;
            player.displayClientMessage(Component.literal("§c★ СЕРИЯ ×" + c + "! §f+" + dmgPct + "% урон • ×" + kc.caseDropMult20() + " кейсы (+1 Редкая)"), true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.85f, 1.15f);
        }

        double coinChance = c >= 20 ? kc.coinChance20() : (c >= 10 ? kc.coinChance10() : (c >= 5 ? kc.coinChance5() : 0.0));
        if (coinChance > 0.0 && ThreadLocalRandom.current().nextDouble() < coinChance) {
            PlayerCS2Data.addVirtualCoin(player, PlayerCS2Data.VCOIN_COMMON, 1);
            syncNeeded = true;
            if (c != 5 && c != 10 && (c < 20 || c % 20 != 0)) {
                player.displayClientMessage(Component.literal("§a+1 Обычная монета §7(серия ×" + c + ")"), true);
            }
        }
        return syncNeeded;
    }

    public static void reset(UUID playerId) {
        if (playerId != null) {
            STATES.remove(playerId);
        }
    }
}
