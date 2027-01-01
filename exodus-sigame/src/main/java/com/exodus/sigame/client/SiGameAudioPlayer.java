package com.exodus.sigame.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.neoforged.fml.loading.FMLPaths;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

public final class SiGameAudioPlayer {
    public static final int EQ_BARS = 24;
    private static final int EQ_SLICE_MS = 50;
    private static final int MAX_CACHED_CLIPS = 16;
    private static final long MAX_CACHED_BYTES = 48L * 1024L * 1024L;
    private static final String CLIENT_CFG_NAME = "exodus_sigame_client.json";

    public record DecodedPcm(short[] pcm, int channels, int sampleRate, float durationSec, float[][] eqBars) {}

    private record RawClip(String format, byte[] bytes) {}

    private record PendingDecoded(String key, long generation, DecodedPcm pcm, boolean startPaused) {}

    private static final class PartialClip {
        final String format;
        final int totalChunks;
        final byte[][] chunks;
        int received = 0;

        PartialClip(String format, int totalChunks) {
            this.format = format;
            this.totalChunks = totalChunks;
            this.chunks = new byte[totalChunks][];
        }

        boolean addChunk(int idx, byte[] data) {
            if (idx < 0 || idx >= totalChunks) return false;
            if (chunks[idx] == null) received++;
            chunks[idx] = data;
            return received >= totalChunks;
        }

        byte[] assemble() {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (byte[] c : chunks) {
                if (c != null) out.write(c, 0, c.length);
            }
            return out.toByteArray();
        }
    }

