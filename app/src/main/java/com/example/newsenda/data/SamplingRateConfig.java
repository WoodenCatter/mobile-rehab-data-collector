package com.example.newsenda.data;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class SamplingRateConfig {
    private final Map<String, Integer> ratesByStreamId;

    public SamplingRateConfig(Map<String, Integer> ratesByStreamId) {
        this.ratesByStreamId = Collections.unmodifiableMap(new HashMap<>(ratesByStreamId));
    }

    public int getRateHz(String streamId, int fallbackRateHz) {
        Integer rate = ratesByStreamId.get(streamId);
        return rate == null ? fallbackRateHz : rate;
    }
}
