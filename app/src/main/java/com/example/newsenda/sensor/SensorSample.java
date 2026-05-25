package com.example.newsenda.sensor;

public final class SensorSample {
    private final String streamId;
    private final long timestampNanos;
    private final float[] values;

    public SensorSample(String streamId, long timestampNanos, float[] values) {
        this.streamId = streamId;
        this.timestampNanos = timestampNanos;
        this.values = values;
    }

    public String getStreamId() {
        return streamId;
    }

    public long getTimestampNanos() {
        return timestampNanos;
    }

    public float[] getValues() {
        return values;
    }
}
