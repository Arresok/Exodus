package com.exodus.sigame;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.imageio.ImageIO;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class SiGamePackLoader {
    public static final String DEFAULT_PACK_ID = "winter_exodus";
    public static final int MAX_AUDIO_BYTES = 6 * 1024 * 1024;
    private static final int MAX_IMG_W = 640;
    private static final int MAX_IMG_H = 360;
    private static final int MAX_IMG_BYTES = 180 * 1024; // safe under 256 KB packet limit
    private static final int MAX_CACHED_IMAGES = 32;
    private static final int MAX_CACHED_AUDIOS = 12;
    private static final long MAX_AUDIO_CACHE_BYTES = 36L * 1024L * 1024L;

    public record AudioBlob(String format, byte[] bytes) {}

    private sealed interface MediaSource permits FileSource, ZipSource {}
    private record FileSource(Path path, String formatHint) implements MediaSource {}
    private record ZipSource(Path zipPath, String entryName, String formatHint) implements MediaSource {}

    private final Map<String, SiGamePack.Pack> packs = new LinkedHashMap<>();
    private final Map<String, MediaSource> imageSources = new ConcurrentHashMap<>();
    private final Map<String, MediaSource> audioSources = new ConcurrentHashMap<>();
    private final Map<String, byte[]> imageCache = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > MAX_CACHED_IMAGES;
        }
    };
    private final Map<String, AudioBlob> audioCache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, AudioBlob> eldest) {
            return size() > MAX_CACHED_AUDIOS;
        }
    };
    private long audioCacheBytes = 0L;
    private final List<String> lastWarnings = new ArrayList<>();

    public synchronized void reload(Path configDir) {
        packs.clear();
        imageSources.clear();
        audioSources.clear();
        synchronized (imageCache) {
            imageCache.clear();
        }
        synchronized (audioCache) {
            audioCache.clear();
            audioCacheBytes = 0L;
        }
        lastWarnings.clear();

        try {
            Files.createDirectories(configDir);
            Path defaultFile = configDir.resolve(DEFAULT_PACK_ID + ".json");
            if (!Files.exists(defaultFile)) {
                extractDefaultPack(defaultFile);
            }

            List<Path> files = new ArrayList<>();
            try (var stream = Files.list(configDir)) {
                stream.filter(Files::isRegularFile).forEach(files::add);
            }
            files.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));

            for (Path file : files) {
                String name = file.getFileName().toString();
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.equals("rewards.json") || lower.equals("exodus_sigame_client.json")) continue;
                try {
                    if (lower.endsWith(".json")) {
                        SiGamePack.Pack pack = loadJsonPack(file, configDir);
                        if (pack != null && !pack.rounds().isEmpty()) {
                            packs.put(pack.id(), pack);
                        }
                    } else if (lower.endsWith(".siq")) {
                        SiGamePack.Pack pack = loadSiqPack(file);
                        if (pack != null && !pack.rounds().isEmpty()) {
                            packs.put(pack.id(), pack);
                        }
                    }
                } catch (Throwable t) {
                    lastWarnings.add("Ошибка загрузки " + name + ": " + t.getMessage());
                }
            }
        } catch (Throwable t) {
            lastWarnings.add("Ошибка каталога паков: " + t.getMessage());
        }
    }

    private void extractDefaultPack(Path target) {
        try (InputStream in = SiGamePackLoader.class.getResourceAsStream("/assets/exodus_sigame/packs/" + DEFAULT_PACK_ID + ".json")) {
            if (in != null) {
                Files.copy(in, target);
            }
        } catch (Throwable t) {
            lastWarnings.add("Не удалось извлечь демо-пак: " + t.getMessage());
        }
    }

    public synchronized List<SiGamePack.Pack> getPacks() {
        return List.copyOf(packs.values());
    }

    public synchronized SiGamePack.Pack getPack(String id) {
        if (id == null) return null;
        return packs.get(id);
    }

    public synchronized SiGamePack.Pack getFirstPack() {
        SiGamePack.Pack def = packs.get(DEFAULT_PACK_ID);
        if (def != null) return def;
        return packs.isEmpty() ? null : packs.values().iterator().next();
    }

    public byte[] getImageBytes(String imageKey) {
        if (imageKey == null || imageKey.isBlank()) return null;
        synchronized (imageCache) {
            byte[] cached = imageCache.get(imageKey);
            if (cached != null) return cached;
        }
        MediaSource src = imageSources.get(imageKey);
        if (src == null) return null;
        try {
            byte[] raw = readMediaSourceBytes(src, Integer.MAX_VALUE);
            if (raw == null) return null;
            byte[] png = transcodeToSafePng(raw);
            if (png == null) return null;
            synchronized (imageCache) {
                imageCache.put(imageKey, png);
            }
            return png;
        } catch (Throwable t) {
            synchronized (this) {
                lastWarnings.add("Изображение " + imageKey + " не загружено: " + t.getMessage());
            }
            return null;
        }
    }

    public AudioBlob getAudioBlob(String audioKey) {
        if (audioKey == null || audioKey.isBlank()) return null;
        synchronized (audioCache) {
            AudioBlob cached = audioCache.get(audioKey);
            if (cached != null) return cached;
        }
        MediaSource src = audioSources.get(audioKey);
        if (src == null) return null;
        try {
            byte[] data = readMediaSourceBytes(src, MAX_AUDIO_BYTES);
            if (data == null) return null;
            String hint = src instanceof FileSource fs ? fs.formatHint() : ((ZipSource) src).formatHint();
            String fmt = hint != null ? hint : detectAudioFormat(null, data);
            if (fmt == null) return null;
            AudioBlob blob = new AudioBlob(fmt, data);
            putAudioCache(audioKey, blob);
            return blob;
        } catch (Throwable t) {
            synchronized (this) {
                lastWarnings.add("Аудио " + audioKey + " не загружено: " + t.getMessage());
            }
            return null;
        }
    }

    public int getCachedImageCount() {
        synchronized (imageCache) {
            return imageCache.size();
        }
    }

    public int getCachedAudioCount() {
        synchronized (audioCache) {
            return audioCache.size();
        }
    }

    private void putAudioCache(String key, AudioBlob blob) {
        synchronized (audioCache) {
            AudioBlob prev = audioCache.put(key, blob);
            if (prev != null) audioCacheBytes -= prev.bytes().length;
            audioCacheBytes += blob.bytes().length;
            var it = audioCache.entrySet().iterator();
            while (it.hasNext() && (audioCacheBytes > MAX_AUDIO_CACHE_BYTES || audioCache.size() > MAX_CACHED_AUDIOS)) {
                Map.Entry<String, AudioBlob> oldest = it.next();
                audioCacheBytes -= oldest.getValue().bytes().length;
                it.remove();
            }
            if (audioCacheBytes < 0L) audioCacheBytes = 0L;
        }
    }

    private static byte[] readMediaSourceBytes(MediaSource src, int maxBytes) throws Exception {
        if (src instanceof FileSource fs) {
            if (!Files.isRegularFile(fs.path())) return null;
            if (maxBytes != Integer.MAX_VALUE && Files.size(fs.path()) > maxBytes) return null;
            try (InputStream in = Files.newInputStream(fs.path())) {
                return maxBytes == Integer.MAX_VALUE ? in.readAllBytes() : readLimitedBytes(in, maxBytes);
            }
        }
        ZipSource zs = (ZipSource) src;
        if (!Files.isRegularFile(zs.zipPath())) return null;
        try (ZipFile zip = new ZipFile(zs.zipPath().toFile(), StandardCharsets.UTF_8)) {
            ZipEntry ze = zip.getEntry(zs.entryName());
            if (ze == null) return null;
            if (maxBytes != Integer.MAX_VALUE && ze.getSize() > maxBytes) return null;
            try (InputStream in = zip.getInputStream(ze)) {
                return maxBytes == Integer.MAX_VALUE ? in.readAllBytes() : readLimitedBytes(in, maxBytes);
            }
        }
    }

    private static byte[] readHeader4(InputStream in) throws Exception {
        byte[] hdr = new byte[4];
        int off = 0;
        while (off < 4) {
            int n = in.read(hdr, off, 4 - off);
            if (n < 0) break;
            off += n;
        }
        return off == 4 ? hdr : null;
    }

    public synchronized List<String> getLastWarnings() {
        return List.copyOf(lastWarnings);
    }

    public SiGamePack.Pack loadJsonPack(Path file, Path baseDir) throws Exception {
        String raw = Files.readString(file, StandardCharsets.UTF_8);
        JsonObject root = JsonParser.parseString(raw).getAsJsonObject();

        // Ignore non-pack JSON configs (e.g. rewards.json if passed directly)
        if (!root.has("rounds") || !root.get("rounds").isJsonArray()) {
            return null;
        }

        String fileStem = stripExt(file.getFileName().toString());
        String id = sanitizeId(getStr(root, "id", fileStem));
        String title = getStr(root, "title", fileStem);
        String author = getStr(root, "author", "");
        String description = getStr(root, "description", "");

        int[] mediaStats = new int[3]; // [0]=images, [1]=audios, [2]=skipped
        List<SiGamePack.Round> rounds = new ArrayList<>();
        JsonArray roundsArr = root.getAsJsonArray("rounds");
        Path resolvedBase = baseDir != null ? baseDir.normalize() : file.getParent();

        for (int rIdx = 0; rIdx < roundsArr.size(); rIdx++) {
            JsonObject ro = roundsArr.get(rIdx).getAsJsonObject();
            String rName = getStr(ro, "name", "Раунд " + (rIdx + 1));
            boolean isFinal = ro.has("isFinal") && ro.get("isFinal").getAsBoolean()
                    || "final".equalsIgnoreCase(getStr(ro, "type", ""));

            List<SiGamePack.Theme> themes = new ArrayList<>();
            JsonArray themesArr = ro.has("themes") && ro.get("themes").isJsonArray()
                    ? ro.getAsJsonArray("themes") : new JsonArray();

            for (int tIdx = 0; tIdx < themesArr.size(); tIdx++) {
                JsonObject to = themesArr.get(tIdx).getAsJsonObject();
                String tName = getStr(to, "name", "Тема " + (tIdx + 1));
                List<SiGamePack.Question> questions = new ArrayList<>();
                JsonArray qArr = to.has("questions") && to.get("questions").isJsonArray()
                        ? to.getAsJsonArray("questions") : new JsonArray();

                for (int qIdx = 0; qIdx < qArr.size(); qIdx++) {
                    JsonObject qo = qArr.get(qIdx).getAsJsonObject();
                    int price = qo.has("price") ? qo.get("price").getAsInt() : (qIdx + 1) * 100;
                    SiGamePack.QuestionType type = isFinal
                            ? SiGamePack.QuestionType.FINAL
                            : SiGamePack.QuestionType.fromString(getStr(qo, "type", "normal"));
                    String prompt = getStr(qo, "prompt", getStr(qo, "question", ""));
                    String answer = getStr(qo, "answer", "");
                    String comment = getStr(qo, "comment", "");
                    String itemId = getStr(qo, "item", getStr(qo, "itemId", ""));
                    String soundId = getStr(qo, "sound", getStr(qo, "soundId", ""));
                    String catTheme = getStr(qo, "catTheme", "");
                    int catPrice = qo.has("catPrice") ? qo.get("catPrice").getAsInt() : price;
                    int catMinPrice = qo.has("catMinPrice") ? qo.get("catMinPrice").getAsInt() : catPrice;
                    int catMaxPrice = qo.has("catMaxPrice") ? qo.get("catMaxPrice").getAsInt() : catPrice;
                    int catStep = qo.has("catStep") ? qo.get("catStep").getAsInt() : 100;

                    String imageKey = loadJsonImage(resolvedBase, id, getStr(qo, "image", ""), mediaStats);
                    String answerImageKey = loadJsonImage(resolvedBase, id, getStr(qo, "answerImage", ""), mediaStats);
                    String audioKey = loadJsonAudio(resolvedBase, id, getStr(qo, "audio", ""), mediaStats);
                    String answerAudioKey = loadJsonAudio(resolvedBase, id, getStr(qo, "answerAudio", ""), mediaStats);

                    List<String> options = parseJsonOptions(qo);
                    int correctOption = parseJsonCorrectOption(qo, options, answer);

                    if (prompt.isBlank() && !audioKey.isEmpty()) {
                        prompt = "♪ Прослушайте аудио-фрагмент!";
                    } else if (prompt.isBlank() && !imageKey.isEmpty()) {
                        prompt = "Внимание на изображение!";
                    }

                    questions.add(new SiGamePack.Question(
                            price, type, prompt, answer, comment, itemId, soundId,
                            imageKey, audioKey, answerImageKey, answerAudioKey,
                            catTheme, catPrice, catMinPrice, catMaxPrice, catStep,
                            options, correctOption
                    ));
                }
                if (!questions.isEmpty()) {
                    themes.add(new SiGamePack.Theme(tName, questions));
                }
            }
            if (!themes.isEmpty()) {
                rounds.add(new SiGamePack.Round(rName, isFinal, themes));
            }
        }

        return new SiGamePack.Pack(id, title, author, description, "json", mediaStats[0], mediaStats[1], mediaStats[2], rounds);
    }

    private String loadJsonImage(Path baseDir, String packId, String imgRel, int[] mediaStats) {
        if (imgRel == null || imgRel.isBlank() || baseDir == null) return "";
        try {
            Path imgPath = baseDir.resolve(imgRel).normalize();
            if (imgPath.startsWith(baseDir) && Files.isRegularFile(imgPath)) {
                if (imgRel.toLowerCase(Locale.ROOT).endsWith(".webp")) {
                    lastWarnings.add("Пропущена .webp-картинка (формат не поддерживается Java): " + imgRel);
                    mediaStats[2]++;
                    return "";
                }
                String key = packId + ":" + imgRel.replace('\\', '/').replaceAll("[^a-zA-Z0-9_.:-]", "_");
                imageSources.put(key, new FileSource(imgPath, null));
                mediaStats[0]++;
                return key;
            }
        } catch (Throwable t) {
            lastWarnings.add("Изображение " + imgRel + " не загружено: " + t.getMessage());
        }
        return "";
    }

    private String loadJsonAudio(Path baseDir, String packId, String audioRel, int[] mediaStats) {
        if (audioRel == null || audioRel.isBlank() || baseDir == null) return "";
        try {
            Path audioPath = baseDir.resolve(audioRel).normalize();
            if (audioPath.startsWith(baseDir) && Files.isRegularFile(audioPath)) {
                long size = Files.size(audioPath);
                if (size > MAX_AUDIO_BYTES) {
                    lastWarnings.add("Аудио слишком большое (>6 МБ): " + audioRel);
                    mediaStats[2]++;
                    return "";
                }
                String fmt = detectAudioFormat(audioRel, null);
                if (fmt == null) {
                    try (InputStream in = Files.newInputStream(audioPath)) {
                        fmt = detectAudioFormat(audioRel, readHeader4(in));
                    }
                }
                if (fmt != null) {
                    String key = packId + ":aud:" + audioRel.replace('\\', '/').replaceAll("[^a-zA-Z0-9_.:-]", "_");
                    audioSources.put(key, new FileSource(audioPath, fmt));
                    mediaStats[1]++;
                    return key;
                }
                lastWarnings.add("Неподдерживаемый формат аудио: " + audioRel);
                mediaStats[2]++;
            }
        } catch (Throwable t) {
            lastWarnings.add("Аудио " + audioRel + " не загружено: " + t.getMessage());
            mediaStats[2]++;
        }
        return "";
    }

    public SiGamePack.Pack loadSiqPack(Path siqFile) throws Exception {
        String fileStem = stripExt(siqFile.getFileName().toString());
        String id = sanitizeId(fileStem);

        try (ZipFile zip = new ZipFile(siqFile.toFile(), StandardCharsets.UTF_8)) {
            ZipEntry contentEntry = zip.getEntry("content.xml");
            if (contentEntry == null) {
                var en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry ze = en.nextElement();
                    if (ze.getName().equalsIgnoreCase("content.xml")) {
                        contentEntry = ze;
                        break;
                    }
                }
            }
            if (contentEntry == null) {
                throw new IllegalStateException("content.xml не найден внутри .siq");
            }

            // Build lookup for Images/* and Audio/* entries (URL-decoded & case-insensitive)
            Map<String, ZipEntry> imageEntries = new HashMap<>();
            Map<String, ZipEntry> audioEntries = new HashMap<>();
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry ze = entries.nextElement();
                if (ze.isDirectory()) continue;
                String ename = ze.getName().replace('\\', '/');
                String elower = ename.toLowerCase(Locale.ROOT);
                if (elower.startsWith("images/")) {
                    indexZipEntry(imageEntries, ename.substring("images/".length()), ze);
                } else if (elower.startsWith("audio/")) {
                    indexZipEntry(audioEntries, ename.substring("audio/".length()), ze);
                }
            }

            byte[] xmlBytes;
            try (InputStream in = zip.getInputStream(contentEntry)) {
                xmlBytes = in.readAllBytes();
            }
            // Strip UTF-8 BOM if present
            if (xmlBytes.length >= 3
                    && (xmlBytes[0] & 0xFF) == 0xEF
                    && (xmlBytes[1] & 0xFF) == 0xBB
                    && (xmlBytes[2] & 0xFF) == 0xBF) {
                byte[] stripped = new byte[xmlBytes.length - 3];
                System.arraycopy(xmlBytes, 3, stripped, 0, stripped.length);
                xmlBytes = stripped;
            }

            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);
            dbf.setNamespaceAware(false);

            Document doc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xmlBytes));
            Element pkg = doc.getDocumentElement();

            String title = attrOr(pkg, "name", fileStem);
            String author = extractAuthors(pkg);
            String description = extractComment(pkg);

            int[] mediaStats = new int[3]; // [0]=images, [1]=audios, [2]=skipped video/unsupported
            List<SiGamePack.Round> rounds = new ArrayList<>();

            Element roundsEl = firstChild(pkg, "rounds");
            if (roundsEl != null) {
                List<Element> roundNodes = childElements(roundsEl, "round");
                for (int rIdx = 0; rIdx < roundNodes.size(); rIdx++) {
                    Element rEl = roundNodes.get(rIdx);
                    String rName = attrOr(rEl, "name", "Раунд " + (rIdx + 1));
                    String rType = attrOr(rEl, "type", "").toLowerCase(Locale.ROOT);
                    boolean isFinal = rType.contains("final")
                            || (rIdx == roundNodes.size() - 1 && rName.toLowerCase(Locale.ROOT).contains("финал"));

                    List<SiGamePack.Theme> themes = new ArrayList<>();
                    Element themesEl = firstChild(rEl, "themes");
                    if (themesEl != null) {
                        for (Element tEl : childElements(themesEl, "theme")) {
                            String tName = attrOr(tEl, "name", "Тема");
                            List<SiGamePack.Question> questions = new ArrayList<>();
                            Element qsEl = firstChild(tEl, "questions");
                            if (qsEl != null) {
                                List<Element> qNodes = childElements(qsEl, "question");
                                for (int qIdx = 0; qIdx < qNodes.size(); qIdx++) {
                                    Element qEl = qNodes.get(qIdx);
                                    SiGamePack.Question q = parseSiqQuestion(
                                            qEl, isFinal, qIdx, id, siqFile, zip, imageEntries, audioEntries, mediaStats
                                    );
                                    questions.add(q);
                                }
                            }
                            if (!questions.isEmpty()) {
                                themes.add(new SiGamePack.Theme(tName, questions));
                            }
                        }
                    }
                    if (!themes.isEmpty()) {
                        rounds.add(new SiGamePack.Round(rName, isFinal, themes));
                    }
                }
            }

            return new SiGamePack.Pack(id, title, author, description, "siq", mediaStats[0], mediaStats[1], mediaStats[2], rounds);
        }
    }

    /**
     * Safe percent-decoding for ZIP/XML media filenames that preserves literal '+' characters
     * (e.g. "AC+DC%20Hit.mp3" -> "AC+DC Hit.mp3").
     */
    public static String decodePercentUtf8(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        try {
            return URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return raw;
        }
    }

    private static void indexZipEntry(Map<String, ZipEntry> map, String base, ZipEntry ze) {
        map.put(base.toLowerCase(Locale.ROOT), ze);
        String decoded = decodePercentUtf8(base);
        map.put(decoded.toLowerCase(Locale.ROOT), ze);
    }

    private static final class MediaHolder {
        String imageKey = "";
        String audioKey = "";
        String answerImageKey = "";
        String answerAudioKey = "";
        final StringBuilder answerExtraComment = new StringBuilder();
    }

    private SiGamePack.Question parseSiqQuestion(
            Element qEl, boolean isFinal, int qIdx, String packId, Path siqFile,
            ZipFile zip, Map<String, ZipEntry> imageEntries, Map<String, ZipEntry> audioEntries, int[] mediaStats
    ) {
        int price = parseInt(attrOr(qEl, "price", String.valueOf((qIdx + 1) * 100)), (qIdx + 1) * 100);
        SiGamePack.QuestionType qType = isFinal ? SiGamePack.QuestionType.FINAL : SiGamePack.QuestionType.NORMAL;
        String catTheme = "";
        int catPrice = price;
        int catMinPrice = price;
        int catMaxPrice = price;
        int catStep = 100;

        // Parse type (SIQ v4 <type name="cat"> / SIQ v5 type="secret" attribute)
        String directType = attrOr(qEl, "type", "");
        if (!directType.isBlank() && !isFinal) {
            qType = SiGamePack.QuestionType.fromString(directType);
        }
        Element typeEl = firstChild(qEl, "type");
        if (typeEl != null && !isFinal) {
            String tName = attrOr(typeEl, "name", "");
            if (!tName.isBlank()) {
                qType = SiGamePack.QuestionType.fromString(tName);
            }
            for (Element param : childElements(typeEl, "param")) {
                String pn = attrOr(param, "name", "").toLowerCase(Locale.ROOT);
                String pv = textOf(param).trim();
                if (pn.equals("theme") && !pv.isBlank()) catTheme = pv;
                else if (pn.equals("cost") && !pv.isBlank()) {
                    catPrice = parseInt(pv, price);
                    catMinPrice = catPrice;
                    catMaxPrice = catPrice;
                }
            }
        }

        // Parse answer(s) first so we can deduplicate post-marker comments
        List<String> answers = new ArrayList<>();
        Element rightEl = firstChild(qEl, "right");
        if (rightEl != null) {
            for (Element ans : childElements(rightEl, "answer")) {
                String a = textOf(ans).trim();
                if (!a.isBlank()) answers.add(a);
            }
        }
        String answerText = answers.isEmpty() ? "(нет ответа)" : String.join(" / ", answers);

        StringBuilder prompt = new StringBuilder();
        MediaHolder media = new MediaHolder();
        List<String> options = new ArrayList<>();

        // SIQ v4 <scenario>/<atom> (supports post-marker answer image/audio!)
        Element scenarioEl = firstChild(qEl, "scenario");
        if (scenarioEl != null) {
            boolean afterMarker = false;
            for (Element atom : childElements(scenarioEl, "atom")) {
                String aType = attrOr(atom, "type", "text").toLowerCase(Locale.ROOT);
                String txt = textOf(atom).trim();
                if (aType.equals("marker")) {
                    afterMarker = true;
                    continue;
                }
                handleSiqItem(aType, txt, afterMarker, prompt, media, answerText, packId, siqFile, zip, imageEntries, audioEntries, mediaStats);
            }
        }

        // SIQ v5 <params>/<param>
        Element paramsEl = firstChild(qEl, "params");
        if (paramsEl != null) {
            for (Element param : childElements(paramsEl, "param")) {
                String pn = attrOr(param, "name", "").toLowerCase(Locale.ROOT);
                if (pn.equals("question")) {
                    parseSiqParamContent(param, false, prompt, media, answerText, packId, siqFile, zip, imageEntries, audioEntries, mediaStats);
                } else if (pn.equals("answer")) {
                    parseSiqParamContent(param, true, prompt, media, answerText, packId, siqFile, zip, imageEntries, audioEntries, mediaStats);
                } else if (pn.equals("answeroptions") || pn.equals("options")) {
                    for (Element item : childElements(param, "item")) {
                        String opt = textOf(item).trim();
                        if (!opt.isBlank() && options.size() < 4) {
                            options.add(opt);
                        }
                    }
                } else if (pn.equals("theme") && catTheme.isBlank()) {
                    catTheme = textOf(param).trim();
                } else if (pn.equals("price")) {
                    Element numSet = firstChild(param, "numberSet");
                    if (numSet != null) {
                        int min = parseInt(attrOr(numSet, "minimum", String.valueOf(catPrice)), catPrice);
                        int max = parseInt(attrOr(numSet, "maximum", String.valueOf(min)), min);
                        int step = parseInt(attrOr(numSet, "step", "100"), 100);
                        catMinPrice = Math.max(100, min);
                        catMaxPrice = Math.max(catMinPrice, max);
                        catStep = Math.max(50, step);
                        catPrice = catMinPrice;
                    } else if (qType == SiGamePack.QuestionType.CAT_IN_BAG) {
                        int cp = parseInt(textOf(param).trim(), catPrice);
                        if (cp > 0) {
                            catPrice = cp;
                            catMinPrice = cp;
                            catMaxPrice = cp;
                        }
                    }
                }
            }
        }

        String comment = extractComment(qEl);
        if (comment.isBlank() && media.answerExtraComment.length() > 0) {
            comment = media.answerExtraComment.toString().trim();
        }
        String promptText = prompt.toString().trim();
        if (promptText.isEmpty() && !media.audioKey.isEmpty()) {
            promptText = "♪ Прослушайте аудио-фрагмент!";
        } else if (promptText.isEmpty() && !media.imageKey.isEmpty()) {
            promptText = "Внимание на изображение!";
        } else if (promptText.isEmpty()) {
            promptText = "(Медиа-вопрос без текста)";
        }

        int correctOption = matchOptionByAnswer(options, answers);
        if (correctOption < 0 && !options.isEmpty()) {
            correctOption = matchOptionByAnswer(options, List.of(answerText));
        }

        return new SiGamePack.Question(
                price, qType, promptText, answerText, comment, "", "",
                media.imageKey, media.audioKey, media.answerImageKey, media.answerAudioKey,
                catTheme, catPrice, catMinPrice, catMaxPrice, catStep,
                options, correctOption
        );
    }

    private void parseSiqParamContent(
            Element param, boolean isAnswer, StringBuilder prompt, MediaHolder media, String answerText,
            String packId, Path siqFile, ZipFile zip, Map<String, ZipEntry> imageEntries, Map<String, ZipEntry> audioEntries, int[] mediaStats
    ) {
        List<Element> items = childElements(param, "item");
        if (!items.isEmpty()) {
            for (Element item : items) {
                String iType = attrOr(item, "type", "text").toLowerCase(Locale.ROOT);
                String txt = textOf(item).trim();
                handleSiqItem(iType, txt, isAnswer, prompt, media, answerText, packId, siqFile, zip, imageEntries, audioEntries, mediaStats);
            }
            return;
        }
        // Fallback: direct text in <param>
        if (!isAnswer) {
            String txt = textOf(param).trim();
            if (!txt.isBlank()) appendTextLine(prompt, txt);
        }
    }

    private void handleSiqItem(
            String type, String raw, boolean isAnswer, StringBuilder prompt, MediaHolder media, String answerText,
            String packId, Path siqFile, ZipFile zip, Map<String, ZipEntry> imageEntries, Map<String, ZipEntry> audioEntries, int[] mediaStats
    ) {
        if (raw.isBlank()) return;
        String ref = raw.startsWith("@") ? raw.substring(1).trim() : raw.trim();
        String refDecoded = decodePercentUtf8(ref);

        if (type.equals("image") || type.equals("img")) {
            String target = isAnswer ? media.answerImageKey : media.imageKey;
            if (target.isEmpty()) {
                ZipEntry ze = imageEntries.get(ref.toLowerCase(Locale.ROOT));
                if (ze == null) ze = imageEntries.get(refDecoded.toLowerCase(Locale.ROOT));
                if (ze != null) {
                    if (refDecoded.toLowerCase(Locale.ROOT).endsWith(".webp")) {
                        lastWarnings.add("Пропущена .webp-картинка (формат не поддерживается Java): " + refDecoded);
                        mediaStats[2]++;
                        return;
                    }
                    String key = packId + ":siq:" + sanitizeId(refDecoded);
                    imageSources.put(key, new ZipSource(siqFile, ze.getName(), null));
                    mediaStats[0]++;
                    if (isAnswer) media.answerImageKey = key;
                    else media.imageKey = key;
                    return;
                }
                mediaStats[2]++;
            }
            return;
        }

        if (type.equals("voice") || type.equals("audio")) {
            String target = isAnswer ? media.answerAudioKey : media.audioKey;
            if (target.isEmpty()) {
                ZipEntry ze = audioEntries.get(ref.toLowerCase(Locale.ROOT));
                if (ze == null) ze = audioEntries.get(refDecoded.toLowerCase(Locale.ROOT));
                if (ze != null) {
                    long entrySize = ze.getSize();
                    if (entrySize > MAX_AUDIO_BYTES) {
                        lastWarnings.add("Пропущено аудио >6 МБ: " + refDecoded);
                        mediaStats[2]++;
                        return;
                    }
                    String fmt = detectAudioFormat(refDecoded, null);
                    if (fmt == null) {
                        try (InputStream in = zip.getInputStream(ze)) {
                            fmt = detectAudioFormat(refDecoded, readHeader4(in));
                        } catch (Throwable t) {
                            lastWarnings.add("Ошибка чтения аудио " + refDecoded + ": " + t.getMessage());
                        }
                    }
                    if (fmt != null) {
                        String key = packId + ":aud:" + sanitizeId(refDecoded);
                        audioSources.put(key, new ZipSource(siqFile, ze.getName(), fmt));
                        mediaStats[1]++;
                        if (isAnswer) media.answerAudioKey = key;
                        else media.audioKey = key;
                        return;
                    }
                    lastWarnings.add("Неподдерживаемый аудио-формат: " + refDecoded);
                }
                mediaStats[2]++;
            }
            return;
        }

        if (type.equals("video") || type.equals("html")) {
            mediaStats[2]++;
            return;
        }

        if (type.equals("say") || type.equals("text") || type.isEmpty()) {
            if (isAnswer) {
                if (!raw.equalsIgnoreCase(answerText)) {
                    appendTextLine(media.answerExtraComment, raw);
                }
            } else {
                appendTextLine(prompt, raw);
            }
        }
    }

    private static byte[] readLimitedBytes(InputStream in, int maxBytes) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int total = 0;
        int n;
        while ((n = in.read(buf)) >= 0) {
            total += n;
            if (total > maxBytes) return null;
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }

    public static String detectAudioFormat(String filename, byte[] data) {
        if (filename != null) {
            String lower = filename.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".mp3")) return "mp3";
            if (lower.endsWith(".ogg") || lower.endsWith(".oga")) return "ogg";
            if (lower.endsWith(".wav")) return "wav";
        }
        if (data != null && data.length >= 4) {
            if (data[0] == 'I' && data[1] == 'D' && data[2] == '3') return "mp3";
            if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xE0) == 0xE0) return "mp3";
            if (data[0] == 'O' && data[1] == 'g' && data[2] == 'g' && data[3] == 'S') return "ogg";
            if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F') return "wav";
        }
        return null;
    }

    private static void appendTextLine(StringBuilder sb, String text) {
        if (sb.length() > 0) sb.append('\n');
        sb.append(text);
    }

    public static byte[] transcodeToSafePng(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length == 0) return null;
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (src == null) return null;

            double scale = 1.0;
            for (int attempt = 0; attempt < 5; attempt++) {
                int w = Math.max(1, (int) Math.round(src.getWidth() * Math.min(1.0,
                        Math.min((double) MAX_IMG_W / src.getWidth(), (double) MAX_IMG_H / src.getHeight())) * scale));
                int h = Math.max(1, (int) Math.round(src.getHeight() * Math.min(1.0,
                        Math.min((double) MAX_IMG_W / src.getWidth(), (double) MAX_IMG_H / src.getHeight())) * scale));

                BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.drawImage(src, 0, 0, w, h, null);
                g.dispose();

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(scaled, "png", baos);
                byte[] out = baos.toByteArray();
                if (out.length <= MAX_IMG_BYTES) {
                    return out;
                }
                scale *= 0.72;
            }
            return null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String extractAuthors(Element el) {
        Element info = firstChild(el, "info");
        if (info == null) return "";
        Element authors = firstChild(info, "authors");
        if (authors == null) return "";
        List<String> list = new ArrayList<>();
        for (Element a : childElements(authors, "author")) {
            String t = textOf(a).trim();
            if (!t.isBlank()) list.add(t);
        }
        return String.join(", ", list);
    }

    private static String extractComment(Element el) {
        Element info = firstChild(el, "info");
        if (info == null) return "";
        Element comments = firstChild(info, "comments");
        if (comments == null) return "";
        return textOf(comments).trim();
    }

    private static Element firstChild(Element parent, String tagName) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n instanceof Element e && e.getTagName().equalsIgnoreCase(tagName)) {
                return e;
            }
        }
        return null;
    }

    private static List<Element> childElements(Element parent, String tagName) {
        List<Element> out = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n instanceof Element e && e.getTagName().equalsIgnoreCase(tagName)) {
                out.add(e);
            }
        }
        return out;
    }

    private static String attrOr(Element el, String attr, String def) {
        if (!el.hasAttribute(attr)) return def;
        String v = el.getAttribute(attr);
        return (v == null || v.isBlank()) ? def : v.trim();
    }

    private static String textOf(Element el) {
        String t = el.getTextContent();
        return t == null ? "" : t;
    }

    private static int parseInt(String raw, int def) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static String getStr(JsonObject obj, String key, String def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return def;
        JsonElement el = obj.get(key);
        return el.isJsonPrimitive() ? el.getAsString() : def;
    }

    private static String stripExt(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static List<String> parseJsonOptions(JsonObject qo) {
        String key = qo.has("options") && qo.get("options").isJsonArray() ? "options"
                : (qo.has("choices") && qo.get("choices").isJsonArray() ? "choices" : null);
        if (key == null) return List.of();
        List<String> out = new ArrayList<>();
        for (JsonElement el : qo.getAsJsonArray(key)) {
            if (el.isJsonPrimitive()) {
                String s = el.getAsString().trim();
                if (!s.isBlank() && out.size() < 4) out.add(s);
            }
        }
        return out;
    }

    private static int parseJsonCorrectOption(JsonObject qo, List<String> options, String answer) {
        if (options.isEmpty()) return -1;
        if (qo.has("correctOption") && qo.get("correctOption").isJsonPrimitive()) {
            JsonElement el = qo.get("correctOption");
            try {
                if (el.getAsJsonPrimitive().isNumber()) {
                    int idx = el.getAsInt();
                    if (idx >= 0 && idx < options.size()) return idx;
                } else {
                    String s = el.getAsString().trim().toUpperCase(Locale.ROOT);
                    if (s.length() == 1 && s.charAt(0) >= 'A' && s.charAt(0) <= 'D') {
                        int idx = s.charAt(0) - 'A';
                        if (idx < options.size()) return idx;
                    }
                    int idx = parseInt(s, -1);
                    if (idx >= 0 && idx < options.size()) return idx;
                }
            } catch (Throwable ignored) {}
        }
        return matchOptionByAnswer(options, answer == null ? List.of() : List.of(answer));
    }

    private static int matchOptionByAnswer(List<String> options, List<String> answers) {
        if (options.isEmpty() || answers.isEmpty()) return -1;
        for (String ans : answers) {
            String a = ans == null ? "" : ans.trim().toLowerCase(Locale.ROOT);
            if (a.isBlank()) continue;
            for (int i = 0; i < options.size(); i++) {
                String opt = options.get(i).trim().toLowerCase(Locale.ROOT);
                if (opt.equals(a)) return i;
            }
        }
        for (String ans : answers) {
            String a = ans == null ? "" : ans.trim().toLowerCase(Locale.ROOT);
            if (a.isBlank()) continue;
            for (int i = 0; i < options.size(); i++) {
                String opt = options.get(i).trim().toLowerCase(Locale.ROOT);
                if (opt.contains(a) || a.contains(opt)) return i;
            }
        }
        return -1;
    }

    private static String sanitizeId(String raw) {
        if (raw == null || raw.isBlank()) return "pack";
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]+", "_");
    }
}
