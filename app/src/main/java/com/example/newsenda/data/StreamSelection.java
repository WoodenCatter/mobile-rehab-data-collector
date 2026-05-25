package com.example.newsenda.data;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class StreamSelection {
    private final Set<String> enabledStreamIds;

    public StreamSelection(Set<String> enabledStreamIds) {
        this.enabledStreamIds = Collections.unmodifiableSet(new HashSet<>(enabledStreamIds));
    }

    public boolean isEnabled(String streamId) {
        return enabledStreamIds.contains(streamId);
    }

    public Set<String> getEnabledStreamIds() {
        return enabledStreamIds;
    }
}
