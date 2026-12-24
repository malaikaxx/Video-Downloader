package com.streamvault;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "saved_media")
public class SavedMedia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String username;

    @Column(nullable = false, length = 1000)
    private String videoUrl;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(length = 1000)
    private String thumbnailUrl;

    @Column(length = 80)
    private String platform = "Universal";

    @Column(length = 40)
    private String durationText;

    @Column(length = 80)
    private String collectionName = "Watch Later";

    @Column(length = 300)
    private String tags;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private LocalDateTime savedAt = LocalDateTime.now();

    public SavedMedia() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
    public String getPlatform() { return platform != null ? platform : "Universal"; }
    public void setPlatform(String platform) { this.platform = platform; }
    public String getDurationText() { return durationText; }
    public void setDurationText(String durationText) { this.durationText = durationText; }
    public String getCollectionName() { return collectionName != null && !collectionName.isBlank() ? collectionName : "Watch Later"; }
    public void setCollectionName(String collectionName) { this.collectionName = collectionName; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getSavedAt() { return savedAt; }
    public void setSavedAt(LocalDateTime savedAt) { this.savedAt = savedAt; }
}
