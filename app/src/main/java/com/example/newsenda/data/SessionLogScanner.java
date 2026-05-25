package com.example.newsenda.data;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SessionLogScanner {
    public List<SessionLogSummary> scanSessions(Context context) {
        File moviesDirectory = SessionStorage.getAppSessionDirectory(context);
        if (moviesDirectory == null || !moviesDirectory.isDirectory()) {
            return Collections.emptyList();
        }

        File[] files = moviesDirectory.listFiles();
        if (files == null || files.length == 0) {
            return Collections.emptyList();
        }

        Map<String, List<File>> filesBySession = new HashMap<>();
        Set<String> sessionIdsWithMeta = new HashSet<>();
        for (File file : files) {
            if (file == null || !file.isFile()) {
                continue;
            }
            String sessionId = SessionStorage.sessionIdFromFileName(file.getName());
            if (sessionId == null) {
                continue;
            }
            List<File> sessionFiles = filesBySession.get(sessionId);
            if (sessionFiles == null) {
                sessionFiles = new ArrayList<>();
                filesBySession.put(sessionId, sessionFiles);
            }
            sessionFiles.add(file);
            if (SessionStorage.isMetaCsv(file.getName())) {
                sessionIdsWithMeta.add(sessionId);
            }
        }

        List<String> sessionIds = new ArrayList<>(sessionIdsWithMeta);
        Collections.sort(sessionIds, Collections.reverseOrder());

        List<SessionLogSummary> summaries = new ArrayList<>();
        for (String sessionId : sessionIds) {
            summaries.add(buildSummary(context, moviesDirectory, sessionId, filesBySession.get(sessionId)));
        }
        return summaries;
    }

    public List<SessionLogSummary> scanRecentSessions(Context context) {
        return scanSessions(context);
    }

    private SessionLogSummary buildSummary(Context context, File directory, String sessionId, List<File> sessionFiles) {
        File videoFile = SessionStorage.findVideoFile(context, sessionId);
        File metaFile = existingFile(directory, sessionId + "_meta.csv");
        File frameMarkersFile = existingFile(directory, sessionId + "_frame_markers.csv");
        long frameMarkerCount = frameMarkersFile == null ? -1L : countCsvSamples(frameMarkersFile);
        long durationMs = readDurationMs(metaFile, frameMarkersFile);
        List<SessionLogSummary.SensorCsvInfo> sensorCsvFiles = findSensorCsvFiles(sessionId, sessionFiles);
        return new SessionLogSummary(
                sessionId,
                videoFile,
                metaFile,
                frameMarkersFile,
                frameMarkerCount,
                durationMs,
                sensorCsvFiles
        );
    }

    private File existingFile(File directory, String fileName) {
        File file = new File(directory, fileName);
        return file.isFile() ? file : null;
    }

    private List<SessionLogSummary.SensorCsvInfo> findSensorCsvFiles(String sessionId, List<File> sessionFiles) {
        if (sessionFiles == null || sessionFiles.isEmpty()) {
            return Collections.emptyList();
        }
        List<File> sensorFiles = new ArrayList<>();
        Set<String> excludedNames = new HashSet<>();
        excludedNames.add(sessionId + "_meta.csv");
        excludedNames.add(sessionId + "_frame_markers.csv");

        for (File file : sessionFiles) {
            String name = file.getName();
            if (!name.endsWith(".csv") || excludedNames.contains(name)) {
                continue;
            }
            sensorFiles.add(file);
        }

        Collections.sort(sensorFiles, (left, right) -> left.getName().compareTo(right.getName()));
        List<SessionLogSummary.SensorCsvInfo> infos = new ArrayList<>();
        for (File sensorFile : sensorFiles) {
            infos.add(new SessionLogSummary.SensorCsvInfo(sensorFile, countCsvSamples(sensorFile)));
        }
        return infos;
    }

    private long countCsvSamples(File file) {
        long lines = 0L;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            while (reader.readLine() != null) {
                lines++;
            }
        } catch (IOException exception) {
            return -1L;
        }
        return Math.max(0L, lines - 1L);
    }

    private long readDurationMs(File metaFile, File frameMarkersFile) {
        long fromMeta = readDurationFromMetaCsv(metaFile);
        if (fromMeta >= 0L) {
            return fromMeta;
        }
        return readDurationFromFrameMarkersCsv(frameMarkersFile);
    }

    private long readDurationFromMetaCsv(File file) {
        return readDurationFromCsv(file, 1, 3, "SESSION_START", "SESSION_STOP");
    }

    private long readDurationFromFrameMarkersCsv(File file) {
        return readDurationFromCsv(file, 6, 4, "RECORDING_START", "RECORDING_STOP");
    }

    private long readDurationFromCsv(
            File file,
            int eventTypeColumn,
            int elapsedRealtimeNanosColumn,
            String startEvent,
            String stopEvent
    ) {
        if (file == null) {
            return -1L;
        }
        long startNanos = -1L;
        long stopNanos = -1L;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                String[] columns = line.split(",", -1);
                if (columns.length <= Math.max(eventTypeColumn, elapsedRealtimeNanosColumn)) {
                    continue;
                }
                String eventType = columns[eventTypeColumn];
                if (!startEvent.equals(eventType) && !stopEvent.equals(eventType)) {
                    continue;
                }
                long elapsedRealtimeNanos = parseLong(columns[elapsedRealtimeNanosColumn]);
                if (elapsedRealtimeNanos < 0L) {
                    continue;
                }
                if (startEvent.equals(eventType) && startNanos < 0L) {
                    startNanos = elapsedRealtimeNanos;
                } else if (stopEvent.equals(eventType)) {
                    stopNanos = elapsedRealtimeNanos;
                }
            }
        } catch (IOException exception) {
            return -1L;
        }
        if (startNanos < 0L || stopNanos < startNanos) {
            return -1L;
        }
        return (stopNanos - startNanos) / 1_000_000L;
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException exception) {
            return -1L;
        }
    }

    public static String formatDuration(long durationMs) {
        if (durationMs < 0L) {
            return "missing";
        }
        return String.format(Locale.US, "%.1f s", durationMs / 1000.0);
    }
}
