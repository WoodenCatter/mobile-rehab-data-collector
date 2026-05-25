package com.example.newsenda.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.newsenda.sensor.SensorTypeConfig;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class SettingsRepository {
    private static final String PREFS_NAME = "senda_settings";
    private static final String KEY_ENABLED_STREAMS = "enabled_streams";
    private static final String KEY_RATE_PREFIX = "rate_";

    private final SharedPreferences preferences;

    public SettingsRepository(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public AppSettings getSettings() {
        return new AppSettings(getStreamSelection(), getSamplingRateConfig());
    }

    public StreamSelection getStreamSelection() {
        Set<String> defaultStreams = new HashSet<>();
        defaultStreams.add(SensorTypeConfig.STREAM_ACCELEROMETER);
        Set<String> enabled = preferences.getStringSet(KEY_ENABLED_STREAMS, defaultStreams);
        return new StreamSelection(enabled);
    }

    public void setStreamEnabled(String streamId, boolean enabled) {
        Set<String> streams = new HashSet<>(getStreamSelection().getEnabledStreamIds());
        if (enabled) {
            streams.add(streamId);
        } else {
            streams.remove(streamId);
        }
        preferences.edit().putStringSet(KEY_ENABLED_STREAMS, streams).apply();
    }

    public SamplingRateConfig getSamplingRateConfig() {
        Map<String, Integer> rates = new HashMap<>();
        for (SensorTypeConfig config : SensorTypeConfig.defaultStreams()) {
            rates.put(config.getStreamId(), getSamplingRateHz(config));
        }
        return new SamplingRateConfig(rates);
    }

    public int getSamplingRateHz(SensorTypeConfig config) {
        return preferences.getInt(KEY_RATE_PREFIX + config.getStreamId(), config.getDefaultSamplingRateHz());
    }

    public void setSamplingRateHz(String streamId, int samplingRateHz) {
        preferences.edit().putInt(KEY_RATE_PREFIX + streamId, Math.max(1, samplingRateHz)).apply();
    }
}
