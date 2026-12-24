package com.streamvault;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Multi-threaded concurrent job queue manager for StreamVault batch and background downloads.
 */
@Service
public class DownloadJobManager {

    private static final Pattern PROGRESS_PATTERN = Pattern.compile(
            "\\[download\\]\\s+([0-9]+(?:\\.[0-9]+)?)%(?:\\s+of\\s+~?\\s*([0-9.]+[A-Za-z]+))?(?:\\s+at\\s+([0-9.]+[A-Za-z/]+))?(?:\\s+ETA\\s+([0-9:]+))?"
    );

    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Map<String, DownloadJob> jobs = new ConcurrentHashMap<>();

    private final VideoDownloadService videoDownloadService;
    private final AsyncDownloadLogger asyncDownloadLogger;

    public DownloadJobManager(VideoDownloadService videoDownloadService,
                              AsyncDownloadLogger asyncDownloadLogger) {
        this.videoDownloadService = videoDownloadService;
        this.asyncDownloadLogger = asyncDownloadLogger;
    }

    public DownloadJob submitJob(String username,
                                 String url,
                                 String formatId,
                                 String qualityLabel,
                                 String titleHint,
                                 String thumbnailHint,
                                 String durationHint,
                                 String clipStart,
                                 String clipEnd,
                                 boolean embedMetadata) {
        String jobId = "JOB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        DownloadJob job = new DownloadJob(jobId, username, url, formatId, qualityLabel != null ? qualityLabel : formatId);
        if (titleHint != null && !titleHint.isBlank()) job.setVideoTitle(titleHint);
        if (thumbnailHint != null && !thumbnailHint.isBlank()) job.setThumbnailUrl(thumbnailHint);
        if (durationHint != null && !durationHint.isBlank()) job.setDurationText(durationHint);

        jobs.put(jobId, job);

        executor.submit(() -> executeJob(job, clipStart, clipEnd, embedMetadata));
        return job;
    }

    private void executeJob(DownloadJob job, String clipStart, String clipEnd, boolean embedMetadata) {
        if ("CANCELLED".equals(job.getStatus())) return;
        job.setStatus("DOWNLOADING");
        job.setProgress(2.0);

        try {
            Path file = videoDownloadService.downloadVideoWithOptions(
                    job.getVideoUrl(),
                    job.getFormatId(),
                    clipStart,
                    clipEnd,
                    embedMetadata,
                    line -> parseProgressLine(job, line),
                    job::setActiveProcess
            );

            if ("CANCELLED".equals(job.getStatus())) {
                VideoDownloadService.deleteDirectoryQuietly(file.getParent());
                return;
            }

            long size = Files.size(file);
            String fileName = file.getFileName().toString();
            job.setTempFilePath(file);
            job.setOutputFileName(fileName);
            job.setFileSizeBytes(size);
            job.setFileSizeText(VideoDownloadService.formatBytes(size));
            job.setProgress(100.0);
            job.setSpeed("Done");
            job.setEta("00:00");
            job.setStatus("COMPLETED");
            job.setCompletedAt(LocalDateTime.now());

            if (job.getVideoTitle() == null || job.getVideoTitle().equals(job.getVideoUrl())) {
                String clean = fileName.replaceFirst("^video_", "").replaceAll("\\.[a-zA-Z0-9]+$", "");
                job.setVideoTitle(clean);
            }

            asyncDownloadLogger.logDownloadAsync(
                    job.getUsername(),
                    job.getVideoUrl(),
                    job.getVideoTitle(),
                    job.getFormatId(),
                    job.getPlatform(),
                    job.getDurationText(),
                    job.getThumbnailUrl(),
                    size,
                    job.getFileSizeText(),
                    job.getQualityLabel(),
                    "COMPLETED"
            );
        } catch (Exception e) {
            if ("CANCELLED".equals(job.getStatus())) return;
            job.setStatus("FAILED");
            job.setErrorMessage(e.getMessage());
            job.setCompletedAt(LocalDateTime.now());
            job.setSpeed("—");
            job.setEta("—");

            asyncDownloadLogger.logDownloadAsync(
                    job.getUsername(),
                    job.getVideoUrl(),
                    job.getVideoTitle(),
                    job.getFormatId(),
                    job.getPlatform(),
                    job.getDurationText(),
                    job.getThumbnailUrl(),
                    0L,
                    "—",
                    job.getQualityLabel(),
                    "FAILED"
            );
        } finally {
            job.setActiveProcess(null);
        }
    }

    private void parseProgressLine(DownloadJob job, String line) {
        if (line == null) return;
        Matcher m = PROGRESS_PATTERN.matcher(line);
        if (m.find()) {
            try {
                double pct = Double.parseDouble(m.group(1));
                job.setProgress(Math.min(99.0, Math.max(job.getProgress(), pct)));
            } catch (NumberFormatException ignored) {}
            if (m.group(2) != null) job.setFileSizeText(m.group(2));
            if (m.group(3) != null) job.setSpeed(m.group(3));
            if (m.group(4) != null) job.setEta(m.group(4));
        }
    }

    public List<DownloadJob> getJobsForUser(String username) {
        return jobs.values().stream()
                .filter(j -> j.getUsername().equalsIgnoreCase(username))
                .sorted(Comparator.comparing(DownloadJob::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    public Optional<DownloadJob> getJob(String jobId, String username) {
        DownloadJob j = jobs.get(jobId);
        if (j != null && j.getUsername().equalsIgnoreCase(username)) {
            return Optional.of(j);
        }
        return Optional.empty();
    }

    public boolean cancelJob(String jobId, String username) {
        Optional<DownloadJob> opt = getJob(jobId, username);
        if (opt.isEmpty()) return false;
        DownloadJob j = opt.get();
        j.setStatus("CANCELLED");
        Process p = j.getActiveProcess();
        if (p != null && p.isAlive()) {
            p.destroyForcibly();
        }
        return true;
    }

    public boolean removeJob(String jobId, String username) {
        Optional<DownloadJob> opt = getJob(jobId, username);
        if (opt.isEmpty()) return false;
        DownloadJob j = opt.get();
        if ("DOWNLOADING".equals(j.getStatus()) || "QUEUED".equals(j.getStatus())) {
            cancelJob(jobId, username);
        }
        if (j.getTempFilePath() != null) {
            VideoDownloadService.deleteDirectoryQuietly(j.getTempFilePath().getParent());
        }
        jobs.remove(jobId);
        return true;
    }

    public int countActiveJobs() {
        return (int) jobs.values().stream()
                .filter(j -> "DOWNLOADING".equals(j.getStatus()) || "QUEUED".equals(j.getStatus()))
                .count();
    }

    public int countTotalJobs() {
        return jobs.size();
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        for (DownloadJob j : jobs.values()) {
            if (j.getTempFilePath() != null) {
                VideoDownloadService.deleteDirectoryQuietly(j.getTempFilePath().getParent());
            }
        }
    }
}
