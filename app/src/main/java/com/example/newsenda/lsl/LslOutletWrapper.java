package com.example.newsenda.lsl;

public final class LslOutletWrapper {
    private final LslStreamConfig config;
    private final LSL.StreamOutlet outlet;

    public LslOutletWrapper(LslStreamConfig config, LSL.StreamOutlet outlet) {
        this.config = config;
        this.outlet = outlet;
    }

    public void pushSample(float[] values, long timestampNanos) {
        outlet.pushSample(values, timestampNanos);
    }

    public void pushChunk(float[] values) {
        outlet.pushChunk(values);
    }

    public void close() {
        outlet.close();
    }

    public LslStreamConfig getConfig() {
        return config;
    }
}
