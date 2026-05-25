package com.example.newsenda.lsl;

public final class LslClient {
    private final boolean nativeLoaded;

    public LslClient() {
        nativeLoaded = LSL.isNativeLoaded();
    }

    public LSL.StreamOutlet createOutlet(LslStreamConfig config) {
        LSL.StreamInfo streamInfo = new LSL.StreamInfo(config);
        return new LSL.StreamOutlet(streamInfo);
    }

    public boolean isNativeLoaded() {
        return nativeLoaded;
    }
}
