package com.example.newsenda.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import com.example.newsenda.data.SamplingRateConfig;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SensorCollector implements SensorEventListener {
    private final SensorManager sensorManager;
    private final SensorSampleListener listener;
    private final Map<Integer, SensorTypeConfig> activeSensors = new HashMap<>();

    public SensorCollector(Context context, SensorSampleListener listener) {
        this.sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        this.listener = listener;
    }

    public void start(List<SensorTypeConfig> sensorConfigs, SamplingRateConfig samplingRateConfig) {
        stop();
        if (sensorManager == null) {
            return;
        }
        for (SensorTypeConfig config : sensorConfigs) {
            if (config.isAudio()) {
                continue;
            }
            Sensor sensor = sensorManager.getDefaultSensor(config.getAndroidSensorType());
            if (sensor == null) {
                continue;
            }
            int samplingPeriodUs = samplingRateToMicros(
                    samplingRateConfig.getRateHz(config.getStreamId(), config.getDefaultSamplingRateHz())
            );
            if (sensorManager.registerListener(this, sensor, samplingPeriodUs)) {
                activeSensors.put(config.getAndroidSensorType(), config);
            }
        }
    }

    public void stop() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        activeSensors.clear();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        SensorTypeConfig config = activeSensors.get(event.sensor.getType());
        if (config == null) {
            return;
        }
        float[] values = new float[config.getChannelCount()];
        int copyLength = Math.min(event.values.length, values.length);
        System.arraycopy(event.values, 0, values, 0, copyLength);
        listener.onSensorSample(new SensorSample(config.getStreamId(), event.timestamp, values));
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Accuracy changes do not affect the streaming contract.
    }

    private int samplingRateToMicros(int samplingRateHz) {
        if (samplingRateHz <= 0) {
            return SensorManager.SENSOR_DELAY_NORMAL;
        }
        return 1_000_000 / samplingRateHz;
    }
}
