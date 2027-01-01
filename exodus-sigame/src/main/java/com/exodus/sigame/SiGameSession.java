package com.exodus.sigame;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SiGameSession {
    public static final int MAX_SLOTS = 6;
    private static final int OPEN_SECONDS = 20;
    private static final int REBOUND_SECONDS = 12;
    private static final int ANSWER_SECONDS = 15;
    private static final int FINAL_ANSWER_SECONDS = 40;
    private static final long FALSE_START_MS = 1500L;
    private static final long SPEAKING_HOLD_MS = 400L;

    public enum Phase {
        IDLE,
        BOARD,
        CAT_ASSIGN,
        AUCTION_BID,
        QUESTION_READING,
        QUESTION_OPEN,
        ANSWER_WAIT,
        ANSWER_REVEAL,
        FINAL_THEMES,
        FINAL_WAGERS,
        FINAL_QUESTION,
        FINAL_REVIEW,
        PODIUM
    }

    public static final class SlotState {
        public final int index;
        public UUID playerUuid;
        public String displayName = "";
        public boolean isBot = false;
        public int score = 0;
        public boolean lockedOut = false;
        public long falseStartUntilMs = 0L;
        public boolean auctionPassed = false;
        public int auctionBid = 0;
        public int finalWager = 0;
        public boolean finalWagerLocked = false;
        public String finalAnswer = "";
        public boolean finalAnswerSubmitted = false;
        public boolean finalRevealed = false;
        public int finalJudged = 0; // 0=pending, 1=correct, -1=wrong
        public boolean speaking = false;
        public long speakingUntilMs = 0L;
        public long lastBuzzMs = 0L;
        public boolean seated = false;

        public SlotState(int index) {
            this.index = index;
        }

        public boolean isOccupied() {
            return playerUuid != null && !displayName.isBlank();
        }

        public void clear() {
            playerUuid = null;
            displayName = "";
            isBot = false;
            score = 0;
            lockedOut = false;
            falseStartUntilMs = 0L;
            auctionPassed = false;
            auctionBid = 0;
            finalWager = 0;
            finalWagerLocked = false;
            finalAnswer = "";
            finalAnswerSubmitted = false;
            finalRevealed = false;
            finalJudged = 0;
            speaking = false;
            speakingUntilMs = 0L;
            lastBuzzMs = 0L;
            seated = false;
        }
    }

    public record SoundCue(String soundId, float volume, float pitch) {}

    public static final class TickResult {
        public boolean stateChanged = false;
        public final List<SoundCue> sounds = new ArrayList<>();
        public String notice = "";
        public String audioCommand = ""; // "", "PLAY", "PAUSE", "RESUME", "STOP"
        public String audioKey = "";
    }

    private final SlotState[] slots = new SlotState[MAX_SLOTS];
    private final Map<UUID, Integer> scoreByPlayer = new ConcurrentHashMap<>();
    private UUID hostUuid = null;
    private String hostName = "";

    private SiGamePack.Pack activePack = null;
    private int roundIndex = 0;
    private Phase phase = Phase.IDLE;
    private final Set<String> usedCells = new HashSet<>(); // "r:t:q"
    private final Set<Integer> eliminatedFinalThemes = new HashSet<>();

    private int curThemeIdx = -1;
    private int curQuestionIdx = -1;
    private SiGamePack.Question activeQuestion = null;
    private int effectivePrice = 0;
    private int pickerSlot = -1;
    private int targetSlot = -1; // Cat / Auction / active buzzer slot
    private int activeBuzzerSlot = -1;

    private int auctionCurrentBid = 0;
    private int auctionLeaderSlot = -1;
    private int auctionTurnSlot = -1;
    private int finalElimTurnSlot = -1;
    private int selectedOptionIdx = -1;
    private int questionsPlayedCount = 0;

    private String lastVerdict = ""; // "correct", "wrong", "timeout", "skip"
    private int lastDelta = 0;
    private String lastJudgedName = "";

    private int timerSeconds = 0;
    private int timerMaxSeconds = 1;
    private long timerEndMs = 0L;
    private long timerTotalMs = 1000L;
    private long lastTimerBroadcastMs = 0L;
    private boolean paused = false;
    private long pausedTimerRemMs = 0L;

    private String activeAudioKey = "";
    private String audioState = "STOPPED"; // "STOPPED", "PLAYING", "PAUSED"
    private String lastSentImageKey = "";
    private String lastSentAnswerImageKey = "";
    private String lastSentAudioKey = "";

    private boolean voiceGroupEnabled = false;
    private boolean rewardsGiven = false;
    private long version = 1L;
    private int turnNonce = 0;

    public SiGameSession() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            slots[i] = new SlotState(i);
        }
    }

    public SlotState getSlot(int index) {
        if (index < 0 || index >= MAX_SLOTS) return null;
        return slots[index];
    }

    public SlotState[] getSlots() {
        return slots;
    }

    public UUID getHostUuid() { return hostUuid; }
    public String getHostName() { return hostName; }
    public void setHost(UUID uuid, String name) {
        this.hostUuid = uuid;
        this.hostName = name == null ? "" : name;
        touch();
    }

    public boolean isHost(UUID uuid) {
        return uuid != null && uuid.equals(hostUuid);
    }

    public Phase getPhase() { return phase; }
    public SiGamePack.Pack getActivePack() { return activePack; }
    public int getRoundIndex() { return roundIndex; }
    public int getActiveBuzzerSlot() { return activeBuzzerSlot; }
    public int getTargetSlot() { return targetSlot; }
    public int getPickerSlot() { return pickerSlot; }
    public int getAuctionCurrentBid() { return auctionCurrentBid; }
    public int getAuctionLeaderSlot() { return auctionLeaderSlot; }
    public int getAuctionTurnSlot() { return auctionTurnSlot; }
    public int getFinalElimTurnSlot() { return finalElimTurnSlot; }
    public int getSelectedOptionIdx() { return selectedOptionIdx; }
    public int getQuestionsPlayedCount() { return questionsPlayedCount; }
    public int getEffectivePrice() { return effectivePrice; }
    public SiGamePack.Question getActiveQuestion() { return activeQuestion; }
    public int getTimerSeconds() { return timerSeconds; }
    public boolean isPaused() { return paused; }
    public String getActiveAudioKey() { return activeAudioKey; }
    public String getAudioState() { return audioState; }
    public boolean isVoiceGroupEnabled() { return voiceGroupEnabled; }
    public void setVoiceGroupEnabled(boolean enabled) { this.voiceGroupEnabled = enabled; touch(); }
    public boolean isRewardsGiven() { return rewardsGiven; }
    public void markRewardsGiven() { this.rewardsGiven = true; touch(); }
    public long getVersion() { return version; }
    public boolean hasActiveTimer() { return !paused && timerEndMs > 0L; }
    public String getLastSentImageKey() { return lastSentImageKey; }
    public void setLastSentImageKey(String k) { this.lastSentImageKey = k == null ? "" : k; }
    public String getLastSentAnswerImageKey() { return lastSentAnswerImageKey; }
    public void setLastSentAnswerImageKey(String k) { this.lastSentAnswerImageKey = k == null ? "" : k; }
    public String getLastSentAudioKey() { return lastSentAudioKey; }
    public void setLastSentAudioKey(String k) { this.lastSentAudioKey = k == null ? "" : k; }

    private void touch() {
        version++;
    }

    private void bumpTurn() {
        turnNonce++;
    }

    public void setPack(SiGamePack.Pack pack) {
        this.activePack = pack;
        touch();
    }

    public boolean assignPlayer(int slotIdx, UUID uuid, String name, boolean isBot) {
        SlotState s = getSlot(slotIdx);
        if (s == null || uuid == null || name == null || name.isBlank()) return false;
        boolean sameSlotSamePlayer = uuid.equals(s.playerUuid);
        if (!isBot) {
            for (SlotState other : slots) {
                if (other.index != slotIdx && uuid.equals(other.playerUuid)) {
                    scoreByPlayer.put(uuid, other.score);
                    other.clear();
                }
            }
        }
        int nextScore;
        if (sameSlotSamePlayer) {
            nextScore = s.score;
        } else if (!isBot && scoreByPlayer.containsKey(uuid)) {
            nextScore = scoreByPlayer.get(uuid);
        } else {
            nextScore = 0;
        }
        s.playerUuid = uuid;
        s.displayName = name;
        s.isBot = isBot;
        s.score = nextScore;
        s.lockedOut = false;
        s.finalJudged = 0;
        if (!isBot) {
            scoreByPlayer.put(uuid, nextScore);
        }
        if (pickerSlot < 0) pickerSlot = slotIdx;
        touch();
        return true;
    }

    public void setPickerSlot(int slotIdx) {
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return;
        this.pickerSlot = slotIdx;
        bumpTurn();
        touch();
    }

    public void setScore(int slotIdx, int newScore) {
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return;
        s.score = newScore;
        if (!s.isBot && s.playerUuid != null) {
            scoreByPlayer.put(s.playerUuid, s.score);
        }
        touch();
    }

    public boolean addBot(int slotIdx, String name) {
        String finalName = (name == null || name.isBlank()) ? ("Бот-" + (slotIdx + 1)) : name.trim();
        UUID botUuid = UUID.nameUUIDFromBytes(("exodus_sigame_bot:" + slotIdx + ":" + finalName).getBytes(StandardCharsets.UTF_8));
        return assignPlayer(slotIdx, botUuid, finalName, true);
    }

    public boolean clearSlot(int slotIdx) {
        SlotState s = getSlot(slotIdx);
        if (s == null) return false;
        s.clear();
        if (activeBuzzerSlot == slotIdx) activeBuzzerSlot = -1;
        if (targetSlot == slotIdx) targetSlot = -1;
        if (pickerSlot == slotIdx) pickerSlot = firstOccupiedSlot();
        if (auctionLeaderSlot == slotIdx) auctionLeaderSlot = -1;
        if (auctionTurnSlot == slotIdx) auctionTurnSlot = nextAuctionBidder(slotIdx);
        if (finalElimTurnSlot == slotIdx) finalElimTurnSlot = nextFinalElimSlot(slotIdx);
        touch();
        return true;
    }

    public int findSlotByPlayer(UUID uuid) {
        if (uuid == null) return -1;
        for (SlotState s : slots) {
            if (uuid.equals(s.playerUuid)) return s.index;
        }
        return -1;
    }

    public int countOccupiedSlots() {
        int c = 0;
        for (SlotState s : slots) if (s.isOccupied()) c++;
        return c;
    }

    public void adjustScore(int slotIdx, int delta) {
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return;
        s.score += delta;
        if (!s.isBot && s.playerUuid != null) {
            scoreByPlayer.put(s.playerUuid, s.score);
        }
        touch();
    }

    public void setSlotSeated(int slotIdx, boolean isSeated) {
        SlotState s = getSlot(slotIdx);
        if (s == null || s.seated == isSeated) return;
        s.seated = isSeated;
        touch();
    }

    public boolean updateSpeaking(UUID uuid, boolean isSpeaking, long nowMs) {
        if (uuid == null) return false;
        for (SlotState s : slots) {
            if (uuid.equals(s.playerUuid)) {
                boolean was = s.speaking;
                if (isSpeaking) {
                    s.speaking = true;
                    s.speakingUntilMs = nowMs + SPEAKING_HOLD_MS;
                } else {
                    s.speaking = false;
                    s.speakingUntilMs = 0L;
                }
                if (was != s.speaking) {
                    touch();
                    return true;
                }
            }
        }
        return false;
    }

    public boolean startGame(SiGamePack.Pack pack) {
        if (pack != null) this.activePack = pack;
        if (this.activePack == null || this.activePack.rounds().isEmpty()) return false;

        this.roundIndex = 0;
        this.usedCells.clear();
        this.eliminatedFinalThemes.clear();
        this.scoreByPlayer.clear();
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        this.curThemeIdx = -1;
        this.curQuestionIdx = -1;
        this.activeQuestion = null;
        this.effectivePrice = 0;
        this.targetSlot = -1;
        this.activeBuzzerSlot = -1;
        this.auctionCurrentBid = 0;
        this.auctionLeaderSlot = -1;
        this.auctionTurnSlot = -1;
        this.finalElimTurnSlot = -1;
        this.selectedOptionIdx = -1;
        this.questionsPlayedCount = 0;
        this.lastVerdict = "";
        this.lastDelta = 0;
        this.lastJudgedName = "";
        this.rewardsGiven = false;
        clearTimer();
        stopAudioState();
        this.lastSentImageKey = "";
        this.lastSentAnswerImageKey = "";
        this.lastSentAudioKey = "";

        int firstOccupied = -1;
        for (SlotState s : slots) {
            s.score = 0;
            s.lockedOut = false;
            s.falseStartUntilMs = 0L;
            s.auctionPassed = false;
            s.auctionBid = 0;
            s.finalWager = 0;
            s.finalWagerLocked = false;
            s.finalAnswer = "";
            s.finalAnswerSubmitted = false;
            s.finalRevealed = false;
            s.finalJudged = 0;
            if (firstOccupied < 0 && s.isOccupied()) firstOccupied = s.index;
        }
        this.pickerSlot = firstOccupied;

        enterCurrentRound();
        bumpTurn();
        touch();
        return true;
    }

    public TickResult resetToIdle() {
        TickResult res = new TickResult();
        this.phase = Phase.IDLE;
        this.curThemeIdx = -1;
        this.curQuestionIdx = -1;
        this.activeQuestion = null;
        this.effectivePrice = 0;
        this.targetSlot = -1;
        this.activeBuzzerSlot = -1;
        this.auctionCurrentBid = 0;
        this.auctionLeaderSlot = -1;
        this.auctionTurnSlot = -1;
        this.finalElimTurnSlot = -1;
        this.selectedOptionIdx = -1;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        this.lastVerdict = "";
        this.lastSentImageKey = "";
        this.lastSentAnswerImageKey = "";
        if (!"STOPPED".equals(audioState) || !activeAudioKey.isEmpty()) {
            stopAudioState();
            res.audioCommand = "STOP";
        }
        for (SlotState s : slots) {
            s.lockedOut = false;
            s.falseStartUntilMs = 0L;
            s.auctionPassed = false;
            s.auctionBid = 0;
            s.finalJudged = 0;
            s.finalAnswer = "";
            s.finalAnswerSubmitted = false;
            s.finalRevealed = false;
            s.finalWagerLocked = false;
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult switchRound(int idx) {
        TickResult res = new TickResult();
        if (activePack == null || idx < 0 || idx >= activePack.rounds().size()) return res;
        this.roundIndex = idx;
        this.curThemeIdx = -1;
        this.curQuestionIdx = -1;
        this.activeQuestion = null;
        this.activeBuzzerSlot = -1;
        this.targetSlot = -1;
        this.auctionCurrentBid = 0;
        this.auctionLeaderSlot = -1;
        this.auctionTurnSlot = -1;
        this.selectedOptionIdx = -1;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        if (!"STOPPED".equals(audioState) || !activeAudioKey.isEmpty()) {
            stopAudioState();
            res.audioCommand = "STOP";
        }
        this.eliminatedFinalThemes.clear();
        enterCurrentRound();
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    private void enterCurrentRound() {
        SiGamePack.Round r = getCurrentRound();
        if (r == null) {
            phase = Phase.PODIUM;
            return;
        }
        if (r.isFinal()) {
            phase = Phase.FINAL_THEMES;
            this.finalElimTurnSlot = pickLowestEligibleFinalSlot();
            for (SlotState s : slots) {
                s.finalJudged = 0;
                s.finalWager = 0;
                s.finalWagerLocked = false;
                s.finalAnswer = "";
                s.finalAnswerSubmitted = false;
                s.finalRevealed = false;
            }
        } else {
            phase = Phase.BOARD;
            if (pickerSlot < 0 || getSlot(pickerSlot) == null || !getSlot(pickerSlot).isOccupied()) {
                pickerSlot = firstOccupiedSlot();
            }
        }
    }

    public SiGamePack.Round getCurrentRound() {
        if (activePack == null || roundIndex < 0 || roundIndex >= activePack.rounds().size()) return null;
        return activePack.rounds().get(roundIndex);
    }

    private String cellKey(int r, int t, int q) {
        return r + ":" + t + ":" + q;
    }

    public boolean isCellUsed(int t, int q) {
        return usedCells.contains(cellKey(roundIndex, t, q));
    }

    public TickResult playerPickCell(int slotIdx, int themeIdx, int qIdx, long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.BOARD) {
            res.notice = "Сейчас нельзя выбрать вопрос.";
            return res;
        }
        if (slotIdx < 0 || slotIdx != pickerSlot) {
            res.notice = "Сейчас выбирает другой игрок.";
            return res;
        }
        return selectQuestion(themeIdx, qIdx, nowMs);
    }

    public TickResult selectQuestion(int themeIdx, int qIdx, long nowMs) {
        TickResult res = new TickResult();
        SiGamePack.Round r = getCurrentRound();
        if (r == null || r.isFinal()) return res;
        if (themeIdx < 0 || themeIdx >= r.themes().size()) return res;
        SiGamePack.Theme theme = r.themes().get(themeIdx);
        if (qIdx < 0 || qIdx >= theme.questions().size()) return res;
        if (isCellUsed(themeIdx, qIdx)) return res;

        usedCells.add(cellKey(roundIndex, themeIdx, qIdx));
        this.curThemeIdx = themeIdx;
        this.curQuestionIdx = qIdx;
        this.activeQuestion = theme.questions().get(qIdx);
        this.effectivePrice = activeQuestion.price();
        this.activeBuzzerSlot = -1;
        this.targetSlot = -1;
        this.selectedOptionIdx = -1;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        this.lastVerdict = "";
        this.lastDelta = 0;
        this.lastJudgedName = "";
        this.lastSentImageKey = "";
        this.lastSentAnswerImageKey = "";
        stopAudioState();
        res.audioCommand = "STOP";
        for (SlotState s : slots) {
            s.lockedOut = false;
            s.falseStartUntilMs = 0L;
            s.auctionPassed = false;
            s.auctionBid = 0;
        }

        if (activeQuestion.type() == SiGamePack.QuestionType.CAT_IN_BAG) {
            this.phase = Phase.CAT_ASSIGN;
            this.effectivePrice = activeQuestion.catMinPrice() > 0 ? activeQuestion.catMinPrice() : activeQuestion.price();
            this.targetSlot = pickerSlot >= 0 ? pickerSlot : firstOccupiedSlot();
            res.sounds.add(new SoundCue("minecraft:entity.cat.ambient", 1.0f, 1.0f));
        } else if (activeQuestion.type() == SiGamePack.QuestionType.AUCTION) {
            this.phase = Phase.AUCTION_BID;
            int opener = (pickerSlot >= 0 && getSlot(pickerSlot) != null && getSlot(pickerSlot).isOccupied())
                    ? pickerSlot : firstOccupiedSlot();
            this.targetSlot = opener;
            this.auctionLeaderSlot = opener;
            this.auctionCurrentBid = Math.max(100, activeQuestion.price());
            if (opener >= 0) {
                slots[opener].auctionBid = this.auctionCurrentBid;
            }
            this.auctionTurnSlot = nextAuctionBidder(opener);
            if (this.auctionTurnSlot < 0) {
                this.auctionTurnSlot = opener;
            }
            res.sounds.add(new SoundCue("minecraft:block.bell.use", 1.0f, 1.2f));
        } else {
            this.phase = Phase.QUESTION_READING;
            clearTimer();
            this.timerMaxSeconds = OPEN_SECONDS;
            if (!activeQuestion.audioKey().isBlank()) {
                this.activeAudioKey = activeQuestion.audioKey();
                this.audioState = "PLAYING";
                res.audioCommand = "PLAY";
                res.audioKey = this.activeAudioKey;
            } else if (!activeQuestion.soundId().isBlank()) {
                res.sounds.add(new SoundCue(activeQuestion.soundId(), 1.0f, 1.0f));
            } else {
                res.sounds.add(new SoundCue("minecraft:block.note_block.pling", 0.7f, 1.3f));
            }
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult playerCatPass(int slotIdx, int targetSlotIdx, int price, long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.CAT_ASSIGN || activeQuestion == null) return res;
        if (slotIdx < 0 || slotIdx != pickerSlot) {
            res.notice = "Кота в мешке передаёт только выбравший клетку игрок.";
            return res;
        }
        SlotState target = getSlot(targetSlotIdx);
        if (target == null || !target.isOccupied()) {
            res.notice = "Выбери занятую трибуну!";
            return res;
        }
        if (countOccupiedSlots() >= 2 && targetSlotIdx == slotIdx) {
            res.notice = "Кота в мешке нужно отдать другому игроку!";
            return res;
        }
        int minP = Math.max(100, activeQuestion.catMinPrice());
        int maxP = Math.max(minP, activeQuestion.catMaxPrice());
        int clamped = (maxP > minP) ? Math.max(minP, Math.min(maxP, price)) : minP;
        return confirmCatAssign(targetSlotIdx, clamped, nowMs);
    }

    public TickResult confirmCatAssign(int slotIdx, int price, long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.CAT_ASSIGN || activeQuestion == null) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;

        this.targetSlot = slotIdx;
        this.activeBuzzerSlot = slotIdx;
        this.effectivePrice = Math.max(100, price);
        this.phase = Phase.ANSWER_WAIT;
        startTimer(ANSWER_SECONDS, nowMs);
        if (!activeQuestion.audioKey().isBlank()) {
            this.activeAudioKey = activeQuestion.audioKey();
            this.audioState = "PLAYING";
            res.audioCommand = "PLAY";
            res.audioKey = this.activeAudioKey;
        } else if (!activeQuestion.soundId().isBlank()) {
            res.sounds.add(new SoundCue(activeQuestion.soundId(), 1.0f, 1.0f));
        } else {
            res.sounds.add(new SoundCue("minecraft:entity.experience_orb.pickup", 0.9f, 1.1f));
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public int getAuctionMaxBidForSlot(int slotIdx) {
        SlotState s = getSlot(slotIdx);
        if (s == null || activeQuestion == null) return 0;
        return Math.max(s.score, activeQuestion.price());
    }

    private int nextAuctionBidder(int fromSlot) {
        if (activeQuestion == null) return -1;
        int start = fromSlot < 0 ? 0 : fromSlot;
        for (int step = 1; step <= MAX_SLOTS; step++) {
            int idx = (start + step) % MAX_SLOTS;
            SlotState s = slots[idx];
            if (!s.isOccupied() || s.auctionPassed || idx == auctionLeaderSlot) continue;
            if (getAuctionMaxBidForSlot(idx) > auctionCurrentBid) {
                return idx;
            }
        }
        return -1;
    }

    public TickResult playerAuctionBid(int slotIdx, int bid, long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.AUCTION_BID || activeQuestion == null) return res;
        if (slotIdx < 0 || slotIdx != auctionTurnSlot) {
            res.notice = "Сейчас очередь ставки другого игрока.";
            return res;
        }
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;

        int maxBid = getAuctionMaxBidForSlot(slotIdx);
        if (bid <= auctionCurrentBid || bid > maxBid) {
            res.notice = "Ставка должна быть выше " + auctionCurrentBid + " и не больше " + maxBid + ".";
            return res;
        }
        // Require +100 step unless player goes all-in
        if (bid < auctionCurrentBid + 100 && bid != maxBid) {
            res.notice = "Минимальное повышение: +100 (или ВА-БАНК: " + maxBid + ").";
            return res;
        }

        this.auctionCurrentBid = bid;
        this.auctionLeaderSlot = slotIdx;
        this.targetSlot = slotIdx;
        s.auctionBid = bid;
        res.sounds.add(new SoundCue("minecraft:block.note_block.pling", 0.7f, 1.4f));

        int next = nextAuctionBidder(slotIdx);
        if (next < 0 || next == auctionLeaderSlot) {
            TickResult won = confirmAuctionBid(auctionLeaderSlot, auctionCurrentBid, nowMs);
            won.notice = s.displayName + " забирает аукцион за " + auctionCurrentBid + "!";
            return won;
        }
        this.auctionTurnSlot = next;
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult playerAuctionPass(int slotIdx, long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.AUCTION_BID || activeQuestion == null) return res;
        if (slotIdx < 0 || slotIdx != auctionTurnSlot) {
            res.notice = "Сейчас очередь другого игрока.";
            return res;
        }
        if (slotIdx == auctionLeaderSlot) {
            // Only leader left? Confirm their bid automatically.
            if (nextAuctionBidder(slotIdx) < 0) {
                return confirmAuctionBid(auctionLeaderSlot, auctionCurrentBid, nowMs);
            }
            res.notice = "Лидер торгов не может спасовать!";
            return res;
        }
        SlotState s = getSlot(slotIdx);
        if (s != null) {
            s.auctionPassed = true;
        }
        res.sounds.add(new SoundCue("minecraft:block.note_block.snare", 0.5f, 0.8f));

        int next = nextAuctionBidder(slotIdx);
        if (next < 0 || next == auctionLeaderSlot) {
            if (auctionLeaderSlot >= 0) {
                TickResult won = confirmAuctionBid(auctionLeaderSlot, auctionCurrentBid, nowMs);
                won.notice = slots[auctionLeaderSlot].displayName + " забирает аукцион за " + auctionCurrentBid + "!";
                return won;
            }
        }
        this.auctionTurnSlot = next;
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult confirmAuctionBid(int slotIdx, int bid, long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.AUCTION_BID || activeQuestion == null) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;

        this.targetSlot = slotIdx;
        this.activeBuzzerSlot = slotIdx;
        this.auctionLeaderSlot = slotIdx;
        this.auctionCurrentBid = Math.max(100, bid);
        this.effectivePrice = this.auctionCurrentBid;
        this.phase = Phase.ANSWER_WAIT;
        startTimer(ANSWER_SECONDS, nowMs);
        if (!activeQuestion.audioKey().isBlank()) {
            this.activeAudioKey = activeQuestion.audioKey();
            this.audioState = "PLAYING";
            res.audioCommand = "PLAY";
            res.audioKey = this.activeAudioKey;
        } else if (!activeQuestion.soundId().isBlank()) {
            res.sounds.add(new SoundCue(activeQuestion.soundId(), 1.0f, 1.0f));
        } else {
            res.sounds.add(new SoundCue("minecraft:block.bell.use", 1.0f, 1.0f));
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult toggleBuzzers(long nowMs) {
        TickResult res = new TickResult();
        if (phase == Phase.QUESTION_READING) {
            phase = Phase.QUESTION_OPEN;
            startTimer(OPEN_SECONDS, nowMs);
            res.sounds.add(new SoundCue("minecraft:block.note_block.bit", 0.8f, 1.6f));
            res.stateChanged = true;
            touch();
        } else if (phase == Phase.QUESTION_OPEN) {
            phase = Phase.QUESTION_READING;
            clearTimer();
            res.stateChanged = true;
            touch();
        }
        return res;
    }

    public TickResult onSlotBuzz(int slotIdx, long nowMs) {
        TickResult res = new TickResult();
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;

        if (phase == Phase.QUESTION_READING) {
            s.falseStartUntilMs = nowMs + FALSE_START_MS;
            res.sounds.add(new SoundCue("minecraft:block.note_block.bass", 0.7f, 0.6f));
            res.notice = "Фальстарт! " + s.displayName + " нажал слишком рано (пауза 1.5с).";
            res.stateChanged = true;
            touch();
            return res;
        }
        if (phase != Phase.QUESTION_OPEN) return res;
        if (s.lockedOut) return res;
        if (nowMs < s.falseStartUntilMs) return res;

        this.activeBuzzerSlot = slotIdx;
        s.lastBuzzMs = nowMs;
        this.phase = Phase.ANSWER_WAIT;
        startTimer(ANSWER_SECONDS, nowMs);
        // Auto-pause audio when a player buzzes in!
        if ("PLAYING".equals(audioState) && !activeAudioKey.isBlank()) {
            audioState = "PAUSED";
            res.audioCommand = "PAUSE";
            res.audioKey = activeAudioKey;
        }
        res.sounds.add(new SoundCue("minecraft:block.bell.use", 1.0f, 1.5f));
        res.notice = s.displayName + " нажал кнопку!";
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult playerSelectOption(int slotIdx, int optionIdx, long nowMs) {
        TickResult res = new TickResult();
        if (activeQuestion == null || activeQuestion.options().isEmpty()) return res;
        if (optionIdx < 0 || optionIdx >= activeQuestion.options().size()) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;

        String letter = String.valueOf((char) ('A' + optionIdx));
        if (phase == Phase.QUESTION_OPEN) {
            TickResult buzzRes = onSlotBuzz(slotIdx, nowMs);
            if (phase == Phase.ANSWER_WAIT && activeBuzzerSlot == slotIdx) {
                this.selectedOptionIdx = optionIdx;
                buzzRes.notice = s.displayName + " выбрал [" + letter + "]!";
                buzzRes.stateChanged = true;
                touch();
            }
            return buzzRes;
        }
        if (phase == Phase.ANSWER_WAIT && activeBuzzerSlot == slotIdx) {
            this.selectedOptionIdx = optionIdx;
            res.sounds.add(new SoundCue("minecraft:ui.button.click", 0.7f, 1.2f));
            res.notice = s.displayName + " выбрал [" + letter + "]!";
            res.stateChanged = true;
            touch();
        }
        return res;
    }

    public TickResult judgeCorrect(long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.ANSWER_WAIT || activeBuzzerSlot < 0) return res;
        SlotState s = getSlot(activeBuzzerSlot);
        if (s == null) return res;

        s.score += effectivePrice;
        if (!s.isBot && s.playerUuid != null) scoreByPlayer.put(s.playerUuid, s.score);
        this.pickerSlot = s.index;
        this.lastVerdict = "correct";
        this.lastDelta = effectivePrice;
        this.lastJudgedName = s.displayName;
        this.phase = Phase.ANSWER_REVEAL;
        this.questionsPlayedCount++;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        applyRevealAudio(res);
        res.sounds.add(new SoundCue("minecraft:entity.player.levelup", 0.9f, 1.25f));
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult judgeWrong(long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.ANSWER_WAIT || activeBuzzerSlot < 0) return res;
        SlotState s = getSlot(activeBuzzerSlot);
        if (s == null) return res;

        boolean isNoRisk = activeQuestion != null && activeQuestion.type() == SiGamePack.QuestionType.NO_RISK;
        int penalty = isNoRisk ? 0 : effectivePrice;
        s.score -= penalty;
        if (!s.isBot && s.playerUuid != null) scoreByPlayer.put(s.playerUuid, s.score);
        s.lockedOut = true;
        this.lastVerdict = "wrong";
        this.lastDelta = -penalty;
        this.lastJudgedName = s.displayName;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        res.sounds.add(new SoundCue("minecraft:block.note_block.bass", 0.9f, 0.55f));

        boolean isSpecial = activeQuestion != null
                && (activeQuestion.type() == SiGamePack.QuestionType.CAT_IN_BAG
                || activeQuestion.type() == SiGamePack.QuestionType.AUCTION);
        boolean someoneLeft = false;
        if (!isSpecial) {
            for (SlotState other : slots) {
                if (other.isOccupied() && !other.lockedOut) {
                    someoneLeft = true;
                    break;
                }
            }
        }

        if (someoneLeft) {
            this.activeBuzzerSlot = -1;
            this.selectedOptionIdx = -1;
            this.phase = Phase.QUESTION_OPEN;
            startTimer(REBOUND_SECONDS, nowMs);
            // Resume paused audio so remaining players can hear the rest!
            if ("PAUSED".equals(audioState) && !activeAudioKey.isBlank()) {
                audioState = "PLAYING";
                res.audioCommand = "RESUME";
                res.audioKey = activeAudioKey;
            }
        } else {
            this.activeBuzzerSlot = -1;
            this.phase = Phase.ANSWER_REVEAL;
            this.questionsPlayedCount++;
            clearTimer();
            applyRevealAudio(res);
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult revealAnswer(long nowMs) {
        TickResult res = new TickResult();
        if (phase == Phase.QUESTION_READING || phase == Phase.QUESTION_OPEN || phase == Phase.ANSWER_WAIT
                || phase == Phase.CAT_ASSIGN || phase == Phase.AUCTION_BID) {
            this.activeBuzzerSlot = -1;
            this.lastVerdict = "skip";
            this.lastDelta = 0;
            this.lastJudgedName = "";
            this.phase = Phase.ANSWER_REVEAL;
            this.questionsPlayedCount++;
            clearTimer();
            applyRevealAudio(res);
            res.sounds.add(new SoundCue("minecraft:block.note_block.harp", 0.8f, 1.0f));
            res.stateChanged = true;
            bumpTurn();
            touch();
        } else if (phase == Phase.ANSWER_REVEAL) {
            return returnToBoardOrNextRound();
        } else if (phase == Phase.FINAL_QUESTION) {
            return startFinalReview();
        } else if (phase == Phase.FINAL_REVIEW) {
            return openPodium();
        }
        return res;
    }

    private void applyRevealAudio(TickResult res) {
        if (activeQuestion != null && !activeQuestion.answerAudioKey().isBlank()) {
            this.activeAudioKey = activeQuestion.answerAudioKey();
            this.audioState = "PLAYING";
            res.audioCommand = "PLAY";
            res.audioKey = this.activeAudioKey;
        } else if (!"STOPPED".equals(audioState) || !activeAudioKey.isEmpty()) {
            stopAudioState();
            res.audioCommand = "STOP";
        }
    }

    private void stopAudioState() {
        this.activeAudioKey = "";
        this.audioState = "STOPPED";
    }

    public TickResult hostToggleAudio() {
        TickResult res = new TickResult();
        if (activeAudioKey.isBlank()) {
            // Try fallback to current question audio
            if (activeQuestion != null) {
                String key = (phase == Phase.ANSWER_REVEAL || phase == Phase.FINAL_REVIEW)
                        && !activeQuestion.answerAudioKey().isBlank()
                        ? activeQuestion.answerAudioKey()
                        : activeQuestion.audioKey();
                if (!key.isBlank()) {
                    activeAudioKey = key;
                    audioState = "PLAYING";
                    res.audioCommand = "PLAY";
                    res.audioKey = key;
                    res.stateChanged = true;
                    touch();
                }
            }
            return res;
        }
        if ("PLAYING".equals(audioState)) {
            audioState = "PAUSED";
            res.audioCommand = "PAUSE";
            res.audioKey = activeAudioKey;
        } else if ("PAUSED".equals(audioState)) {
            audioState = "PLAYING";
            res.audioCommand = "RESUME";
            res.audioKey = activeAudioKey;
        } else {
            audioState = "PLAYING";
            res.audioCommand = "PLAY";
            res.audioKey = activeAudioKey;
        }
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult hostReplayAudio() {
        TickResult res = new TickResult();
        String key = activeAudioKey;
        if (key.isBlank() && activeQuestion != null) {
            key = (phase == Phase.ANSWER_REVEAL || phase == Phase.FINAL_REVIEW)
                    && !activeQuestion.answerAudioKey().isBlank()
                    ? activeQuestion.answerAudioKey()
                    : activeQuestion.audioKey();
        }
        if (key.isBlank()) return res;
        activeAudioKey = key;
        audioState = "PLAYING";
        res.audioCommand = "PLAY";
        res.audioKey = key;
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult togglePause(long nowMs) {
        TickResult res = new TickResult();
        boolean canPause = phase == Phase.QUESTION_READING || phase == Phase.QUESTION_OPEN
                || phase == Phase.ANSWER_WAIT || phase == Phase.FINAL_QUESTION;
        if (!canPause) return res;

        if (!paused) {
            paused = true;
            pausedTimerRemMs = timerEndMs > 0L ? Math.max(1000L, timerEndMs - nowMs) : 0L;
            timerEndMs = 0L;
            if ("PLAYING".equals(audioState) && !activeAudioKey.isBlank()) {
                audioState = "PAUSED";
                res.audioCommand = "PAUSE";
                res.audioKey = activeAudioKey;
            }
            res.notice = "Эфир на паузе";
        } else {
            paused = false;
            if (pausedTimerRemMs > 0L) {
                timerEndMs = nowMs + pausedTimerRemMs;
                timerSeconds = (int) ((pausedTimerRemMs + 999L) / 1000L);
                pausedTimerRemMs = 0L;
            }
            if ("PAUSED".equals(audioState) && !activeAudioKey.isBlank() && phase != Phase.ANSWER_WAIT) {
                audioState = "PLAYING";
                res.audioCommand = "RESUME";
                res.audioKey = activeAudioKey;
            }
            res.notice = "Эфир продолжен";
        }
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult undoReturnCellToBoard() {
        TickResult res = new TickResult();
        boolean reversible = phase == Phase.QUESTION_READING || phase == Phase.QUESTION_OPEN
                || phase == Phase.ANSWER_WAIT || phase == Phase.CAT_ASSIGN || phase == Phase.AUCTION_BID;
        if (!reversible || curThemeIdx < 0 || curQuestionIdx < 0) return res;

        usedCells.remove(cellKey(roundIndex, curThemeIdx, curQuestionIdx));
        this.curThemeIdx = -1;
        this.curQuestionIdx = -1;
        this.activeQuestion = null;
        this.activeBuzzerSlot = -1;
        this.targetSlot = -1;
        this.auctionCurrentBid = 0;
        this.auctionLeaderSlot = -1;
        this.auctionTurnSlot = -1;
        this.selectedOptionIdx = -1;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        this.lastVerdict = "";
        this.lastSentImageKey = "";
        this.lastSentAnswerImageKey = "";
        if (!"STOPPED".equals(audioState) || !activeAudioKey.isEmpty()) {
            stopAudioState();
            res.audioCommand = "STOP";
        }
        for (SlotState s : slots) {
            s.lockedOut = false;
            s.falseStartUntilMs = 0L;
            s.auctionPassed = false;
            s.auctionBid = 0;
        }
        this.phase = Phase.BOARD;
        res.notice = "Клетка возвращена на табло";
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult hostStopAudio() {
        TickResult res = new TickResult();
        stopAudioState();
        res.audioCommand = "STOP";
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult returnToBoardOrNextRound() {
        TickResult res = new TickResult();
        this.curThemeIdx = -1;
        this.curQuestionIdx = -1;
        this.activeQuestion = null;
        this.activeBuzzerSlot = -1;
        this.targetSlot = -1;
        this.auctionCurrentBid = 0;
        this.auctionLeaderSlot = -1;
        this.auctionTurnSlot = -1;
        this.selectedOptionIdx = -1;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        this.lastVerdict = "";
        this.lastSentImageKey = "";
        this.lastSentAnswerImageKey = "";
        if (!"STOPPED".equals(audioState) || !activeAudioKey.isEmpty()) {
            stopAudioState();
            res.audioCommand = "STOP";
        }
        for (SlotState s : slots) {
            s.lockedOut = false;
            s.falseStartUntilMs = 0L;
            s.auctionPassed = false;
            s.auctionBid = 0;
        }

        SiGamePack.Round r = getCurrentRound();
        if (r != null && !r.isFinal() && allCellsUsedInCurrentRound()) {
            if (roundIndex + 1 < activePack.rounds().size()) {
                roundIndex++;
                enterCurrentRound();
                res.sounds.add(new SoundCue("minecraft:entity.experience_orb.pickup", 0.9f, 1.3f));
            } else {
                phase = Phase.PODIUM;
                res.sounds.add(new SoundCue("minecraft:ui.toast.challenge_complete", 1.0f, 1.0f));
            }
        } else {
            phase = (r != null && r.isFinal()) ? Phase.FINAL_THEMES : Phase.BOARD;
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    private boolean allCellsUsedInCurrentRound() {
        SiGamePack.Round r = getCurrentRound();
        if (r == null) return true;
        for (int t = 0; t < r.themes().size(); t++) {
            SiGamePack.Theme th = r.themes().get(t);
            for (int q = 0; q < th.questions().size(); q++) {
                if (!usedCells.contains(cellKey(roundIndex, t, q))) return false;
            }
        }
        return true;
    }

    private int pickLowestEligibleFinalSlot() {
        int best = -1;
        int bestScore = Integer.MAX_VALUE;
        for (SlotState s : slots) {
            if (s.isOccupied() && s.score > 0 && s.score < bestScore) {
                bestScore = s.score;
                best = s.index;
            }
        }
        return best >= 0 ? best : firstOccupiedSlot();
    }

    private int nextFinalElimSlot(int fromSlot) {
        int start = fromSlot < 0 ? 0 : fromSlot;
        for (int step = 1; step <= MAX_SLOTS; step++) {
            int idx = (start + step) % MAX_SLOTS;
            SlotState s = slots[idx];
            if (s.isOccupied() && s.score > 0) return idx;
        }
        return firstOccupiedSlot();
    }

    public TickResult playerFinalEliminate(int slotIdx, int themeIdx) {
        TickResult res = new TickResult();
        SiGamePack.Round r = getCurrentRound();
        if (phase != Phase.FINAL_THEMES || r == null || !r.isFinal()) return res;
        if (slotIdx < 0 || slotIdx != finalElimTurnSlot) {
            res.notice = "Сейчас вычёркивает тему другой игрок.";
            return res;
        }
        if (themeIdx < 0 || themeIdx >= r.themes().size()) return res;
        if (eliminatedFinalThemes.contains(themeIdx)) {
            res.notice = "Эта тема уже вычеркнута.";
            return res;
        }
        int remaining = r.themes().size() - eliminatedFinalThemes.size();
        if (remaining <= 1) {
            res.notice = "Осталась последняя тема — ждём ведущего!";
            return res;
        }
        eliminatedFinalThemes.add(themeIdx);
        res.sounds.add(new SoundCue("minecraft:block.note_block.snare", 0.7f, 0.9f));
        this.finalElimTurnSlot = nextFinalElimSlot(slotIdx);
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult toggleFinalThemeEliminate(int themeIdx) {
        TickResult res = new TickResult();
        SiGamePack.Round r = getCurrentRound();
        if (phase != Phase.FINAL_THEMES || r == null || !r.isFinal()) return res;
        if (themeIdx < 0 || themeIdx >= r.themes().size()) return res;

        if (eliminatedFinalThemes.contains(themeIdx)) {
            eliminatedFinalThemes.remove(themeIdx);
        } else {
            int remaining = r.themes().size() - eliminatedFinalThemes.size();
            if (remaining > 1) {
                eliminatedFinalThemes.add(themeIdx);
                res.sounds.add(new SoundCue("minecraft:block.note_block.snare", 0.7f, 0.9f));
            }
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult startFinalWagers() {
        TickResult res = new TickResult();
        SiGamePack.Round r = getCurrentRound();
        if (phase != Phase.FINAL_THEMES || r == null || !r.isFinal()) return res;

        int chosenTheme = -1;
        for (int i = 0; i < r.themes().size(); i++) {
            if (!eliminatedFinalThemes.contains(i)) {
                chosenTheme = i;
                break;
            }
        }
        if (chosenTheme < 0 || r.themes().get(chosenTheme).questions().isEmpty()) return res;

        this.curThemeIdx = chosenTheme;
        this.curQuestionIdx = 0;
        this.activeQuestion = r.themes().get(chosenTheme).questions().get(0);
        this.phase = Phase.FINAL_WAGERS;
        this.lastSentImageKey = "";
        this.lastSentAnswerImageKey = "";
        for (SlotState s : slots) {
            s.finalJudged = 0;
            s.finalAnswer = "";
            s.finalAnswerSubmitted = false;
            s.finalRevealed = false;
            if (s.isOccupied() && s.score > 0 && s.isBot) {
                // Bots auto-place a sensible wager so solo testing flows effortlessly
                s.finalWager = Math.min(s.score, Math.max(100, s.score / 2));
                s.finalWagerLocked = true;
            } else {
                s.finalWager = 0;
                s.finalWagerLocked = false;
            }
        }
        res.sounds.add(new SoundCue("minecraft:block.bell.use", 0.9f, 0.9f));
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult playerSetFinalWager(int slotIdx, int wager) {
        TickResult res = new TickResult();
        if (phase != Phase.FINAL_WAGERS) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;
        if (s.score <= 0) {
            res.notice = "У тебя ≤0 очков — в финале нет ставки.";
            return res;
        }
        int clamped = Math.max(1, Math.min(s.score, wager));
        s.finalWager = clamped;
        s.finalWagerLocked = true;
        res.sounds.add(new SoundCue("minecraft:entity.experience_orb.pickup", 0.6f, 1.3f));
        res.notice = "Тайная ставка принята: " + clamped + "!";
        res.stateChanged = true;
        touch();
        return res;
    }

    public void setFinalWager(int slotIdx, int wager) {
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return;
        int max = Math.max(0, s.score);
        s.finalWager = Math.max(0, Math.min(max, wager));
        s.finalWagerLocked = (s.finalWager > 0);
        touch();
    }

    public TickResult startFinalQuestion(long nowMs) {
        TickResult res = new TickResult();
        if (phase != Phase.FINAL_WAGERS || activeQuestion == null) return res;
        this.phase = Phase.FINAL_QUESTION;
        startTimer(FINAL_ANSWER_SECONDS, nowMs);
        for (SlotState s : slots) {
            if (s.isOccupied() && s.score > 0 && s.isBot && !s.finalAnswerSubmitted) {
                s.finalAnswer = "(ответ бота)";
                s.finalAnswerSubmitted = true;
            }
        }
        if (!activeQuestion.audioKey().isBlank()) {
            this.activeAudioKey = activeQuestion.audioKey();
            this.audioState = "PLAYING";
            res.audioCommand = "PLAY";
            res.audioKey = this.activeAudioKey;
        } else if (!activeQuestion.soundId().isBlank()) {
            res.sounds.add(new SoundCue(activeQuestion.soundId(), 1.0f, 1.0f));
        } else {
            res.sounds.add(new SoundCue("minecraft:block.beacon.activate", 0.8f, 1.1f));
        }
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult playerSubmitFinalAnswer(int slotIdx, String text) {
        TickResult res = new TickResult();
        if (phase != Phase.FINAL_QUESTION) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;
        if (s.score <= 0) {
            res.notice = "У тебя ≤0 очков — ты не участвуешь в финале.";
            return res;
        }
        String clean = text == null ? "" : text.trim().replaceAll("[\\r\\n]+", " ");
        if (clean.isEmpty()) {
            res.notice = "Введи текст ответа!";
            return res;
        }
        if (clean.length() > 160) clean = clean.substring(0, 160);
        s.finalAnswer = clean;
        s.finalAnswerSubmitted = true;
        res.sounds.add(new SoundCue("minecraft:entity.experience_orb.pickup", 0.55f, 1.45f));
        res.notice = "Ответ принят!";
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult startFinalReview() {
        TickResult res = new TickResult();
        if (phase != Phase.FINAL_QUESTION && phase != Phase.FINAL_WAGERS) return res;
        this.phase = Phase.FINAL_REVIEW;
        this.questionsPlayedCount++;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        applyRevealAudio(res);
        res.sounds.add(new SoundCue("minecraft:block.note_block.harp", 0.85f, 1.0f));
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult revealFinalSlot(int slotIdx) {
        TickResult res = new TickResult();
        if (phase != Phase.FINAL_REVIEW) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied()) return res;
        s.finalRevealed = true;
        res.sounds.add(new SoundCue("minecraft:block.note_block.pling", 0.7f, 1.2f));
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult judgeFinalSlot(int slotIdx, boolean correct) {
        TickResult res = new TickResult();
        if (phase != Phase.FINAL_QUESTION && phase != Phase.FINAL_REVIEW) return res;
        SlotState s = getSlot(slotIdx);
        if (s == null || !s.isOccupied() || s.finalJudged != 0) return res;

        int wager = Math.max(0, s.finalWager);
        s.finalRevealed = true;
        s.finalJudged = correct ? 1 : -1;
        s.score += correct ? wager : -wager;
        if (!s.isBot && s.playerUuid != null) scoreByPlayer.put(s.playerUuid, s.score);
        res.sounds.add(new SoundCue(
                correct ? "minecraft:entity.player.levelup" : "minecraft:block.note_block.bass",
                0.85f, correct ? 1.25f : 0.6f
        ));
        res.stateChanged = true;
        touch();
        return res;
    }

    public TickResult openPodium() {
        TickResult res = new TickResult();
        this.phase = Phase.PODIUM;
        this.paused = false;
        this.pausedTimerRemMs = 0L;
        clearTimer();
        if (!"STOPPED".equals(audioState) || !activeAudioKey.isEmpty()) {
            stopAudioState();
            res.audioCommand = "STOP";
        }
        res.sounds.add(new SoundCue("minecraft:ui.toast.challenge_complete", 1.0f, 1.0f));
        res.stateChanged = true;
        bumpTurn();
        touch();
        return res;
    }

    public TickResult tick(long nowMs) {
        TickResult res = new TickResult();

        for (SlotState s : slots) {
            if (s.speaking && nowMs >= s.speakingUntilMs) {
                s.speaking = false;
                res.stateChanged = true;
            }
        }

        if (!paused && timerEndMs > 0L) {
            long remMs = Math.max(0L, timerEndMs - nowMs);
            int newSec = (int) ((remMs + 999L) / 1000L);
            if (newSec != timerSeconds) {
                timerSeconds = newSec;
            }
            if (remMs == 0L) {
                clearTimer();
                if (phase == Phase.QUESTION_OPEN) {
                    this.phase = Phase.ANSWER_REVEAL;
                    this.lastVerdict = "timeout";
                    this.lastDelta = 0;
                    this.questionsPlayedCount++;
                    applyRevealAudio(res);
                    res.sounds.add(new SoundCue("minecraft:block.note_block.bass", 0.9f, 0.5f));
                    res.stateChanged = true;
                    bumpTurn();
                    touch();
                } else if (phase == Phase.ANSWER_WAIT) {
                    if (activeBuzzerSlot >= 0) {
                        return judgeWrong(nowMs);
                    }
                } else if (phase == Phase.FINAL_QUESTION) {
                    return startFinalReview();
                }
            } else if (nowMs - lastTimerBroadcastMs >= 5000L) {
                lastTimerBroadcastMs = nowMs;
                res.stateChanged = true;
                touch();
            }
        }
        return res;
    }

    private void startTimer(int seconds, long nowMs) {
        this.timerSeconds = seconds;
        this.timerMaxSeconds = Math.max(1, seconds);
        this.timerTotalMs = Math.max(1000L, seconds * 1000L);
        this.timerEndMs = nowMs + this.timerTotalMs;
        this.lastTimerBroadcastMs = nowMs;
    }

    private void clearTimer() {
        this.timerSeconds = 0;
        this.timerEndMs = 0L;
        this.timerTotalMs = 1000L;
    }

    private int firstOccupiedSlot() {
        for (SlotState s : slots) {
            if (s.isOccupied()) return s.index;
        }
        return -1;
    }

    public List<SlotState> getRankedOccupiedSlots() {
        List<SlotState> list = new ArrayList<>();
        for (SlotState s : slots) {
            if (s.isOccupied()) list.add(s);
        }
        list.sort(Comparator.comparingInt((SlotState s) -> s.score).reversed().thenComparingInt(s -> s.index));
        return list;
    }

    public String getCurrentThemeName() {
        SiGamePack.Round r = getCurrentRound();
        if (r == null || curThemeIdx < 0 || curThemeIdx >= r.themes().size()) return "";
        if (activeQuestion != null && activeQuestion.type() == SiGamePack.QuestionType.CAT_IN_BAG
                && !activeQuestion.catTheme().isBlank()) {
            return activeQuestion.catTheme();
        }
        return r.themes().get(curThemeIdx).name();
    }

    public String buildTurnToken() {
        return phase.name() + ":" + roundIndex + ":" + curThemeIdx + ":" + curQuestionIdx
                + ":" + pickerSlot + ":" + auctionTurnSlot + ":" + finalElimTurnSlot + ":" + turnNonce;
    }

    public JsonObject buildPublicStateJson(JsonObject arenaJson) {
        JsonObject root = new JsonObject();
        root.addProperty("phase", phase.name());
        root.addProperty("version", version);
        root.addProperty("turnToken", buildTurnToken());
        root.addProperty("hostUuid", hostUuid == null ? "" : hostUuid.toString());
        root.addProperty("hostName", hostName);
        root.addProperty("packTitle", activePack == null ? "Пак не выбран" : activePack.title());
        root.addProperty("packId", activePack == null ? "" : activePack.id());
        root.addProperty("roundIndex", roundIndex);
        root.addProperty("roundCount", activePack == null ? 0 : activePack.rounds().size());
        SiGamePack.Round r = getCurrentRound();
        root.addProperty("roundName", r == null ? "" : r.name());
        root.addProperty("isFinalRound", r != null && r.isFinal());
        root.addProperty("pickerSlot", pickerSlot);
        root.addProperty("targetSlot", targetSlot);
        root.addProperty("activeBuzzerSlot", activeBuzzerSlot);
        root.addProperty("selectedOption", selectedOptionIdx);
        root.addProperty("auctionCurrentBid", auctionCurrentBid);
        root.addProperty("auctionLeaderSlot", auctionLeaderSlot);
        root.addProperty("auctionTurnSlot", auctionTurnSlot);
        root.addProperty("finalElimTurnSlot", finalElimTurnSlot);
        root.addProperty("questionsPlayedCount", questionsPlayedCount);
        root.addProperty("effectivePrice", effectivePrice);
        root.addProperty("timer", timerSeconds);
        root.addProperty("timerMax", timerMaxSeconds);
        root.addProperty("paused", paused);
        long remMs = paused ? pausedTimerRemMs : (timerEndMs > 0L ? Math.max(0L, timerEndMs - System.currentTimeMillis()) : 0L);
        root.addProperty("timerRemMs", remMs);
        root.addProperty("timerTotalMs", timerTotalMs);
        root.addProperty("audioKey", activeAudioKey);
        root.addProperty("audioState", audioState);
        root.addProperty("voiceGroup", voiceGroupEnabled);
        root.addProperty("rewardsGiven", rewardsGiven);
        root.addProperty("lastVerdict", lastVerdict);
        root.addProperty("lastDelta", lastDelta);
        root.addProperty("lastJudgedName", lastJudgedName);
        if (arenaJson != null) {
            root.add("arena", arenaJson);
        }

        // Slots — SECRET SAFETY: never leak unrevealed final wagers or written answers!
        JsonArray slotsArr = new JsonArray();
        for (SlotState s : slots) {
            JsonObject so = new JsonObject();
            so.addProperty("i", s.index);
            so.addProperty("occupied", s.isOccupied());
            so.addProperty("uuid", s.playerUuid == null ? "" : s.playerUuid.toString());
            so.addProperty("name", s.displayName);
            so.addProperty("bot", s.isBot);
            so.addProperty("score", s.score);
            so.addProperty("locked", s.lockedOut);
            so.addProperty("speaking", s.speaking);
            so.addProperty("seated", s.seated);
            so.addProperty("auctionPassed", s.auctionPassed);
            so.addProperty("auctionBid", s.auctionBid);
            so.addProperty("wagerReady", s.finalWagerLocked);
            so.addProperty("answerSubmitted", s.finalAnswerSubmitted);
            so.addProperty("finalRevealed", s.finalRevealed);
            so.addProperty("finalJudged", s.finalJudged);

            boolean exposeFinal = (phase == Phase.FINAL_REVIEW && s.finalRevealed) || phase == Phase.PODIUM;
            so.addProperty("wager", exposeFinal ? s.finalWager : 0);
            so.addProperty("finalAnswer", (phase == Phase.FINAL_REVIEW && s.finalRevealed) ? s.finalAnswer : "");
            slotsArr.add(so);
        }
        root.add("slots", slotsArr);

        // Current board themes & prices (NO answers!)
        if (r != null && (phase == Phase.BOARD || phase == Phase.FINAL_THEMES || phase == Phase.FINAL_WAGERS)) {
            JsonArray themesArr = new JsonArray();
            for (int t = 0; t < r.themes().size(); t++) {
                SiGamePack.Theme th = r.themes().get(t);
                JsonObject to = new JsonObject();
                to.addProperty("name", th.name());
                to.addProperty("eliminated", eliminatedFinalThemes.contains(t));
                JsonArray qsArr = new JsonArray();
                for (int q = 0; q < th.questions().size(); q++) {
                    SiGamePack.Question qu = th.questions().get(q);
                    JsonObject qo = new JsonObject();
                    qo.addProperty("price", qu.price());
                    qo.addProperty("used", isCellUsed(t, q));
                    qsArr.add(qo);
                }
                to.add("qs", qsArr);
                themesArr.add(to);
            }
            root.add("board", themesArr);
        }

        // Active question public data (NO secret answer until ANSWER_REVEAL / FINAL_REVIEW / PODIUM!)
        if (activeQuestion != null && phase != Phase.IDLE && phase != Phase.BOARD) {
            JsonObject qObj = new JsonObject();
            qObj.addProperty("theme", getCurrentThemeName());
            qObj.addProperty("price", effectivePrice);
            qObj.addProperty("type", activeQuestion.type().name());
            qObj.addProperty("catMinPrice", activeQuestion.catMinPrice());
            qObj.addProperty("catMaxPrice", activeQuestion.catMaxPrice());
            qObj.addProperty("catStep", activeQuestion.catStep());

            boolean showPrompt = phase != Phase.CAT_ASSIGN && phase != Phase.AUCTION_BID && phase != Phase.FINAL_WAGERS;
            if (showPrompt) {
                qObj.addProperty("prompt", activeQuestion.promptText());
                qObj.addProperty("itemId", activeQuestion.itemId());
                qObj.addProperty("soundId", activeQuestion.soundId());
                qObj.addProperty("imageKey", activeQuestion.imageKey());
                qObj.addProperty("audioKey", activeQuestion.audioKey());
                JsonArray optArr = new JsonArray();
                for (String opt : activeQuestion.options()) optArr.add(opt);
                qObj.add("options", optArr);
            } else {
                qObj.addProperty("prompt", "");
                qObj.addProperty("itemId", "");
                qObj.addProperty("soundId", "");
                qObj.addProperty("imageKey", "");
                qObj.addProperty("audioKey", "");
                qObj.add("options", new JsonArray());
            }

            boolean showAnswer = phase == Phase.ANSWER_REVEAL || phase == Phase.FINAL_REVIEW || phase == Phase.PODIUM;
            if (showAnswer) {
                qObj.addProperty("answer", activeQuestion.answerText());
                qObj.addProperty("comment", activeQuestion.comment());
                qObj.addProperty("answerImageKey", activeQuestion.answerImageKey());
                qObj.addProperty("answerAudioKey", activeQuestion.answerAudioKey());
                qObj.addProperty("correctOption", activeQuestion.correctOption());
            } else {
                qObj.addProperty("answer", "");
                qObj.addProperty("comment", "");
                qObj.addProperty("answerImageKey", "");
                qObj.addProperty("answerAudioKey", "");
                qObj.addProperty("correctOption", -1);
            }
            root.add("question", qObj);
        }

        return root;
    }

    public JsonObject buildPlayerPrivateJson(int slotIdx) {
        JsonObject root = new JsonObject();
        SlotState s = getSlot(slotIdx);
        root.addProperty("slot", slotIdx);
        if (s != null && s.isOccupied()) {
            root.addProperty("myWager", s.finalWager);
            root.addProperty("myWagerLocked", s.finalWagerLocked);
            root.addProperty("myFinalAnswer", s.finalAnswer);
            root.addProperty("myAnswerSubmitted", s.finalAnswerSubmitted);
        } else {
            root.addProperty("myWager", 0);
            root.addProperty("myWagerLocked", false);
            root.addProperty("myFinalAnswer", "");
            root.addProperty("myAnswerSubmitted", false);
        }
        return root;
    }

    public JsonObject buildHostSecretJson(List<SiGamePack.Pack> allPacks, List<String> warnings, List<String> onlinePlayers) {
        JsonObject root = new JsonObject();
        if (activeQuestion != null) {
            root.addProperty("answer", activeQuestion.answerText());
            root.addProperty("comment", activeQuestion.comment());
            root.addProperty("prompt", activeQuestion.promptText());
            root.addProperty("type", activeQuestion.type().name());
            root.addProperty("soundId", activeQuestion.soundId());
            root.addProperty("audioKey", activeQuestion.audioKey());
            root.addProperty("answerAudioKey", activeQuestion.answerAudioKey());
            root.addProperty("answerImageKey", activeQuestion.answerImageKey());
            root.addProperty("theme", getCurrentThemeName());
            root.addProperty("correctOption", activeQuestion.correctOption());
            JsonArray hOpts = new JsonArray();
            for (String opt : activeQuestion.options()) hOpts.add(opt);
            root.add("options", hOpts);
        } else {
            root.addProperty("answer", "");
            root.addProperty("comment", "");
            root.addProperty("prompt", "");
            root.addProperty("type", "");
            root.addProperty("soundId", "");
            root.addProperty("audioKey", "");
            root.addProperty("answerAudioKey", "");
            root.addProperty("answerImageKey", "");
            root.addProperty("theme", "");
            root.addProperty("correctOption", -1);
            root.add("options", new JsonArray());
        }

        // Host sees real final wagers & written answers live
        JsonArray fArr = new JsonArray();
        for (SlotState s : slots) {
            if (!s.isOccupied()) continue;
            JsonObject fo = new JsonObject();
            fo.addProperty("slot", s.index);
            fo.addProperty("wager", s.finalWager);
            fo.addProperty("wagerReady", s.finalWagerLocked);
            fo.addProperty("finalAnswer", s.finalAnswer);
            fo.addProperty("answerSubmitted", s.finalAnswerSubmitted);
            fo.addProperty("finalRevealed", s.finalRevealed);
            fo.addProperty("finalJudged", s.finalJudged);
            fArr.add(fo);
        }
        root.add("finalSlots", fArr);

        JsonArray pArr = new JsonArray();
        for (SiGamePack.Pack p : allPacks) {
            JsonObject po = new JsonObject();
            po.addProperty("id", p.id());
            po.addProperty("title", p.title());
            po.addProperty("author", p.author());
            po.addProperty("sourceType", p.sourceType());
            po.addProperty("rounds", p.rounds().size());
            po.addProperty("questions", p.totalQuestions());
            po.addProperty("images", p.imageCount());
            po.addProperty("audios", p.audioCount());
            po.addProperty("skipped", p.skippedMediaCount());
            pArr.add(po);
        }
        root.add("packs", pArr);

        JsonArray wArr = new JsonArray();
        for (String w : warnings) wArr.add(w);
        root.add("warnings", wArr);

        JsonArray oArr = new JsonArray();
        for (String n : onlinePlayers) oArr.add(n);
        root.add("onlinePlayers", oArr);

        SiGamePack.Round r = getCurrentRound();
        if (r != null) {
            JsonArray rNames = new JsonArray();
            for (SiGamePack.Round rnd : activePack.rounds()) rNames.add(rnd.name());
            root.add("roundNames", rNames);

            JsonArray boardHints = new JsonArray();
            for (int t = 0; t < r.themes().size(); t++) {
                JsonArray row = new JsonArray();
                for (SiGamePack.Question q : r.themes().get(t).questions()) {
                    row.add(q.type().name());
                }
                boardHints.add(row);
            }
            root.add("boardHints", boardHints);
        }

        return root;
    }
}
