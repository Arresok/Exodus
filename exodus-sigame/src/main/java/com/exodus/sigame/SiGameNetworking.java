package com.exodus.sigame;

import com.exodus.sigame.client.SiGameClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Arrays;

public final class SiGameNetworking {
    private static final int MAX_IMAGE_BYTES = 262144;
    private static final int MAX_AUDIO_CHUNK_BYTES = 65536;
    public static final int AUDIO_CHUNK_SIZE = 49152; // 48 KB per packet
    private static final int MAX_AUDIO_CHUNKS = 140;  // ~6.5 MB cap

    private SiGameNetworking() {}

    public record S2CStateSyncPayload(String json) implements CustomPacketPayload {
        public static final Type<S2CStateSyncPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "state_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CStateSyncPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(131072), S2CStateSyncPayload::json,
                        S2CStateSyncPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CHostSecretPayload(String json, boolean openPanel) implements CustomPacketPayload {
        public static final Type<S2CHostSecretPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "host_secret"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CHostSecretPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(131072), S2CHostSecretPayload::json,
                        ByteBufCodecs.BOOL, S2CHostSecretPayload::openPanel,
                        S2CHostSecretPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CPlayerPrivatePayload(String json) implements CustomPacketPayload {
        public static final Type<S2CPlayerPrivatePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "player_private"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CPlayerPrivatePayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(16384), S2CPlayerPrivatePayload::json,
                        S2CPlayerPrivatePayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CImagePayload(String imageKey, byte[] pngBytes) implements CustomPacketPayload {
        public static final Type<S2CImagePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "question_image"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CImagePayload> CODEC =
                new StreamCodec<>() {
                    @Override
                    public S2CImagePayload decode(RegistryFriendlyByteBuf buf) {
                        String key = ByteBufCodecs.stringUtf8(256).decode(buf);
                        int len = buf.readVarInt();
                        if (len < 0 || len > MAX_IMAGE_BYTES) {
                            throw new IllegalArgumentException("Invalid SIGame image size: " + len);
                        }
                        byte[] data = new byte[len];
                        buf.readBytes(data);
                        return new S2CImagePayload(key, data);
                    }

                    @Override
                    public void encode(RegistryFriendlyByteBuf buf, S2CImagePayload val) {
                        ByteBufCodecs.stringUtf8(256).encode(buf, val.imageKey());
                        byte[] data = val.pngBytes() == null ? new byte[0] : val.pngBytes();
                        buf.writeVarInt(data.length);
                        buf.writeBytes(data);
                    }
                };

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CAudioChunkPayload(String audioKey, String format, int chunkIndex, int totalChunks, byte[] data)
            implements CustomPacketPayload {
        public static final Type<S2CAudioChunkPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "audio_chunk"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CAudioChunkPayload> CODEC =
                new StreamCodec<>() {
                    @Override
                    public S2CAudioChunkPayload decode(RegistryFriendlyByteBuf buf) {
                        String key = ByteBufCodecs.stringUtf8(256).decode(buf);
                        String fmt = ByteBufCodecs.stringUtf8(16).decode(buf);
                        int idx = buf.readVarInt();
                        int total = buf.readVarInt();
                        int len = buf.readVarInt();
                        if (total < 1 || total > MAX_AUDIO_CHUNKS || idx < 0 || idx >= total
                                || len < 0 || len > MAX_AUDIO_CHUNK_BYTES) {
                            throw new IllegalArgumentException("Invalid SIGame audio chunk: " + idx + "/" + total + " len=" + len);
                        }
                        byte[] data = new byte[len];
                        buf.readBytes(data);
                        return new S2CAudioChunkPayload(key, fmt, idx, total, data);
                    }

                    @Override
                    public void encode(RegistryFriendlyByteBuf buf, S2CAudioChunkPayload val) {
                        ByteBufCodecs.stringUtf8(256).encode(buf, val.audioKey());
                        ByteBufCodecs.stringUtf8(16).encode(buf, val.format());
                        buf.writeVarInt(val.chunkIndex());
                        buf.writeVarInt(val.totalChunks());
                        byte[] data = val.data() == null ? new byte[0] : val.data();
                        buf.writeVarInt(data.length);
                        buf.writeBytes(data);
                    }
                };

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CAudioControlPayload(String audioKey, String command, float seekSec)
            implements CustomPacketPayload {
        public static final Type<S2CAudioControlPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "audio_control"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CAudioControlPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(256), S2CAudioControlPayload::audioKey,
                        ByteBufCodecs.stringUtf8(24), S2CAudioControlPayload::command,
                        ByteBufCodecs.FLOAT, S2CAudioControlPayload::seekSec,
                        S2CAudioControlPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CSoundCuePayload(String soundId, float volume, float pitch) implements CustomPacketPayload {
        public static final Type<S2CSoundCuePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "sound_cue"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CSoundCuePayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(256), S2CSoundCuePayload::soundId,
                        ByteBufCodecs.FLOAT, S2CSoundCuePayload::volume,
                        ByteBufCodecs.FLOAT, S2CSoundCuePayload::pitch,
                        S2CSoundCuePayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SHostActionPayload(String action, String json) implements CustomPacketPayload {
        public static final Type<C2SHostActionPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "host_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SHostActionPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(64), C2SHostActionPayload::action,
                        ByteBufCodecs.stringUtf8(8192), C2SHostActionPayload::json,
                        C2SHostActionPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SPlayerActionPayload(String action, String json) implements CustomPacketPayload {
        public static final Type<C2SPlayerActionPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "player_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SPlayerActionPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(64), C2SPlayerActionPayload::action,
                        ByteBufCodecs.stringUtf8(4096), C2SPlayerActionPayload::json,
                        C2SPlayerActionPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SBuzzPayload() implements CustomPacketPayload {
        public static final Type<C2SBuzzPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusSiGameMod.MOD_ID, "buzz"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SBuzzPayload> CODEC =
                StreamCodec.unit(new C2SBuzzPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("2");
        reg.playToClient(S2CStateSyncPayload.TYPE, S2CStateSyncPayload.CODEC, SiGameNetworking::handleStateSyncClient);
        reg.playToClient(S2CHostSecretPayload.TYPE, S2CHostSecretPayload.CODEC, SiGameNetworking::handleHostSecretClient);
        reg.playToClient(S2CPlayerPrivatePayload.TYPE, S2CPlayerPrivatePayload.CODEC, SiGameNetworking::handlePlayerPrivateClient);
        reg.playToClient(S2CImagePayload.TYPE, S2CImagePayload.CODEC, SiGameNetworking::handleImageClient);
        reg.playToClient(S2CAudioChunkPayload.TYPE, S2CAudioChunkPayload.CODEC, SiGameNetworking::handleAudioChunkClient);
        reg.playToClient(S2CAudioControlPayload.TYPE, S2CAudioControlPayload.CODEC, SiGameNetworking::handleAudioControlClient);
        reg.playToClient(S2CSoundCuePayload.TYPE, S2CSoundCuePayload.CODEC, SiGameNetworking::handleSoundCueClient);
        reg.playToServer(C2SHostActionPayload.TYPE, C2SHostActionPayload.CODEC, SiGameNetworking::handleHostActionServer);
        reg.playToServer(C2SPlayerActionPayload.TYPE, C2SPlayerActionPayload.CODEC, SiGameNetworking::handlePlayerActionServer);
        reg.playToServer(C2SBuzzPayload.TYPE, C2SBuzzPayload.CODEC, SiGameNetworking::handleBuzzServer);
    }

    public static void sendToAll(MinecraftServer server, CustomPacketPayload payload) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    public static void sendToPlayer(ServerPlayer sp, CustomPacketPayload payload) {
        if (sp != null) {
            PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    public static void sendAudioChunksToAll(MinecraftServer server, String audioKey, String format, byte[] bytes) {
        if (server == null || bytes == null || bytes.length == 0) return;
        int total = (bytes.length + AUDIO_CHUNK_SIZE - 1) / AUDIO_CHUNK_SIZE;
        if (total > MAX_AUDIO_CHUNKS) return;
        for (int i = 0; i < total; i++) {
            int start = i * AUDIO_CHUNK_SIZE;
            int end = Math.min(bytes.length, start + AUDIO_CHUNK_SIZE);
            byte[] slice = Arrays.copyOfRange(bytes, start, end);
            sendToAll(server, new S2CAudioChunkPayload(audioKey, format, i, total, slice));
        }
    }

    public static void sendAudioChunksToPlayer(ServerPlayer sp, String audioKey, String format, byte[] bytes) {
        if (sp == null || bytes == null || bytes.length == 0) return;
        int total = (bytes.length + AUDIO_CHUNK_SIZE - 1) / AUDIO_CHUNK_SIZE;
        if (total > MAX_AUDIO_CHUNKS) return;
        for (int i = 0; i < total; i++) {
            int start = i * AUDIO_CHUNK_SIZE;
            int end = Math.min(bytes.length, start + AUDIO_CHUNK_SIZE);
            byte[] slice = Arrays.copyOfRange(bytes, start, end);
            sendToPlayer(sp, new S2CAudioChunkPayload(audioKey, format, i, total, slice));
        }
    }

    private static void handleStateSyncClient(S2CStateSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handleStateSync(payload.json());
            }
        });
    }

    private static void handleHostSecretClient(S2CHostSecretPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handleHostSecret(payload.json(), payload.openPanel());
            }
        });
    }

    private static void handlePlayerPrivateClient(S2CPlayerPrivatePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handlePlayerPrivate(payload.json());
            }
        });
    }

    private static void handleImageClient(S2CImagePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handleQuestionImage(payload.imageKey(), payload.pngBytes());
            }
        });
    }

    private static void handleAudioChunkClient(S2CAudioChunkPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handleAudioChunk(payload.audioKey(), payload.format(),
                        payload.chunkIndex(), payload.totalChunks(), payload.data());
            }
        });
    }

    private static void handleAudioControlClient(S2CAudioControlPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handleAudioControl(payload.audioKey(), payload.command(), payload.seekSec());
            }
        });
    }

    private static void handleSoundCueClient(S2CSoundCuePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                SiGameClient.handleSoundCue(payload.soundId(), payload.volume(), payload.pitch());
            }
        });
    }

    private static void handleHostActionServer(C2SHostActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                SiGameManager.handleHostAction(sp, payload.action(), payload.json());
            }
        });
    }

    private static void handlePlayerActionServer(C2SPlayerActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                SiGameManager.handlePlayerAction(sp, payload.action(), payload.json());
            }
        });
    }

    private static void handleBuzzServer(C2SBuzzPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                SiGameManager.handleFallbackBuzz(sp);
            }
        });
    }
}
