package com.exodus.sigame;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class SiGameManager {
    public static final double SERVER_MEDIA_RADIUS = 80.0;
    private static final int AUDIO_CHUNKS_PER_TICK_PER_PLAYER = 6;

    private record QueuedAudioChunk(UUID playerUuid, SiGameNetworking.S2CAudioChunkPayload payload) {}

    private static final SiGameSession SESSION = new SiGameSession();
    private static final SiGamePackLoader LOADER = new SiGamePackLoader();
    private static final ConcurrentLinkedQueue<QueuedAudioChunk> AUDIO_CHUNK_QUEUE = new ConcurrentLinkedQueue<>();
    private static final Map<UUID, Set<String>> SENT_MEDIA_BY_PLAYER = new ConcurrentHashMap<>();
    private static volatile SiGameRewardConfig rewardConfig = SiGameRewardConfig.defaults();
    private static volatile MinecraftServer currentServer = null;
    private static boolean packsLoaded = false;

    private static long cachedPublicVersion = -1L;
    private static long cachedArenaRevision = -1L;
    private static String cachedPublicJson = null;

    private static long lastHostSecretVersion = -1L;
    private static UUID lastHostSecretUuid = null;
    private static int lastHostOnlineCount = -1;

    private SiGameManager() {}

    public static SiGameSession session() { return SESSION; }
    public static SiGamePackLoader loader() { return LOADER; }
    public static SiGameRewardConfig rewardConfig() { return rewardConfig; }

    public static Path packsDir() {
        return FMLPaths.CONFIGDIR.get().resolve("exodus_sigame");
    }

    public static void onServerStarted(MinecraftServer server) {
        currentServer = server;
        reloadPacks(server);
        if (SESSION.getActivePack() == null) {
            SiGamePack.Pack first = LOADER.getFirstPack();
            if (first != null) SESSION.setPack(first);
        }
    }

    public static void onServerStopped() {
        AUDIO_CHUNK_QUEUE.clear();
        SENT_MEDIA_BY_PLAYER.clear();
        cachedPublicJson = null;
        cachedPublicVersion = -1L;
        cachedArenaRevision = -1L;
        lastHostSecretVersion = -1L;
        lastHostSecretUuid = null;
        lastHostOnlineCount = -1;
        if (currentServer != null) {
            SiGameSeatManager.cleanupAll(currentServer);
            if (SESSION.isVoiceGroupEnabled()) {
                VoiceChatBridge.syncStudioGroup(false, collectStudioMembers());
            }
        }
        currentServer = null;
    }

    public static void onPlayerLogout(ServerPlayer sp) {
        if (sp != null) {
            SENT_MEDIA_BY_PLAYER.remove(sp.getUUID());
            if (sp.getUUID().equals(lastHostSecretUuid)) {
                lastHostSecretUuid = null;
                lastHostSecretVersion = -1L;
            }
        }
        SiGameSeatManager.onPlayerLogout(sp);
        if (currentServer != null) {
            broadcastAll(currentServer);
        }
    }

    public static void reloadPacks(MinecraftServer server) {
        Path dir = packsDir();
        LOADER.reload(dir);
        SENT_MEDIA_BY_PLAYER.clear();
        cachedPublicJson = null;
        lastHostSecretVersion = -1L;
        rewardConfig = SiGameRewardConfig.loadOrCreate(dir);
        packsLoaded = true;
        if (SESSION.getActivePack() != null) {
            SiGamePack.Pack updated = LOADER.getPack(SESSION.getActivePack().id());
            if (updated != null) {
                SESSION.setPack(updated);
            }
        } else {
            SiGamePack.Pack first = LOADER.getFirstPack();
            if (first != null) SESSION.setPack(first);
        }
        if (server != null) {
            broadcastAll(server);
        }
    }

    public static void ensurePacksLoaded() {
        if (!packsLoaded) {
            reloadPacks(currentServer);
        }
    }

    public static void onPlayerSpeaking(UUID playerUuid) {
        if (SESSION.findSlotByPlayer(playerUuid) < 0) return;
        MinecraftServer srv = currentServer;
        if (srv == null) return;
        boolean changed = SESSION.updateSpeaking(playerUuid, true, System.currentTimeMillis());
        if (changed) {
            srv.execute(() -> broadcastStateOnly(srv));
        }
    }

    public static void onServerTick(MinecraftServer server) {
        currentServer = server;
        boolean seatChanged = SiGameSeatManager.tickCleanup(server);
        SiGameSession.TickResult res = SESSION.tick(System.currentTimeMillis());
        if (seatChanged || res.stateChanged || !res.sounds.isEmpty() || !res.audioCommand.isBlank()) {
            applyEffects(server, res);
            maybeBroadcastActiveMedia(server);
            broadcastAll(server);
        }
    }

    public static void flushAudioQueue(MinecraftServer server) {
        if (server == null || AUDIO_CHUNK_QUEUE.isEmpty()) return;
        java.util.Map<UUID, Integer> sentPerPlayer = new java.util.HashMap<>();
        List<QueuedAudioChunk> deferred = new ArrayList<>();
        QueuedAudioChunk item;
        while ((item = AUDIO_CHUNK_QUEUE.poll()) != null) {
            int sent = sentPerPlayer.getOrDefault(item.playerUuid(), 0);
            if (sent >= AUDIO_CHUNKS_PER_TICK_PER_PLAYER) {
                deferred.add(item);
                continue;
            }
            ServerPlayer sp = server.getPlayerList().getPlayer(item.playerUuid());
            if (sp != null) {
                SiGameNetworking.sendToPlayer(sp, item.payload());
                sentPerPlayer.put(item.playerUuid(), sent + 1);
            }
        }
        if (!deferred.isEmpty()) {
            AUDIO_CHUNK_QUEUE.addAll(deferred);
        }
    }

    private static List<ServerPlayer> collectArenaViewers(MinecraftServer server) {
        if (server == null) return List.of();
        SiGameArenaData arena = SiGameArenaData.get(server);
        if (!arena.isScreenConfigured()) {
            return server.getPlayerList().getPlayers();
        }
        BlockPos c = arena.getScreenCenter();
        double cx = c.getX() + 0.5;
        double cy = c.getY() + 0.5;
        double cz = c.getZ() + 0.5;
        double maxSq = SERVER_MEDIA_RADIUS * SERVER_MEDIA_RADIUS;
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.serverLevel().dimension().equals(arena.getDimension())
                    && p.position().distanceToSqr(cx, cy, cz) <= maxSq) {
                out.add(p);
            }
        }
        return out;
    }

    private static void enqueueAudioForPlayer(ServerPlayer sp, String audioKey, String format, byte[] bytes) {
        if (sp == null || bytes == null || bytes.length == 0) return;
        int total = (bytes.length + SiGameNetworking.AUDIO_CHUNK_SIZE - 1) / SiGameNetworking.AUDIO_CHUNK_SIZE;
        if (total > 140) return;
        for (int i = 0; i < total; i++) {
            int start = i * SiGameNetworking.AUDIO_CHUNK_SIZE;
            int end = Math.min(bytes.length, start + SiGameNetworking.AUDIO_CHUNK_SIZE);
            byte[] slice = Arrays.copyOfRange(bytes, start, end);
            AUDIO_CHUNK_QUEUE.add(new QueuedAudioChunk(sp.getUUID(),
                    new SiGameNetworking.S2CAudioChunkPayload(audioKey, format, i, total, slice)));
        }
    }

    private static boolean markMediaSent(UUID playerUuid, String key) {
        if (playerUuid == null || key == null || key.isBlank()) return false;
        return SENT_MEDIA_BY_PLAYER.computeIfAbsent(playerUuid, k -> ConcurrentHashMap.newKeySet()).add(key);
    }

    public static void onPlayerJoin(ServerPlayer sp) {
        ensurePacksLoaded();
        sendStateToPlayer(sp.server, sp);
        if (SESSION.isHost(sp.getUUID())) {
            lastHostSecretUuid = null;
            sendHostSecret(sp.server, sp, false);
        }
        int slot = SESSION.findSlotByPlayer(sp.getUUID());
        if (slot >= 0) {
            sendPlayerPrivate(sp, slot);
        }
        if (SESSION.isVoiceGroupEnabled() && isStudioMember(sp.getUUID())) {
            VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
        }
        // Only push active media if player is in arena zone (or screen unconfigured)
        SiGameArenaData arena = SiGameArenaData.get(sp.server);
        boolean inZone = !arena.isScreenConfigured()
                || (sp.serverLevel().dimension().equals(arena.getDimension())
                && sp.position().distanceToSqr(arena.getScreenCenter().getX() + 0.5,
                arena.getScreenCenter().getY() + 0.5,
                arena.getScreenCenter().getZ() + 0.5) <= SERVER_MEDIA_RADIUS * SERVER_MEDIA_RADIUS);
        if (!inZone) return;

        SiGamePack.Question q = SESSION.getActiveQuestion();
        if (q != null) {
            if (!q.imageKey().isBlank() && markMediaSent(sp.getUUID(), q.imageKey())) {
                byte[] png = LOADER.getImageBytes(q.imageKey());
                if (png != null && png.length > 0) {
                    SiGameNetworking.sendToPlayer(sp, new SiGameNetworking.S2CImagePayload(q.imageKey(), png));
                }
            }
            SiGameSession.Phase ph = SESSION.getPhase();
            if ((ph == SiGameSession.Phase.ANSWER_REVEAL || ph == SiGameSession.Phase.FINAL_REVIEW)
                    && !q.answerImageKey().isBlank()
                    && markMediaSent(sp.getUUID(), q.answerImageKey())) {
                byte[] ansPng = LOADER.getImageBytes(q.answerImageKey());
                if (ansPng != null && ansPng.length > 0) {
                    SiGameNetworking.sendToPlayer(sp, new SiGameNetworking.S2CImagePayload(q.answerImageKey(), ansPng));
                }
            }
        }
        String activeAud = SESSION.getActiveAudioKey();
        if (!activeAud.isBlank() && !"STOPPED".equals(SESSION.getAudioState())) {
            if (markMediaSent(sp.getUUID(), activeAud)) {
                SiGamePackLoader.AudioBlob blob = LOADER.getAudioBlob(activeAud);
                if (blob != null) {
                    enqueueAudioForPlayer(sp, activeAud, blob.format(), blob.bytes());
                    flushAudioQueue(sp.server);
                }
            }
            SiGameNetworking.sendToPlayer(sp,
                    new SiGameNetworking.S2CAudioControlPayload(activeAud,
                            "PAUSED".equals(SESSION.getAudioState()) ? "PAUSE" : "PLAY", 0.0f));
        }
    }

    public static boolean isAuthorizedHost(ServerPlayer sp) {
        return sp.hasPermissions(2) || SESSION.isHost(sp.getUUID());
    }

    public static void assignHost(ServerPlayer target) {
        if (target == null) return;
        ensurePacksLoaded();
        SESSION.setHost(target.getUUID(), target.getGameProfile().getName());
        if (SESSION.isVoiceGroupEnabled()) {
            VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
        }
        broadcastAll(target.server);
        sendHostSecret(target.server, target, false);
        target.sendSystemMessage(Component.literal("§b❄ [SIGame] §aТебе передана роль ведущего! Жми §e[G] §aдля пульта."));
    }

    public static void clearHost(MinecraftServer server) {
        SESSION.setHost(null, "");
        if (SESSION.isVoiceGroupEnabled()) {
            VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
        }
        broadcastAll(server);
    }

    public static void claimHostAndOpen(ServerPlayer sp) {
        ensurePacksLoaded();
        if (SESSION.getHostUuid() == null && !sp.hasPermissions(2)) {
            sp.sendSystemMessage(Component.literal("§c[SIGame] Роль ведущего может взять только OP (или через /sigame host <ник>)."));
            return;
        }
        if (SESSION.getHostUuid() != null && !SESSION.isHost(sp.getUUID()) && !sp.hasPermissions(2)) {
            sp.sendSystemMessage(Component.literal("§c[SIGame] Ведущий уже назначен: §e" + SESSION.getHostName()));
            return;
        }
        SESSION.setHost(sp.getUUID(), sp.getGameProfile().getName());
        if (SESSION.isVoiceGroupEnabled()) {
            VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
        }
        broadcastAll(sp.server);
        sendHostSecret(sp.server, sp, true);
    }

    public static boolean onBlockRightClick(ServerPlayer sp, BlockPos clickedPos) {
        MinecraftServer srv = sp.server;
        SiGameArenaData arena = SiGameArenaData.get(srv);

        int seatSlot = arena.findSeatSlot(sp.serverLevel().dimension(), clickedPos);
        if (seatSlot >= 0) {
            boolean sat = SiGameSeatManager.sitPlayer(sp, arena, seatSlot);
            if (sat && SESSION.isVoiceGroupEnabled()) {
                VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
            }
            broadcastAll(srv);
            return true;
        }

        int slot = arena.findButtonSlot(sp.serverLevel().dimension(), clickedPos);
        if (slot < 0) return false;

        int playerSlot = SESSION.findSlotByPlayer(sp.getUUID());
        if (playerSlot == slot || (isAuthorizedHost(sp) && SESSION.getSlot(slot) != null && SESSION.getSlot(slot).isOccupied())) {
            SiGameSession.TickResult res = SESSION.onSlotBuzz(slot, System.currentTimeMillis());
            if (res.stateChanged || !res.sounds.isEmpty() || !res.audioCommand.isBlank()) {
                applyEffects(srv, res);
                broadcastAll(srv);
            }
            if (!res.notice.isBlank()) {
                sp.displayClientMessage(Component.literal("§b[SIGame] §f" + res.notice), true);
            }
        }
        return true;
    }

    public static void handleFallbackBuzz(ServerPlayer sp) {
        int slot = SESSION.findSlotByPlayer(sp.getUUID());
        if (slot < 0) return;
        SiGameSession.TickResult res = SESSION.onSlotBuzz(slot, System.currentTimeMillis());
        if (res.stateChanged || !res.sounds.isEmpty() || !res.audioCommand.isBlank()) {
            applyEffects(sp.server, res);
            broadcastAll(sp.server);
        }
        if (!res.notice.isBlank()) {
            sp.displayClientMessage(Component.literal("§b[SIGame] §f" + res.notice), true);
        }
    }

    public static void handlePlayerAction(ServerPlayer sp, String action, String rawJson) {
        ensurePacksLoaded();
        int slot = SESSION.findSlotByPlayer(sp.getUUID());
        if (slot < 0) {
            sp.displayClientMessage(Component.literal("§c[SIGame] Сначала сядь на трибуну (ПКМ по стулу)!"), true);
            return;
        }

        JsonObject j;
        try {
            j = (rawJson == null || rawJson.isBlank()) ? new JsonObject() : JsonParser.parseString(rawJson).getAsJsonObject();
        } catch (Throwable ignored) {
            j = new JsonObject();
        }

        long now = System.currentTimeMillis();
        SiGameSession.TickResult res = switch (action) {
            case "pick_cell" -> SESSION.playerPickCell(slot, num(j, "theme", 0), num(j, "q", 0), now);
            case "cat_pass" -> SESSION.playerCatPass(slot, num(j, "targetSlot", 0), num(j, "price", 300), now);
            case "auction_bid" -> SESSION.playerAuctionBid(slot, num(j, "bid", 0), now);
            case "auction_pass" -> SESSION.playerAuctionPass(slot, now);
            case "final_eliminate" -> SESSION.playerFinalEliminate(slot, num(j, "theme", 0));
            case "final_wager" -> SESSION.playerSetFinalWager(slot, num(j, "wager", 1));
            case "final_answer" -> SESSION.playerSubmitFinalAnswer(slot, str(j, "text", ""));
            case "select_option" -> SESSION.playerSelectOption(slot, num(j, "option", -1), now);
            default -> new SiGameSession.TickResult();
        };

        if (!res.notice.isBlank()) {
            sp.displayClientMessage(Component.literal("§b[SIGame] §f" + res.notice), true);
        }
        applyEffects(sp.server, res);
        maybeBroadcastActiveMedia(sp.server);
        broadcastAll(sp.server);
    }

    public static void triggerRewards(ServerPlayer sp, boolean force) {
        MinecraftServer srv = sp.server;
        SiGameArenaData arena = SiGameArenaData.get(srv);
        if (SESSION.isRewardsGiven() && !force) {
            sp.sendSystemMessage(Component.literal("§e[SIGame] Призы за этот матч уже выданы! Для повтора: /sigame rewards force"));
            ExodusCs2RewardBridge.spawnStudioFireworks(srv, arena);
            return;
        }
        ExodusCs2RewardBridge.RewardResult rr = ExodusCs2RewardBridge.distributeRewardsAndFireworks(
                srv, arena, SESSION, rewardConfig, force);
        if (rr.distributed()) {
            SESSION.markRewardsGiven();
            srv.getPlayerList().broadcastSystemMessage(Component.literal("§b❄ [SIGame] §a" + rr.message()), false);
        } else {
            sp.sendSystemMessage(Component.literal("§e[SIGame] " + rr.message()));
        }
        broadcastAll(srv);
    }

    public static void handleHostAction(ServerPlayer sp, String action, String rawJson) {
        ensurePacksLoaded();
        if ("request_open_panel".equals(action)) {
            if (isAuthorizedHost(sp)) {
                claimHostAndOpen(sp);
            } else if (SESSION.getHostUuid() == null) {
                sp.displayClientMessage(Component.literal("§c[SIGame] Ведущего назначает администратор (/sigame host <ник>)."), true);
            } else {
                sp.displayClientMessage(Component.literal("§c[SIGame] Пульт доступен только ведущему (" + SESSION.getHostName() + ")"), true);
            }
            return;
        }

        if (!isAuthorizedHost(sp)) {
            sp.displayClientMessage(Component.literal("§c[SIGame] Нет прав ведущего."), true);
            return;
        }

        JsonObject j;
        try {
            j = (rawJson == null || rawJson.isBlank()) ? new JsonObject() : JsonParser.parseString(rawJson).getAsJsonObject();
        } catch (Throwable ignored) {
            j = new JsonObject();
        }

        MinecraftServer srv = sp.server;
        SiGameArenaData arena = SiGameArenaData.get(srv);
        long now = System.currentTimeMillis();
        SiGameSession.TickResult res = new SiGameSession.TickResult();

        switch (action) {
            case "select_pack" -> {
                String packId = str(j, "packId", "");
                SiGamePack.Pack p = LOADER.getPack(packId);
                if (p != null) {
                    SESSION.setPack(p);
                    sp.sendSystemMessage(Component.literal("§b[SIGame] §fВыбран пак: §e" + p.title()));
                }
            }
            case "start_game" -> {
                String packId = str(j, "packId", "");
                SiGamePack.Pack p = packId.isBlank() ? SESSION.getActivePack() : LOADER.getPack(packId);
                if (p == null) p = LOADER.getFirstPack();
                if (p != null && SESSION.startGame(p)) {
                    res.audioCommand = "STOP";
                    res.sounds.add(new SiGameSession.SoundCue("minecraft:block.beacon.activate", 0.8f, 1.15f));
                    srv.getPlayerList().broadcastSystemMessage(
                            Component.literal("§b❄ [SIGame] §fШоу «§e" + p.title() + "§f» начинается! Ведущий: §a" + sp.getGameProfile().getName()),
                            false
                    );
                }
            }
            case "reset_game" -> {
                res = SESSION.resetToIdle();
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fЭфир переведён в режим ожидания."));
            }
            case "reload_packs" -> {
                reloadPacks(srv);
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fПаки и rewards.json перезагружены: §a" + LOADER.getPacks().size()));
            }
            case "switch_round" -> res = SESSION.switchRound(num(j, "round", 0));
            case "select_cell" -> res = SESSION.selectQuestion(num(j, "theme", 0), num(j, "q", 0), now);
            case "toggle_buzzers" -> res = SESSION.toggleBuzzers(now);
            case "judge_correct" -> res = SESSION.judgeCorrect(now);
            case "judge_wrong" -> res = SESSION.judgeWrong(now);
            case "reveal_or_next" -> res = SESSION.revealAnswer(now);
            case "back_to_board" -> res = SESSION.returnToBoardOrNextRound();
            case "replay_sound" -> {
                SiGamePack.Question q = SESSION.getActiveQuestion();
                if (q != null && !q.soundId().isBlank()) {
                    res.sounds.add(new SiGameSession.SoundCue(q.soundId(), 1.0f, 1.0f));
                }
            }
            case "toggle_audio" -> res = SESSION.hostToggleAudio();
            case "replay_audio" -> res = SESSION.hostReplayAudio();
            case "stop_audio" -> res = SESSION.hostStopAudio();
            case "toggle_pause" -> res = SESSION.togglePause(now);
            case "undo_cell" -> res = SESSION.undoReturnCellToBoard();
            case "set_picker" -> SESSION.setPickerSlot(num(j, "slot", 0));
            case "set_score" -> SESSION.setScore(num(j, "slot", 0), num(j, "score", 0));
            case "cat_confirm" -> res = SESSION.confirmCatAssign(num(j, "slot", 0), num(j, "price", 300), now);
            case "auction_confirm" -> res = SESSION.confirmAuctionBid(num(j, "slot", 0), num(j, "bid", 300), now);
            case "final_eliminate" -> res = SESSION.toggleFinalThemeEliminate(num(j, "theme", 0));
            case "final_wagers_open" -> res = SESSION.startFinalWagers();
            case "final_set_wager" -> SESSION.setFinalWager(num(j, "slot", 0), num(j, "wager", 0));
            case "final_start_question" -> res = SESSION.startFinalQuestion(now);
            case "final_start_review" -> res = SESSION.startFinalReview();
            case "final_reveal_slot" -> res = SESSION.revealFinalSlot(num(j, "slot", 0));
            case "final_judge" -> res = SESSION.judgeFinalSlot(num(j, "slot", 0), bool(j, "correct", false));
            case "open_podium" -> res = SESSION.openPodium();
            case "adjust_score" -> SESSION.adjustScore(num(j, "slot", 0), num(j, "delta", 0));
            case "assign_player" -> {
                int slot = num(j, "slot", 0);
                String name = str(j, "name", "");
                ServerPlayer target = srv.getPlayerList().getPlayerByName(name);
                if (target != null) {
                    SESSION.assignPlayer(slot, target.getUUID(), target.getGameProfile().getName(), false);
                    if (SESSION.isVoiceGroupEnabled()) {
                        VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
                    }
                }
            }
            case "add_bot" -> SESSION.addBot(num(j, "slot", 0), str(j, "name", ""));
            case "clear_slot" -> {
                SESSION.clearSlot(num(j, "slot", 0));
                if (SESSION.isVoiceGroupEnabled()) {
                    VoiceChatBridge.syncStudioGroup(true, collectStudioMembers());
                }
            }
            case "bot_buzz" -> res = SESSION.onSlotBuzz(num(j, "slot", 0), now);
            case "toggle_voice_group" -> {
                boolean next = !SESSION.isVoiceGroupEnabled();
                SESSION.setVoiceGroupEnabled(next);
                VoiceChatBridge.syncStudioGroup(next, collectStudioMembers());
                String status = VoiceChatBridge.isAvailable()
                        ? (next ? "Голосовая группа студии ВКЛ" : "Голосовая группа студии ВЫКЛ")
                        : "Simple Voice Chat API ещё не готов (проверь, что мод активен)";
                sp.sendSystemMessage(Component.literal("§b[SIGame] §f" + status));
            }
            case "give_rewards" -> triggerRewards(sp, false);
            case "bind_screen_pos1" -> {
                BlockPos p = raycastOrFeet(sp);
                arena.setScreenPos1(sp.serverLevel().dimension(), p);
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fЭкран Pos1 = §a" + p.toShortString()));
            }
            case "bind_screen_pos2" -> {
                BlockPos p = raycastOrFeet(sp);
                arena.setScreenPos2(sp.serverLevel().dimension(), p);
                arena.setScreenFacing(sp.getDirection().getOpposite());
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fЭкран Pos2 = §a" + p.toShortString()
                        + " §7(facing: " + arena.getScreenFacing().getName() + ")"));
            }
            case "bind_screen_facing" -> {
                Direction d = Direction.byName(str(j, "facing", sp.getDirection().getOpposite().getName()));
                arena.setScreenFacing(d);
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fСторона экрана = §a" + arena.getScreenFacing().getName()));
            }
            case "bind_button" -> {
                int slot = num(j, "slot", 0);
                BlockPos p = raycastOrFeet(sp);
                arena.setButtonPos(slot, p);
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fКнопка слота §e" + (slot + 1) + " §f= §a" + p.toShortString()));
            }
            case "bind_lamp" -> {
                int slot = num(j, "slot", 0);
                BlockPos p = raycastOrFeet(sp);
                arena.setLampPos(slot, p);
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fЛампа слота §e" + (slot + 1) + " §f= §a" + p.toShortString()));
            }
            case "bind_seat" -> {
                int slot = num(j, "slot", 0);
                BlockPos p = raycastOrFeet(sp);
                arena.setSeatPos(slot, p);
                sp.sendSystemMessage(Component.literal("§b[SIGame] §fСтул слота §e" + (slot + 1) + " §f= §a" + p.toShortString()));
            }
            case "quick_studio" -> buildQuickStudio(sp);
            default -> {}
        }

        applyEffects(srv, res);
        maybeBroadcastActiveMedia(srv);
        broadcastAll(srv);
    }

    public static void buildQuickStudio(ServerPlayer sp) {
        if (!sp.hasPermissions(2)) {
            sp.sendSystemMessage(Component.literal("§c[SIGame] Команда quickstudio требует прав OP / творческого режима."));
            return;
        }
        ensurePacksLoaded();
        ServerLevel level = sp.serverLevel();
        Direction look = sp.getDirection();
        Direction facingPlayers = look.getOpposite();
        Direction right = look.getClockWise();

        BlockPos origin = sp.blockPosition();
        // Large raised 15x8 LED screen 12 blocks in front of host (9 blocks in front of player seats!)
        BlockPos wallCenter = origin.relative(look, 12);
        BlockPos p1 = wallCenter.relative(right, -7).above(1);
        BlockPos p2 = wallCenter.relative(right, 7).above(8);

        // 23x21 dark deepslate & polished blackstone studio floor with moody cyan-glass recessed lighting
        for (int f = -7; f <= 13; f++) {
            for (int r = -11; r <= 11; r++) {
                BlockPos floorPos = origin.relative(look, f).relative(right, r).below();
                boolean isOuter = (Math.abs(r) == 11 || f == -7 || f == 13);
                boolean isRunner = (Math.abs(r) <= 1 && f >= -3 && f <= 10);
                boolean isSideLight = (Math.abs(r) == 9 && f >= -4 && f <= 10 && Math.floorMod(f + 4, 3) == 0);
                boolean isStageLight = (f == 11 && (r == -6 || r == -3 || r == 0 || r == 3 || r == 6));

                if (isSideLight || isStageLight) {
                    level.setBlock(floorPos.below(), Blocks.SEA_LANTERN.defaultBlockState(), 3);
                    level.setBlock(floorPos, Blocks.CYAN_STAINED_GLASS.defaultBlockState(), 3);
                } else {
                    BlockState floorState = isOuter
                            ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                            : (isRunner ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState());
                    level.setBlock(floorPos, floorState, 3);
                }
                for (int h = 0; h <= 10; h++) {
                    level.setBlock(floorPos.above(h + 1), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // Low polished blackstone perimeter curb + 4 corner soul-lantern pillars
        for (int f = -7; f <= 13; f++) {
            level.setBlock(origin.relative(look, f).relative(right, -11), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
            level.setBlock(origin.relative(look, f).relative(right, 11), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
        }
        for (int r = -11; r <= 11; r++) {
            level.setBlock(origin.relative(look, -7).relative(right, r), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
        }
        int[] cornerF = {-7, 13};
        int[] cornerR = {-11, 11};
        for (int cf : cornerF) {
            for (int cr : cornerR) {
                BlockPos colBase = origin.relative(look, cf).relative(right, cr);
                for (int h = 0; h < 4; h++) {
                    level.setBlock(colBase.above(h), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), 3);
                }
                level.setBlock(colBase.above(4), Blocks.CHISELED_DEEPSLATE.defaultBlockState(), 3);
                level.setBlock(colBase.above(5), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
            }
        }

        // Giant 15x8 LED backdrop framed in dark slate & polished blackstone
        for (int r = -8; r <= 8; r++) {
            for (int y = 0; y <= 9; y++) {
                BlockPos wp = wallCenter.relative(right, r).above(y);
                boolean isCorner = (Math.abs(r) == 8 && (y == 0 || y == 9));
                boolean isBase = (y == 0);
                boolean isFrame = (Math.abs(r) == 8 || y == 0 || y == 9);
                BlockState st;
                if (isCorner) {
                    st = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
                } else if (isBase) {
                    st = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                } else if (isFrame) {
                    st = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                } else {
                    st = Blocks.BLACK_CONCRETE.defaultBlockState();
                }
                level.setBlock(wp, st, 3);
            }
        }
        level.setBlock(wallCenter.relative(right, -8).above(10), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        level.setBlock(wallCenter.above(10), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        level.setBlock(wallCenter.relative(right, 8).above(10), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

        SiGameArenaData arena = SiGameArenaData.get(sp.server);
        arena.setScreen(level.dimension(), p1, p2, facingPlayers);
        arena.setHostPos(origin);

        // 4 spacious dark-slate player podiums 8 blocks from the LED screen (seats 9 blocks away!)
        int[] podiumOffsets = {-6, -2, 2, 6};
        for (int i = 0; i < podiumOffsets.length; i++) {
            BlockPos base = origin.relative(look, 4).relative(right, podiumOffsets[i]);
            level.setBlock(base, Blocks.CHISELED_DEEPSLATE.defaultBlockState(), 3);
            level.setBlock(base.relative(right, -1), Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState(), 3);
            level.setBlock(base.relative(right, 1), Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState(), 3);

            BlockPos btnPos = base.above();
            BlockState btnState = Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
                    .setValue(ButtonBlock.FACE, AttachFace.FLOOR)
                    .setValue(ButtonBlock.FACING, look);
            level.setBlock(btnPos, btnState, 3);
            BlockPos lampPos = base.relative(look, 1);
            level.setBlock(lampPos, Blocks.REDSTONE_LAMP.defaultBlockState(), 3);

            BlockPos seatPos = base.relative(facingPlayers, 1); // f = 3 (9 blocks from LED screen!)
            BlockState stairState = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, look);
            level.setBlock(seatPos, stairState, 3);

            arena.setButtonPos(i, btnPos);
            arena.setLampPos(i, lampPos);
            arena.setSeatPos(i, seatPos);
        }
        arena.setButtonPos(4, null);
        arena.setButtonPos(5, null);
        arena.setLampPos(4, null);
        arena.setLampPos(5, null);
        arena.setSeatPos(4, null);
        arena.setSeatPos(5, null);

        // Dark-slate host podium & lectern (12 blocks from screen, full view of players & wall)
        BlockPos hostDesk = origin.relative(look, 1);
        level.setBlock(hostDesk.relative(right, -1), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
        level.setBlock(hostDesk, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
        level.setBlock(hostDesk.relative(right, 1), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
        level.setBlock(hostDesk.above(), Blocks.LECTERN.defaultBlockState()
                .setValue(LecternBlock.FACING, facingPlayers), 3);
        level.setBlock(hostDesk.relative(right, -1).above(), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        level.setBlock(hostDesk.relative(right, 1).above(), Blocks.SOUL_LANTERN.defaultBlockState(), 3);

        // 3-tier dark slate spectator gallery behind host desk
        for (int r = -7; r <= 7; r++) {
            BlockPos row1 = origin.relative(look, -4).relative(right, r);
            level.setBlock(row1, Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, look), 3);

            BlockPos row2Base = origin.relative(look, -5).relative(right, r);
            level.setBlock(row2Base, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
            level.setBlock(row2Base.above(), Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, look), 3);

            BlockPos row3Base = origin.relative(look, -6).relative(right, r);
            level.setBlock(row3Base, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
            level.setBlock(row3Base.above(), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
            level.setBlock(row3Base.above(2), Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, look), 3);
        }
        // Low side railings framing the spectator gallery
        for (int f = -6; f <= -4; f++) {
            int elev = (-f) - 4; // 0, 1, 2
            BlockPos wl = origin.relative(look, f).relative(right, -8).above(elev);
            BlockPos wr = origin.relative(look, f).relative(right, 8).above(elev);
            level.setBlock(wl, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
            level.setBlock(wr, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
            if (f == -6) {
                level.setBlock(wl.above(), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
                level.setBlock(wr.above(), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
            }
        }

        // Assign Host to slot 1 + 3 test bots to slots 2..4 so solo test works instantly
        SESSION.setHost(sp.getUUID(), sp.getGameProfile().getName());
        SESSION.assignPlayer(0, sp.getUUID(), sp.getGameProfile().getName(), false);
        SESSION.addBot(1, "Снеговик");
        SESSION.addBot(2, "Пингвин");
        SESSION.addBot(3, "Олень");
        SESSION.clearSlot(4);
        SESSION.clearSlot(5);

        SiGamePack.Pack demo = LOADER.getFirstPack();
        if (demo != null) {
            SESSION.setPack(demo);
            SESSION.startGame(demo);
        }

        broadcastAll(sp.server);
        sendHostSecret(sp.server, sp, false);
        sp.sendSystemMessage(Component.literal(
                "§b❄ [SIGame] §aТВ-студия построена и привязана! §f[G] пульт ведущего • [B] меню игрока • ПКМ по стулу трибуны чтобы сесть!"
        ));
    }

    public static BlockPos raycastOrFeet(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(1.0f);
        Vec3 end = eye.add(sp.getLookAngle().scale(7.0));
        BlockHitResult hit = sp.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, sp));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos().immutable();
        }
        return sp.blockPosition().immutable();
    }

    private static void applyEffects(MinecraftServer server, SiGameSession.TickResult res) {
        SiGameArenaData arena = SiGameArenaData.get(server);
        arena.updateLamps(server, SESSION.getActiveBuzzerSlot(), SESSION.getPhase() == SiGameSession.Phase.PODIUM);
        List<ServerPlayer> viewers = collectArenaViewers(server);
        for (SiGameSession.SoundCue cue : res.sounds) {
            var payload = new SiGameNetworking.S2CSoundCuePayload(cue.soundId(), cue.volume(), cue.pitch());
            for (ServerPlayer vp : viewers) {
                SiGameNetworking.sendToPlayer(vp, payload);
            }
        }
        if (res.audioCommand != null && !res.audioCommand.isBlank()) {
            if ("STOP".equals(res.audioCommand)) {
                AUDIO_CHUNK_QUEUE.clear();
            } else if ("PLAY".equals(res.audioCommand) && res.audioKey != null && !res.audioKey.isBlank()) {
                maybeBroadcastAudio(server, res.audioKey, viewers);
            }
            var ctrl = new SiGameNetworking.S2CAudioControlPayload(res.audioKey == null ? "" : res.audioKey, res.audioCommand, 0.0f);
            for (ServerPlayer vp : viewers) {
                SiGameNetworking.sendToPlayer(vp, ctrl);
            }
        }
    }

    private static void maybeBroadcastAudio(MinecraftServer server, String audioKey, List<ServerPlayer> viewers) {
        if (audioKey == null || audioKey.isBlank()) return;
        SESSION.setLastSentAudioKey(audioKey);
        List<ServerPlayer> targets = null;
        for (ServerPlayer vp : viewers) {
            if (markMediaSent(vp.getUUID(), audioKey)) {
                if (targets == null) targets = new ArrayList<>();
                targets.add(vp);
            }
        }
        if (targets == null) return;
        SiGamePackLoader.AudioBlob blob = LOADER.getAudioBlob(audioKey);
        if (blob != null && blob.bytes().length > 0) {
            AUDIO_CHUNK_QUEUE.clear();
            for (ServerPlayer vp : targets) {
                enqueueAudioForPlayer(vp, audioKey, blob.format(), blob.bytes());
            }
            flushAudioQueue(server);
        }
    }

    private static void maybeBroadcastActiveMedia(MinecraftServer server) {
        SiGamePack.Question q = SESSION.getActiveQuestion();
        if (q == null) return;
        List<ServerPlayer> viewers = collectArenaViewers(server);
        if (!q.imageKey().isBlank()) {
            List<ServerPlayer> targets = null;
            for (ServerPlayer vp : viewers) {
                if (markMediaSent(vp.getUUID(), q.imageKey())) {
                    if (targets == null) targets = new ArrayList<>();
                    targets.add(vp);
                }
            }
            if (targets != null) {
                byte[] png = LOADER.getImageBytes(q.imageKey());
                if (png != null && png.length > 0) {
                    SESSION.setLastSentImageKey(q.imageKey());
                    var payload = new SiGameNetworking.S2CImagePayload(q.imageKey(), png);
                    for (ServerPlayer vp : targets) {
                        SiGameNetworking.sendToPlayer(vp, payload);
                    }
                }
            }
        }
        SiGameSession.Phase ph = SESSION.getPhase();
        if ((ph == SiGameSession.Phase.ANSWER_REVEAL || ph == SiGameSession.Phase.FINAL_REVIEW)
                && !q.answerImageKey().isBlank()) {
            List<ServerPlayer> targets = null;
            for (ServerPlayer vp : viewers) {
                if (markMediaSent(vp.getUUID(), q.answerImageKey())) {
                    if (targets == null) targets = new ArrayList<>();
                    targets.add(vp);
                }
            }
            if (targets != null) {
                byte[] ansPng = LOADER.getImageBytes(q.answerImageKey());
                if (ansPng != null && ansPng.length > 0) {
                    SESSION.setLastSentAnswerImageKey(q.answerImageKey());
                    var payload = new SiGameNetworking.S2CImagePayload(q.answerImageKey(), ansPng);
                    for (ServerPlayer vp : targets) {
                        SiGameNetworking.sendToPlayer(vp, payload);
                    }
                }
            }
        }
    }

    private static String getPublicStateJson(MinecraftServer server) {
        SiGameArenaData arena = SiGameArenaData.get(server);
        long v = SESSION.getVersion();
        long ar = arena.getRevision();
        if (cachedPublicJson == null || v != cachedPublicVersion || ar != cachedArenaRevision || SESSION.hasActiveTimer()) {
            cachedPublicJson = SESSION.buildPublicStateJson(arena.toJson()).toString();
            cachedPublicVersion = v;
            cachedArenaRevision = ar;
        }
        return cachedPublicJson;
    }

    public static void broadcastAll(MinecraftServer server) {
        if (server == null) return;
        broadcastStateOnly(server);
        if (SESSION.getHostUuid() != null) {
            ServerPlayer host = server.getPlayerList().getPlayer(SESSION.getHostUuid());
            if (host != null) {
                sendHostSecret(server, host, false);
            }
        }
        SiGameSession.Phase ph = SESSION.getPhase();
        if (ph == SiGameSession.Phase.FINAL_WAGERS || ph == SiGameSession.Phase.FINAL_QUESTION) {
            // Keep each seated/assigned real player's private wager/answer synced only to them
            for (SiGameSession.SlotState s : SESSION.getSlots()) {
                if (s.isOccupied() && !s.isBot && s.playerUuid != null) {
                    ServerPlayer p = server.getPlayerList().getPlayer(s.playerUuid);
                    if (p != null) {
                        sendPlayerPrivate(p, s.index);
                    }
                }
            }
        }
    }

    public static void broadcastStateOnly(MinecraftServer server) {
        if (server == null) return;
        String json = getPublicStateJson(server);
        SiGameNetworking.sendToAll(server, new SiGameNetworking.S2CStateSyncPayload(json));
    }

    private static void sendStateToPlayer(MinecraftServer server, ServerPlayer sp) {
        String json = getPublicStateJson(server);
        SiGameNetworking.sendToPlayer(sp, new SiGameNetworking.S2CStateSyncPayload(json));
    }

    private static void sendPlayerPrivate(ServerPlayer sp, int slotIdx) {
        String json = SESSION.buildPlayerPrivateJson(slotIdx).toString();
        SiGameNetworking.sendToPlayer(sp, new SiGameNetworking.S2CPlayerPrivatePayload(json));
    }

    private static void sendHostSecret(MinecraftServer server, ServerPlayer host, boolean openPanel) {
        long ver = SESSION.getVersion();
        int onlineCount = server.getPlayerList().getPlayerCount();
        if (!openPanel
                && host.getUUID().equals(lastHostSecretUuid)
                && ver == lastHostSecretVersion
                && onlineCount == lastHostOnlineCount) {
            return;
        }
        List<String> online = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            online.add(p.getGameProfile().getName());
        }
        String secretJson = SESSION.buildHostSecretJson(LOADER.getPacks(), LOADER.getLastWarnings(), online).toString();
        lastHostSecretUuid = host.getUUID();
        lastHostSecretVersion = ver;
        lastHostOnlineCount = onlineCount;
        SiGameNetworking.sendToPlayer(host, new SiGameNetworking.S2CHostSecretPayload(secretJson, openPanel));
    }

    private static List<UUID> collectStudioMembers() {
        List<UUID> ids = new ArrayList<>();
        if (SESSION.getHostUuid() != null) ids.add(SESSION.getHostUuid());
        for (SiGameSession.SlotState s : SESSION.getSlots()) {
            if (s.isOccupied() && !s.isBot && s.playerUuid != null && !ids.contains(s.playerUuid)) {
                ids.add(s.playerUuid);
            }
        }
        return ids;
    }

    private static boolean isStudioMember(UUID uuid) {
        if (uuid == null) return false;
        if (uuid.equals(SESSION.getHostUuid())) return true;
        return SESSION.findSlotByPlayer(uuid) >= 0;
    }

    private static String str(JsonObject o, String key, String def) {
        return (o.has(key) && o.get(key).isJsonPrimitive()) ? o.get(key).getAsString() : def;
    }

    private static int num(JsonObject o, String key, int def) {
        try {
            return (o.has(key) && o.get(key).isJsonPrimitive()) ? o.get(key).getAsInt() : def;
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static boolean bool(JsonObject o, String key, boolean def) {
        try {
            return (o.has(key) && o.get(key).isJsonPrimitive()) ? o.get(key).getAsBoolean() : def;
        } catch (Throwable ignored) {
            return def;
        }
    }
}
