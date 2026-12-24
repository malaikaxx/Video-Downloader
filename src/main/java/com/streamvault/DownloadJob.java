package com.streamvault;

import java.nio.file.Path;
import java.time.LocalDateTime;

/**
 * Represents a live background download job managed by DownloadJobManager.
 */
public class DownloadJob {
    private String jobId;
    private String username;
    private String videoUrl;
    private String videoTitle;
    private String platform;
    private String thumbnailUrl;
    private String durationText;
    private String formatId;
    private String qualityLabel;
    private volatile String status; // QUEUED, DOWNLOADING, COMPLETED, FAILED, CANCELLED
    private volatile double progress; // 0.0 to 100.0
    private volatile String speed = "—";
    private volatile String eta = "—";
    private volatile String fileSizeText = "—";
    private volatile long fileSizeBytes = 0L;
    private volatile String errorMessage;
    private volatile String outputFileName;
    private transient volatile Path tempFilePath;
    private transient volatile Process activeProcess;
    private LocalDateTime createdAt = LocalDateTime.now();
    private volatile LocalDateTime completedAt;

    public DownloadJob() {}

    public DownloadJob(String jobId, String username, String videoUrl, String formatId, String qualityLabel) {
        this.jobId = jobId;
        this.username = username;
        this.videoUrl = videoUrl;
        this.formatId = formatId;
        this.qualityLabel = qualityLabel;
        this.status = "QUEUED";
        this.progress = 0.0;
        this.platform = VideoDownloadService.detectPlatform(videoUrl);
        this.videoTitle = videoUrl;
    }

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getVideoTitle() { return videoTitle; }
    public void setVideoTitle(String videoTitle) { this.videoTitle = videoTitle; }
    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
    public String getDurationText() { return durationText; }
    public void setDurationText(String durationText) { this.durationText = durationText; }
    public String getFormatId() { return formatId; }
    public void setFormatId(String formatId) { this.formatId = formatId; }
    public String getQualityLabel() { return qualityLabel; }
    public void setQualityLabel(String qualityLabel) { this.qualityLabel = qualityLabel; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getProgress() { return progress; }
    public void setProgress(double progress) { this.progress = progress; }
    public String getSpeed() { return speed; }
    public void setSpeed(String speed) { this.speed = speed; }
    public String getEta() { return eta; }
    public void setEta(String eta) { this.eta = eta; }
    public String getFileSizeText() { return fileSizeText; }
    public void setFileSizeText(String fileSizeText) { this.fileSizeText = fileSizeText; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getOutputFileName() { return outputFileName; }
    public void setOutputFileName(String outputFileName) { this.outputFileName = outputFileName; }
    public Path getTempFilePath() { return tempFilePath; }
    public void setTempFilePath(Path tempFilePath) { this.tempFilePath = tempFilePath; }
    public Process getActiveProcess() { return activeProcess; }
    public void setActiveProcess(Process activeProcess) { this.activeProcess = activeProcess; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}
