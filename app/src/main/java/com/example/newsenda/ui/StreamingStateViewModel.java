package com.example.newsenda.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public final class StreamingStateViewModel extends ViewModel {
    private final MutableLiveData<Boolean> streaming = new MutableLiveData<>(false);

    public LiveData<Boolean> getStreaming() {
        return streaming;
    }

    public void setStreaming(boolean enabled) {
        streaming.setValue(enabled);
    }
}
