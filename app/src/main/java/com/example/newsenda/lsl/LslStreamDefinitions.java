package com.example.newsenda.lsl;

import com.example.newsenda.data.SamplingRateConfig;
import com.example.newsenda.sensor.SensorTypeConfig;

public final class LslStreamDefinitions {
    public static final String VIDEO_FRAME_MARKER_STREAM_ID = "video_frame_marker";
    public static final String VIDEO_FRAME_MARKER_STREAM_NAME = "SENDA_VideoFrameMarker";

    private LslStreamDefinitions() {
    }

    public static LslStreamConfig forSensor(SensorTypeConfig stream, SamplingRateConfig samplingRateConfig) {
        if (stream.isAudio()) {
            throw new IllegalArgumentException("Audio is recorded in the local video file and is not an LSL stream.");
        }
        return new LslStreamConfig(
                stream.getStreamId(),
                getSensorStreamName(stream),
                "Sensor",
                stream.getChannelCount(),
                samplingRateConfig.getRateHz(stream.getStreamId(), stream.getDefaultSamplingRateHz()),
                LSL.CHANNEL_FORMAT_FLOAT32,
                getSensorChannelNames(stream)
        );
    }

    public static LslStreamConfig videoFrameMarker() {
        return new LslStreamConfig(
                VIDEO_FRAME_MARKER_STREAM_ID,
                VIDEO_FRAME_MARKER_STREAM_NAME,
                "Markers",
                1,
                0,
                LSL.CHANNEL_FORMAT_STRING,
                new String[]{"marker_json"}
        );
    }

    private static String getSensorStreamName(SensorTypeConfig stream) {
        switch (stream.getStreamId()) {
            case SensorTypeConfig.STREAM_ACCELEROMETER:
                return "SENDA_Accelerometer";
            case SensorTypeConfig.STREAM_LIGHT:
                return "SENDA_Light";
            case SensorTypeConfig.STREAM_GRAVITY:
                return "SENDA_Gravity";
            case SensorTypeConfig.STREAM_LINEAR_ACCELERATION:
                return "SENDA_Linear_Acceleration";
            case SensorTypeConfig.STREAM_ROTATION_VECTOR:
                return "SENDA_Rotation_Vector";
            case SensorTypeConfig.STREAM_PROXIMITY:
                return "SENDA_Proximity";
            case SensorTypeConfig.STREAM_STEP_COUNT:
                return "SENDA_Step_Count";
            default:
                return "SENDA_" + stream.getDisplayName().replace(" ", "_");
        }
    }

    private static String[] getSensorChannelNames(SensorTypeConfig stream) {
        switch (stream.getStreamId()) {
            case SensorTypeConfig.STREAM_ACCELEROMETER:
            case SensorTypeConfig.STREAM_GRAVITY:
            case SensorTypeConfig.STREAM_LINEAR_ACCELERATION:
                return new String[]{"x", "y", "z"};
            case SensorTypeConfig.STREAM_ROTATION_VECTOR:
                return new String[]{"x", "y", "z", "scalar"};
            case SensorTypeConfig.STREAM_LIGHT:
                return new String[]{"illuminance"};
            case SensorTypeConfig.STREAM_PROXIMITY:
                return new String[]{"distance"};
            case SensorTypeConfig.STREAM_STEP_COUNT:
                return new String[]{"steps"};
            default:
                String[] channelNames = new String[stream.getChannelCount()];
                for (int i = 0; i < channelNames.length; i++) {
                    channelNames[i] = "value_" + i;
                }
                return channelNames;
        }
    }
}
