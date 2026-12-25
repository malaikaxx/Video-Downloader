package com.streamvault;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory pattern implementation for constructing resilient yt-dlp commands
 * across analysis, playlist inspection, video/audio downloads, and subtitle extraction.
 */
public class YtDlpCommandFactory {

    public static List<String> createBaseCommand(String ytDlpPath) {
        List<String> command = new ArrayList<>();
        command.add(ytDlpPath);
        command.add("--no-check-certificates");
        command.add("--no-warnings");
        command.add("-4"); // Force IPv4 to prevent socket connection drops
        command.add("--geo-bypass");
        command.add("--socket-timeout");
        command.add("25");
        command.add("--retries");
        command.add("3");
        command.add("--fragment-retries");
        command.add("3");
        command.add("--user-agent");
        command.add("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36");
        return command;
    }

    public static List<String> createAnalyzeCommand(String ytDlpPath, String videoUrl) {
        List<String> command = createBaseCommand(ytDlpPath);
        command.add("--no-playlist");
        command.add("--dump-single-json");
        command.add("--skip-download");
        command.add(videoUrl);
        return command;
    }

    public static List<String> createPlaylistAnalyzeCommand(String ytDlpPath, String playlistUrl) {
        List<String> command = createBaseCommand(ytDlpPath);
        command.add("--flat-playlist");
        command.add("--dump-single-json");
        command.add("--playlist-end");
        command.add("50");
        command.add(playlistUrl);
        return command;
    }

    public static List<String> createDownloadCommand(String ytDlpPath,
                                                     String outputTemplate,
                                                     String videoUrl,
                                                     String formatId) {
        return createDownloadCommand(ytDlpPath, outputTemplate, videoUrl, formatId, false, null, null, false);
    }

