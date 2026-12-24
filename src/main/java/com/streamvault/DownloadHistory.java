package com.streamvault;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "download_history")
public class DownloadHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false, length = 1000)
    private String videoUrl;

    @Column(nullable = false, length = 500)
    private String videoTitle;

    @Column(nullable = false)
    private String formatSelected;

    @Column(nullable = false)
    private LocalDateTime downloadedAt = LocalDateTime.now();

    // Extended Enterprise fields (nullable-safe for existing rows)
    @Column(length = 80)
    private String platform = "Universal";

    @Column(length = 40)
    private String durationText;

    @Column(length = 1000)
    private String thumbnailUrl;

    private Long fileSizeBytes = 0L;

    @Column(length = 60)
    private String fileSizeText;

    @Column(length = 100)
    private String qualityLabel;

    @Column(length = 30)
    private String mediaType = "VIDEO";

    @Column(length = 30)
    private String status = "COMPLETED";

    public DownloadHistory() {}

    public DownloadHistory(String username, String videoUrl, String videoTitle, String formatSelected) {
        this.username = username;
        this.videoUrl = videoUrl;
        this.videoTitle = videoTitle;
        this.formatSelected = formatSelected;
        this.status = "COMPLETED";
        this.mediaType = formatSelected != null && formatSelected.contains("audio") ? "AUDIO" :
                (formatSelected != null && formatSelected.contains("subtitle") ? "SUBTITLE" : "VIDEO");
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getVideoTitle() { return videoTitle; }
    public void setVideoTitle(String videoTitle) { this.videoTitle = videoTitle; }
    public String getFormatSelected() { return formatSelected; }
    public void setFormatSelected(String formatSelected) { this.formatSelected = formatSelected; }
    public LocalDateTime getDownloadedAt() { return downloadedAt; }
    public void setDownloadedAt(LocalDateTime downloadedAt) { this.downloadedAt = downloadedAt; }
    public String getPlatform() { return platform != null ? platform : "Universal"; }
    public void setPlatform(String platform) { this.platform = platform; }
    public String getDurationText() { return durationText; }
    public void setDurationText(String durationText) { this.durationText = durationText; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
    public Long getFileSizeBytes() { return fileSizeBytes != null ? fileSizeBytes : 0L; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public String getFileSizeText() { return fileSizeText; }
    public void setFileSizeText(String fileSizeText) { this.fileSizeText = fileSizeText; }
    public String getQualityLabel() { return qualityLabel != null ? qualityLabel : formatSelected; }
    public void setQualityLabel(String qualityLabel) { this.qualityLabel = qualityLabel; }
    public String getMediaType() { return mediaType != null ? mediaType : "VIDEO"; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }
    public String getStatus() { return status != null ? status : "COMPLETED"; }
    public void setStatus(String status) { this.status = status; }
}
