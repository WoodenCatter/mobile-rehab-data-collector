package com.example.newsenda.data;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SessionLogSummary {
    private final String sessionId;
    private final File videoFile;
    private final File metaFile;
    private final File frameMarkersFile;
    private final long frameMarkerCount;
    private final long durationMs;
    private final List<SensorCsvInfo> sensorCsvFiles;

    public SessionLogSummary(
            String sessionId,
            File videoFile,
            File metaFile,
            File frameMarkersFile,
            long frameMarkerCount,
            long durationMs,
            List<SensorCsvInfo> sensorCsvFiles
    ) {
        this.sessionId = sessionId;
        this.videoFile = videoFile;
        this.metaFile = metaFile;
        this.frameMarkersFile = frameMarkersFile;
        this.frameMarkerCount = frameMarkerCount;
        this.durationMs = durationMs;
        this.sensorCsvFiles = Collections.unmodifiableList(new ArrayList<>(sensorCsvFiles));
    }

    public String getSessionId() {
        return sessionId;
    }

    public File getVideoFile() {
        return videoFile;
    }

    public File getMetaFile() {
        return metaFile;
    }

    public File getFrameMarkersFile() {
        return frameMarkersFile;
    }

    public long getFrameMarkerCount() {
        return frameMarkerCount;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public List<SensorCsvInfo> getSensorCsvFiles() {
        return sensorCsvFiles;
    }

    public static final class SensorCsvInfo {
        private final File file;
        private final long sampleCount;

        public SensorCsvInfo(File file, long sampleCount) {
            this.file = file;
            this.sampleCount = sampleCount;
        }

        public File getFile() {
            return file;
        }

        public long getSampleCount() {
            return sampleCount;
        }
    }
}
