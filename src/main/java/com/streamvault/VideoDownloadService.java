package com.streamvault;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.function.Consumer;

@Service
public class VideoDownloadService {

    @Value("${streamvault.ytdlp.path:yt-dlp.exe}")
    private String configuredYtDlpPath;

    private String ytDlpPath;
    private boolean ffmpegAvailable = false;
    private String ytDlpVersion = "Unknown";
    private final Instant startedAt = Instant.now();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void init() {
        File configured = new File(configuredYtDlpPath != null ? configuredYtDlpPath.trim() : "yt-dlp.exe");
        if (configured.exists() && configured.isFile()) {
            this.ytDlpPath = configured.getAbsolutePath();
        } else {
            File local = new File("yt-dlp.exe");
            this.ytDlpPath = local.exists() ? local.getAbsolutePath() : "yt-dlp";
        }
        this.ffmpegAvailable = checkBinaryAvailable("ffmpeg", "-version");
        this.ytDlpVersion = readCommandVersion(this.ytDlpPath, "--version");
    }

    private boolean checkBinaryAvailable(String binary, String flag) {
        try {
            Process p = new ProcessBuilder(binary, flag).redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                while (br.readLine() != null) { /* drain */ }
            }
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private String readCommandVersion(String binary, String flag) {
        try {
            Process p = new ProcessBuilder(binary, flag).redirectErrorStream(true).start();
            String firstLine = null;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                firstLine = br.readLine();
                while (br.readLine() != null) { /* drain */ }
            }
            p.waitFor();
            return firstLine != null && !firstLine.isBlank() ? firstLine.trim() : "Installed";
        } catch (Exception e) {
            return "Not Detected";
        }
    }

    public boolean isFfmpegAvailable() {
        return ffmpegAvailable;
    }

    public String getYtDlpPath() {
        return ytDlpPath;
    }

    public String getYtDlpVersion() {
        return ytDlpVersion;
    }

    public Map<String, Object> getEngineStatus() {
        Runtime rt = Runtime.getRuntime();
        long totalMem = rt.totalMemory();
        long freeMem = rt.freeMemory();
        long usedMem = totalMem - freeMem;
        long maxMem = rt.maxMemory();
        Duration uptime = Duration.between(startedAt, Instant.now());
        String uptimeStr = String.format("%dh %dm %ds", uptime.toHours(), uptime.toMinutesPart(), uptime.toSecondsPart());

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("ytDlpOnline", !"Not Detected".equals(ytDlpVersion));
        status.put("ytDlpVersion", ytDlpVersion);
        status.put("ytDlpPath", ytDlpPath);
        status.put("ffmpegAvailable", ffmpegAvailable);
        status.put("javaVersion", System.getProperty("java.version"));
        status.put("osName", System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")");
        status.put("cpuCores", rt.availableProcessors());
        status.put("heapUsedMb", usedMem / (1024 * 1024));
        status.put("heapMaxMb", maxMem / (1024 * 1024));
        status.put("heapPercent", maxMem > 0 ? Math.round((usedMem * 100.0) / maxMem) : 0);
        status.put("uptime", uptimeStr);
        status.put("activeThreads", Thread.activeCount());
        return status;
    }

    public static String detectPlatform(String url) {
        if (url == null) return "Universal";
        String u = url.toLowerCase();
        if (u.contains("youtube.com") || u.contains("youtu.be")) return "YouTube";
        if (u.contains("tiktok.com")) return "TikTok";
        if (u.contains("instagram.com")) return "Instagram";
        if (u.contains("twitter.com") || u.contains("x.com")) return "X / Twitter";
        if (u.contains("facebook.com") || u.contains("fb.watch")) return "Facebook";
        if (u.contains("tumblr.com")) return "Tumblr";
        if (u.contains("vimeo.com")) return "Vimeo";
        if (u.contains("reddit.com") || u.contains("v.redd.it")) return "Reddit";
        if (u.contains("twitch.tv")) return "Twitch";
        if (u.contains("dailymotion.com") || u.contains("dai.ly")) return "Dailymotion";
        if (u.contains("soundcloud.com")) return "SoundCloud";
        if (u.contains("linkedin.com")) return "LinkedIn";
        if (u.contains("pinterest.com") || u.contains("pin.it")) return "Pinterest";
        return "Universal";
    }

