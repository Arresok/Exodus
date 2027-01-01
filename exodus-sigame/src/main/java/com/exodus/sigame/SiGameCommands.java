package com.exodus.sigame;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class SiGameCommands {
    private SiGameCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sigame")
                .executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    SiGameManager.claimHostAndOpen(sp);
                    return 1;
                })
                .then(Commands.literal("host")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SiGameManager.claimHostAndOpen(sp);
                            return 1;
                        })
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    SiGameManager.assignHost(target);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§b[SIGame] §fВедущий назначен: §a" + target.getGameProfile().getName()), false);
                                    return 1;
                                })))
                .then(Commands.literal("unhost")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            if (!SiGameManager.isAuthorizedHost(sp)) {
                                sp.sendSystemMessage(Component.literal("§c[SIGame] Нет прав ведущего."));
                                return 0;
                            }
                            SiGameManager.clearHost(sp.server);
                            ctx.getSource().sendSuccess(() -> Component.literal("§b[SIGame] §fРоль ведущего освобождена."), false);
                            return 1;
                        }))
                .then(Commands.literal("score")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("value", IntegerArgumentType.integer(-1000000, 1000000)).executes(ctx -> {
                                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                            int val = IntegerArgumentType.getInteger(ctx, "value");
                                            SiGameManager.session().setScore(slot, val);
                                            SiGameManager.broadcastAll(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§b[SIGame] §fСчёт слота #" + (slot + 1) + " = §e" + val), false);
                                            return 1;
                                        })))
                                .then(Commands.literal("add")
                                        .then(Commands.argument("delta", IntegerArgumentType.integer(-1000000, 1000000)).executes(ctx -> {
                                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                            int d = IntegerArgumentType.getInteger(ctx, "delta");
                                            SiGameManager.session().adjustScore(slot, d);
                                            SiGameManager.broadcastAll(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§b[SIGame] §fСчёт слота #" + (slot + 1) + " изменён на §e" + (d >= 0 ? "+" : "") + d), false);
                                            return 1;
                                        })))))
                .then(Commands.literal("quickstudio")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SiGameManager.buildQuickStudio(sp);
                            return 1;
                        }))
                .then(Commands.literal("reload")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            SiGameManager.reloadPacks(ctx.getSource().getServer());
                            int n = SiGameManager.loader().getPacks().size();
                            ctx.getSource().sendSuccess(() -> Component.literal("§b[SIGame] §fПаки и rewards.json перезагружены: §a" + n), false);
                            return n;
                        }))
                .then(Commands.literal("rewards")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SiGameManager.triggerRewards(sp, false);
                            return 1;
                        })
                        .then(Commands.literal("force").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SiGameManager.triggerRewards(sp, true);
                            return 1;
                        })))
                .then(Commands.literal("reset")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            SiGameManager.session().resetToIdle();
                            SiGameManager.broadcastAll(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal("§b[SIGame] §fСессия сброшена в ожидание."), false);
                            return 1;
                        }))
                .then(Commands.literal("screen")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("pos1").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            BlockPos p = SiGameManager.raycastOrFeet(sp);
                            SiGameArenaData.get(sp.server).setScreenPos1(sp.serverLevel().dimension(), p);
                            SiGameManager.broadcastAll(sp.server);
                            sp.sendSystemMessage(Component.literal("§b[SIGame] §fЭкран Pos1 = §a" + p.toShortString()));
                            return 1;
                        }))
                        .then(Commands.literal("pos2").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            BlockPos p = SiGameManager.raycastOrFeet(sp);
                            SiGameArenaData arena = SiGameArenaData.get(sp.server);
                            arena.setScreenPos2(sp.serverLevel().dimension(), p);
                            arena.setScreenFacing(sp.getDirection().getOpposite());
                            SiGameManager.broadcastAll(sp.server);
                            sp.sendSystemMessage(Component.literal("§b[SIGame] §fЭкран Pos2 = §a" + p.toShortString()
                                    + " §7(facing: " + arena.getScreenFacing().getName() + ")"));
                            return 1;
                        }))
                        .then(Commands.literal("facing")
                                .then(Commands.argument("dir", StringArgumentType.word()).executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    String dirStr = StringArgumentType.getString(ctx, "dir");
                                    Direction d = Direction.byName(dirStr);
                                    if (d == null || !d.getAxis().isHorizontal()) {
                                        sp.sendSystemMessage(Component.literal("§c[SIGame] Укажи north / south / east / west"));
                                        return 0;
                                    }
                                    SiGameArenaData.get(sp.server).setScreenFacing(d);
                                    SiGameManager.broadcastAll(sp.server);
                                    sp.sendSystemMessage(Component.literal("§b[SIGame] §fСторона экрана = §a" + d.getName()));
                                    return 1;
                                })))
                        .then(Commands.literal("set")
                                .then(Commands.argument("p1", BlockPosArgument.blockPos())
                                        .then(Commands.argument("p2", BlockPosArgument.blockPos())
                                                .then(Commands.argument("facing", StringArgumentType.word()).executes(ctx -> {
                                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                                    BlockPos p1 = BlockPosArgument.getBlockPos(ctx, "p1");
                                                    BlockPos p2 = BlockPosArgument.getBlockPos(ctx, "p2");
                                                    Direction d = Direction.byName(StringArgumentType.getString(ctx, "facing"));
                                                    if (d == null || !d.getAxis().isHorizontal()) d = sp.getDirection().getOpposite();
                                                    SiGameArenaData.get(sp.server).setScreen(sp.serverLevel().dimension(), p1, p2, d);
                                                    SiGameManager.broadcastAll(sp.server);
                                                    sp.sendSystemMessage(Component.literal("§b[SIGame] §fЭкран привязан!"));
                                                    return 1;
                                                }))))))
                .then(Commands.literal("bindbutton")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS)).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                            BlockPos p = SiGameManager.raycastOrFeet(sp);
                            SiGameArenaData.get(sp.server).setButtonPos(slot, p);
                            SiGameManager.broadcastAll(sp.server);
                            sp.sendSystemMessage(Component.literal("§b[SIGame] §fКнопка слота §e" + (slot + 1) + " §f= §a" + p.toShortString()));
                            return 1;
                        })))
                .then(Commands.literal("bindlamp")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS)).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                            BlockPos p = SiGameManager.raycastOrFeet(sp);
                            SiGameArenaData.get(sp.server).setLampPos(slot, p);
                            SiGameManager.broadcastAll(sp.server);
                            sp.sendSystemMessage(Component.literal("§b[SIGame] §fЛампа слота §e" + (slot + 1) + " §f= §a" + p.toShortString()));
                            return 1;
                        })))
                .then(Commands.literal("bindseat")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS)).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                            BlockPos p = SiGameManager.raycastOrFeet(sp);
                            SiGameArenaData.get(sp.server).setSeatPos(slot, p);
                            SiGameManager.broadcastAll(sp.server);
                            sp.sendSystemMessage(Component.literal("§b[SIGame] §fСтул слота §e" + (slot + 1) + " §f= §a" + p.toShortString()));
                            return 1;
                        })))
                .then(Commands.literal("assign")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS))
                                .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                                    int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    SiGameManager.session().assignPlayer(slot, target.getUUID(), target.getGameProfile().getName(), false);
                                    SiGameManager.broadcastAll(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("§b[SIGame] §fСлот " + (slot + 1) + " → §e" + target.getGameProfile().getName()), false);
                                    return 1;
                                }))))
                .then(Commands.literal("addbot")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS))
                                .executes(ctx -> {
                                    int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                    SiGameManager.session().addBot(slot, "");
                                    SiGameManager.broadcastAll(ctx.getSource().getServer());
                                    return 1;
                                })
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                                    int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                    String name = StringArgumentType.getString(ctx, "name");
                                    SiGameManager.session().addBot(slot, name);
                                    SiGameManager.broadcastAll(ctx.getSource().getServer());
                                    return 1;
                                }))))
                .then(Commands.literal("clear")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS)).executes(ctx -> {
                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                            SiGameManager.session().clearSlot(slot);
                            SiGameManager.broadcastAll(ctx.getSource().getServer());
                            return 1;
                        })))
                .then(Commands.literal("join")
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, SiGameSession.MAX_SLOTS)).executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            int slot = IntegerArgumentType.getInteger(ctx, "slot") - 1;
                            SiGameSession.SlotState cur = SiGameManager.session().getSlot(slot);
                            if (cur != null && cur.isOccupied() && !sp.getUUID().equals(cur.playerUuid)) {
                                sp.sendSystemMessage(Component.literal("§c[SIGame] Слот " + (slot + 1) + " уже занят: " + cur.displayName));
                                return 0;
                            }
                            SiGameManager.session().assignPlayer(slot, sp.getUUID(), sp.getGameProfile().getName(), false);
                            SiGameManager.broadcastAll(sp.server);
                            sp.sendSystemMessage(Component.literal("§b[SIGame] §fВы заняли трибуну §e#" + (slot + 1) + "§f!"));
                            return 1;
                        })))
                .then(Commands.literal("info")
                        .executes(ctx -> {
                            var s = SiGameManager.session();
                            int packs = SiGameManager.loader().getPacks().size();
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "§b[SIGame] §fФаза: §e" + s.getPhase().name()
                                            + " §7| Ведущий: §f" + (s.getHostName().isBlank() ? "—" : s.getHostName())
                                            + " §7| Паков: §a" + packs
                                            + " §7| Войс-группа: " + (s.isVoiceGroupEnabled() ? "§aВКЛ" : "§7ВЫКЛ")
                            ), false);
                            return 1;
                        }))
        );
    }
}
