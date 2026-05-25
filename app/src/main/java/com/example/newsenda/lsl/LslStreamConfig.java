package com.example.newsenda.lsl;

public final class LslStreamConfig {
    private final String streamId;
    private final String name;
    private final String type;
    private final int channelCount;
    private final double nominalSamplingRate;
    private final String channelFormat;
    private final String[] channelNames;

    public LslStreamConfig(String streamId, String name, String type, int channelCount, double nominalSamplingRate, String channelFormat) {
        this(streamId, name, type, channelCount, nominalSamplingRate, channelFormat, createDefaultChannelNames(channelCount));
    }

    public LslStreamConfig(
            String streamId,
            String name,
            String type,
            int channelCount,
            double nominalSamplingRate,
            String channelFormat,
            String[] channelNames
    ) {
        this.streamId = streamId;
        this.name = name;
        this.type = type;
        this.channelCount = channelCount;
        this.nominalSamplingRate = nominalSamplingRate;
        this.channelFormat = channelFormat;
        this.channelNames = channelNames == null ? createDefaultChannelNames(channelCount) : channelNames.clone();
    }

    public String getStreamId() {
        return streamId;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public int getChannelCount() {
        return channelCount;
    }

    public double getNominalSamplingRate() {
        return nominalSamplingRate;
    }

    public String getChannelFormat() {
        return channelFormat;
    }

    public String[] getChannelNames() {
        return channelNames.clone();
    }

    private static String[] createDefaultChannelNames(int channelCount) {
        String[] names = new String[channelCount];
        for (int i = 0; i < channelCount; i++) {
            names[i] = "value_" + i;
        }
        return names;
    }
}
