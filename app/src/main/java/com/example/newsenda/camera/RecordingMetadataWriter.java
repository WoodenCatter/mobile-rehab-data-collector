package com.example.newsenda.camera;

import android.os.SystemClock;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;

public final class RecordingMetadataWriter implements Closeable {
    public static final String EVENT_SESSION_START = "SESSION_START";
    public static final String EVENT_SESSION_STOP = "SESSION_STOP";
    public static final String EVENT_RECORDING_START = "RECORDING_START";
    public static final String EVENT_RECORDING_STOP = "RECORDING_STOP";

    private final File metadataFile;
    private final String sessionId;
    private final BufferedWriter writer;
    private long recordingStartElapsedRealtimeNanos = -1L;
    private boolean closed;

    public RecordingMetadataWriter(File metadataFile, String sessionId) throws IOException {
        this.metadataFile = metadataFile;
        this.sessionId = sessionId;
        File parent = metadataFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Unable to create metadata directory: " + parent);
        }
        writer = new BufferedWriter(new FileWriter(metadataFile, false));
        writer.write("session_id,event_type,system_time_ms,elapsed_realtime_nanos,relative_video_time_ms,note");
        writer.newLine();
    }

    public void writeEvent(String eventType, String note) throws IOException {
        if (closed) {
            return;
        }
        long systemTimeMs = System.currentTimeMillis();
        long elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos();
        if (EVENT_RECORDING_START.equals(eventType) && recordingStartElapsedRealtimeNanos < 0L) {
            recordingStartElapsedRealtimeNanos = elapsedRealtimeNanos;
        }
        long relativeVideoTimeMs = recordingStartElapsedRealtimeNanos < 0L
                ? 0L
                : (elapsedRealtimeNanos - recordingStartElapsedRealtimeNanos) / 1_000_000L;
        writer.write(String.format(
                Locale.US,
                "%s,%s,%d,%d,%d,%s",
                escapeCsv(sessionId),
                escapeCsv(eventType),
                systemTimeMs,
                elapsedRealtimeNanos,
                relativeVideoTimeMs,
                escapeCsv(note)
        ));
        writer.newLine();
        writer.flush();
    }

    public File getMetadataFile() {
        return metadataFile;
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        writer.close();
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }
}
