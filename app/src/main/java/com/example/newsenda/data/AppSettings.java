package com.example.newsenda.data;

public final class AppSettings {
    private final StreamSelection streamSelection;
    private final SamplingRateConfig samplingRateConfig;

    public AppSettings(StreamSelection streamSelection, SamplingRateConfig samplingRateConfig) {
        this.streamSelection = streamSelection;
        this.samplingRateConfig = samplingRateConfig;
    }

    public StreamSelection getStreamSelection() {
        return streamSelection;
    }

    public SamplingRateConfig getSamplingRateConfig() {
        return samplingRateConfig;
    }
}