    private static final Map<String, PartialClip> PARTIALS = new ConcurrentHashMap<>();
    private static final Map<String, RawClip> RAW_CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, RawClip> eldest) {
            if (size() > MAX_CACHED_CLIPS) return true;
            long total = 0L;
            for (RawClip rc : values()) total += rc.bytes().length;
            return total > MAX_CACHED_BYTES;
        }
    };

    private static final ExecutorService DECODE_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "exodus-sigame-audio-decode");
        t.setDaemon(true);
        return t;
    });

    private static final AtomicReference<PendingDecoded> PENDING_UPLOAD = new AtomicReference<>(null);
    private static volatile long decodeGen = 0L;

    // OpenAL handles (only touched on client thread!)
    private static int alSource = 0;
    private static int alBuffer = 0;
    private static float lastAppliedGain = -1.0f;

    // Active playback state
    private static volatile String activeKey = "";
    private static volatile String pendingPlayKey = "";
    private static volatile boolean pendingPlayPaused = false;
    private static volatile boolean loading = false;
    private static volatile boolean playing = false;
    private static volatile boolean paused = false;
    private static volatile float durationSec = 0.0f;
    private static volatile float[][] activeEqSlices = new float[0][0];
    private static final float[] SMOOTH_EQ = new float[EQ_BARS];
    private static long lastEqUpdateMs = 0L;

    // Volume persistence
    private static volatile float userVolume = 0.75f;
    private static boolean volumeLoaded = false;

    static {
        Arrays.fill(SMOOTH_EQ, 0.05f);
    }

    private SiGameAudioPlayer() {}

    public static void ensureVolumeLoaded() {
        if (volumeLoaded) return;
        volumeLoaded = true;
        try {
            Path p = FMLPaths.CONFIGDIR.get().resolve(CLIENT_CFG_NAME);
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("audioVolume")) {
                    userVolume = clamp01(o.get("audioVolume").getAsFloat());
                }
                if (o.has("showPodiumPlaques")) {
                    SiGameClientState.showPodiumPlaques = o.get("showPodiumPlaques").getAsBoolean();
                }
            }
        } catch (Throwable ignored) {}
    }

    public static void saveClientPrefs() {
        try {
            Path p = FMLPaths.CONFIGDIR.get().resolve(CLIENT_CFG_NAME);
            Files.createDirectories(p.getParent());
            JsonObject o = new JsonObject();
            o.addProperty("audioVolume", userVolume);
            o.addProperty("showPodiumPlaques", SiGameClientState.showPodiumPlaques);
            Files.writeString(p, o.toString(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {}
    }

    public static float getVolume() {
        ensureVolumeLoaded();
        return userVolume;
    }

    public static void adjustVolume(float delta) {
        ensureVolumeLoaded();
        userVolume = Math.round(clamp01(userVolume + delta) * 20.0f) / 20.0f;
        saveClientPrefs();
        if (alSource != 0) {
            try {
                float g = getEffectiveGain();
                if (Math.abs(g - lastAppliedGain) > 0.005f) {
                    AL10.alSourcef(alSource, AL10.AL_GAIN, g);
                    lastAppliedGain = g;
                }
            } catch (Throwable ignored) {}
        }
    }

    private static float getEffectiveGain() {
        if (!SiGameClientState.isLocalPlayerInEventZone()) return 0.0f;
        float master = 1.0f;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null) {
                master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
            }
        } catch (Throwable ignored) {}
        return clamp01(getVolume() * master);
    }

    public static void onAudioChunk(String audioKey, String format, int chunkIndex, int totalChunks, byte[] data) {
        if (audioKey == null || audioKey.isBlank() || totalChunks < 1 || data == null) return;
        PartialClip pc = PARTIALS.computeIfAbsent(audioKey, k -> new PartialClip(format, totalChunks));
        if (pc.totalChunks != totalChunks) {
            pc = new PartialClip(format, totalChunks);
            PARTIALS.put(audioKey, pc);
        }
        boolean done = pc.addChunk(chunkIndex, data);
        if (done) {
            PARTIALS.remove(audioKey);
            byte[] full = pc.assemble();
            synchronized (RAW_CACHE) {
                RAW_CACHE.put(audioKey, new RawClip(pc.format, full));
            }
            if (audioKey.equals(pendingPlayKey)) {
                String k = pendingPlayKey;
                boolean sp = pendingPlayPaused;
                pendingPlayKey = "";
                startDecodeAsync(k, sp);
            }
        }
    }

    public static void onAudioControl(String audioKey, String command, float seekSec) {
        if (command == null) return;
        switch (command) {
            case "PLAY" -> {
                if (audioKey == null || audioKey.isBlank()) return;
                activeKey = audioKey;
                RawClip cached;
                synchronized (RAW_CACHE) {
                    cached = RAW_CACHE.get(audioKey);
                }
                if (cached != null) {
                    pendingPlayKey = "";
                    startDecodeAsync(audioKey, false);
                } else {
                    loading = true;
                    playing = false;
                    paused = false;
                    pendingPlayKey = audioKey;
                    pendingPlayPaused = false;
                }
            }
            case "PAUSE" -> {
                if (loading || !pendingPlayKey.isBlank()) {
                    pendingPlayPaused = true;
                    paused = true;
                    playing = false;
                } else if (alSource != 0) {
                    try {
                        AL10.alSourcePause(alSource);
                        paused = true;
                        playing = false;
                    } catch (Throwable ignored) {}
                }
            }
            case "RESUME" -> {
                if (loading || !pendingPlayKey.isBlank()) {
                    pendingPlayPaused = false;
                    paused = false;
                } else if (alSource != 0) {
                    try {
                        AL10.alSourcef(alSource, AL10.AL_GAIN, getEffectiveGain());
                        AL10.alSourcePlay(alSource);
                        paused = false;
                        playing = true;
                    } catch (Throwable ignored) {}
                }
            }
            case "STOP" -> stopPlaybackOnly();
            default -> {}
        }
    }

    private static void startDecodeAsync(String key, boolean startPaused) {
        RawClip clip;
        synchronized (RAW_CACHE) {
            clip = RAW_CACHE.get(key);
        }
        if (clip == null) {
            loading = false;
            return;
        }
        final long gen = ++decodeGen;
        loading = true;
        activeKey = key;
        paused = startPaused;
        DECODE_EXEC.submit(() -> {
            try {
                DecodedPcm pcm = decodeAudio(clip.format(), clip.bytes());
                if (pcm != null && gen == decodeGen) {
                    PENDING_UPLOAD.set(new PendingDecoded(key, gen, pcm, pendingPlayPaused || startPaused));
                }
            } catch (Throwable ignored) {
                if (gen == decodeGen) loading = false;
            }
        });
    }

    public static void tick() {
        ensureVolumeLoaded();
        PendingDecoded ready = PENDING_UPLOAD.getAndSet(null);
        if (ready != null && ready.generation() == decodeGen) {
            uploadAndPlay(ready);
        }

        if (alSource != 0) {
            try {
                int state = AL10.alGetSourcei(alSource, AL10.AL_SOURCE_STATE);
                if (state == AL10.AL_PLAYING) {
                    playing = true;
                    paused = false;
                    float g = getEffectiveGain();
                    if (Math.abs(g - lastAppliedGain) > 0.005f) {
                        AL10.alSourcef(alSource, AL10.AL_GAIN, g);
                        lastAppliedGain = g;
                    }
                } else if (state == AL10.AL_PAUSED) {
                    playing = false;
                    paused = true;
                } else if (state == AL10.AL_STOPPED && playing) {
                    playing = false;
                    paused = false;
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void uploadAndPlay(PendingDecoded pd) {
        releaseAlSourceAndBuffer();
        DecodedPcm d = pd.pcm();
        if (d.pcm().length == 0 || d.sampleRate() <= 0) {
            loading = false;
            return;
        }
        ShortBuffer sb = null;
        try {
            int format = d.channels() >= 2 ? AL10.AL_FORMAT_STEREO16 : AL10.AL_FORMAT_MONO16;
            sb = MemoryUtil.memAllocShort(d.pcm().length);
            sb.put(d.pcm()).flip();

            alBuffer = AL10.alGenBuffers();
            AL10.alBufferData(alBuffer, format, sb, d.sampleRate());

            alSource = AL10.alGenSources();
            AL10.alSourcei(alSource, AL10.AL_BUFFER, alBuffer);
            AL10.alSourcei(alSource, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(alSource, AL10.AL_POSITION, 0.0f, 0.0f, 0.0f);
            float g = getEffectiveGain();
            AL10.alSourcef(alSource, AL10.AL_GAIN, g);
            lastAppliedGain = g;

            durationSec = d.durationSec();
            activeEqSlices = d.eqBars();
            activeKey = pd.key();
            loading = false;

            if (pd.startPaused()) {
                AL10.alSourcePlay(alSource);
                AL10.alSourcePause(alSource);
                playing = false;
                paused = true;
            } else {
                AL10.alSourcePlay(alSource);
                playing = true;
                paused = false;
            }
        } catch (Throwable ignored) {
            releaseAlSourceAndBuffer();
            loading = false;
            playing = false;
            paused = false;
        } finally {
            if (sb != null) MemoryUtil.memFree(sb);
        }
    }

    private static void stopPlaybackOnly() {
        decodeGen++;
        PENDING_UPLOAD.set(null);
        pendingPlayKey = "";
        pendingPlayPaused = false;
        loading = false;
        playing = false;
        paused = false;
        durationSec = 0.0f;
        activeKey = "";
        activeEqSlices = new float[0][0];
        releaseAlSourceAndBuffer();
    }

    private static void releaseAlSourceAndBuffer() {
        try {
            if (alSource != 0) {
                AL10.alSourceStop(alSource);
                AL10.alSourcei(alSource, AL10.AL_BUFFER, 0);
                AL10.alDeleteSources(alSource);
                alSource = 0;
            }
            if (alBuffer != 0) {
                AL10.alDeleteBuffers(alBuffer);
                alBuffer = 0;
            }
        } catch (Throwable ignored) {
            alSource = 0;
            alBuffer = 0;
            lastAppliedGain = -1.0f;
        }
    }

    public static void cleanupAll() {
        stopPlaybackOnly();
        PARTIALS.clear();
        synchronized (RAW_CACHE) {
            RAW_CACHE.clear();
        }
        Arrays.fill(SMOOTH_EQ, 0.05f);
    }

    public static boolean isActive() {
        return !activeKey.isBlank() && (loading || playing || paused || durationSec > 0.0f);
    }

    public static boolean isPlaying() { return playing; }
    public static boolean isPaused() { return paused; }
    public static boolean isLoading() { return loading; }
    public static String getActiveAudioKey() { return activeKey; }
    public static float getDurationSec() { return durationSec; }

    public static float getPositionSec() {
        if (alSource == 0) return 0.0f;
        try {
            return Math.max(0.0f, AL10.alGetSourcef(alSource, AL11.AL_SEC_OFFSET));
        } catch (Throwable ignored) {
            return 0.0f;
        }
    }

    public static float getPlaybackFraction() {
        if (durationSec <= 0.01f) return 0.0f;
        return clamp01(getPositionSec() / durationSec);
    }

    public static float[] getCurrentEqualizerBars() {
        long now = System.currentTimeMillis();
        float dt = lastEqUpdateMs == 0L ? 0.016f : Math.min(0.1f, Math.max(0.001f, (now - lastEqUpdateMs) / 1000.0f));
        lastEqUpdateMs = now;
        float smooth = Math.min(1.0f, dt * 14.0f);

        float[][] slices = activeEqSlices;
        float[] target = null;
        if (playing && slices.length > 0) {
            int idx = (int) (getPositionSec() * 1000.0f / EQ_SLICE_MS);
            if (idx >= 0 && idx < slices.length) {
                target = slices[idx];
            }
        }
        for (int i = 0; i < EQ_BARS; i++) {
            float want = target != null ? target[i] : (paused ? 0.14f : 0.05f);
            SMOOTH_EQ[i] += (want - SMOOTH_EQ[i]) * smooth;
        }
        return SMOOTH_EQ;
    }

    /** Public test hook (no OpenAL context required). */
    public static DecodedPcm decodeForTest(String format, byte[] bytes) throws Exception {
        return decodeAudio(format, bytes);
    }

    private static DecodedPcm decodeAudio(String format, byte[] bytes) throws Exception {
        if (format == null || bytes == null || bytes.length == 0) return null;
        return switch (format.toLowerCase()) {
            case "mp3" -> decodeMp3(bytes);
            case "ogg", "oga" -> decodeOgg(bytes);
            case "wav" -> decodeWav(bytes);
            default -> null;
        };
    }

    private static DecodedPcm decodeMp3(byte[] bytes) throws Exception {
        Bitstream bitstream = new Bitstream(new ByteArrayInputStream(bytes));
        Decoder decoder = new Decoder();
        int sampleRate = 44100;
        int channels = 2;
        short[] acc = new short[65536];
        int pos = 0;
        final int maxSamples = 48000 * 2 * 180; // safety cap (~3 min stereo)

        try {
            Header h;
            while ((h = bitstream.readFrame()) != null) {
                SampleBuffer out = (SampleBuffer) decoder.decodeFrame(h, bitstream);
                if (out != null) {
                    sampleRate = out.getSampleFrequency();
                    channels = Math.max(1, Math.min(2, out.getChannelCount()));
                    short[] frame = out.getBuffer();
                    int len = out.getBufferLength();
                    if (pos + len > maxSamples) {
                        bitstream.closeFrame();
                        break;
                    }
                    if (pos + len > acc.length) {
                        int nextLen = Math.max(acc.length * 2, pos + len);
                        acc = Arrays.copyOf(acc, nextLen);
                    }
                    System.arraycopy(frame, 0, acc, pos, len);
                    pos += len;
                }
                bitstream.closeFrame();
            }
        } finally {
            try { bitstream.close(); } catch (Throwable ignored) {}
        }
        if (pos == 0) return null;
        short[] pcm = Arrays.copyOf(acc, pos);
        float dur = (float) pos / (float) (sampleRate * channels);
        return new DecodedPcm(pcm, channels, sampleRate, dur, buildEqualizerSlices(pcm, channels, sampleRate));
    }

    private static DecodedPcm decodeOgg(byte[] bytes) {
        ByteBuffer nativeData = MemoryUtil.memAlloc(bytes.length);
        ShortBuffer decoded = null;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            nativeData.put(bytes).flip();
            IntBuffer chBuf = stack.mallocInt(1);
            IntBuffer srBuf = stack.mallocInt(1);
            decoded = STBVorbis.stb_vorbis_decode_memory(nativeData, chBuf, srBuf);
            if (decoded == null) return null;
            int channels = Math.max(1, Math.min(2, chBuf.get(0)));
            int sampleRate = srBuf.get(0);
            int len = decoded.remaining();
            short[] pcm = new short[len];
            decoded.get(pcm);
            float dur = (float) len / (float) (sampleRate * channels);
            return new DecodedPcm(pcm, channels, sampleRate, dur, buildEqualizerSlices(pcm, channels, sampleRate));
        } finally {
            if (decoded != null) MemoryUtil.memFree(decoded);
            MemoryUtil.memFree(nativeData);
        }
    }

    private static DecodedPcm decodeWav(byte[] bytes) throws Exception {
        try (AudioInputStream rawIn = AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes))) {
            AudioFormat base = rawIn.getFormat();
            int sr = (int) Math.max(8000, base.getSampleRate());
            int ch = Math.max(1, Math.min(2, base.getChannels()));
            AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, sr, 16, ch, ch * 2, sr, false);
            try (AudioInputStream pcmIn = AudioSystem.getAudioInputStream(target, rawIn)) {
                byte[] pcmBytes = pcmIn.readAllBytes();
                int samples = pcmBytes.length / 2;
                short[] pcm = new short[samples];
                for (int i = 0; i < samples; i++) {
                    int lo = pcmBytes[i * 2] & 0xFF;
                    int hi = pcmBytes[i * 2 + 1];
                    pcm[i] = (short) ((hi << 8) | lo);
                }
                float dur = (float) samples / (float) (sr * ch);
                return new DecodedPcm(pcm, ch, sr, dur, buildEqualizerSlices(pcm, ch, sr));
            }
        }
    }

    private static float[][] buildEqualizerSlices(short[] pcm, int channels, int sampleRate) {
        if (pcm.length == 0 || sampleRate <= 0 || channels <= 0) return new float[0][0];
        int framesPerSlice = Math.max(1, (sampleRate * EQ_SLICE_MS) / 1000);
        int samplesPerSlice = framesPerSlice * channels;
        int sliceCount = Math.max(1, (pcm.length + samplesPerSlice - 1) / samplesPerSlice);
        float[][] out = new float[sliceCount][EQ_BARS];

        float globalPeak = 0.05f;
        for (int s = 0; s < sliceCount; s++) {
            int start = s * samplesPerSlice;
            int end = Math.min(pcm.length, start + samplesPerSlice);
            int span = Math.max(1, end - start);
            double prev = 0.0;
            for (int b = 0; b < EQ_BARS; b++) {
                int bStart = start + (int) ((long) b * span / EQ_BARS);
                int bEnd = Math.min(end, start + (int) ((long) (b + 1) * span / EQ_BARS));
                if (bEnd <= bStart) bEnd = Math.min(end, bStart + 1);
                double sumSq = 0.0;
                double diffSq = 0.0;
                int cnt = 0;
                for (int i = bStart; i < bEnd; i += channels) {
                    double v = pcm[i] / 32768.0;
                    sumSq += v * v;
                    double d = v - prev;
                    diffSq += d * d;
                    prev = v;
                    cnt++;
                }
                float rms = (float) Math.sqrt(sumSq / Math.max(1, cnt));
                float hf = (float) Math.sqrt(diffSq / Math.max(1, cnt));
                // Blend low/mid/high energy across bar index for a pleasing musical silhouette
                float w = (float) b / (EQ_BARS - 1);
                float val = rms * (1.0f - 0.55f * w) + hf * (0.25f + 0.85f * w);
                out[s][b] = val;
                if (val > globalPeak) globalPeak = val;
            }
        }
        float norm = 1.0f / Math.max(0.08f, globalPeak);
        for (int s = 0; s < sliceCount; s++) {
            for (int b = 0; b < EQ_BARS; b++) {
                float v = clamp01(out[s][b] * norm * 1.15f);
                out[s][b] = Math.max(0.06f, (float) Math.pow(v, 0.72));
            }
        }
        return out;
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }
}
