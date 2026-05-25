package com.example.newsenda.audio;

public final class AudioSampleConverter {
    private AudioSampleConverter() {
    }

    public static float[] pcm16ToFloat(short[] pcm, int sampleCount) {
        float[] samples = new float[sampleCount];
        for (int i = 0; i < sampleCount; i++) {
            samples[i] = pcm[i] / 32768.0f;
        }
        return samples;
    }
}
