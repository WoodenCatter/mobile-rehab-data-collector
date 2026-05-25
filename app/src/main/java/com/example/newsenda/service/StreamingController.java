package com.example.newsenda.service;

import android.content.Context;
import android.util.Log;

import com.example.newsenda.data.AppSettings;
import com.example.newsenda.data.SettingsRepository;
import com.example.newsenda.lsl.LslClient;
import com.example.newsenda.lsl.LslStreamManager;
import com.example.newsenda.sensor.SensorCsvRecorder;
import com.example.newsenda.sensor.SensorCollector;
import com.example.newsenda.sensor.SensorSample;
import com.example.newsenda.sensor.SensorSampleListener;
import com.example.newsenda.sensor.SensorTypeConfig;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class StreamingController implements SensorSampleListener {
    private static final String TAG = "StreamingController";
    private final Context context;
    private final SettingsRepository settingsRepository;
    private final SensorCollector sensorCollector;
    private final LslStreamManager lslStreamManager;
    private SensorCsvRecorder sensorCsvRecorder;
    private boolean streaming;

    public StreamingController(Context context) {
        this.context = context.getApplicationContext();
        settingsRepository = new SettingsRepository(this.context);
        sensorCollector = new SensorCollector(this.context, this);
        lslStreamManager = new LslStreamManager(new LslClient());
    }

    public void start() {
        start(null, null);
    }

    public void start(String sessionId, File sessionDirectory) {
        if (streaming) {
            return;
        }
        AppSettings settings = settingsRepository.getSettings();
        List<SensorTypeConfig> enabledStreams = getEnabledStreams(settings);
        try {
            lslStreamManager.openStreams(enabledStreams, settings.getSamplingRateConfig());
            openSensorCsvRecorder(sessionId, sessionDirectory, enabledStreams);
            sensorCollector.start(enabledStreams, settings.getSamplingRateConfig());
        } catch (RuntimeException exception) {
            Log.e(TAG, "Unable to start sensor placeholder streaming.", exception);
            stop();
            return;
        }
        streaming = true;
    }

    public void stop() {
        Log.d(TAG, "Stopping streaming controller.");
        sensorCollector.stop();
        closeSensorCsvRecorder();
        lslStreamManager.closeAll();
        streaming = false;
        Log.d(TAG, "Streaming controller stopped.");
    }

    public boolean isStreaming() {
        return streaming;
    }

    @Override
    public void onSensorSample(SensorSample sample) {
        writeSensorCsvSample(sample);
        lslStreamManager.pushSample(sample.getStreamId(), sample.getValues(), sample.getTimestampNanos());
    }

    private void openSensorCsvRecorder(String sessionId, File sessionDirectory, List<SensorTypeConfig> enabledStreams) {
        if (sessionId == null || sessionDirectory == null) {
            return;
        }
        try {
            sensorCsvRecorder = new SensorCsvRecorder(sessionId, sessionDirectory, enabledStreams);
        } catch (IOException exception) {
            Log.e(TAG, "Unable to open sensor CSV recorder.", exception);
            sensorCsvRecorder = null;
        }
    }

    private void writeSensorCsvSample(SensorSample sample) {
        if (sensorCsvRecorder == null) {
            return;
        }
        try {
            sensorCsvRecorder.writeSample(sample);
        } catch (IOException exception) {
            Log.e(TAG, "Unable to write sensor CSV sample.", exception);
        }
    }

    private void closeSensorCsvRecorder() {
        if (sensorCsvRecorder == null) {
            return;
        }
        try {
            sensorCsvRecorder.close();
        } catch (IOException exception) {
            Log.e(TAG, "Unable to close sensor CSV recorder.", exception);
        } finally {
            sensorCsvRecorder = null;
        }
    }

    private List<SensorTypeConfig> getEnabledStreams(AppSettings settings) {
        List<SensorTypeConfig> enabledStreams = new ArrayList<>();
        for (SensorTypeConfig config : SensorTypeConfig.defaultStreams()) {
            if (!config.isAudio() && settings.getStreamSelection().isEnabled(config.getStreamId())) {
                enabledStreams.add(config);
            }
        }
        return enabledStreams;
    }
}
