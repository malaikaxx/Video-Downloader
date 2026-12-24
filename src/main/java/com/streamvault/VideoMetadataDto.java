package com.streamvault;

import java.util.ArrayList;
import java.util.List;

public class VideoMetadataDto {
    private String sourceUrl;
    private String title;
    private String thumbnail;
    private String extractor;
    private String durationText;
    private List<VideoFormatDto> formats;

    // Extended Enterprise Metadata
    private String videoId;
    private String uploader;
    private String uploadDate;
    private Long viewCount;
    private Long likeCount;
    private String description;
    private boolean hasSubtitles;
    private boolean isPlaylist;
    private int playlistCount;
    private List<PlaylistEntryDto> playlistEntries = new ArrayList<>();
    private List<String> tags = new ArrayList<>();

    public VideoMetadataDto() {}

    public VideoMetadataDto(String sourceUrl, String title, String thumbnail, String extractor, String durationText, List<VideoFormatDto> formats) {
        this.sourceUrl = sourceUrl;
        this.title = title;
        this.thumbnail = thumbnail;
        this.extractor = extractor;
        this.durationText = durationText;
        this.formats = formats;
    }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getThumbnail() { return thumbnail; }
    public void setThumbnail(String thumbnail) { this.thumbnail = thumbnail; }
    public String getExtractor() { return extractor; }
    public void setExtractor(String extractor) { this.extractor = extractor; }
    public String getDurationText() { return durationText; }
    public void setDurationText(String durationText) { this.durationText = durationText; }
    public List<VideoFormatDto> getFormats() { return formats; }
    public void setFormats(List<VideoFormatDto> formats) { this.formats = formats; }
    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }
    public String getUploader() { return uploader; }
    public void setUploader(String uploader) { this.uploader = uploader; }
    public String getUploadDate() { return uploadDate; }
    public void setUploadDate(String uploadDate) { this.uploadDate = uploadDate; }
    public Long getViewCount() { return viewCount; }
    public void setViewCount(Long viewCount) { this.viewCount = viewCount; }
    public Long getLikeCount() { return likeCount; }
    public void setLikeCount(Long likeCount) { this.likeCount = likeCount; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isHasSubtitles() { return hasSubtitles; }
    public void setHasSubtitles(boolean hasSubtitles) { this.hasSubtitles = hasSubtitles; }
    public boolean isPlaylist() { return isPlaylist; }
    public void setPlaylist(boolean playlist) { isPlaylist = playlist; }
    public int getPlaylistCount() { return playlistCount; }
    public void setPlaylistCount(int playlistCount) { this.playlistCount = playlistCount; }
    public List<PlaylistEntryDto> getPlaylistEntries() { return playlistEntries; }
    public void setPlaylistEntries(List<PlaylistEntryDto> playlistEntries) { this.playlistEntries = playlistEntries; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}
