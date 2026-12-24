package com.streamvault;

public class PlaylistEntryDto {
    private int index;
    private String id;
    private String title;
    private String url;
    private String durationText;
    private String thumbnail;
    private String uploader;

    public PlaylistEntryDto() {}

    public PlaylistEntryDto(int index, String id, String title, String url, String durationText, String thumbnail, String uploader) {
        this.index = index;
        this.id = id;
        this.title = title;
        this.url = url;
        this.durationText = durationText;
        this.thumbnail = thumbnail;
        this.uploader = uploader;
    }

    public int getIndex() { return index; }
    public void setIndex(int index) { this.index = index; }
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getDurationText() { return durationText; }
    public void setDurationText(String durationText) { this.durationText = durationText; }
    public String getThumbnail() { return thumbnail; }
    public void setThumbnail(String thumbnail) { this.thumbnail = thumbnail; }
    public String getUploader() { return uploader; }
    public void setUploader(String uploader) { this.uploader = uploader; }
}
