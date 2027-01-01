package com.exodus.sigame.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SiGameClientState {
    public record SlotView(
            int index,
            boolean occupied,
            UUID uuid,
            String name,
            boolean bot,
            int score,
            boolean locked,
            boolean speaking,
            boolean seated,
            boolean auctionPassed,
            int auctionBid,
            boolean wagerReady,
            boolean answerSubmitted,
            boolean finalRevealed,
            int wager,
            String finalAnswer,
            int finalJudged
    ) {
        public static SlotView empty(int i) {
            return new SlotView(i, false, null, "", false, 0, false, false, false,
                    false, 0, false, false, false, 0, "", 0);
        }
    }

    public record ArenaView(
            boolean configured,
            String dim,
            int x1, int y1, int z1,
            int x2, int y2, int z2,
            String facing,
            String[] buttons,
            String[] lamps,
            String[] seats
    ) {
        public static final ArenaView EMPTY = new ArenaView(
                false, "minecraft:overworld", 0, 0, 0, 0, 0, 0, "south",
                new String[6], new String[6], new String[6]);
    }

    public record BoardCell(int price, boolean used) {}
    public record BoardTheme(String name, boolean eliminated, List<BoardCell> questions) {}
    public record QuestionView(
            String theme,
            int price,
            String type,
            String prompt,
            String itemId,
            String soundId,
            String imageKey,
            String audioKey,
            String answer,
            String comment,
            String answerImageKey,
            String answerAudioKey,
            int catMinPrice,
            int catMaxPrice,
            int catStep,
            List<String> options,
            int correctOption
    ) {}

    public record PackSummary(
            String id,
            String title,
            String author,
            String sourceType,
            int rounds,
            int questions,
            int images,
            int audios,
            int skipped
    ) {}

    public record FinalSecretView(
            int slot,
            int wager,
            boolean wagerReady,
            String finalAnswer,
            boolean answerSubmitted,
            boolean finalRevealed,
            int finalJudged
    ) {}

    public record CachedImage(ResourceLocation textureId, DynamicTexture texture, int width, int height) {}

    // Public state
    public static volatile String phase = "IDLE";
    public static volatile String turnToken = "";
    public static volatile String hostUuid = "";
    public static volatile String hostName = "";
    public static volatile String packTitle = "Зимний Exodus";
    public static volatile String packId = "";
    public static volatile int roundIndex = 0;
    public static volatile int roundCount = 0;
    public static volatile String roundName = "";
    public static volatile boolean isFinalRound = false;
    public static volatile int pickerSlot = -1;
    public static volatile int targetSlot = -1;
    public static volatile int activeBuzzerSlot = -1;
    public static volatile int selectedOption = -1;
    public static volatile int auctionCurrentBid = 0;
    public static volatile int auctionLeaderSlot = -1;
    public static volatile int auctionTurnSlot = -1;
    public static volatile int finalElimTurnSlot = -1;
    public static volatile int questionsPlayedCount = 0;
    public static volatile int effectivePrice = 0;
    public static volatile int timer = 0;
    public static volatile int timerMax = 1;
    public static volatile boolean paused = false;
    public static volatile long timerRemMs = 0L;
    public static volatile long timerTotalMs = 1000L;
    public static volatile long timerSyncedAtMs = 0L;
    public static volatile String audioKey = "";
    public static volatile String audioState = "STOPPED";
    public static volatile boolean voiceGroup = false;
    public static volatile boolean rewardsGiven = false;
    public static volatile String lastVerdict = "";
    public static volatile int lastDelta = 0;
    public static volatile String lastJudgedName = "";
    public static volatile ArenaView arena = ArenaView.EMPTY;
    public static volatile SlotView[] slots = new SlotView[6];
    public static volatile List<BoardTheme> board = List.of();
    public static volatile QuestionView question = null;

    // Private local player state (only sent to this player)
    public static volatile int mySlot = -1;
    public static volatile int myWager = 0;
    public static volatile boolean myWagerLocked = false;
    public static volatile String myFinalAnswer = "";
    public static volatile boolean myAnswerSubmitted = false;

    // Host secret state (never sent to non-host clients)
    public static volatile int hostHudCorner = 0; // 0=Сверху-слева, 1=Снизу-справа, 2=Сверху-центр, 3=Скрыт
    public static volatile boolean showPodiumPlaques = true;
    public static volatile String secretAnswer = "";
    public static volatile String secretComment = "";
    public static volatile String secretPrompt = "";
    public static volatile String secretType = "";
    public static volatile String secretSoundId = "";
    public static volatile String secretAudioKey = "";
    public static volatile String secretAnswerAudioKey = "";
    public static volatile String secretAnswerImageKey = "";
    public static volatile String secretTheme = "";
    public static volatile int secretCorrectOption = -1;
    public static volatile List<String> secretOptions = List.of();
    public static volatile List<PackSummary> availablePacks = List.of();
    public static volatile List<FinalSecretView> finalSecrets = List.of();
    public static volatile List<String> roundNames = List.of();
    public static volatile List<String> warnings = List.of();
    public static volatile List<String> onlinePlayers = List.of();
    public static volatile List<List<String>> boardHints = List.of();

    // Auto-open tracking so Esc never re-spams the popup within the same turn
    public static volatile String dismissedTurnToken = "";
    public static volatile String lastAutoOpenedToken = "";

    // Pre-parsed hot-path caches (rebuilt only on applyPublicJson / clearAll)
    public static volatile int[][] parsedSeatCoords = new int[6][];
    public static volatile List<SlotView> rankedOccupiedSlots = List.of();
    private static volatile int cachedLocalAssignedSlot = -1;
    private static volatile boolean cachedIsLocalHost = false;
    private static volatile UUID cachedLocalUuid = null;

    // Dynamic texture caches (bounded LRU to prevent VRAM leaks over long sessions)
    private static final int MAX_CACHED_CLIENT_IMAGES = 24;
    private static final Map<String, CachedImage> IMAGE_CACHE = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CachedImage> eldest) {
            if (size() > MAX_CACHED_CLIENT_IMAGES) {
                try { eldest.getValue().texture().close(); } catch (Throwable ignored) {}
                return true;
            }
            return false;
        }
    };
    private static CachedImage whitePixel = null;

    static {
        for (int i = 0; i < 6; i++) {
            slots[i] = SlotView.empty(i);
        }
    }

    private SiGameClientState() {}

    public static float getSmoothTimerFraction() {
        return getSmoothTimerFraction(System.currentTimeMillis());
    }

    public static float getSmoothTimerFraction(long nowMs) {
        if (timerTotalMs <= 0L || timerRemMs <= 0L) return 0.0f;
        long elapsed = paused ? 0L : Math.max(0L, nowMs - timerSyncedAtMs);
        long rem = Math.max(0L, timerRemMs - elapsed);
        return Math.max(0.0f, Math.min(1.0f, (float) rem / (float) timerTotalMs));
    }

    public static int getSmoothTimerSeconds() {
        return getSmoothTimerSeconds(System.currentTimeMillis());
    }

    public static int getSmoothTimerSeconds(long nowMs) {
        if (timerRemMs <= 0L) return Math.max(0, timer);
        long elapsed = paused ? 0L : Math.max(0L, nowMs - timerSyncedAtMs);
        long rem = Math.max(0L, timerRemMs - elapsed);
        return (int) ((rem + 999L) / 1000L);
    }

    public static int getLocalSeatedSlot() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isPassenger()) return -1;
        int idx = getLocalAssignedSlot();
        if (idx >= 0 && idx < 6 && slots[idx].occupied() && slots[idx].seated()) {
            return idx;
        }
        return -1;
    }

    public static int getLocalAssignedSlot() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return -1;
        UUID me = mc.player.getUUID();
        if (!me.equals(cachedLocalUuid)) {
            recomputeLocalRoleCache(me);
        }
        return cachedLocalAssignedSlot;
    }

    public static boolean isLocalPlayerActionTurn() {
        int slot = getLocalSeatedSlot();
        if (slot < 0 || slot >= 6) return false;
        SlotView me = slots[slot];
        if (!me.occupied()) return false;
        return switch (phase) {
            case "BOARD", "CAT_ASSIGN" -> slot == pickerSlot;
            case "AUCTION_BID" -> slot == auctionTurnSlot && !me.auctionPassed();
            case "FINAL_THEMES" -> slot == finalElimTurnSlot;
            case "FINAL_WAGERS" -> me.score() > 0 && !me.wagerReady();
            case "FINAL_QUESTION" -> me.score() > 0 && !me.answerSubmitted();
            default -> false;
        };
    }

    public static boolean isAutoClosePhase() {
        return switch (phase) {
            case "IDLE", "QUESTION_READING", "QUESTION_OPEN", "ANSWER_WAIT",
                 "ANSWER_REVEAL", "FINAL_REVIEW", "PODIUM" -> true;
            default -> false;
        };
    }

    public static void dismissCurrentTurn() {
        dismissedTurnToken = turnToken;
    }

    public static final double EVENT_ZONE_RADIUS = 40.0;

    public static boolean isLocalPlayerInEventZone() {
        Minecraft mc = Minecraft.getInstance();
        ArenaView a = arena;
        if (mc.player == null || mc.level == null || a == null || !a.configured()) return false;
        if (!mc.level.dimension().location().toString().equals(a.dim())) return false;
        double cx = (a.x1() + a.x2() + 1) * 0.5;
        double cy = (a.y1() + a.y2() + 1) * 0.5;
        double cz = (a.z1() + a.z2() + 1) * 0.5;
        return mc.player.position().distanceToSqr(cx, cy, cz) <= EVENT_ZONE_RADIUS * EVENT_ZONE_RADIUS;
    }

    public static boolean isLocalHost() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || hostUuid == null || hostUuid.isBlank()) return false;
        UUID me = mc.player.getUUID();
        if (!me.equals(cachedLocalUuid)) {
            recomputeLocalRoleCache(me);
        }
        return cachedIsLocalHost;
    }

    private static void recomputeLocalRoleCache(UUID me) {
        cachedLocalUuid = me;
        cachedIsLocalHost = me != null && hostUuid != null && !hostUuid.isBlank() && me.toString().equals(hostUuid);
        int found = -1;
        if (me != null) {
            for (SlotView s : slots) {
                if (s.occupied() && me.equals(s.uuid())) {
                    found = s.index();
                    break;
                }
            }
        }
        cachedLocalAssignedSlot = found;
    }

    private static int[] parseCoordTriple(String raw) {
        if (raw == null || raw.isBlank()) return null;
        int c1 = raw.indexOf(',');
        if (c1 <= 0) return null;
        int c2 = raw.indexOf(',', c1 + 1);
        if (c2 <= c1 + 1) return null;
        try {
            return new int[]{
                    Integer.parseInt(raw.substring(0, c1).trim()),
                    Integer.parseInt(raw.substring(c1 + 1, c2).trim()),
                    Integer.parseInt(raw.substring(c2 + 1).trim())
            };
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static FinalSecretView getFinalSecret(int slot) {
        for (FinalSecretView fv : finalSecrets) {
            if (fv.slot() == slot) return fv;
        }
        return null;
    }

    public static String optionLetter(int idx) {
        return (idx >= 0 && idx < 4) ? String.valueOf((char) ('A' + idx)) : "";
    }

    public static String hostHudCornerLabel() {
        return switch (hostHudCorner) {
            case 1 -> "Снизу-справа";
            case 2 -> "Сверху-центр";
            case 3 -> "Скрыт";
            default -> "Сверху-слева";
        };
    }

    public static void cycleHostHudCorner() {
        hostHudCorner = (hostHudCorner + 1) % 4;
    }

    public static String phaseLabelRu(String p) {
        if (p == null) return "—";
        return switch (p) {
            case "IDLE" -> "ОЖИДАНИЕ";
            case "BOARD" -> "ТАБЛО";
            case "CAT_ASSIGN" -> "КОТ В МЕШКЕ";
            case "AUCTION_BID" -> "АУКЦИОН";
            case "QUESTION_READING" -> "ЧТЕНИЕ ВОПРОСА";
            case "QUESTION_OPEN" -> "КНОПКИ ОТКРЫТЫ";
            case "ANSWER_WAIT" -> "ОТВЕТ ИГРОКА";
            case "ANSWER_REVEAL" -> "ПОКАЗ ОТВЕТА";
            case "FINAL_THEMES" -> "ФИНАЛ: ТЕМЫ";
            case "FINAL_WAGERS" -> "ФИНАЛ: СТАВКИ";
            case "FINAL_QUESTION" -> "ФИНАЛ: ВОПРОС";
            case "FINAL_REVIEW" -> "ФИНАЛ: ПРОВЕРКА";
            case "PODIUM" -> "ПОДИУМ";
            default -> p;
        };
    }

    public static void applyPublicJson(String raw) {
        try {
            JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
            phase = str(o, "phase", "IDLE");
            turnToken = str(o, "turnToken", "");
            hostUuid = str(o, "hostUuid", "");
            hostName = str(o, "hostName", "");
            packTitle = str(o, "packTitle", "");
            packId = str(o, "packId", "");
            roundIndex = num(o, "roundIndex", 0);
            roundCount = num(o, "roundCount", 0);
            roundName = str(o, "roundName", "");
            isFinalRound = bool(o, "isFinalRound", false);
            pickerSlot = num(o, "pickerSlot", -1);
            targetSlot = num(o, "targetSlot", -1);
            activeBuzzerSlot = num(o, "activeBuzzerSlot", -1);
            selectedOption = num(o, "selectedOption", -1);
            auctionCurrentBid = num(o, "auctionCurrentBid", 0);
            auctionLeaderSlot = num(o, "auctionLeaderSlot", -1);
            auctionTurnSlot = num(o, "auctionTurnSlot", -1);
            finalElimTurnSlot = num(o, "finalElimTurnSlot", -1);
            questionsPlayedCount = num(o, "questionsPlayedCount", 0);
            effectivePrice = num(o, "effectivePrice", 0);
            timer = num(o, "timer", 0);
            timerMax = Math.max(1, num(o, "timerMax", 1));
            paused = bool(o, "paused", false);
            timerRemMs = o.has("timerRemMs") ? Math.max(0L, o.get("timerRemMs").getAsLong()) : timer * 1000L;
            timerTotalMs = o.has("timerTotalMs") ? Math.max(1000L, o.get("timerTotalMs").getAsLong()) : timerMax * 1000L;
            timerSyncedAtMs = System.currentTimeMillis();
            audioKey = str(o, "audioKey", "");
            audioState = str(o, "audioState", "STOPPED");
            voiceGroup = bool(o, "voiceGroup", false);
            rewardsGiven = bool(o, "rewardsGiven", false);
            lastVerdict = str(o, "lastVerdict", "");
            lastDelta = num(o, "lastDelta", 0);
            lastJudgedName = str(o, "lastJudgedName", "");

            if (o.has("arena") && o.get("arena").isJsonObject()) {
                JsonObject a = o.getAsJsonObject("arena");
                String[] btns = new String[6];
                String[] lmps = new String[6];
                String[] sts = new String[6];
                if (a.has("buttons") && a.get("buttons").isJsonArray()) {
                    JsonArray ba = a.getAsJsonArray("buttons");
                    for (int i = 0; i < Math.min(6, ba.size()); i++) btns[i] = ba.get(i).getAsString();
                }
                if (a.has("lamps") && a.get("lamps").isJsonArray()) {
                    JsonArray la = a.getAsJsonArray("lamps");
                    for (int i = 0; i < Math.min(6, la.size()); i++) lmps[i] = la.get(i).getAsString();
                }
                if (a.has("seats") && a.get("seats").isJsonArray()) {
                    JsonArray sta = a.getAsJsonArray("seats");
                    for (int i = 0; i < Math.min(6, sta.size()); i++) sts[i] = sta.get(i).getAsString();
                }
                arena = new ArenaView(
                        bool(a, "configured", false),
                        str(a, "dim", "minecraft:overworld"),
                        num(a, "x1", 0), num(a, "y1", 0), num(a, "z1", 0),
                        num(a, "x2", 0), num(a, "y2", 0), num(a, "z2", 0),
                        str(a, "facing", "south"),
                        btns, lmps, sts
                );
                int[][] seatsParsed = new int[6][];
                for (int i = 0; i < 6; i++) {
                    int[] sc = parseCoordTriple(sts[i]);
                    if (sc == null) sc = parseCoordTriple(btns[i]);
                    seatsParsed[i] = sc;
                }
                parsedSeatCoords = seatsParsed;
            }

            if (o.has("slots") && o.get("slots").isJsonArray()) {
                JsonArray sa = o.getAsJsonArray("slots");
                SlotView[] next = new SlotView[6];
                List<SlotView> ranked = new ArrayList<>(6);
                for (int i = 0; i < 6; i++) {
                    if (i < sa.size()) {
                        JsonObject so = sa.get(i).getAsJsonObject();
                        String uStr = str(so, "uuid", "");
                        UUID uuid = null;
                        if (!uStr.isBlank()) {
                            try { uuid = UUID.fromString(uStr); } catch (Throwable ignored) {}
                        }
                        next[i] = new SlotView(
                                i,
                                bool(so, "occupied", false),
                                uuid,
                                str(so, "name", ""),
                                bool(so, "bot", false),
                                num(so, "score", 0),
                                bool(so, "locked", false),
                                bool(so, "speaking", false),
                                bool(so, "seated", false),
                                bool(so, "auctionPassed", false),
                                num(so, "auctionBid", 0),
                                bool(so, "wagerReady", false),
                                bool(so, "answerSubmitted", false),
                                bool(so, "finalRevealed", false),
                                num(so, "wager", 0),
                                str(so, "finalAnswer", ""),
                                num(so, "finalJudged", 0)
                        );
                    } else {
                        next[i] = SlotView.empty(i);
                    }
                    if (next[i].occupied()) {
                        ranked.add(next[i]);
                    }
                }
                ranked.sort(Comparator.comparingInt(SlotView::score).reversed().thenComparingInt(SlotView::index));
                slots = next;
                rankedOccupiedSlots = List.copyOf(ranked);
            }
            Minecraft mcLocal = Minecraft.getInstance();
            recomputeLocalRoleCache(mcLocal != null && mcLocal.player != null ? mcLocal.player.getUUID() : null);

            if (o.has("board") && o.get("board").isJsonArray()) {
                List<BoardTheme> bt = new ArrayList<>();
                for (var el : o.getAsJsonArray("board")) {
                    JsonObject to = el.getAsJsonObject();
                    List<BoardCell> cells = new ArrayList<>();
                    if (to.has("qs") && to.get("qs").isJsonArray()) {
                        for (var qel : to.getAsJsonArray("qs")) {
                            JsonObject qo = qel.getAsJsonObject();
                            cells.add(new BoardCell(num(qo, "price", 100), bool(qo, "used", false)));
                        }
                    }
                    bt.add(new BoardTheme(str(to, "name", "Тема"), bool(to, "eliminated", false), cells));
                }
                board = bt;
            } else {
                board = List.of();
            }

            if (o.has("question") && o.get("question").isJsonObject()) {
                JsonObject qo = o.getAsJsonObject("question");
                List<String> opts = new ArrayList<>();
                if (qo.has("options") && qo.get("options").isJsonArray()) {
                    for (var el : qo.getAsJsonArray("options")) {
                        if (el.isJsonPrimitive()) opts.add(el.getAsString());
                    }
                }
                question = new QuestionView(
                        str(qo, "theme", ""),
                        num(qo, "price", 0),
                        str(qo, "type", "NORMAL"),
                        str(qo, "prompt", ""),
                        str(qo, "itemId", ""),
                        str(qo, "soundId", ""),
                        str(qo, "imageKey", ""),
                        str(qo, "audioKey", ""),
                        str(qo, "answer", ""),
                        str(qo, "comment", ""),
                        str(qo, "answerImageKey", ""),
                        str(qo, "answerAudioKey", ""),
                        num(qo, "catMinPrice", 100),
                        num(qo, "catMaxPrice", 500),
                        num(qo, "catStep", 100),
                        List.copyOf(opts),
                        num(qo, "correctOption", -1)
                );
            } else {
                question = null;
            }
        } catch (Throwable ignored) {
        }
    }

    public static void applyPlayerPrivateJson(String raw) {
        try {
            JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
            mySlot = num(o, "slot", -1);
            myWager = num(o, "myWager", 0);
            myWagerLocked = bool(o, "myWagerLocked", false);
            myFinalAnswer = str(o, "myFinalAnswer", "");
            myAnswerSubmitted = bool(o, "myAnswerSubmitted", false);
        } catch (Throwable ignored) {}
    }

    public static void applyHostSecretJson(String raw) {
        try {
            JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
            secretAnswer = str(o, "answer", "");
            secretComment = str(o, "comment", "");
            secretPrompt = str(o, "prompt", "");
            secretType = str(o, "type", "");
            secretSoundId = str(o, "soundId", "");
            secretAudioKey = str(o, "audioKey", "");
            secretAnswerAudioKey = str(o, "answerAudioKey", "");
            secretAnswerImageKey = str(o, "answerImageKey", "");
            secretTheme = str(o, "theme", "");
            secretCorrectOption = num(o, "correctOption", -1);
            List<String> sOpts = new ArrayList<>();
            if (o.has("options") && o.get("options").isJsonArray()) {
                for (var el : o.getAsJsonArray("options")) {
                    if (el.isJsonPrimitive()) sOpts.add(el.getAsString());
                }
            }
            secretOptions = List.copyOf(sOpts);

            List<FinalSecretView> fList = new ArrayList<>();
            if (o.has("finalSlots") && o.get("finalSlots").isJsonArray()) {
                for (var el : o.getAsJsonArray("finalSlots")) {
                    JsonObject fo = el.getAsJsonObject();
                    fList.add(new FinalSecretView(
                            num(fo, "slot", -1),
                            num(fo, "wager", 0),
                            bool(fo, "wagerReady", false),
                            str(fo, "finalAnswer", ""),
                            bool(fo, "answerSubmitted", false),
                            bool(fo, "finalRevealed", false),
                            num(fo, "finalJudged", 0)
                    ));
                }
            }
            finalSecrets = fList;

            List<PackSummary> pList = new ArrayList<>();
            if (o.has("packs") && o.get("packs").isJsonArray()) {
                for (var el : o.getAsJsonArray("packs")) {
                    JsonObject po = el.getAsJsonObject();
                    pList.add(new PackSummary(
                            str(po, "id", ""),
                            str(po, "title", ""),
                            str(po, "author", ""),
                            str(po, "sourceType", "json"),
                            num(po, "rounds", 0),
                            num(po, "questions", 0),
                            num(po, "images", 0),
                            num(po, "audios", 0),
                            num(po, "skipped", 0)
                    ));
                }
            }
            availablePacks = pList;

            List<String> rn = new ArrayList<>();
            if (o.has("roundNames") && o.get("roundNames").isJsonArray()) {
                for (var el : o.getAsJsonArray("roundNames")) rn.add(el.getAsString());
            }
            roundNames = rn;

            List<String> warn = new ArrayList<>();
            if (o.has("warnings") && o.get("warnings").isJsonArray()) {
                for (var el : o.getAsJsonArray("warnings")) warn.add(el.getAsString());
            }
            warnings = warn;

            List<String> onl = new ArrayList<>();
            if (o.has("onlinePlayers") && o.get("onlinePlayers").isJsonArray()) {
                for (var el : o.getAsJsonArray("onlinePlayers")) onl.add(el.getAsString());
            }
            onlinePlayers = onl;

            List<List<String>> hints = new ArrayList<>();
            if (o.has("boardHints") && o.get("boardHints").isJsonArray()) {
                for (var rowEl : o.getAsJsonArray("boardHints")) {
                    List<String> row = new ArrayList<>();
                    for (var cel : rowEl.getAsJsonArray()) row.add(cel.getAsString());
                    hints.add(row);
                }
            }
            boardHints = hints;
        } catch (Throwable ignored) {
        }
    }

    public static void putImage(String key, byte[] pngBytes) {
        if (key == null || key.isBlank() || pngBytes == null || pngBytes.length == 0) return;
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(pngBytes));
            DynamicTexture tex = new DynamicTexture(img);
            String safePath = "qimg_" + Integer.toHexString(key.hashCode());
            ResourceLocation rl = Minecraft.getInstance().getTextureManager().register("exodus_sigame_" + safePath, tex);
            CachedImage old;
            synchronized (IMAGE_CACHE) {
                old = IMAGE_CACHE.put(key, new CachedImage(rl, tex, img.getWidth(), img.getHeight()));
            }
            if (old != null) {
                old.texture().close();
            }
        } catch (Throwable ignored) {
        }
    }

    public static CachedImage getImage(String key) {
        if (key == null || key.isBlank()) return null;
        synchronized (IMAGE_CACHE) {
            return IMAGE_CACHE.get(key);
        }
    }

    public static ResourceLocation getWhitePixelTexture() {
        if (whitePixel == null) {
            NativeImage img = new NativeImage(1, 1, true);
            img.setPixelRGBA(0, 0, 0xFFFFFFFF);
            DynamicTexture tex = new DynamicTexture(img);
            ResourceLocation rl = Minecraft.getInstance().getTextureManager().register("exodus_sigame_white", tex);
            whitePixel = new CachedImage(rl, tex, 1, 1);
        }
        return whitePixel.textureId();
    }

    public static void clearAll() {
        phase = "IDLE";
        turnToken = "";
        dismissedTurnToken = "";
        lastAutoOpenedToken = "";
        hostUuid = "";
        hostName = "";
        arena = ArenaView.EMPTY;
        board = List.of();
        question = null;
        secretAnswer = "";
        secretComment = "";
        secretAudioKey = "";
        secretAnswerAudioKey = "";
        secretAnswerImageKey = "";
        secretCorrectOption = -1;
        secretOptions = List.of();
        selectedOption = -1;
        finalSecrets = List.of();
        mySlot = -1;
        myWager = 0;
        myWagerLocked = false;
        myFinalAnswer = "";
        myAnswerSubmitted = false;
        audioKey = "";
        audioState = "STOPPED";
        paused = false;
        timer = 0;
        timerRemMs = 0L;
        timerTotalMs = 1000L;
        SlotView[] fresh = new SlotView[6];
        for (int i = 0; i < 6; i++) {
            fresh[i] = SlotView.empty(i);
        }
        slots = fresh;
        parsedSeatCoords = new int[6][];
        rankedOccupiedSlots = List.of();
        cachedLocalAssignedSlot = -1;
        cachedIsLocalHost = false;
        cachedLocalUuid = null;
        synchronized (IMAGE_CACHE) {
            for (CachedImage ci : IMAGE_CACHE.values()) {
                try { ci.texture().close(); } catch (Throwable ignored) {}
            }
            IMAGE_CACHE.clear();
        }
        WebcamBridge.clearCaches();
        SiGameWallRenderer.clearRenderCaches();
        SiGameAudioPlayer.cleanupAll();
    }

    private static String str(JsonObject o, String k, String def) {
        return (o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsString() : def;
    }

    private static int num(JsonObject o, String k, int def) {
        try {
            return (o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsInt() : def;
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static boolean bool(JsonObject o, String k, boolean def) {
        try {
            return (o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsBoolean() : def;
        } catch (Throwable ignored) {
            return def;
        }
    }
}
