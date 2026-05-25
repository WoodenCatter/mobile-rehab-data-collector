package com.example.newsenda.sensor;

import android.hardware.Sensor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SensorTypeConfig {
    public static final String STREAM_ACCELEROMETER = "accelerometer";
    public static final String STREAM_LIGHT = "light";
    public static final String STREAM_PROXIMITY = "proximity";
    public static final String STREAM_GRAVITY = "gravity";
    public static final String STREAM_LINEAR_ACCELERATION = "linear_acceleration";
    public static final String STREAM_ROTATION_VECTOR = "rotation_vector";
    public static final String STREAM_STEP_COUNT = "step_count";
    public static final String STREAM_AUDIO = "audio";

    private static final List<SensorTypeConfig> DEFAULT_STREAMS = createDefaultStreams();

    private final String streamId;
    private final String displayName;
    private final int androidSensorType;
    private final int channelCount;
    private final int defaultSamplingRateHz;
    private final boolean audio;

    private SensorTypeConfig(
            String streamId,
            String displayName,
            int androidSensorType,
            int channelCount,
            int defaultSamplingRateHz,
            boolean audio
    ) {
        this.streamId = streamId;
        this.displayName = displayName;
        this.androidSensorType = androidSensorType;
        this.channelCount = channelCount;
        this.defaultSamplingRateHz = defaultSamplingRateHz;
        this.audio = audio;
    }

    public static SensorTypeConfig sensor(
            String streamId,
            String displayName,
            int androidSensorType,
            int channelCount,
            int defaultSamplingRateHz
    ) {
        return new SensorTypeConfig(streamId, displayName, androidSensorType, channelCount, defaultSamplingRateHz, false);
    }

    public static SensorTypeConfig audio() {
        return new SensorTypeConfig(STREAM_AUDIO, "Audio", -1, 1, 16000, true);
    }

    public static List<SensorTypeConfig> defaultStreams() {
        return DEFAULT_STREAMS;
    }

    public static SensorTypeConfig findById(String streamId) {
        for (SensorTypeConfig config : DEFAULT_STREAMS) {
            if (config.streamId.equals(streamId)) {
                return config;
            }
        }
        return null;
    }

    private static List<SensorTypeConfig> createDefaultStreams() {
        List<SensorTypeConfig> streams = new ArrayList<>();
        streams.add(sensor(STREAM_ACCELEROMETER, "Accelerometer", Sensor.TYPE_ACCELEROMETER, 3, 50));
        streams.add(sensor(STREAM_LIGHT, "Light", Sensor.TYPE_LIGHT, 1, 10));
        streams.add(sensor(STREAM_PROXIMITY, "Proximity", Sensor.TYPE_PROXIMITY, 1, 10));
        streams.add(sensor(STREAM_GRAVITY, "Gravity", Sensor.TYPE_GRAVITY, 3, 50));
        streams.add(sensor(STREAM_LINEAR_ACCELERATION, "Linear Acceleration", Sensor.TYPE_LINEAR_ACCELERATION, 3, 50));
        streams.add(sensor(STREAM_ROTATION_VECTOR, "Rotation Vector", Sensor.TYPE_ROTATION_VECTOR, 4, 50));
        streams.add(sensor(STREAM_STEP_COUNT, "Step Count", Sensor.TYPE_STEP_COUNTER, 1, 1));
        streams.add(audio());
        return Collections.unmodifiableList(streams);
    }

    public String getStreamId() {
        return streamId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getAndroidSensorType() {
        return androidSensorType;
    }

    public int getChannelCount() {
        return channelCount;
    }

    public int getDefaultSamplingRateHz() {
        return defaultSamplingRateHz;
    }

    public boolean isAudio() {
        return audio;
    }
}