    public static List<String> createDownloadCommand(String ytDlpPath,
                                                     String outputTemplate,
                                                     String videoUrl,
                                                     String formatId,
                                                     boolean hasFfmpeg,
                                                     String clipStart,
                                                     String clipEnd,
                                                     boolean embedMetadata) {
        List<String> command = createBaseCommand(ytDlpPath);
        command.add("--no-playlist");
        command.add("--newline");
        command.add("--progress");
        command.add("-N");
        command.add("8"); // Concurrent fragment downloader

        String fmt = (formatId == null || formatId.isBlank()) ? "best_mp4" : formatId.trim();

        switch (fmt) {
            case "best_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add(hasFfmpeg
                        ? "bestvideo[vcodec^=avc1]+bestaudio[acodec^=mp4a]/bestvideo[ext=mp4][vcodec^=avc]+bestaudio[ext=m4a]/best[ext=mp4][vcodec^=avc]/bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best[ext=mp4]/best"
                        : "best[ext=mp4][vcodec^=avc]/best[ext=mp4]/best[height<=1080]/best");
                if (hasFfmpeg) {
                    addMp4MergeArgs(command);
                }
                break;
            case "2160p_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add(hasFfmpeg
                        ? "bestvideo[height<=2160][vcodec^=avc1]+bestaudio[acodec^=mp4a]/bestvideo[height<=2160][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=2160]+bestaudio/best[height<=2160]/best"
                        : "best[height<=2160][ext=mp4][vcodec^=avc]/best[height<=2160][ext=mp4]/best[height<=2160]/best");
                if (hasFfmpeg) {
                    addMp4MergeArgs(command);
                }
                break;
            case "1440p_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add(hasFfmpeg
                        ? "bestvideo[height<=1440][vcodec^=avc1]+bestaudio[acodec^=mp4a]/bestvideo[height<=1440][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1440]+bestaudio/best[height<=1440]/best"
                        : "best[height<=1440][ext=mp4][vcodec^=avc]/best[height<=1440][ext=mp4]/best[height<=1440]/best");
                if (hasFfmpeg) {
                    addMp4MergeArgs(command);
                }
                break;
            case "1080p_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add(hasFfmpeg
                        ? "bestvideo[height<=1080][vcodec^=avc1]+bestaudio[acodec^=mp4a]/bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1080]+bestaudio/best[height<=1080]/best"
                        : "best[height<=1080][ext=mp4][vcodec^=avc]/best[height<=1080][ext=mp4]/best[height<=1080]/best");
                if (hasFfmpeg) {
                    addMp4MergeArgs(command);
                }
                break;
            case "720p_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add(hasFfmpeg
                        ? "bestvideo[height<=720][vcodec^=avc1]+bestaudio[acodec^=mp4a]/best[height<=720][ext=mp4][vcodec^=avc]/bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/best[height<=720][ext=mp4]/best[height<=720]/best"
                        : "best[height<=720][ext=mp4][vcodec^=avc]/best[height<=720][ext=mp4]/best[height<=720]/best");
                if (hasFfmpeg) {
                    addMp4MergeArgs(command);
                }
                break;
            case "480p_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add(hasFfmpeg
                        ? "bestvideo[height<=480][vcodec^=avc1]+bestaudio[acodec^=mp4a]/best[height<=480][ext=mp4][vcodec^=avc]/bestvideo[height<=480][ext=mp4]+bestaudio[ext=m4a]/best[height<=480][ext=mp4]/best[height<=480]/best"
                        : "best[height<=480][ext=mp4][vcodec^=avc]/best[height<=480][ext=mp4]/best[height<=480]/best");
                if (hasFfmpeg) {
                    addMp4MergeArgs(command);
                }
                break;
            case "360p_mp4":
                command.add("-S");
                command.add("vcodec:h264,res,acodec:m4a");
                command.add("-f");
                command.add("best[height<=360][ext=mp4][vcodec^=avc]/best[height<=360][ext=mp4]/best[height<=360]/worst[ext=mp4]/best");
                break;
            case "best_audio":
                command.add("-f");
                command.add("bestaudio[ext=m4a]/bestaudio/best");
                break;
            case "audio_mp3":
                if (hasFfmpeg) {
                    command.add("-f");
                    command.add("bestaudio/best");
                    command.add("-x");
                    command.add("--audio-format");
                    command.add("mp3");
                    command.add("--audio-quality");
                    command.add("0");
                } else {
                    command.add("-f");
                    command.add("bestaudio[ext=m4a]/bestaudio/best");
                }
                break;
            case "audio_wav":
                if (hasFfmpeg) {
                    command.add("-f");
                    command.add("bestaudio/best");
                    command.add("-x");
                    command.add("--audio-format");
                    command.add("wav");
                } else {
                    command.add("-f");
                    command.add("bestaudio[ext=m4a]/bestaudio/best");
                }
                break;
            case "subtitle_en":
                command.add("--skip-download");
                command.add("--write-subs");
                command.add("--write-auto-subs");
                command.add("--sub-langs");
                command.add("en.*,en");
                command.add("--sub-format");
                command.add(hasFfmpeg ? "srt/vtt/best" : "vtt/srt/best");
                break;
            default:
                command.add("-f");
                command.add(hasFfmpeg ? fmt + "+bestaudio/" + fmt + "/best" : fmt + "/best");
                break;
        }

        if (hasFfmpeg && clipStart != null && !clipStart.isBlank() && clipEnd != null && !clipEnd.isBlank()) {
            command.add("--download-sections");
            command.add("*" + clipStart.trim() + "-" + clipEnd.trim());
            command.add("--force-keyframes-at-cuts");
        }

        if (embedMetadata && hasFfmpeg && !"subtitle_en".equals(fmt)) {
            command.add("--add-metadata");
        }

        command.add("-o");
        command.add(outputTemplate);
        command.add(videoUrl);
        return command;
    }

    private static void addMp4MergeArgs(List<String> command) {
        command.add("--merge-output-format");
        command.add("mp4");
        command.add("--postprocessor-args");
        command.add("Merger+ffmpeg_o:-movflags +faststart");
    }
}
