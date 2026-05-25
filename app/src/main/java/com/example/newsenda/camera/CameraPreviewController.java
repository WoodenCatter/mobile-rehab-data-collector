package com.example.newsenda.camera;

import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaScannerConnection;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Surface;

import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.MediaStoreOutputOptions;
import androidx.camera.video.PendingRecording;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.content.PermissionChecker;
import androidx.lifecycle.LifecycleOwner;

import com.example.newsenda.data.SessionStorage;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class CameraPreviewController {
    public interface Listener {
        void onPreviewStarted();

        void onPreviewError(Throwable throwable);
    }

    public interface RecordingListener {
        void onRecordingStarted(File outputFile);

        void onRecordingSaved(File outputFile);

        void onRecordingError(Throwable throwable);
    }

    private static final String TAG = "CameraPreviewController";

    private final Context context;
    private final LifecycleOwner lifecycleOwner;
    private final PreviewView previewView;
    private ProcessCameraProvider cameraProvider;
    private VideoCapture<Recorder> videoCapture;
    private Recording activeRecording;
    private final List<Listener> pendingPreviewListeners = new ArrayList<>();
    private boolean previewRunning;
    private boolean previewStarting;

    public CameraPreviewController(Context context, LifecycleOwner lifecycleOwner, PreviewView previewView) {
        this.context = context.getApplicationContext();
        this.lifecycleOwner = lifecycleOwner;
        this.previewView = previewView;
    }

    public void startPreview(Listener listener) {
        if (previewRunning) {
            listener.onPreviewStarted();
            return;
        }
        if (previewStarting) {
            pendingPreviewListeners.add(listener);
            return;
        }
        previewStarting = true;
        pendingPreviewListeners.add(listener);
        bindCamera(listener);
    }

    public void startRecording(File outputFile, RecordingListener listener) {
        if (activeRecording != null) {
            return;
        }
        if (!previewRunning || videoCapture == null) {
            startPreview(new Listener() {
                @Override
                public void onPreviewStarted() {
                    beginRecording(outputFile, listener);
                }

                @Override
                public void onPreviewError(Throwable throwable) {
                    listener.onRecordingError(throwable);
                }
            });
            return;
        }
        beginRecording(outputFile, listener);
    }

    public void stopRecording() {
        if (activeRecording != null) {
            activeRecording.stop();
        }
    }

    public boolean isRecording() {
        return activeRecording != null;
    }

    public void stopPreview() {
        stopRecording();
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        previewRunning = false;
        previewStarting = false;
        videoCapture = null;
        pendingPreviewListeners.clear();
    }

    public boolean isPreviewRunning() {
        return previewRunning;
    }

    private void bindCamera(Listener listener) {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(context);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder()
                        .setTargetRotation(getDisplayRotation())
                        .build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                Recorder recorder = new Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(
                                Quality.HD,
                                FallbackStrategy.higherQualityOrLowerThan(Quality.HD)
                        ))
                        .build();
                videoCapture = VideoCapture.withOutput(recorder);
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        videoCapture
                );
                previewRunning = true;
                previewStarting = false;
                notifyPreviewStarted();
            } catch (Exception exception) {
                previewRunning = false;
                previewStarting = false;
                Log.e(TAG, "Unable to start camera preview.", exception);
                notifyPreviewError(exception);
            }
        }, ContextCompat.getMainExecutor(context));
    }

    private void notifyPreviewStarted() {
        List<Listener> listeners = new ArrayList<>(pendingPreviewListeners);
        pendingPreviewListeners.clear();
        for (Listener listener : listeners) {
            listener.onPreviewStarted();
        }
    }

    private void notifyPreviewError(Throwable throwable) {
        List<Listener> listeners = new ArrayList<>(pendingPreviewListeners);
        pendingPreviewListeners.clear();
        for (Listener listener : listeners) {
            listener.onPreviewError(throwable);
        }
    }

    @SuppressLint("MissingPermission")
    private void beginRecording(File outputFile, RecordingListener listener) {
        if (videoCapture == null) {
            listener.onRecordingError(new IllegalStateException("Camera is not ready for recording."));
            return;
        }
        videoCapture.setTargetRotation(getDisplayRotation());
        PendingRecording pendingRecording;
        try {
            pendingRecording = prepareRecording(outputFile);
        } catch (RuntimeException exception) {
            listener.onRecordingError(exception);
            return;
        }
        if (PermissionChecker.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO)
                == PermissionChecker.PERMISSION_GRANTED) {
            pendingRecording = pendingRecording.withAudioEnabled();
        }
        activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context), event -> {
            if (event instanceof VideoRecordEvent.Start) {
                listener.onRecordingStarted(outputFile);
            } else if (event instanceof VideoRecordEvent.Finalize) {
                VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) event;
                activeRecording = null;
                if (finalizeEvent.getError() == VideoRecordEvent.Finalize.ERROR_NONE) {
                    scanSavedVideo(outputFile);
                    listener.onRecordingSaved(outputFile);
                } else {
                    Throwable cause = finalizeEvent.getCause();
                    listener.onRecordingError(cause == null
                            ? new IllegalStateException("Recording failed with error code " + finalizeEvent.getError())
                            : cause);
                }
            }
        });
    }

    private PendingRecording prepareRecording(File outputFile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues contentValues = new ContentValues();
            contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, outputFile.getName());
            contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
            contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, SessionStorage.getGalleryRelativePath());
            MediaStoreOutputOptions outputOptions = new MediaStoreOutputOptions.Builder(
                    context.getContentResolver(),
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
                    .setContentValues(contentValues)
                    .build();
            return videoCapture.getOutput().prepareRecording(context, outputOptions);
        }
        File parent = outputFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IllegalStateException("Unable to create recording directory.");
        }
        FileOutputOptions outputOptions = new FileOutputOptions.Builder(outputFile).build();
        return videoCapture.getOutput().prepareRecording(context, outputOptions);
    }

    private void scanSavedVideo(File outputFile) {
        MediaScannerConnection.scanFile(
                context,
                new String[]{outputFile.getAbsolutePath()},
                new String[]{"video/mp4"},
                null
        );
    }

    private int getDisplayRotation() {
        if (previewView.getDisplay() == null) {
            return Surface.ROTATION_0;
        }
        return previewView.getDisplay().getRotation();
    }
}
