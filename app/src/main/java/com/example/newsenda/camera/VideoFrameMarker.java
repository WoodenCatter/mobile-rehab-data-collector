package com.example.newsenda.camera;

import java.util.Locale;

public final class VideoFrameMarker {
    public static final String TYPE_RECORDING_START = "RECORDING_START";
    public static final String TYPE_FRAME_ESTIMATED = "FRAME_ESTIMATED";
    public static final String TYPE_RECORDING_STOP = "RECORDING_STOP";

    private final String sessionId;
    private final String videoFilename;
    private final long frameIndex;
    private final long videoTimeMs;
    private final long elapsedRealtimeNanos;
    private final long systemTimeMs;
    private final String markerType;

    public VideoFrameMarker(
            String sessionId,
            String videoFilename,
            long frameIndex,
            long videoTimeMs,
            long elapsedRealtimeNanos,
            long systemTimeMs,
            String markerType
    ) {
        this.sessionId = sessionId;
        this.videoFilename = videoFilename;
        this.frameIndex = frameIndex;
        this.videoTimeMs = videoTimeMs;
        this.elapsedRealtimeNanos = elapsedRealtimeNanos;
        this.systemTimeMs = systemTimeMs;
        this.markerType = markerType;
    }

    public String[] toStringSample() {
        return new String[]{toJson()};
    }

    public long getElapsedRealtimeNanos() {
        return elapsedRealtimeNanos;
    }

    public String toCsvRow() {
        return String.format(
                Locale.US,
                "%s,%s,%d,%d,%d,%d,%s",
                escapeCsv(sessionId),
                escapeCsv(videoFilename),
                frameIndex,
                videoTimeMs,
                elapsedRealtimeNanos,
                systemTimeMs,
                escapeCsv(markerType)
        );
    }

    public String toJson() {
        return "{"
                + "\"session_id\":\"" + escapeJson(sessionId) + "\","
                + "\"video_filename\":\"" + escapeJson(videoFilename) + "\","
                + "\"frame_index\":" + frameIndex + ","
                + "\"video_time_ms\":" + videoTimeMs + ","
                + "\"elapsed_realtime_nanos\":" + elapsedRealtimeNanos + ","
                + "\"system_time_ms\":" + systemTimeMs + ","
                + "\"marker_type\":\"" + escapeJson(markerType) + "\""
                + "}";
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
