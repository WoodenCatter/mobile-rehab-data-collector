package com.example.newsenda.sensor;

import android.os.SystemClock;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SensorCsvRecorder implements Closeable {
    private static final int MAX_VALUE_COLUMNS = 4;

    private final String sessionId;
    private final File sessionDirectory;
    private final Map<String, BufferedWriter> writersByStreamId = new HashMap<>();

    public SensorCsvRecorder(String sessionId, File sessionDirectory, List<SensorTypeConfig> streams) throws IOException {
        this.sessionId = sessionId;
        this.sessionDirectory = sessionDirectory;
        if (!sessionDirectory.exists() && !sessionDirectory.mkdirs()) {
            throw new IOException("Unable to create sensor CSV directory: " + sessionDirectory);
        }
        for (SensorTypeConfig stream : streams) {
            if (!stream.isAudio()) {
                openWriter(stream.getStreamId());
            }
        }
    }

    public synchronized void writeSample(SensorSample sample) throws IOException {
        BufferedWriter writer = writersByStreamId.get(sample.getStreamId());
        if (writer == null) {
            return;
        }
        writer.write(buildRow(sample));
        writer.newLine();
        writer.flush();
    }

    @Override
    public synchronized void close() throws IOException {
        IOException closeException = null;
        for (BufferedWriter writer : writersByStreamId.values()) {
            try {
                writer.close();
            } catch (IOException exception) {
                closeException = exception;
            }
        }
        writersByStreamId.clear();
        if (closeException != null) {
            throw closeException;
        }
    }

    private void openWriter(String streamId) throws IOException {
        File csvFile = new File(sessionDirectory, sessionId + "_" + streamId + ".csv");
        BufferedWriter writer = new BufferedWriter(new FileWriter(csvFile, false));
        writer.write("session_id,stream_id,elapsed_realtime_nanos,sensor_event_timestamp_nanos,system_time_ms,value_0,value_1,value_2,value_3");
        writer.newLine();
        writersByStreamId.put(streamId, writer);
    }

    private String buildRow(SensorSample sample) {
        StringBuilder row = new StringBuilder();
        row.append(escapeCsv(sessionId)).append(',')
                .append(escapeCsv(sample.getStreamId())).append(',')
                .append(SystemClock.elapsedRealtimeNanos()).append(',')
                .append(sample.getTimestampNanos()).append(',')
                .append(System.currentTimeMillis());

        float[] values = sample.getValues();
        for (int i = 0; i < MAX_VALUE_COLUMNS; i++) {
            row.append(',');
            if (values != null && i < values.length) {
                row.append(String.format(Locale.US, "%s", values[i]));
            }
        }
        return row.toString();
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
