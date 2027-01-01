package com.exodus.sigame.client;

import com.exodus.sigame.SiGameNetworking;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SiGameClient {
    public static final KeyMapping KEY_HOST_PANEL = new KeyMapping(
            "key.exodus_sigame.host_panel", InputConstants.Type.KEYSYM, InputConstants.KEY_G, "key.categories.exodus_sigame");
    public static final KeyMapping KEY_PLAYER_PANEL = new KeyMapping(
            "key.exodus_sigame.player_panel", InputConstants.Type.KEYSYM, InputConstants.KEY_B, "key.categories.exodus_sigame");
    public static final KeyMapping KEY_QUICK_UNLOCK = new KeyMapping(
            "key.exodus_sigame.quick_unlock", InputConstants.Type.KEYSYM, InputConstants.KEY_F8, "key.categories.exodus_sigame");
    public static final KeyMapping KEY_QUICK_CORRECT = new KeyMapping(
            "key.exodus_sigame.quick_correct", InputConstants.Type.KEYSYM, InputConstants.KEY_F9, "key.categories.exodus_sigame");
    public static final KeyMapping KEY_QUICK_WRONG = new KeyMapping(
            "key.exodus_sigame.quick_wrong", InputConstants.Type.KEYSYM, InputConstants.KEY_F10, "key.categories.exodus_sigame");
    public static final KeyMapping KEY_QUICK_NEXT = new KeyMapping(
            "key.exodus_sigame.quick_next", InputConstants.Type.KEYSYM, InputConstants.KEY_F7, "key.categories.exodus_sigame");
    public static final KeyMapping KEY_BUZZ = new KeyMapping(
            "key.exodus_sigame.buzz", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.exodus_sigame");

    private static boolean wasSpaceDown = false;
    private static final boolean[] wasDigitDown = new boolean[4];
    private static final int[] DIGIT_KEYS = {
            InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3, InputConstants.KEY_4
    };
    private static KeyMapping cachedVoicePttKey = null;
    private static boolean voicePttChecked = false;

    private SiGameClient() {}

    private static KeyMapping findVoicePttKey() {
        if (!voicePttChecked) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null && mc.options.keyMappings != null) {
                voicePttChecked = true;
                for (KeyMapping km : mc.options.keyMappings) {
                    if (km == null) continue;
                    String name = km.getName();
                    if (name == null) continue;
                    String lower = name.toLowerCase(java.util.Locale.ROOT);
                    if (lower.equals("key.push_to_talk") || lower.endsWith("push_to_talk")) {
                        cachedVoicePttKey = km;
                        break;
                    }
                }
            }
        }
        return cachedVoicePttKey;
    }

    public static String keyLabel(KeyMapping km) {
        if (km == null || km.isUnbound()) return "[—]";
        return "[" + shortenKeyName(km.getTranslatedKeyMessage().getString()) + "]";
    }

    private static String shortenKeyName(String raw) {
        if (raw == null) return "—";
        String s = raw.trim();
        if (s.isEmpty()) return "—";
        String lower = s.toLowerCase(java.util.Locale.ROOT);
        if (lower.equals("left shift") || lower.equals("левый shift")) return "LShift";
        if (lower.equals("right shift") || lower.equals("правый shift")) return "RShift";
        if (lower.equals("left control") || lower.equals("левый ctrl") || lower.equals("левый control")) return "LCtrl";
        if (lower.equals("right control") || lower.equals("правый ctrl") || lower.equals("правый control")) return "RCtrl";
        if (lower.equals("left alt") || lower.equals("левый alt")) return "LAlt";
        if (lower.equals("right alt") || lower.equals("правый alt")) return "RAlt";
        if (lower.equals("space") || lower.equals("пробел")) return "ПРОБЕЛ";
        if (lower.equals("left button") || lower.equals("левая кнопка мыши")) return "ЛКМ";
        if (lower.equals("right button") || lower.equals("правая кнопка мыши")) return "ПКМ";
        if (lower.equals("middle button") || lower.equals("средняя кнопка мыши")) return "СКМ";
        if (lower.startsWith("button ")) return "MB" + s.substring(7).trim();
        if (lower.startsWith("кнопка мыши ")) return "MB" + s.substring(12).trim();
        if (s.length() == 1 && s.charAt(0) >= 'a' && s.charAt(0) <= 'z') {
            return s.toUpperCase(java.util.Locale.ROOT);
        }
        return s;
    }

    public static String hostKey() { return keyLabel(KEY_HOST_PANEL); }
    public static String playerKey() { return keyLabel(KEY_PLAYER_PANEL); }
    public static String unlockKey() { return keyLabel(KEY_QUICK_UNLOCK); }
    public static String correctKey() { return keyLabel(KEY_QUICK_CORRECT); }
    public static String wrongKey() { return keyLabel(KEY_QUICK_WRONG); }
    public static String nextKey() { return keyLabel(KEY_QUICK_NEXT); }
    public static String buzzKey() { return !KEY_BUZZ.isUnbound() ? keyLabel(KEY_BUZZ) : "[ПРОБЕЛ]"; }

    public static String dismountKey() {
        Minecraft mc = Minecraft.getInstance();
        return (mc != null && mc.options != null) ? keyLabel(mc.options.keyShift) : "[Shift]";
    }

    public static String voicePttKey() {
        KeyMapping ptt = findVoicePttKey();
        return (ptt != null && !ptt.isUnbound()) ? keyLabel(ptt) : "[V]";
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(SiGameClient::onRegisterKeys);
        NeoForge.EVENT_BUS.addListener(SiGameWallRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(SiGameHostHud::onRenderGui);
        NeoForge.EVENT_BUS.addListener(SiGamePlayerHud::onRenderGui);
        NeoForge.EVENT_BUS.addListener(SiGameClient::onClientTick);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> SiGameClientState.clearAll());
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_HOST_PANEL);
        event.register(KEY_PLAYER_PANEL);
        event.register(KEY_QUICK_UNLOCK);
        event.register(KEY_QUICK_CORRECT);
        event.register(KEY_QUICK_WRONG);
        event.register(KEY_QUICK_NEXT);
        event.register(KEY_BUZZ);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        SiGameAudioPlayer.tick();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            wasSpaceDown = false;
            java.util.Arrays.fill(wasDigitDown, false);
            return;
        }

        while (KEY_HOST_PANEL.consumeClick()) {
            sendAction("request_open_panel", new JsonObject());
        }
        while (KEY_PLAYER_PANEL.consumeClick()) {
            if (mc.screen instanceof SiGamePlayerScreen) {
                SiGameClientState.dismissCurrentTurn();
                mc.setScreen(null);
            } else if (mc.screen == null && (SiGameClientState.getLocalAssignedSlot() >= 0 || SiGameClientState.isLocalPlayerInEventZone())) {
                mc.setScreen(new SiGamePlayerScreen());
            }
        }
        while (KEY_QUICK_UNLOCK.consumeClick()) {
            if (SiGameClientState.isLocalHost()) sendAction("toggle_buzzers", new JsonObject());
        }
        while (KEY_QUICK_CORRECT.consumeClick()) {
            if (SiGameClientState.isLocalHost()) sendAction("judge_correct", new JsonObject());
        }
        while (KEY_QUICK_WRONG.consumeClick()) {
            if (SiGameClientState.isLocalHost()) sendAction("judge_wrong", new JsonObject());
        }
        while (KEY_QUICK_NEXT.consumeClick()) {
            if (SiGameClientState.isLocalHost()) sendAction("reveal_or_next", new JsonObject());
        }
        while (KEY_BUZZ.consumeClick()) {
            PacketDistributor.sendToServer(new SiGameNetworking.C2SBuzzPayload());
        }

        // Smart auto-close when question/reveal/podium starts so players immediately see the 3D LED wall
        if (mc.screen instanceof SiGamePlayerScreen && SiGameClientState.isAutoClosePhase()) {
            mc.setScreen(null);
        }

        // Smart auto-open when it becomes the seated player's turn (once per turnToken)
        String token = SiGameClientState.turnToken;
        if (mc.screen == null
                && SiGameClientState.getLocalSeatedSlot() >= 0
                && SiGameClientState.isLocalPlayerActionTurn()
                && !token.isBlank()
                && !token.equals(SiGameClientState.dismissedTurnToken)
                && !token.equals(SiGameClientState.lastAutoOpenedToken)) {
            SiGameClientState.lastAutoOpenedToken = token;
            mc.setScreen(new SiGamePlayerScreen());
        }

        // Edge-triggered SPACE buzzer while seated on a SIGame podium seat (does not dismount!)
        int seatedSlot = SiGameClientState.getLocalSeatedSlot();
        boolean seated = seatedSlot >= 0;
        boolean spaceDown = seated && mc.screen == null
                && InputConstants.isKeyDown(mc.getWindow().getWindow(), InputConstants.KEY_SPACE);
        if (spaceDown && !wasSpaceDown) {
            PacketDistributor.sendToServer(new SiGameNetworking.C2SBuzzPayload());
        }
        wasSpaceDown = spaceDown;

        // Edge-triggered [1]-[4] shortcuts for multiple-choice questions while seated
        SiGameClientState.QuestionView activeQ = SiGameClientState.question;
        boolean canPickOption = seated && mc.screen == null && activeQ != null && !activeQ.options().isEmpty()
                && ("QUESTION_OPEN".equals(SiGameClientState.phase)
                || ("ANSWER_WAIT".equals(SiGameClientState.phase) && SiGameClientState.activeBuzzerSlot == seatedSlot));
        for (int d = 0; d < 4; d++) {
            boolean down = canPickOption && d < activeQ.options().size()
                    && InputConstants.isKeyDown(mc.getWindow().getWindow(), DIGIT_KEYS[d]);
            if (down && !wasDigitDown[d]) {
                JsonObject j = new JsonObject();
                j.addProperty("option", d);
                sendPlayerAction("select_option", j);
            }
            wasDigitDown[d] = down;
        }
    }

    public static void sendAction(String action, JsonObject data) {
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new SiGameNetworking.C2SHostActionPayload(action, data == null ? "{}" : data.toString()));
    }

    public static void sendPlayerAction(String action, JsonObject data) {
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new SiGameNetworking.C2SPlayerActionPayload(action, data == null ? "{}" : data.toString()));
    }

    public static void handleStateSync(String json) {
        SiGameClientState.applyPublicJson(json);
    }

    public static void handleHostSecret(String json, boolean openPanel) {
        SiGameClientState.applyHostSecretJson(json);
        if (openPanel) {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new SiGameHostScreen());
        }
    }

    public static void handlePlayerPrivate(String json) {
        SiGameClientState.applyPlayerPrivateJson(json);
    }

    public static void handleQuestionImage(String imageKey, byte[] pngBytes) {
        SiGameClientState.putImage(imageKey, pngBytes);
    }

    public static void handleAudioChunk(String audioKey, String format, int chunkIndex, int totalChunks, byte[] data) {
        SiGameAudioPlayer.onAudioChunk(audioKey, format, chunkIndex, totalChunks, data);
    }

    public static void handleAudioControl(String audioKey, String command, float seekSec) {
        SiGameAudioPlayer.onAudioControl(audioKey, command, seekSec);
    }

    public static void handleSoundCue(String soundId, float volume, float pitch) {
        if (!SiGameClientState.isLocalPlayerInEventZone()) return;
        try {
            ResourceLocation rl = ResourceLocation.tryParse(soundId);
            if (rl == null) return;
            SoundEvent se = BuiltInRegistries.SOUND_EVENT.getOptional(rl)
                    .orElseGet(() -> SoundEvent.createVariableRangeEvent(rl));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(se, pitch, Math.max(0.1f, Math.min(1.5f, volume))));
        } catch (Throwable ignored) {
        }
    }
}
