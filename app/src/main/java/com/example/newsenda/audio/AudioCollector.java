package com.example.newsenda.audio;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import androidx.core.content.ContextCompat;

public final class AudioCollector {
    public interface Listener {
        void onAudioChunk(float[] samples);
    }

    private final Context context;
    private final int sampleRateHz;
    private final Listener listener;
    private AudioRecord audioRecord;
    private Thread readThread;
    private volatile boolean running;

    public AudioCollector(Context context, int sampleRateHz, Listener listener) {
        this.context = context.getApplicationContext();
        this.sampleRateHz = sampleRateHz;
        this.listener = listener;
    }

    public boolean start() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        int minBufferSize = AudioRecord.getMinBufferSize(
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        if (minBufferSize <= 0) {
            return false;
        }
        audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 2
        );
        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release();
            audioRecord = null;
            return false;
        }
        running = true;
        audioRecord.startRecording();
        readThread = new Thread(this::readLoop, "SENDA-AudioCollector");
        readThread.start();
        return true;
    }

    public void stop() {
        running = false;
        if (readThread != null) {
            readThread.interrupt();
            readThread = null;
        }
        if (audioRecord != null) {
            audioRecord.stop();
            audioRecord.release();
            audioRecord = null;
        }
    }

    private void readLoop() {
        short[] buffer = new short[Math.max(256, sampleRateHz / 10)];
        while (running && audioRecord != null) {
            int read = audioRecord.read(buffer, 0, buffer.length);
            if (read > 0) {
                listener.onAudioChunk(AudioSampleConverter.pcm16ToFloat(buffer, read));
            }
        }
    }
}
