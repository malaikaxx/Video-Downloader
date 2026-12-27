package com.streamvault;

import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class VideoController {

    private final VideoDownloadService videoDownloadService;
    private final DownloadHistoryRepository historyRepository;
    private final SavedMediaRepository savedMediaRepository;
    private final AsyncDownloadLogger asyncDownloadLogger;
    private final DownloadJobManager jobManager;
    private final UserService userService;
    private final UserRepository userRepository;
    private final ContactMessageRepository contactMessageRepository;

    public VideoController(VideoDownloadService videoDownloadService,
                           DownloadHistoryRepository historyRepository,
                           SavedMediaRepository savedMediaRepository,
                           AsyncDownloadLogger asyncDownloadLogger,
                           DownloadJobManager jobManager,
                           UserService userService,
                           UserRepository userRepository,
                           ContactMessageRepository contactMessageRepository) {
        this.videoDownloadService = videoDownloadService;
        this.historyRepository = historyRepository;
        this.savedMediaRepository = savedMediaRepository;
        this.asyncDownloadLogger = asyncDownloadLogger;
        this.jobManager = jobManager;
        this.userService = userService;
        this.userRepository = userRepository;
        this.contactMessageRepository = contactMessageRepository;
    }

    private User getSessionUser(HttpSession session) {
        User u = (User) session.getAttribute("loggedInUser");
        if (u == null) return null;
        return userService.findByUsername(u.getUsername()).orElse(u);
    }

    @GetMapping("/")
    public String showHomePage(HttpSession session, Model model) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) {
            return "redirect:/login";
        }
        session.setAttribute("loggedInUser", currentUser);
        model.addAttribute("user", currentUser);

        List<DownloadHistory> historyList = historyRepository.findByUsernameIgnoreCaseOrderByDownloadedAtDesc(currentUser.getUsername());
        model.addAttribute("historyList", historyList);
        model.addAttribute("savedCount", savedMediaRepository.countByUsernameIgnoreCase(currentUser.getUsername()));
        model.addAttribute("ffmpegAvailable", videoDownloadService.isFfmpegAvailable());
        model.addAttribute("ytDlpVersion", videoDownloadService.getYtDlpVersion());
        return "index";
    }

    // =========================================================================
    // 1. VIDEO & PLAYLIST ANALYSIS
    // =========================================================================

    @PostMapping("/api/video/analyze")
    @ResponseBody
    public ResponseEntity<?> analyzeVideo(@RequestBody Map<String, String> payload, HttpSession session) {
        if (getSessionUser(session) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Please sign in to analyze videos."));
        }
        String url = payload.get("url");
        if (url == null || url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please paste a valid video URL."));
        }
        try {
            VideoMetadataDto metadata = videoDownloadService.analyzeVideoUrl(url.trim());
            return ResponseEntity.ok(metadata);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/video/playlist")
    @ResponseBody
    public ResponseEntity<?> analyzePlaylist(@RequestBody Map<String, String> payload, HttpSession session) {
        if (getSessionUser(session) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Please sign in to inspect playlists."));
        }
        String url = payload.get("url");
        if (url == null || url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please paste a valid playlist or channel URL."));
        }
        try {
            VideoMetadataDto metadata = videoDownloadService.analyzePlaylistUrl(url.trim());
            return ResponseEntity.ok(metadata);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // =========================================================================
    // 2. INSTANT STREAM DOWNLOAD (Backward Compatible + Enhanced)
    // =========================================================================

    @GetMapping("/api/video/download")
    public ResponseEntity<Resource> downloadVideo(@RequestParam("url") String url,
                                                  @RequestParam("formatId") String formatId,
                                                  @RequestParam(value = "title", required = false) String title,
                                                  @RequestParam(value = "thumbnail", required = false) String thumbnail,
                                                  @RequestParam(value = "duration", required = false) String duration,
                                                  @RequestParam(value = "clipStart", required = false) String clipStart,
                                                  @RequestParam(value = "clipEnd", required = false) String clipEnd,
                                                  @RequestParam(value = "embedMeta", required = false, defaultValue = "false") boolean embedMeta,
                                                  HttpSession session) throws Exception {
        User currentUser = getSessionUser(session);
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Path downloadedFile = videoDownloadService.downloadVideoWithOptions(
                url, formatId, clipStart, clipEnd, embedMeta, null, null);
        String filename = downloadedFile.getFileName().toString();
        long fileLength = Files.size(downloadedFile);

        String videoTitle = (title != null && !title.isBlank())
                ? title
                : filename.replaceFirst("^video_", "").replaceAll("\\.[a-zA-Z0-9]+$", "");

        asyncDownloadLogger.logDownloadAsync(
                currentUser.getUsername(), url, videoTitle, formatId,
                VideoDownloadService.detectPlatform(url), duration, thumbnail,
                fileLength, VideoDownloadService.formatBytes(fileLength), formatId, "COMPLETED"
        );

        InputStreamResource resource = new InputStreamResource(new FileInputStream(downloadedFile.toFile()) {
            @Override
            public void close() throws java.io.IOException {
                super.close();
                VideoDownloadService.deleteDirectoryQuietly(downloadedFile.getParent());
            }
        });

        String safeName = sanitizeFilename("StreamVault_" + filename);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(safeName).build());
        headers.setContentType(resolveMediaType(safeName));
        headers.setContentLength(fileLength);
        headers.set("Accept-Ranges", "bytes");
        headers.set("X-Content-Type-Options", "nosniff");

        return new ResponseEntity<>(resource, headers, HttpStatus.OK);
    }

    @GetMapping("/api/video/thumbnail")
    public ResponseEntity<byte[]> downloadThumbnail(@RequestParam("url") String thumbUrl,
                                                    @RequestParam(value = "title", required = false) String title,
                                                    HttpSession session) {
        if (getSessionUser(session) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(thumbUrl))
                    .header("User-Agent", "Mozilla/5.0")
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build();
            HttpResponse<InputStream> res = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
            byte[] bytes = res.body().readAllBytes();
            String safeTitle = sanitizeFilename((title != null && !title.isBlank() ? title : "thumbnail") + ".jpg");
            HttpHeaders headers = new HttpHeaders();
            headers.setContentDisposition(ContentDisposition.attachment().filename(safeTitle).build());
            headers.setContentType(MediaType.IMAGE_JPEG);
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    // =========================================================================
    // 2B. PHOTO / SLIDESHOW EXTRACTION & PROXY DOWNLOAD
    // =========================================================================

    @PostMapping("/api/media/photos")
    @ResponseBody
    public ResponseEntity<?> extractPhotos(@RequestBody Map<String, String> payload, HttpSession session) {
        if (getSessionUser(session) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Please sign in to extract photos."));
        }
        String url = payload.get("url");
        if (url == null || url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please paste a valid post or image URL."));
        }
        try {
            Map<String, Object> result = videoDownloadService.extractPhotosFromUrl(url.trim());
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/api/video/photo-download")
    public ResponseEntity<byte[]> downloadPhoto(@RequestParam("url") String photoUrl,
                                                @RequestParam(value = "title", required = false) String title,
                                                @RequestParam(value = "index", required = false, defaultValue = "1") int index,
                                                HttpSession session) {
        if (getSessionUser(session) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            String trimmed = photoUrl != null ? photoUrl.trim() : "";
            if (!(trimmed.startsWith("http://") || trimmed.startsWith("https://"))) {
                return ResponseEntity.badRequest().build();
            }
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(trimmed))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                    .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    .timeout(Duration.ofSeconds(25))
                    .GET()
                    .build();
            HttpResponse<InputStream> res = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
            if (res.statusCode() < 200 || res.statusCode() >= 400) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
            }
            byte[] bytes = res.body().readAllBytes();
            String ct = res.headers().firstValue("content-type").orElse("image/jpeg").toLowerCase();
            String ext = ".jpg";
            MediaType mediaType = MediaType.IMAGE_JPEG;
            if (ct.contains("png")) { ext = ".png"; mediaType = MediaType.IMAGE_PNG; }
            else if (ct.contains("webp")) { ext = ".webp"; mediaType = MediaType.parseMediaType("image/webp"); }
            else if (ct.contains("gif")) { ext = ".gif"; mediaType = MediaType.IMAGE_GIF; }

            String base = (title != null && !title.isBlank()) ? title : "StreamVault_Photo";
            String safeName = sanitizeFilename(base + "_" + index + ext);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentDisposition(ContentDisposition.attachment().filename(safeName).build());
            headers.setContentType(mediaType);
            headers.set("X-Content-Type-Options", "nosniff");
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    // =========================================================================
    // 3. LIVE CONCURRENT JOB QUEUE & BATCH DOWNLOADER
    // =========================================================================

    @PostMapping("/api/jobs/start")
    @ResponseBody
    public ResponseEntity<?> startJob(@RequestBody Map<String, Object> payload, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        String url = String.valueOf(payload.getOrDefault("url", "")).trim();
        if (url.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "URL is required."));
        }
        String formatId = String.valueOf(payload.getOrDefault("formatId", "best_mp4"));
        String qualityLabel = String.valueOf(payload.getOrDefault("qualityLabel", formatId));
        String title = payload.get("title") != null ? String.valueOf(payload.get("title")) : null;
        String thumbnail = payload.get("thumbnail") != null ? String.valueOf(payload.get("thumbnail")) : null;
        String duration = payload.get("duration") != null ? String.valueOf(payload.get("duration")) : null;
        String clipStart = payload.get("clipStart") != null ? String.valueOf(payload.get("clipStart")) : null;
        String clipEnd = payload.get("clipEnd") != null ? String.valueOf(payload.get("clipEnd")) : null;
        boolean embedMeta = Boolean.TRUE.equals(payload.get("embedMeta"));

        DownloadJob job = jobManager.submitJob(currentUser.getUsername(), url, formatId, qualityLabel,
                title, thumbnail, duration, clipStart, clipEnd, embedMeta);
        return ResponseEntity.ok(job);
    }

    @PostMapping("/api/jobs/batch")
    @ResponseBody
    public ResponseEntity<?> startBatch(@RequestBody Map<String, Object> payload, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        Object urlsObj = payload.get("urls");
        if (!(urlsObj instanceof List<?> rawList) || rawList.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Provide at least one video URL."));
        }
        String formatId = String.valueOf(payload.getOrDefault("formatId", "best_mp4"));
        String qualityLabel = String.valueOf(payload.getOrDefault("qualityLabel", formatId));

        List<DownloadJob> created = new ArrayList<>();
        for (Object item : rawList) {
            if (created.size() >= 25) break; // Safe batch ceiling
            String url;
            String title = null;
            String thumb = null;
            String dur = null;
            if (item instanceof Map<?, ?> m) {
                url = m.get("url") != null ? String.valueOf(m.get("url")).trim() : "";
                title = m.get("title") != null ? String.valueOf(m.get("title")) : null;
                thumb = m.get("thumbnail") != null ? String.valueOf(m.get("thumbnail")) : null;
                dur = m.get("duration") != null ? String.valueOf(m.get("duration")) : null;
            } else {
                url = String.valueOf(item).trim();
            }
            if (url.startsWith("http")) {
                created.add(jobManager.submitJob(currentUser.getUsername(), url, formatId, qualityLabel,
                        title, thumb, dur, null, null, false));
            }
        }
        return ResponseEntity.ok(Map.of("queued", created.size(), "jobs", created));
    }

    @GetMapping("/api/jobs")
    @ResponseBody
    public ResponseEntity<?> listJobs(HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(jobManager.getJobsForUser(currentUser.getUsername()));
    }

    @PostMapping("/api/jobs/{jobId}/cancel")
    @ResponseBody
    public ResponseEntity<?> cancelJob(@PathVariable String jobId, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean ok = jobManager.cancelJob(jobId, currentUser.getUsername());
        return ok ? ResponseEntity.ok(Map.of("status", "CANCELLED")) : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/api/jobs/{jobId}")
    @ResponseBody
    public ResponseEntity<?> removeJob(@PathVariable String jobId, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean ok = jobManager.removeJob(jobId, currentUser.getUsername());
        return ok ? ResponseEntity.ok(Map.of("deleted", true)) : ResponseEntity.notFound().build();
    }

    @GetMapping("/api/jobs/{jobId}/file")
    public ResponseEntity<Resource> fetchJobFile(@PathVariable String jobId, HttpSession session) throws Exception {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Optional<DownloadJob> opt = jobManager.getJob(jobId, currentUser.getUsername());
        if (opt.isEmpty() || opt.get().getTempFilePath() == null || !Files.exists(opt.get().getTempFilePath())) {
            return ResponseEntity.notFound().build();
        }
        Path path = opt.get().getTempFilePath();
        long size = Files.size(path);
        String safeName = sanitizeFilename("StreamVault_" + opt.get().getOutputFileName());

        InputStreamResource resource = new InputStreamResource(new FileInputStream(path.toFile()));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(safeName).build());
        headers.setContentType(resolveMediaType(safeName));
        headers.setContentLength(size);
        headers.set("Accept-Ranges", "bytes");
        headers.set("X-Content-Type-Options", "nosniff");
        return new ResponseEntity<>(resource, headers, HttpStatus.OK);
    }

    // =========================================================================
    // 4. DOWNLOAD HISTORY & CSV EXPORT
    // =========================================================================

    @GetMapping("/api/history")
    @ResponseBody
    public ResponseEntity<?> getHistory(@RequestParam(value = "q", required = false) String q,
                                        @RequestParam(value = "platform", required = false) String platform,
                                        @RequestParam(value = "type", required = false) String type,
                                        HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        List<DownloadHistory> all = historyRepository.findByUsernameIgnoreCaseOrderByDownloadedAtDesc(currentUser.getUsername());
        List<DownloadHistory> filtered = all.stream()
                .filter(h -> q == null || q.isBlank()
                        || h.getVideoTitle().toLowerCase().contains(q.toLowerCase())
                        || h.getVideoUrl().toLowerCase().contains(q.toLowerCase())
                        || h.getPlatform().toLowerCase().contains(q.toLowerCase()))
                .filter(h -> platform == null || platform.isBlank() || "ALL".equalsIgnoreCase(platform)
                        || h.getPlatform().equalsIgnoreCase(platform))
                .filter(h -> type == null || type.isBlank() || "ALL".equalsIgnoreCase(type)
                        || h.getMediaType().equalsIgnoreCase(type))
                .collect(Collectors.toList());
        return ResponseEntity.ok(filtered);
    }

    @DeleteMapping("/api/history/{id}")
    @ResponseBody
    public ResponseEntity<?> deleteHistory(@PathVariable Long id, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Optional<DownloadHistory> opt = historyRepository.findByIdAndUsernameIgnoreCase(id, currentUser.getUsername());
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        historyRepository.delete(opt.get());
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    @DeleteMapping("/api/history/clear")
    @ResponseBody
    public ResponseEntity<?> clearHistory(HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<DownloadHistory> all = historyRepository.findByUsernameIgnoreCaseOrderByDownloadedAtDesc(currentUser.getUsername());
        historyRepository.deleteAll(all);
        return ResponseEntity.ok(Map.of("cleared", all.size()));
    }

    @GetMapping("/api/history/export")
    public ResponseEntity<byte[]> exportHistoryCsv(HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        List<DownloadHistory> all = historyRepository.findByUsernameIgnoreCaseOrderByDownloadedAtDesc(currentUser.getUsername());
        StringBuilder sb = new StringBuilder();
        sb.append("ID,Title,Platform,MediaType,Format,Size,Status,URL,DownloadedAt\n");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (DownloadHistory h : all) {
            sb.append(h.getId()).append(",")
              .append(csvEscape(h.getVideoTitle())).append(",")
              .append(csvEscape(h.getPlatform())).append(",")
              .append(csvEscape(h.getMediaType())).append(",")
              .append(csvEscape(h.getQualityLabel())).append(",")
              .append(csvEscape(h.getFileSizeText())).append(",")
              .append(csvEscape(h.getStatus())).append(",")
              .append(csvEscape(h.getVideoUrl())).append(",")
              .append(csvEscape(h.getDownloadedAt() != null ? h.getDownloadedAt().format(fmt) : ""))
              .append("\n");
        }
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename("StreamVault_History.csv").build());
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    // =========================================================================
    // 5. SAVED LIBRARY & COLLECTIONS
    // =========================================================================

    @GetMapping("/api/library")
    @ResponseBody
    public ResponseEntity<?> listLibrary(HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(savedMediaRepository.findByUsernameIgnoreCaseOrderBySavedAtDesc(currentUser.getUsername()));
    }

    @PostMapping("/api/library")
    @ResponseBody
    public ResponseEntity<?> saveToLibrary(@RequestBody Map<String, String> payload, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        String url = payload.getOrDefault("url", "").trim();
        if (url.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Video URL is required."));

        SavedMedia item = new SavedMedia();
        item.setUsername(currentUser.getUsername());
        item.setVideoUrl(url);
        item.setTitle(payload.getOrDefault("title", url).trim());
        item.setThumbnailUrl(payload.get("thumbnail"));
        item.setPlatform(payload.getOrDefault("platform", VideoDownloadService.detectPlatform(url)));
        item.setDurationText(payload.get("duration"));
        item.setCollectionName(payload.getOrDefault("collectionName", "Watch Later"));
        item.setTags(payload.get("tags"));
        item.setNotes(payload.get("notes"));

        SavedMedia saved = savedMediaRepository.save(item);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/api/library/{id}")
    @ResponseBody
    public ResponseEntity<?> removeFromLibrary(@PathVariable Long id, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Optional<SavedMedia> opt = savedMediaRepository.findByIdAndUsernameIgnoreCase(id, currentUser.getUsername());
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        savedMediaRepository.delete(opt.get());
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // =========================================================================
    // 6. ANALYTICS & INSIGHTS
    // =========================================================================

    @GetMapping("/api/analytics")
    @ResponseBody
    public ResponseEntity<?> getAnalytics(HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        List<DownloadHistory> history = historyRepository.findByUsernameIgnoreCaseOrderByDownloadedAtDesc(currentUser.getUsername());
        long total = history.size();
        long completed = history.stream().filter(h -> "COMPLETED".equalsIgnoreCase(h.getStatus())).count();
        long totalBytes = history.stream().mapToLong(DownloadHistory::getFileSizeBytes).sum();
        if (totalBytes == 0) totalBytes = currentUser.getTotalBytesDownloaded();

        Map<String, Long> byPlatform = history.stream()
                .collect(Collectors.groupingBy(DownloadHistory::getPlatform, LinkedHashMap::new, Collectors.counting()));

        Map<String, Long> byType = history.stream()
                .collect(Collectors.groupingBy(DownloadHistory::getMediaType, LinkedHashMap::new, Collectors.counting()));

        // Last 7 days trend
        Map<String, Long> dailyTrend = new LinkedHashMap<>();
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("MMM dd");
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            String label = d.format(dayFmt);
            long count = history.stream()
                    .filter(h -> h.getDownloadedAt() != null && h.getDownloadedAt().toLocalDate().equals(d))
                    .count();
            dailyTrend.put(label, count);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalDownloads", total);
        result.put("completedDownloads", completed);
        result.put("successRate", total > 0 ? Math.round((completed * 100.0) / total) : 100);
        result.put("totalBytes", totalBytes);
        result.put("totalVolumeText", totalBytes > 0 ? VideoDownloadService.formatBytes(totalBytes) : "0 MB");
        result.put("savedItems", savedMediaRepository.countByUsernameIgnoreCase(currentUser.getUsername()));
        result.put("activeJobs", jobManager.countActiveJobs());
        result.put("byPlatform", byPlatform);
        result.put("byType", byType);
        result.put("dailyTrend", dailyTrend);
        result.put("recentActivity", history.stream().limit(6).collect(Collectors.toList()));
        return ResponseEntity.ok(result);
    }

    // =========================================================================
    // 7. SYSTEM CONSOLE & HEALTH
    // =========================================================================

    @GetMapping("/api/system/status")
    @ResponseBody
    public ResponseEntity<?> getSystemStatus(HttpSession session) {
        if (getSessionUser(session) == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Map<String, Object> status = videoDownloadService.getEngineStatus();
        status.put("totalUsers", userRepository.count());
        status.put("totalHistoryRecords", historyRepository.count());
        status.put("totalSavedBookmarks", savedMediaRepository.count());
        status.put("totalSupportTickets", contactMessageRepository.count());
        status.put("activeJobs", jobManager.countActiveJobs());
        status.put("totalQueueJobs", jobManager.countTotalJobs());
        return ResponseEntity.ok(status);
    }

    // =========================================================================
    // 8. PROFILE, SETTINGS & SUPPORT TICKETS
    // =========================================================================

    @PostMapping("/api/profile/update")
    @ResponseBody
    public ResponseEntity<?> updateProfile(@RequestBody Map<String, String> payload, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            LocalDate bd = null;
            if (payload.get("birthdate") != null && !payload.get("birthdate").isBlank()) {
                bd = LocalDate.parse(payload.get("birthdate"));
            }
            User updated = userService.updateProfile(
                    currentUser.getUsername(),
                    payload.get("displayName"),
                    payload.get("email"),
                    payload.get("phoneNumber"),
                    bd,
                    payload.get("defaultQuality"),
                    payload.get("themePreference")
            );
            session.setAttribute("loggedInUser", updated);
            return ResponseEntity.ok(Map.of(
                    "message", "Profile preferences saved.",
                    "displayName", updated.getDisplayName(),
                    "email", updated.getEmail(),
                    "defaultQuality", updated.getDefaultQuality(),
                    "themePreference", updated.getThemePreference(),
                    "avatarInitials", updated.getAvatarInitials()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/profile/password")
    @ResponseBody
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> payload, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            userService.changePassword(currentUser.getUsername(),
                    payload.getOrDefault("currentPassword", ""),
                    payload.getOrDefault("newPassword", ""));
            return ResponseEntity.ok(Map.of("message", "Password updated securely with BCrypt."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/api/support/tickets")
    @ResponseBody
    public ResponseEntity<?> listTickets(HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean isAdmin = "ADMIN".equalsIgnoreCase(currentUser.getRole());
        return ResponseEntity.ok(userService.getTicketsForUser(currentUser.getUsername(), isAdmin));
    }

    @PostMapping("/api/support/tickets")
    @ResponseBody
    public ResponseEntity<?> createTicket(@RequestBody Map<String, String> payload, HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            String subject = payload.getOrDefault("subject", "").trim();
            String message = payload.getOrDefault("message", "").trim();
            String priority = payload.getOrDefault("priority", "NORMAL");
            if (subject.isBlank() || message.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Subject and message are required."));
            }
            ContactMessage ticket = userService.saveContactMessage(
                    currentUser.getDisplayName(), currentUser.getEmail(),
                    subject, message, currentUser.getUsername(), priority
            );
            return ResponseEntity.ok(ticket);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/support/tickets/{id}/status")
    @ResponseBody
    public ResponseEntity<?> updateTicketStatus(@PathVariable Long id,
                                                @RequestBody Map<String, String> payload,
                                                HttpSession session) {
        User currentUser = getSessionUser(session);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            String status = payload.getOrDefault("status", "RESOLVED");
            return ResponseEntity.ok(userService.updateTicketStatus(id, status));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private MediaType resolveMediaType(String filename) {
        String lower = filename == null ? "" : filename.toLowerCase();
        if (lower.endsWith(".mp4")) return MediaType.parseMediaType("video/mp4");
        if (lower.endsWith(".m4v")) return MediaType.parseMediaType("video/x-m4v");
        if (lower.endsWith(".mov")) return MediaType.parseMediaType("video/quicktime");
        if (lower.endsWith(".webm")) return MediaType.parseMediaType("video/webm");
        if (lower.endsWith(".mkv")) return MediaType.parseMediaType("video/x-matroska");
        if (lower.endsWith(".m4a")) return MediaType.parseMediaType("audio/mp4");
        if (lower.endsWith(".mp3")) return MediaType.parseMediaType("audio/mpeg");
        if (lower.endsWith(".wav")) return MediaType.parseMediaType("audio/wav");
        if (lower.endsWith(".ogg")) return MediaType.parseMediaType("audio/ogg");
        if (lower.endsWith(".vtt")) return MediaType.parseMediaType("text/vtt; charset=UTF-8");
        if (lower.endsWith(".srt") || lower.endsWith(".txt")) return MediaType.parseMediaType("text/plain; charset=UTF-8");
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private String sanitizeFilename(String input) {
        return input.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String csvEscape(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
