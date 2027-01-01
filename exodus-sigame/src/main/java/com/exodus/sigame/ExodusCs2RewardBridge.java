package com.exodus.sigame;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class ExodusCs2RewardBridge {
    public record RewardResult(boolean distributed, String message) {}

    private ExodusCs2RewardBridge() {}

    public static RewardResult distributeRewardsAndFireworks(
            MinecraftServer server, SiGameArenaData arena, SiGameSession session,
            SiGameRewardConfig cfg, boolean force
    ) {
        if (cfg == null) cfg = SiGameRewardConfig.defaults();
        List<SiGameSession.SlotState> ranked = session.getRankedOccupiedSlots();
        spawnStudioFireworks(server, arena);

        if (ranked.isEmpty()) {
            return new RewardResult(false, "Салют запущен (участников нет).");
        }
        if (!cfg.enabled && !force) {
            return new RewardResult(false, "Выдача призов отключена в rewards.json (запущен салют).");
        }
        int played = session.getQuestionsPlayedCount();
        if (!force && played < cfg.minQuestionsPlayed) {
            return new RewardResult(false,
                    "Слишком короткая партия (" + played + "/" + cfg.minQuestionsPlayed
                            + " вопросов). Для принудительной выдачи: /sigame rewards force");
        }

        boolean cs2Loaded = ModList.get().isLoaded("exodus_cs2_ui");
        Method addCases = null;
        Method addCoin = null;
        Method sendSync = null;
        if (cs2Loaded) {
            try {
                Class<?> dataCls = Class.forName("com.exodus.cs2ui.PlayerCS2Data");
                Class<?> netCls = Class.forName("com.exodus.cs2ui.ModNetworking");
                addCases = dataCls.getMethod("addCases", ServerPlayer.class, int.class, String.class);
                addCoin = dataCls.getMethod("addVirtualCoin", ServerPlayer.class, String.class, int.class);
                sendSync = netCls.getMethod("sendSync", ServerPlayer.class, boolean.class, String.class);
            } catch (Throwable ignored) {
                cs2Loaded = false;
            }
        }

        long nowMs = System.currentTimeMillis();
        long cdMs = cfg.playerCooldownMinutes * 60_000L;
        int rewardedPlayers = 0;
        int skippedCooldown = 0;
        int skippedScore = 0;

        for (int i = 0; i < ranked.size(); i++) {
            SiGameSession.SlotState s = ranked.get(i);
            if (s.isBot || s.playerUuid == null) continue;
            ServerPlayer sp = server.getPlayerList().getPlayer(s.playerUuid);
            if (sp == null) continue;

            if (!force && cfg.requireNonNegativeScore && s.score < 0) {
                skippedScore++;
                sp.sendSystemMessage(Component.literal(
                        "§e❄ [SIGame] §fДля награды нужен неотрицательный счёт (у тебя: §c" + s.score + "§f)."
                ));
                continue;
            }

            if (!force && cdMs > 0L) {
                long last = arena.getLastRewardMs(s.playerUuid);
                long elapsed = nowMs - last;
                if (last > 0L && elapsed < cdMs) {
                    long remMin = Math.max(1L, (cdMs - elapsed + 59_999L) / 60_000L);
                    skippedCooldown++;
                    sp.sendSystemMessage(Component.literal(
                            "§e❄ [SIGame] §fКулдаун на призы: осталось §6" + remMin + " мин."
                    ));
                    continue;
                }
            }

            SiGameRewardConfig.Tier tier = cfg.tierForPlace(i);
            int cases = tier.cases();
            String coinKey = tier.coinKey();
            int coins = tier.coins();
            String coinLabel = tier.coinLabel();

            if (cs2Loaded && addCases != null && addCoin != null && sendSync != null) {
                try {
                    if (cases > 0) addCases.invoke(null, sp, cases, "");
                    if (coins > 0 && coinKey != null && !coinKey.isBlank()) {
                        addCoin.invoke(null, sp, coinKey, coins);
                    }
                    sendSync.invoke(null, sp, false, "");
                    arena.recordRewardNow(s.playerUuid, nowMs);
                    sp.sendSystemMessage(Component.literal(
                            "§b❄ [SIGame] §fПоздравляем с §e" + (i + 1) + " местом§f! Награда: §a+"
                                    + cases + " кейс(а) CS2 §fи §6+" + coins + " " + coinLabel + "§f!"
                    ));
                    rewardedPlayers++;
                } catch (Throwable ignored) {
                }
            } else {
                int xp = Math.max(100, cases * 150 + coins * 25);
                sp.giveExperiencePoints(xp);
                arena.recordRewardNow(s.playerUuid, nowMs);
                sp.sendSystemMessage(Component.literal(
                        "§b❄ [SIGame] §fПоздравляем с §e" + (i + 1) + " местом§f! Награда: §a+" + xp + " XP§f!"
                ));
                rewardedPlayers++;
            }
        }

        StringBuilder msg = new StringBuilder();
        if (cs2Loaded) {
            msg.append("Призы CS2 выданы (").append(rewardedPlayers).append(" игр.) + салют на студии!");
        } else {
            msg.append("Запущен салют и выдан XP (").append(rewardedPlayers).append(" игр.; exodus_cs2_ui не найден).");
        }
        if (skippedCooldown > 0) msg.append(" На кулдауне: ").append(skippedCooldown).append('.');
        if (skippedScore > 0) msg.append(" Счёт <0: ").append(skippedScore).append('.');
        return new RewardResult(rewardedPlayers > 0, msg.toString());
    }

    public static void spawnStudioFireworks(MinecraftServer server, SiGameArenaData arena) {
        if (arena == null || !arena.isScreenConfigured()) return;
        ServerLevel level = server.getLevel(arena.getDimension());
        if (level == null) return;

        BlockPos center = arena.getHostPos() != null ? arena.getHostPos() : arena.getScreenCenter();
        if (!level.isLoaded(center)) return;

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int[] palette = {0x38BDF8, 0xFBBF24, 0x4ADE80, 0xF472B6, 0xFFFFFF};
        for (int i = 0; i < 4; i++) {
            double x = center.getX() + 0.5 + rng.nextDouble(-4.0, 4.0);
            double y = center.getY() + 2.5 + rng.nextDouble(0.0, 2.0);
            double z = center.getZ() + 0.5 + rng.nextDouble(-4.0, 4.0);

            int c1 = palette[rng.nextInt(palette.length)];
            int c2 = palette[rng.nextInt(palette.length)];
            FireworkExplosion exp = new FireworkExplosion(
                    i % 2 == 0 ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
                    IntList.of(c1, c2),
                    IntList.of(0xFFFFFF),
                    true,
                    true
            );
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + rng.nextInt(2), List.of(exp)));
            FireworkRocketEntity entity = new FireworkRocketEntity(level, x, y, z, rocket);
            level.addFreshEntity(entity);
        }
    }
}