    public static String formatDuration(long durationSec) {
        if (durationSec <= 0) return "Live / N/A";
        long hrs = durationSec / 3600;
        long mins = (durationSec % 3600) / 60;
        long secs = durationSec % 60;
        if (hrs > 0) {
            return String.format("%d:%02d:%02d", hrs, mins, secs);
        }
        return String.format("%02d:%02d", mins, secs);
    }

    public static String formatBytes(long bytes) {
        if (bytes <= 0) return "Auto";
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format("%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format("%.1f MB", mb);
        double gb = mb / 1024.0;
        return String.format("%.2f GB", gb);
    }

    public static String formatUploadDate(String raw) {
        if (raw != null && raw.length() == 8 && raw.matches("\\d{8}")) {
            return raw.substring(0, 4) + "-" + raw.substring(4, 6) + "-" + raw.substring(6, 8);
        }
        return raw != null ? raw : "";
    }

    /**
     * Analyzes video URL using yt-dlp and extracts rich metadata + real available formats.
     */
    public VideoMetadataDto analyzeVideoUrl(String videoUrl) throws Exception {
        List<String> command = YtDlpCommandFactory.createAnalyzeCommand(ytDlpPath, videoUrl);
        String rawOutput = executeAndCapture(command);

        String jsonLine = extractJsonLine(rawOutput);
        if (jsonLine == null) {
            throw new RuntimeException(buildFriendlyError(rawOutput));
        }

        JsonNode rootNode = objectMapper.readTree(jsonLine);
        String title = rootNode.path("title").asText("Untitled Video");
        String thumbnail = rootNode.path("thumbnail").asText("");
        String extractor = rootNode.path("extractor_key").asText(
                rootNode.path("extractor").asText(detectPlatform(videoUrl)));
        if (extractor == null || extractor.isBlank() || "generic".equalsIgnoreCase(extractor)) {
            extractor = detectPlatform(videoUrl);
        }

        long durationSec = rootNode.has("duration") && !rootNode.get("duration").isNull()
                ? rootNode.get("duration").asLong(0) : 0;
        String durationText = formatDuration(durationSec);

        // Estimate available heights & file sizes from actual yt-dlp formats array
        Set<Integer> availableHeights = new TreeSet<>(Collections.reverseOrder());
        Map<Integer, Long> bestSizeByHeight = new HashMap<>();
        Map<Integer, String> bestFpsByHeight = new HashMap<>();
        Map<Integer, String> bestCodecByHeight = new HashMap<>();
        long bestAudioSize = 0L;
        String bestAudioCodec = "AAC / Opus";

        JsonNode formatsNode = rootNode.path("formats");
        if (formatsNode.isArray()) {
            for (JsonNode f : formatsNode) {
                int h = f.path("height").asInt(0);
                String vcodec = f.path("vcodec").asText("none");
                String acodec = f.path("acodec").asText("none");
                long size = f.path("filesize").asLong(f.path("filesize_approx").asLong(0));
                int fps = f.path("fps").asInt(0);

                if (h > 0 && !"none".equalsIgnoreCase(vcodec)) {
                    availableHeights.add(h);
                    if (size > bestSizeByHeight.getOrDefault(h, 0L)) {
                        bestSizeByHeight.put(h, size);
                    }
                    if (fps > 0) {
                        bestFpsByHeight.put(h, fps + "fps");
                    }
                    if (!vcodec.isBlank()) {
                        bestCodecByHeight.put(h, simplifyCodec(vcodec));
                    }
                } else if ("none".equalsIgnoreCase(vcodec) && !"none".equalsIgnoreCase(acodec)) {
                    if (size > bestAudioSize) {
                        bestAudioSize = size;
                        bestAudioCodec = simplifyCodec(acodec);
                    }
                }
            }
        }

        boolean hasSubtitles = (rootNode.has("subtitles") && rootNode.get("subtitles").size() > 0)
                || (rootNode.has("automatic_captions") && rootNode.get("automatic_captions").size() > 0);

        List<VideoFormatDto> formats = new ArrayList<>();

        // Recommended Best MP4
        formats.add(new VideoFormatDto(
                "best_mp4", "mp4", "Best Available HD",
                formatBytes(findClosestSize(bestSizeByHeight, 1080)),
                false, "Smart auto-select for highest compatible quality",
                findClosestFps(bestFpsByHeight, 1080), "H.264/MP4", "AAC",
                "VIDEO", "RECOMMENDED", findClosestSize(bestSizeByHeight, 1080), true
        ));

        int[] presets = {2160, 1440, 1080, 720, 480, 360};
        String[] presetIds = {"2160p_mp4", "1440p_mp4", "1080p_mp4", "720p_mp4", "480p_mp4", "360p_mp4"};
        String[] presetLabels = {"4K Ultra HD", "2K Quad HD", "1080p Full HD", "720p HD", "480p SD", "360p Lite"};
        String[] presetBadges = {"4K UHD", "2K QHD", "FULL HD", "HD", "SD", "FAST"};
        String[] presetDesc = {
                "Ultra-sharp cinema clarity",
                "High-detail desktop viewing",
                "Crisp standard HD output",
                "Balanced quality & file size",
                "Compact mobile-friendly MP4",
                "Fastest download & minimal size"
        };

        for (int i = 0; i < presets.length; i++) {
            int p = presets[i];
            boolean show = availableHeights.isEmpty()
                    ? (p == 1080 || p == 720 || p == 480)
                    : hasHeightNear(availableHeights, p);
            // Without ffmpeg, prefer <= 1080p progressive options to remain clearly labelled
            if (!ffmpegAvailable && (p == 2160 || p == 1440) && !bestSizeByHeight.containsKey(p)) {
                continue;
            }
            if (show) {
                long est = findClosestSize(bestSizeByHeight, p);
                formats.add(new VideoFormatDto(
                        presetIds[i], "mp4", presetLabels[i], formatBytes(est),
                        false, presetDesc[i],
                        findClosestFps(bestFpsByHeight, p),
                        findClosestCodec(bestCodecByHeight, p), "AAC",
                        "VIDEO", presetBadges[i], est, false
                ));
            }
        }

        // Audio Formats
        formats.add(new VideoFormatDto(
                "best_audio", "m4a", "Master Audio (M4A)", formatBytes(bestAudioSize),
                true, "Lossless container stream, instant extract",
                "—", "Audio Only", bestAudioCodec,
                "AUDIO", "M4A", bestAudioSize, false
        ));
        formats.add(new VideoFormatDto(
                "audio_mp3", ffmpegAvailable ? "mp3" : "m4a",
                ffmpegAvailable ? "MP3 High-Bitrate (320k)" : "Audio Track (MP3/M4A)",
                formatBytes(bestAudioSize),
                true, ffmpegAvailable ? "Converted studio MP3 via FFmpeg" : "Original stream audio (install FFmpeg for MP3)",
                "—", "Audio Only", ffmpegAvailable ? "MP3" : bestAudioCodec,
                "AUDIO", "MP3", bestAudioSize, false
        ));
        if (ffmpegAvailable) {
            formats.add(new VideoFormatDto(
                    "audio_wav", "wav", "Uncompressed WAV", "Lossless",
                    true, "Studio editing WAV audio track",
                    "—", "Audio Only", "PCM",
                    "AUDIO", "WAV", 0L, false
            ));
        }

        // Subtitles option
        if (hasSubtitles) {
            formats.add(new VideoFormatDto(
                    "subtitle_en", ffmpegAvailable ? "srt" : "vtt",
                    "English Subtitles", "Text",
                    true, "Download closed captions / auto-captions",
                    "—", "Text Track", "UTF-8",
                    "SUBTITLE", "CC / SRT", 0L, false
            ));
        }

        VideoMetadataDto dto = new VideoMetadataDto(videoUrl, title, thumbnail, extractor, durationText, formats);
        dto.setVideoId(rootNode.path("id").asText(""));
        dto.setUploader(rootNode.path("uploader").asText(rootNode.path("channel").asText("")));
        dto.setUploadDate(formatUploadDate(rootNode.path("upload_date").asText("")));
        if (rootNode.has("view_count") && !rootNode.get("view_count").isNull()) {
            dto.setViewCount(rootNode.get("view_count").asLong());
        }
        if (rootNode.has("like_count") && !rootNode.get("like_count").isNull()) {
            dto.setLikeCount(rootNode.get("like_count").asLong());
        }
        String desc = rootNode.path("description").asText("");
        dto.setDescription(desc.length() > 600 ? desc.substring(0, 600) + "..." : desc);
        dto.setHasSubtitles(hasSubtitles);

        JsonNode tagsNode = rootNode.path("tags");
        if (tagsNode.isArray()) {
            List<String> tags = new ArrayList<>();
            for (int i = 0; i < Math.min(tagsNode.size(), 8); i++) {
                tags.add(tagsNode.get(i).asText());
            }
            dto.setTags(tags);
        }

        return dto;
    }

    /**
     * Inspects a playlist or channel URL and returns up to 50 entries.
     */
    public VideoMetadataDto analyzePlaylistUrl(String playlistUrl) throws Exception {
        List<String> command = YtDlpCommandFactory.createPlaylistAnalyzeCommand(ytDlpPath, playlistUrl);
        String rawOutput = executeAndCapture(command);

        String jsonLine = extractJsonLine(rawOutput);
        if (jsonLine == null) {
            throw new RuntimeException(buildFriendlyError(rawOutput));
        }

        JsonNode root = objectMapper.readTree(jsonLine);
        String title = root.path("title").asText("Playlist Collection");
        String uploader = root.path("uploader").asText(root.path("channel").asText(""));
        String extractor = root.path("extractor_key").asText(detectPlatform(playlistUrl));

        List<PlaylistEntryDto> entries = new ArrayList<>();
        JsonNode entriesNode = root.path("entries");
        if (entriesNode.isArray()) {
            int idx = 1;
            for (JsonNode e : entriesNode) {
                if (e == null || e.isNull()) continue;
                String id = e.path("id").asText("");
                String eTitle = e.path("title").asText("Video #" + idx);
                String eUrl = e.path("url").asText("");
                if (eUrl.isBlank() && !id.isBlank() && "YouTube".equalsIgnoreCase(detectPlatform(playlistUrl))) {
                    eUrl = "https://www.youtube.com/watch?v=" + id;
                } else if (!eUrl.startsWith("http") && !id.isBlank()) {
                    eUrl = "https://www.youtube.com/watch?v=" + id;
                }
                long dur = e.has("duration") && !e.get("duration").isNull() ? e.get("duration").asLong(0) : 0;
                String thumb = "";
                if (e.has("thumbnails") && e.get("thumbnails").isArray() && e.get("thumbnails").size() > 0) {
                    thumb = e.get("thumbnails").get(0).path("url").asText("");
                }
                String eUploader = e.path("uploader").asText(uploader);
                entries.add(new PlaylistEntryDto(idx++, id, eTitle, eUrl, formatDuration(dur), thumb, eUploader));
            }
        }

        VideoMetadataDto dto = new VideoMetadataDto(playlistUrl, title,
                entries.isEmpty() ? "" : entries.get(0).getThumbnail(),
                extractor, entries.size() + " videos", Collections.emptyList());
        dto.setPlaylist(true);
        dto.setPlaylistCount(entries.size());
        dto.setUploader(uploader);
        dto.setPlaylistEntries(entries);
        return dto;
    }

    /**
     * Backward-compatible instant download method.
     */
    public Path downloadVideoToTempFile(String videoUrl, String formatId) throws Exception {
        return downloadVideoWithOptions(videoUrl, formatId, null, null, false, null, null);
    }

    /**
     * Downloads video/audio/subtitles with optional clip range, metadata embedding,
     * and real-time progress line callback.
     */
    public Path downloadVideoWithOptions(String videoUrl,
                                         String formatId,
                                         String clipStart,
                                         String clipEnd,
                                         boolean embedMetadata,
                                         Consumer<String> progressLineConsumer,
                                         Consumer<Process> processConsumer) throws Exception {
        Path tempDir = Files.createTempDirectory("streamvault_dl_");
        String outputTemplate = tempDir.resolve("video_%(id)s.%(ext)s").toString();

        List<String> command = YtDlpCommandFactory.createDownloadCommand(
                ytDlpPath, outputTemplate, videoUrl, formatId, ffmpegAvailable, clipStart, clipEnd, embedMetadata
        );

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        if (processConsumer != null) {
            processConsumer.accept(process);
        }

        StringBuilder errorBuf = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (progressLineConsumer != null) {
                    progressLineConsumer.accept(line);
                }
                if (errorBuf.length() < 4000) {
                    errorBuf.append(line).append("\n");
                }
            }
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            deleteDirectoryQuietly(tempDir);
            throw new RuntimeException(buildFriendlyError(errorBuf.toString()));
        }

