package com.example.newsenda.camera;

import android.os.SystemClock;

import com.example.newsenda.lsl.LSL;
import com.example.newsenda.lsl.LslClient;
import com.example.newsenda.lsl.LslStreamDefinitions;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class VideoFrameMarkerManager implements Closeable {
    private final String sessionId;
    private final String videoFilename;
    private final int targetFrameRate;
    private final BufferedWriter writer;
    private final LSL.StreamOutlet markerOutlet;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private ScheduledFuture<?> frameTask;
    private long recordingStartElapsedRealtimeNanos = -1L;
    private long nextFrameIndex = 1L;
    private boolean running;
    private boolean stopped;

    public VideoFrameMarkerManager(File videoFile, File markerDirectory, String sessionId, int targetFrameRate) throws IOException {
        this.sessionId = sessionId;
        this.videoFilename = videoFile.getName();
        this.targetFrameRate = Math.max(1, targetFrameRate);
        File markerFile = createMarkerFile(videoFile, markerDirectory);
        writer = new BufferedWriter(new FileWriter(markerFile, false));
        writer.write("session_id,video_filename,frame_index,video_time_ms,elapsed_realtime_nanos,system_time_ms,marker_type");
        writer.newLine();
        markerOutlet = new LslClient().createOutlet(LslStreamDefinitions.videoFrameMarker());
    }

    public synchronized void start() throws IOException {
        if (running) {
            return;
        }
        running = true;
        recordingStartElapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos();
        writeMarker(newMarker(0L, 0L, VideoFrameMarker.TYPE_RECORDING_START));
        long framePeriodMs = Math.max(1L, 1000L / targetFrameRate);
        frameTask = scheduler.scheduleAtFixedRate(this::writeEstimatedFrameSafely, framePeriodMs, framePeriodMs, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() throws IOException {
        if (stopped) {
            return;
        }
        stopped = true;
        running = false;
        if (frameTask != null) {
            frameTask.cancel(false);
            frameTask = null;
        }
        long videoTimeMs = getCurrentVideoTimeMs();
        writeMarker(newMarker(Math.max(0L, nextFrameIndex - 1L), videoTimeMs, VideoFrameMarker.TYPE_RECORDING_STOP));
        close();
    }

    @Override
    public synchronized void close() throws IOException {
        running = false;
        stopped = true;
        if (frameTask != null) {
            frameTask.cancel(false);
            frameTask = null;
        }
        scheduler.shutdownNow();
        markerOutlet.close();
        writer.close();
    }

    private void writeEstimatedFrameSafely() {
        synchronized (this) {
            if (!running || stopped) {
                return;
            }
            try {
                long videoTimeMs = getCurrentVideoTimeMs();
                writeMarker(newMarker(nextFrameIndex, videoTimeMs, VideoFrameMarker.TYPE_FRAME_ESTIMATED));
                nextFrameIndex++;
            } catch (IOException ignored) {
                running = false;
            }
        }
    }

    private VideoFrameMarker newMarker(long frameIndex, long videoTimeMs, String markerType) {
        return new VideoFrameMarker(
                sessionId,
                videoFilename,
                frameIndex,
                videoTimeMs,
                SystemClock.elapsedRealtimeNanos(),
                System.currentTimeMillis(),
                markerType
        );
    }

    private void writeMarker(VideoFrameMarker marker) throws IOException {
        writer.write(marker.toCsvRow());
        writer.newLine();
        writer.flush();
        markerOutlet.pushStringSample(marker.toStringSample(), marker.getElapsedRealtimeNanos());
    }

    private long getCurrentVideoTimeMs() {
        if (recordingStartElapsedRealtimeNanos < 0L) {
            return 0L;
        }
        return (SystemClock.elapsedRealtimeNanos() - recordingStartElapsedRealtimeNanos) / 1_000_000L;
    }

    private File createMarkerFile(File videoFile, File markerDirectory) throws IOException {
        String videoName = videoFile.getName();
        String baseName = videoName.endsWith(".mp4")
                ? videoName.substring(0, videoName.length() - 4)
                : videoName;
        if (markerDirectory != null && !markerDirectory.exists() && !markerDirectory.mkdirs()) {
            throw new IOException("Unable to create frame marker directory: " + markerDirectory);
        }
        return new File(markerDirectory, baseName + "_frame_markers.csv");
    }
}
