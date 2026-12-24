package com.streamvault;

public class VideoFormatDto {
    private String formatId;
    private String extension;
    private String resolution;
    private String fileSizeText;
    private boolean audioOnly;
    private String label;
    private String fps;
    private String vcodec;
    private String acodec;
    private String category; // VIDEO, AUDIO, SUBTITLE
    private String badge;
    private long estimatedBytes;
    private boolean recommended;

    public VideoFormatDto() {}

    public VideoFormatDto(String formatId, String extension, String resolution, String fileSizeText, boolean audioOnly, String label) {
        this.formatId = formatId;
        this.extension = extension;
        this.resolution = resolution;
        this.fileSizeText = fileSizeText;
        this.audioOnly = audioOnly;
        this.label = label;
        this.category = audioOnly ? "AUDIO" : "VIDEO";
    }

    public VideoFormatDto(String formatId, String extension, String resolution, String fileSizeText,
                          boolean audioOnly, String label, String fps, String vcodec, String acodec,
                          String category, String badge, long estimatedBytes, boolean recommended) {
        this.formatId = formatId;
        this.extension = extension;
        this.resolution = resolution;
        this.fileSizeText = fileSizeText;
        this.audioOnly = audioOnly;
        this.label = label;
        this.fps = fps;
        this.vcodec = vcodec;
        this.acodec = acodec;
        this.category = category;
        this.badge = badge;
        this.estimatedBytes = estimatedBytes;
        this.recommended = recommended;
    }

    public String getFormatId() { return formatId; }
    public void setFormatId(String formatId) { this.formatId = formatId; }
    public String getExtension() { return extension; }
    public void setExtension(String extension) { this.extension = extension; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getFileSizeText() { return fileSizeText; }
    public void setFileSizeText(String fileSizeText) { this.fileSizeText = fileSizeText; }
    public boolean isAudioOnly() { return audioOnly; }
    public void setAudioOnly(boolean audioOnly) { this.audioOnly = audioOnly; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getFps() { return fps; }
    public void setFps(String fps) { this.fps = fps; }
    public String getVcodec() { return vcodec; }
    public void setVcodec(String vcodec) { this.vcodec = vcodec; }
    public String getAcodec() { return acodec; }
    public void setAcodec(String acodec) { this.acodec = acodec; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getBadge() { return badge; }
    public void setBadge(String badge) { this.badge = badge; }
    public long getEstimatedBytes() { return estimatedBytes; }
    public void setEstimatedBytes(long estimatedBytes) { this.estimatedBytes = estimatedBytes; }
    public boolean isRecommended() { return recommended; }
    public void setRecommended(boolean recommended) { this.recommended = recommended; }
}
