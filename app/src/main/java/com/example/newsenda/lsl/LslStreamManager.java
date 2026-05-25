package com.example.newsenda.lsl;

import android.util.Log;

import com.example.newsenda.data.SamplingRateConfig;
import com.example.newsenda.sensor.SensorTypeConfig;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LslStreamManager {
    private static final String TAG = "LslStreamManager";
    private final LslClient lslClient;
    private final Map<String, LslOutletWrapper> outlets = new HashMap<>();

    public LslStreamManager(LslClient lslClient) {
        this.lslClient = lslClient;
    }

    public void openStreams(List<SensorTypeConfig> streams, SamplingRateConfig samplingRateConfig) {
        closeAll();
        for (SensorTypeConfig stream : streams) {
            if (stream.isAudio()) {
                continue;
            }
            LslStreamConfig config = LslStreamDefinitions.forSensor(stream, samplingRateConfig);
            try {
                LSL.StreamOutlet outlet = lslClient.createOutlet(config);
                if (outlet.isActive()) {
                    outlets.put(stream.getStreamId(), new LslOutletWrapper(config, outlet));
                } else {
                    outlet.close();
                    Log.e(TAG, "Skipping inactive LSL stream: " + config.getName());
                }
            } catch (RuntimeException exception) {
                Log.e(TAG, "Skipping failed LSL stream: " + config.getName(), exception);
            }
        }
    }

    public void pushSample(String streamId, float[] values, long timestampNanos) {
        LslOutletWrapper outlet = outlets.get(streamId);
        if (outlet != null) {
            outlet.pushSample(values, timestampNanos);
        }
    }

    public void pushChunk(String streamId, float[] values) {
        LslOutletWrapper outlet = outlets.get(streamId);
        if (outlet != null) {
            outlet.pushChunk(values);
        }
    }

    public void closeAll() {
        for (LslOutletWrapper outlet : outlets.values()) {
            outlet.close();
        }
        outlets.clear();
    }
}