        Path downloadedFile;
        try (var stream = Files.list(tempDir)) {
            downloadedFile = stream.filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().endsWith(".part"))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Downloaded file not found in temporary storage."));
        }

        if (ffmpegAvailable && isMp4Format(formatId, downloadedFile)) {
            downloadedFile = ensureMobileCompatibleMp4(downloadedFile, progressLineConsumer);
        }

        return downloadedFile;
    }

    private boolean isMp4Format(String formatId, Path file) {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".mp4") || name.endsWith(".m4v")) {
            return true;
        }
        return formatId != null && formatId.toLowerCase().endsWith("_mp4");
    }

    /**
     * Ensures downloaded MP4 files use iOS/Android-compatible codecs (H.264 + AAC)
     * and place the moov atom at the start (+faststart) so mobile browsers and Photos
     * can generate thumbnails and play the video immediately.
     */
    private Path ensureMobileCompatibleMp4(Path inputFile, Consumer<String> progressLineConsumer) {
        try {
            String videoCodec = probeStreamCodec(inputFile, "v:0");
            String audioCodec = probeStreamCodec(inputFile, "a:0");

            boolean videoCompatible = videoCodec.isEmpty()
                    || "h264".equalsIgnoreCase(videoCodec)
                    || "hevc".equalsIgnoreCase(videoCodec);
            boolean audioCompatible = audioCodec.isEmpty()
                    || "aac".equalsIgnoreCase(audioCodec)
                    || "mp3".equalsIgnoreCase(audioCodec);

            boolean isMp4Ext = inputFile.getFileName().toString().toLowerCase().endsWith(".mp4");
            if (videoCompatible && audioCompatible && isMp4Ext) {
                // Already compatible codecs — fast stream-copy remux to guarantee +faststart
                Path remuxed = inputFile.getParent().resolve(
                        inputFile.getFileName().toString().replaceFirst("\\.[^.]+$", "_fast.mp4"));
                List<String> remuxCmd = List.of(
                        "ffmpeg", "-y", "-i", inputFile.toString(),
                        "-c", "copy", "-movflags", "+faststart",
                        remuxed.toString()
                );
                if (runSilentCommand(remuxCmd) && Files.exists(remuxed) && Files.size(remuxed) > 0) {
                    Files.deleteIfExists(inputFile);
                    Path finalPath = inputFile.getParent().resolve(inputFile.getFileName().toString());
                    Files.move(remuxed, finalPath);
                    return finalPath;
                }
                Files.deleteIfExists(remuxed);
                return inputFile;
            }

            // Transcode incompatible codecs (e.g. VP9/AV1/Opus from Instagram/YouTube) to H.264 + AAC
            if (progressLineConsumer != null) {
                progressLineConsumer.accept("[StreamVault] Optimizing video for mobile playback (H.264/AAC)...");
            }
            String baseName = inputFile.getFileName().toString().replaceFirst("\\.[^.]+$", "");
            Path transcoded = inputFile.getParent().resolve(baseName + "_compat.mp4");
            List<String> transcodeCmd = new ArrayList<>();
            transcodeCmd.addAll(List.of("ffmpeg", "-y", "-i", inputFile.toString()));
            if (!videoCompatible) {
                transcodeCmd.addAll(List.of(
                        "-c:v", "libx264",
                        "-preset", "veryfast",
                        "-crf", "23",
                        "-pix_fmt", "yuv420p",
                        "-threads", "1"
                ));
            } else {
                transcodeCmd.addAll(List.of("-c:v", "copy"));
            }
            if (!audioCompatible) {
                transcodeCmd.addAll(List.of("-c:a", "aac", "-b:a", "128k"));
            } else {
                transcodeCmd.addAll(List.of("-c:a", "copy"));
            }
            transcodeCmd.addAll(List.of("-movflags", "+faststart", transcoded.toString()));

            if (runSilentCommand(transcodeCmd) && Files.exists(transcoded) && Files.size(transcoded) > 0) {
                Files.deleteIfExists(inputFile);
                Path finalPath = inputFile.getParent().resolve(baseName + ".mp4");
                Files.move(transcoded, finalPath);
                return finalPath;
            }
            Files.deleteIfExists(transcoded);
        } catch (Exception ignored) {
            // Fall back safely to the original downloaded file
        }
        return inputFile;
    }

    private String probeStreamCodec(Path file, String streamSelector) {
        try {
            Process p = new ProcessBuilder(
                    "ffprobe", "-v", "error",
                    "-select_streams", streamSelector,
                    "-show_entries", "stream=codec_name",
                    "-of", "default=noprint_wrappers=1:nokey=1",
                    file.toString()
            ).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (!line.isBlank() && out.isEmpty()) {
                        out.append(line.trim());
                    }
                }
            }
            p.waitFor();
            return out.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private boolean runSilentCommand(List<String> command) {
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                while (br.readLine() != null) { /* drain */ }
            }
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private String executeAndCapture(List<String> command) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }
        process.waitFor();
        return output.toString();
    }

    private String extractJsonLine(String rawOutput) {
        String[] lines = rawOutput.split("\\r?\\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String trimmed = lines[i].trim();
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                return trimmed;
            }
        }
        return null;
    }

    private String buildFriendlyError(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Unable to process this URL. Please verify the link is public and reachable.";
        }
        if (raw.contains("10054") || raw.contains("Connection reset") || raw.contains("Unable to download webpage")) {
            return "The target platform temporarily rate-limited or reset the connection. Please retry shortly.";
        }
        if (raw.contains("Private video") || raw.contains("Sign in to confirm")) {
            return "This video is private, age-restricted, or requires authentication.";
        }
        if (raw.contains("Unsupported URL")) {
            return "This URL is not supported by the current extractor engine.";
        }
        String trimmed = raw.trim();
        return trimmed.length() > 220 ? trimmed.substring(0, 220) + "..." : trimmed;
    }

    private boolean hasHeightNear(Set<Integer> heights, int target) {
        for (int h : heights) {
            if (Math.abs(h - target) <= target * 0.12) return true;
        }
        return false;
    }

    private long findClosestSize(Map<Integer, Long> map, int target) {
        if (map.containsKey(target)) return map.get(target);
        int bestKey = -1;
        int minDiff = Integer.MAX_VALUE;
        for (int k : map.keySet()) {
            int diff = Math.abs(k - target);
            if (diff < minDiff) {
                minDiff = diff;
                bestKey = k;
            }
        }
        return bestKey != -1 && minDiff <= target * 0.25 ? map.get(bestKey) : 0L;
    }

    private String findClosestFps(Map<Integer, String> map, int target) {
        if (map.containsKey(target)) return map.get(target);
        for (int k : map.keySet()) {
            if (Math.abs(k - target) <= target * 0.2) return map.get(k);
        }
        return "30fps";
    }

    private String findClosestCodec(Map<Integer, String> map, int target) {
        if (map.containsKey(target)) return map.get(target);
        for (int k : map.keySet()) {
            if (Math.abs(k - target) <= target * 0.2) return map.get(k);
        }
        return "H.264";
    }

    private String simplifyCodec(String raw) {
        if (raw == null || raw.isBlank() || "none".equalsIgnoreCase(raw)) return "Auto";
        String r = raw.toLowerCase();
        if (r.startsWith("avc1") || r.contains("h264")) return "H.264";
        if (r.startsWith("av01")) return "AV1";
        if (r.startsWith("vp9") || r.startsWith("vp09")) return "VP9";
        if (r.startsWith("hev") || r.startsWith("hvc")) return "HEVC";
        if (r.startsWith("mp4a")) return "AAC";
        if (r.contains("opus")) return "Opus";
        if (r.contains("mp3")) return "MP3";
        return raw.length() > 10 ? raw.substring(0, 10) : raw;
    }

    // =========================================================================
    // PHOTO / SLIDESHOW EXTRACTION (TikTok photo posts, direct images, OG tags)
    // =========================================================================

    public Map<String, Object> extractPhotosFromUrl(String rawUrl) throws Exception {
        String url = rawUrl != null ? rawUrl.trim() : "";
        if (!(url.startsWith("http://") || url.startsWith("https://"))) {
            throw new RuntimeException("Please enter a valid http/https URL.");
        }

        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15))
                .build();

        String resolvedUrl = resolveRedirects(client, url);
        String lower = resolvedUrl.toLowerCase();
        String platform = detectPlatform(resolvedUrl);

        List<String> images = new ArrayList<>();
        String title = platform + " Photo";
        String uploader = "";
        String cover = "";

        // 1. Direct image URL
        if (lower.matches(".*\\.(jpg|jpeg|png|webp|gif)(\\?.*)?$")) {
            images.add(resolvedUrl);
            cover = resolvedUrl;
            title = "Direct Image";
        }
        // 2. TikTok (including vt.tiktok.com / vm.tiktok.com / /photo/ slideshows)
        else if (lower.contains("tiktok.com")) {
            try {
                String apiUrl = "https://www.tikwm.com/api/?url=" + URLEncoder.encode(resolvedUrl, StandardCharsets.UTF_8);
                HttpRequest req = HttpRequest.newBuilder(URI.create(apiUrl))
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .timeout(Duration.ofSeconds(20))
                        .GET()
                        .build();
                HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                JsonNode root = objectMapper.readTree(res.body());
                JsonNode data = root.path("data");
                if (data != null && !data.isMissingNode() && !data.isNull()) {
                    if (!data.path("title").asText("").isBlank()) {
                        title = data.path("title").asText();
                    }
                    uploader = data.path("author").path("nickname").asText(
                            data.path("author").path("unique_id").asText(""));
                    cover = data.path("cover").asText("");
                    JsonNode imgs = data.path("images");
                    if (imgs.isArray() && imgs.size() > 0) {
                        for (JsonNode img : imgs) {
                            String imgUrl = img.asText("");
                            if (!imgUrl.isBlank()) images.add(imgUrl);
                        }
                    } else if (!cover.isBlank()) {
                        images.add(cover);
                    }
                }
            } catch (Exception ignored) {
                // Fall through to generic HTML OG image extraction
            }
        }

        // 3. Fallback: try extracting OpenGraph / Twitter meta images from public HTML (Instagram, Pinterest, Tumblr, X, Reddit, etc.)
        if (images.isEmpty()) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(resolvedUrl))
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .timeout(Duration.ofSeconds(20))
                        .GET()
                        .build();
                HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                String html = res.body() != null ? res.body() : "";

                // Title
                Matcher titleMatcher = Pattern.compile("<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
                if (titleMatcher.find()) {
                    title = unescapeHtmlAttr(titleMatcher.group(1));
                }

                // Collect og:image / twitter:image
                Set<String> found = new LinkedHashSet<>();
                Matcher ogImg = Pattern.compile("<meta[^>]+(?:property|name)=[\"'](?:og:image|og:image:secure_url|twitter:image)[\"'][^>]+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
                while (ogImg.find()) {
                    String imgUrl = unescapeHtmlAttr(ogImg.group(1));
                    if (imgUrl.startsWith("http")) found.add(imgUrl);
                }
                // Reversed attribute order: content="..." property="og:image"
                Matcher ogImgRev = Pattern.compile("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"'](?:og:image|og:image:secure_url|twitter:image)[\"']", Pattern.CASE_INSENSITIVE).matcher(html);
                while (ogImgRev.find()) {
                    String imgUrl = unescapeHtmlAttr(ogImgRev.group(1));
                    if (imgUrl.startsWith("http")) found.add(imgUrl);
                }
                images.addAll(found);
                if (cover.isBlank() && !images.isEmpty()) {
                    cover = images.get(0);
                }
            } catch (Exception ignored) {
                // Handled below
            }
        }

        if (images.isEmpty()) {
            throw new RuntimeException("No public photos found at this URL. Make sure the post is public and try again.");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("url", resolvedUrl);
        result.put("platform", platform);
        result.put("title", title.length() > 140 ? title.substring(0, 140) + "..." : title);
        result.put("uploader", uploader);
        result.put("cover", cover);
        result.put("count", images.size());
        result.put("images", images);
        return result;
    }

    private String resolveRedirects(HttpClient client, String url) {
        try {
            HttpRequest head = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(Duration.ofSeconds(10))
                    .method("HEAD", HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<Void> res = client.send(head, HttpResponse.BodyHandlers.discarding());
            if (res.uri() != null) {
                return res.uri().toString();
            }
        } catch (Exception ignored) {
            // Return original URL
        }
        return url;
    }

    private String unescapeHtmlAttr(String s) {
        return s.replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">");
    }

    public static void deleteDirectoryQuietly(Path dir) {
        if (dir == null) return;
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }
}
