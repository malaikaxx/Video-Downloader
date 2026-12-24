package com.streamvault;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class AsyncDownloadLogger {

    private final DownloadHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public AsyncDownloadLogger(DownloadHistoryRepository historyRepository,
                               UserRepository userRepository) {
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    @Async
    public void logDownloadAsync(String username, String videoUrl, String videoTitle, String formatSelected) {
        logDownloadAsync(username, videoUrl, videoTitle, formatSelected,
                VideoDownloadService.detectPlatform(videoUrl), null, null, 0L, null, formatSelected, "COMPLETED");
    }

    @Async
    public void logDownloadAsync(String username,
                                 String videoUrl,
                                 String videoTitle,
                                 String formatSelected,
                                 String platform,
                                 String durationText,
                                 String thumbnailUrl,
                                 long fileSizeBytes,
                                 String fileSizeText,
                                 String qualityLabel,
                                 String status) {
        try {
            DownloadHistory history = new DownloadHistory(username, videoUrl,
                    videoTitle != null && !videoTitle.isBlank() ? videoTitle : "Untitled Video",
                    formatSelected != null ? formatSelected : "best_mp4");
            history.setPlatform(platform != null && !platform.isBlank() ? platform : VideoDownloadService.detectPlatform(videoUrl));
            history.setDurationText(durationText);
            history.setThumbnailUrl(thumbnailUrl);
            history.setFileSizeBytes(Math.max(0L, fileSizeBytes));
            history.setFileSizeText(fileSizeText != null ? fileSizeText : VideoDownloadService.formatBytes(fileSizeBytes));
            history.setQualityLabel(qualityLabel != null ? qualityLabel : formatSelected);
            history.setStatus(status != null ? status : "COMPLETED");

            String fmtLower = (formatSelected != null ? formatSelected : "").toLowerCase();
            if (fmtLower.contains("audio") || fmtLower.contains("mp3") || fmtLower.contains("m4a") || fmtLower.contains("wav")) {
                history.setMediaType("AUDIO");
            } else if (fmtLower.contains("subtitle") || fmtLower.contains("sub")) {
                history.setMediaType("SUBTITLE");
            } else if (fmtLower.contains("thumb")) {
                history.setMediaType("THUMBNAIL");
            } else {
                history.setMediaType("VIDEO");
            }

            historyRepository.save(history);

            if (fileSizeBytes > 0 && "COMPLETED".equalsIgnoreCase(status)) {
                userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(username, username).ifPresent(user -> {
                    user.setTotalBytesDownloaded(user.getTotalBytesDownloaded() + fileSizeBytes);
                    userRepository.save(user);
                });
            }
            System.out.println("--> [ASYNC THREAD " + Thread.currentThread().getName() + "] Logged " + status + " download for: " + username);
        } catch (Exception e) {
            System.err.println("Failed to log download history asynchronously: " + e.getMessage());
        }
    }
}
