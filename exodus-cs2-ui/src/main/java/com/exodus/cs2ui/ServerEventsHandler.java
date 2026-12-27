package com.exodus.cs2ui;

import com.mojang.brigadier.CommandDispatcher;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.minechestplate.mcpskins.api.UnlockSource;
import org.minechestplate.mcpskins.skin.SkinAttachment;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ServerEventsHandler {
    private static final Map<String, Integer> BOSS_DROPS = Map.ofEntries(
            Map.entry("minecraft:ender_dragon", 3),
            Map.entry("minecraft:wither", 2),
            Map.entry("minecraft:warden", 2),
            Map.entry("cataclysm:ignis", 2),
            Map.entry("cataclysm:netherite_monstrosity", 2),
            Map.entry("cataclysm:the_harbinger", 2),
            Map.entry("cataclysm:ender_guardian", 2),
            Map.entry("cataclysm:the_leviathan", 2),
            Map.entry("cataclysm:ancient_remnant", 2),
            Map.entry("cataclysm:maledictus", 2),
            Map.entry("cataclysm:scylla", 2),
            Map.entry("mowziesmobs:ferrous_wroughtnaut", 1),
            Map.entry("mowziesmobs:frostmaw", 1),
            Map.entry("mowziesmobs:umvuthi", 1),
            Map.entry("born_in_chaos_v1:lord_pumpkinhead", 1),
            Map.entry("born_in_chaos_v1:lord_pumpkinhead_withouta_horse", 1),
            Map.entry("born_in_chaos_v1:sir_pumpkinhead", 1),
            Map.entry("born_in_chaos_v1:missioner", 1),
            Map.entry("born_in_chaos_v1:nightmare_stalker", 1)
    );

    private static final class PendingBroadcast {
        final UUID playerId;
        final String message;
        int ticksLeft;

        PendingBroadcast(UUID playerId, String message, int ticksLeft) {
            this.playerId = playerId;
            this.message = message;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final List<PendingBroadcast> PENDING_BROADCASTS = new ArrayList<>();

    private ServerEventsHandler() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, ServerEventsHandler::onGunKill);
        bus.addListener(ServerEventsHandler::onLivingDeath);
        bus.addListener(ServerEventsHandler::onPlayerTick);
        bus.addListener(ServerEventsHandler::onPlayerLogin);
        bus.addListener(ServerEventsHandler::onServerTick);
        bus.addListener(ServerEventsHandler::onRegisterCommands);
    }

    public static void scheduleBroadcast(MinecraftServer server, UUID playerId, String message, int delayTicks) {
        synchronized (PENDING_BROADCASTS) {
            PENDING_BROADCASTS.add(new PendingBroadcast(playerId, message, delayTicks));
        }
    }

    private static void onGunKill(EntityKillByGunEvent event) {
        if (!event.getLogicalSide().isServer()) return;
        LivingEntity attacker = event.getAttacker();
        LivingEntity killed = event.getKilledEntity();
        if (!(attacker instanceof ServerPlayer sp) || killed == null || killed instanceof Player) return;

        boolean isHostile = killed instanceof Enemy;
        boolean isSturdy = killed.getMaxHealth() >= 10.0f;
        if (!isHostile && !isSturdy) return;

        String gunId = String.valueOf(event.getGunId());
        int kills = PlayerCS2Data.incrementGunKills(sp, gunId);
        if (event.isHeadShot()) {
            PlayerCS2Data.incrementHeadshots(sp);
        }

        SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
        List<SkinCatalog.KillSkinTier> tiers = catalog.killTiersByGun().get(gunId);
        boolean unlockedAny = false;
        if (tiers != null) {
            for (SkinCatalog.KillSkinTier tier : tiers) {
                if (kills >= tier.requiredKills() && !SkinAttachment.hasSkin(sp, tier.id())) {
                    SkinAttachment.unlockSkin(sp, tier.id(), UnlockSource.API);
                    PlayerCS2Data.recordRecentDrop(sp, tier.id());
                    unlockedAny = true;
                    sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.0f);
                    if (sp.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                                sp.getX(), sp.getY() + 1.0, sp.getZ(), 22, 0.35, 0.5, 0.35, 0.2);
                    }
                    sp.sendSystemMessage(Component.literal(
                            "§6★ [CS2 Скин] §aОткрыт скин §e" + tier.name()
                                    + " §7(за " + kills + " убийств из этого оружия)!"
                    ));
                }
            }

            if (!unlockedAny) {
                SkinCatalog.KillSkinTier next = null;
                for (SkinCatalog.KillSkinTier tier : tiers) {
                    if (!SkinAttachment.hasSkin(sp, tier.id())) {
                        next = tier;
                        break;
                    }
                }
                if (next != null && (kills == 1 || kills % 10 == 0)) {
                    sp.displayClientMessage(Component.literal(
                            "§7[CS2] §f" + kills + "/" + next.requiredKills()
                                    + " §7убийств до скина §b" + next.name()
                    ), true);
                }
            }
        }

        if (isHostile && ThreadLocalRandom.current().nextDouble() < 0.015) {
            PlayerCS2Data.addCases(sp, 1, "casesFromMobs");
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.3f);
            sp.sendSystemMessage(Component.literal(
                    "§6★ [CS2] §a+1 виртуальный кейс CS2 §fза убийство из оружия! §7(открой на [K])"
            ));
            ModNetworking.sendSync(sp, false, "");
        } else if (unlockedAny) {
            ModNetworking.sendSync(sp, false, "");
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) return;
        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        Integer dropCount = BOSS_DROPS.get(entityId);
        if (dropCount == null) return;

        ServerPlayer killer = null;
        if (event.getSource() != null && event.getSource().getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (entity.getKillCredit() instanceof ServerPlayer sp) {
            killer = sp;
        }
        if (killer == null) return;

        PlayerCS2Data.addCases(killer, dropCount, "casesFromBosses");
        killer.level().playSound(null, killer.getX(), killer.getY(), killer.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 1.0f);
        killer.sendSystemMessage(Component.literal(
                "§6★ [CS2] §fЗа победу над боссом начислено: §d+" + dropCount + " "
                        + PlayerCS2Data.pluralCases(dropCount) + " §7(открой на [K])"
        ));
        ModNetworking.sendSync(killer, false, "");
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp.tickCount % 100 != 0) return;
        if (PlayerCS2Data.checkAndGrantMilestones(sp)) {
            ModNetworking.sendSync(sp, false, "");
        }
    }

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PlayerCS2Data.applyOneTimeCs2Reset(sp);
            ModNetworking.sendSync(sp, false, "");
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        List<PendingBroadcast> ready = null;
        synchronized (PENDING_BROADCASTS) {
            Iterator<PendingBroadcast> it = PENDING_BROADCASTS.iterator();
            while (it.hasNext()) {
                PendingBroadcast pb = it.next();
                pb.ticksLeft--;
                if (pb.ticksLeft <= 0) {
                    if (ready == null) ready = new ArrayList<>();
                    ready.add(pb);
                    it.remove();
                }
            }
        }
        if (ready != null) {
            for (PendingBroadcast pb : ready) {
                server.getPlayerList().broadcastSystemMessage(Component.literal(pb.message), false);
                ServerPlayer sp = server.getPlayerList().getPlayer(pb.playerId);
                if (sp != null) {
                    sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.95f, 1.0f);
                    if (sp.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                                sp.getX(), sp.getY() + 1.0, sp.getZ(), 32, 0.4, 0.6, 0.4, 0.25);
                    }
                }
            }
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("cs2")
                .executes(ctx -> openTab(ctx.getSource(), "weapons"))
                .then(Commands.literal("skins").executes(ctx -> openTab(ctx.getSource(), "skins")))
                .then(Commands.literal("cases").executes(ctx -> openTab(ctx.getSource(), "cases")))
                .then(Commands.literal("stats").executes(ctx -> openTab(ctx.getSource(), "stats")))
                .then(Commands.literal("overview").executes(ctx -> openTab(ctx.getSource(), "stats")))
                .then(Commands.literal("reset")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                    int removed = PlayerCS2Data.revokeAllCs2Skins(target);
                                    ModNetworking.sendSync(target, false, "");
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§a[CS2] §fСброшено CS2-скинов у §e" + target.getGameProfile().getName()
                                                    + "§f: §c" + removed
                                    ), true);
                                    return removed;
                                }))));
        d.register(Commands.literal("cs2stats")
                .executes(ctx -> openTab(ctx.getSource(), "stats")));
    }

    private static int openTab(CommandSourceStack source, String tab) {
        ServerPlayer sp = source.getPlayer();
        if (sp == null) return 0;
        ModNetworking.sendSync(sp, true, tab);
        return 1;
    }
}
