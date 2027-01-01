package com.exodus.sigame.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WebcamBridge {
    private static boolean webcamChecked = false;
    private static Object webcamManagerInstance = null;
    private static MethodHandle webcamGetHandle = null;
    private static MethodHandle webcamGetRenderDataHandle = null;
    private static MethodHandle webcamTextureIdHandle = null;

    private static boolean voiceChecked = false;
    private static MethodHandle vcGetClientHandle = null;
    private static MethodHandle vcGetTalkCacheHandle = null;
    private static MethodHandle vcIsTalkingHandle = null;

    private record CachedAspect(float ratio, long expiresAtMs) {}
    private record CachedTalk(boolean talking, long expiresAtMs) {}
    private static final Map<Integer, CachedAspect> ASPECT_CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, CachedTalk> TALK_CACHE = new ConcurrentHashMap<>();
    private static final float DEFAULT_WEBCAM_ASPECT = 16.0f / 9.0f;
    private static final long TALK_CACHE_TTL_MS = 80L;

    private WebcamBridge() {}

    public static void clearCaches() {
        ASPECT_CACHE.clear();
        TALK_CACHE.clear();
    }

    /**
     * Read-only lookup of DimasKama's Webcam live texture for a player UUID.
     * Does NOT suppress or alter webcam rendering on player heads in the world.
     */
    public static ResourceLocation getWebcamTexture(UUID playerUuid) {
        if (playerUuid == null) return null;
        if (!webcamChecked) {
            webcamChecked = true;
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                Class<?> mgrCls = Class.forName("ru.dimaskama.webcam.client.DisplayingVideoManager");
                Field instField = mgrCls.getField("INSTANCE");
                webcamManagerInstance = instField.get(null);
                webcamGetHandle = lookup.unreflect(mgrCls.getMethod("get", UUID.class));

                Class<?> dvCls = Class.forName("ru.dimaskama.webcam.client.DisplayingVideo");
                webcamGetRenderDataHandle = lookup.unreflect(dvCls.getMethod("getRenderData"));

                Class<?> rdCls = Class.forName("ru.dimaskama.webcam.client.DisplayingVideo$RenderData");
                webcamTextureIdHandle = lookup.unreflect(rdCls.getMethod("textureId"));
            } catch (Throwable ignored) {
                webcamManagerInstance = null;
                webcamGetHandle = null;
            }
        }
        if (webcamManagerInstance == null || webcamGetHandle == null) return null;
        try {
            Object video = webcamGetHandle.invoke(webcamManagerInstance, playerUuid);
            if (video == null) return null;
            Object renderData = webcamGetRenderDataHandle.invoke(video);
            if (renderData == null) return null;
            Object tex = webcamTextureIdHandle.invoke(renderData);
            return (tex instanceof ResourceLocation rl) ? rl : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Reads true width/height aspect ratio of a webcam texture (cached 2s per GL texture id
     * so we never stall the render pipeline every frame).
     */
    public static float getTextureAspectRatio(ResourceLocation texId) {
        if (texId == null) return DEFAULT_WEBCAM_ASPECT;
        try {
            AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(texId);
            if (tex == null) return DEFAULT_WEBCAM_ASPECT;
            if (tex instanceof DynamicTexture dt && dt.getPixels() != null) {
                int w = dt.getPixels().getWidth();
                int h = dt.getPixels().getHeight();
                if (w > 0 && h > 0) {
                    return clampAspect((float) w / (float) h);
                }
            }
            int glId = tex.getId();
            if (glId <= 0) return DEFAULT_WEBCAM_ASPECT;
            long now = System.currentTimeMillis();
            CachedAspect cached = ASPECT_CACHE.get(glId);
            if (cached != null && now < cached.expiresAtMs()) {
                return cached.ratio();
            }
            int prevBound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            int w;
            int h;
            try {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, glId);
                w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
                h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            } finally {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevBound);
            }
            float ratio = (w > 0 && h > 0) ? clampAspect((float) w / (float) h) : DEFAULT_WEBCAM_ASPECT;
            ASPECT_CACHE.put(glId, new CachedAspect(ratio, now + 2000L));
            return ratio;
        } catch (Throwable ignored) {
            return DEFAULT_WEBCAM_ASPECT;
        }
    }

    private static float clampAspect(float r) {
        return Math.max(0.4f, Math.min(3.0f, r));
    }

    public static boolean isWebcamModDetected() {
        if (!webcamChecked) getWebcamTexture(new UUID(0, 0));
        return webcamManagerInstance != null;
    }

    /**
     * Low-latency client-side speaking indicator from Simple Voice Chat's TalkCache.
     */
    public static boolean isPlayerTalkingClient(UUID playerUuid) {
        if (playerUuid == null) return false;
        if (!voiceChecked) {
            voiceChecked = true;
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                Class<?> cmCls = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager");
                vcGetClientHandle = lookup.unreflect(cmCls.getMethod("getClient"));
                Class<?> cvCls = Class.forName("de.maxhenkel.voicechat.voice.client.ClientVoicechat");
                vcGetTalkCacheHandle = lookup.unreflect(cvCls.getMethod("getTalkCache"));
                Class<?> tcCls = Class.forName("de.maxhenkel.voicechat.voice.client.TalkCache");
                vcIsTalkingHandle = lookup.unreflect(tcCls.getMethod("isTalking", UUID.class));
            } catch (Throwable ignored) {
                vcGetClientHandle = null;
            }
        }
        if (vcGetClientHandle == null) return false;
        long now = System.currentTimeMillis();
        CachedTalk cached = TALK_CACHE.get(playerUuid);
        if (cached != null && now < cached.expiresAtMs()) {
            return cached.talking();
        }
        boolean talking = false;
        try {
            Object client = vcGetClientHandle.invoke();
            if (client != null) {
                Object talkCache = vcGetTalkCacheHandle.invoke(client);
                if (talkCache != null) {
                    talking = (boolean) vcIsTalkingHandle.invoke(talkCache, playerUuid);
                }
            }
        } catch (Throwable ignored) {
            talking = false;
        }
        TALK_CACHE.put(playerUuid, new CachedTalk(talking, now + TALK_CACHE_TTL_MS));
        return talking;
    }
}
