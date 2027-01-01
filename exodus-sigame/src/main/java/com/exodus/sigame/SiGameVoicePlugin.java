package com.exodus.sigame;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;

import java.util.UUID;

@ForgeVoicechatPlugin
public final class SiGameVoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return ExodusSiGameMod.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        // Nothing required here
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, e ->
                VoiceChatBridge.setServerApi(e.getVoicechat()));
        registration.registerEvent(VoicechatServerStoppedEvent.class, e ->
                VoiceChatBridge.setServerApi(null));
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicPacket);
    }

    private void onMicPacket(MicrophonePacketEvent event) {
        try {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender == null || sender.getPlayer() == null) return;
            UUID uuid = sender.getPlayer().getUuid();
            SiGameManager.onPlayerSpeaking(uuid);
        } catch (Throwable ignored) {
        }
    }
}
