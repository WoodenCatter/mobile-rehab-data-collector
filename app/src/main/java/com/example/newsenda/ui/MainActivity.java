package com.example.newsenda.ui;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.camera.view.PreviewView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.newsenda.R;
import com.example.newsenda.camera.CameraPreviewController;
import com.example.newsenda.camera.RecordingMetadataWriter;
import com.example.newsenda.camera.VideoFrameMarkerManager;
import com.example.newsenda.data.SessionStorage;
import com.example.newsenda.lsl.LSL;
import com.example.newsenda.permissions.CameraPermissionManager;
import com.example.newsenda.permissions.PermissionManager;
import com.example.newsenda.service.StreamingForegroundService;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends AppCompatActivity {
    private StreamingStateViewModel viewModel;
    private Button startStopButton;
    private Button cameraPreviewButton;
    private Button startRecordingButton;
    private Button stopRecordingButton;
    private TextView statusTextView;
    private TextView recordingStatusTextView;
    private TextView saveHintTextView;
    private CameraPreviewController cameraPreviewController;
    private RecordingMetadataWriter recordingMetadataWriter;
    private VideoFrameMarkerManager videoFrameMarkerManager;
    private String activeSessionId;
    private File activeSessionDirectory;
    private boolean sessionActive;
    private boolean sessionStarting;
    private boolean pendingStartSession;
    private boolean recordingStopEventWritten;
    private boolean sessionStopEventWritten;
    private final Handler statusHandler = new Handler(Looper.getMainLooper());
    private final Runnable activeOutletStatusUpdater = new Runnable() {
        @Override
        public void run() {
            updateActiveOutletStatus();
            statusHandler.postDelayed(this, 500L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(StreamingStateViewModel.class);
        statusTextView = findViewById(R.id.streamingStatus);
        startStopButton = findViewById(R.id.startStopButton);
        cameraPreviewButton = findViewById(R.id.cameraPreviewButton);
        startRecordingButton = findViewById(R.id.startRecordingButton);
        stopRecordingButton = findViewById(R.id.stopRecordingButton);
        recordingStatusTextView = findViewById(R.id.recordingStatus);
        saveHintTextView = findViewById(R.id.saveHint);
        PreviewView cameraPreviewView = findViewById(R.id.cameraPreviewView);
        cameraPreviewController = new CameraPreviewController(this, this, cameraPreviewView);

        findViewById(R.id.settingsButton).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class))
        );
        findViewById(R.id.logsButton).setOnClickListener(v ->
                startActivity(new Intent(this, SessionLogsActivity.class))
        );
        cameraPreviewButton.setVisibility(View.GONE);
        startRecordingButton.setOnClickListener(v -> startSession());
        stopRecordingButton.setOnClickListener(v -> stopSession("Stop requested by user"));
        startStopButton.setOnClickListener(v -> toggleSession());
        viewModel.getStreaming().observe(this, this::renderStreamingState);
        updateActiveOutletStatus();
        startCameraPreviewIfPermitted();
    }

    @Override
    protected void onResume() {
        super.onResume();
        startActiveOutletStatusUpdates();
        startCameraPreviewIfPermitted();
    }

    @Override
    protected void onPause() {
        stopActiveOutletStatusUpdates();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) {
            if (cameraPreviewController != null) {
                if (cameraPreviewController.isRecording()) {
                    writeRecordingStopEvent("Activity destroyed");
                    writeSessionStopEvent("Activity destroyed");
                    stopVideoFrameMarkers();
                }
                cameraPreviewController.stopPreview();
                closeVideoFrameMarkers();
                closeRecordingMetadata();
            }
            stopNoOpStreaming();
        }
        stopActiveOutletStatusUpdates();
        super.onDestroy();
    }

    private void startCameraPreviewIfPermitted() {
        if (cameraPreviewController.isPreviewRunning()) {
            return;
        }
        if (CameraPermissionManager.hasCameraPermission(this)) {
            startCameraPreview();
        } else {
            CameraPermissionManager.requestCameraPermission(this);
        }
    }

    private void startCameraPreview() {
        cameraPreviewController.startPreview(new CameraPreviewController.Listener() {
            @Override
            public void onPreviewStarted() {
                renderCameraPreviewState(true);
            }

            @Override
            public void onPreviewError(Throwable throwable) {
                renderCameraPreviewState(false);
                Toast.makeText(MainActivity.this, R.string.camera_preview_error_message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void toggleSession() {
        if (sessionActive) {
            stopSession("Stop requested by user");
        } else {
            startSession();
        }
    }

    private void startSession() {
        if (sessionActive || sessionStarting || recordingMetadataWriter != null) {
            return;
        }
        if (!CameraPermissionManager.hasCameraPermission(this)) {
            pendingStartSession = true;
            CameraPermissionManager.requestCameraPermission(this);
            return;
        }
        if (!PermissionManager.hasRequiredStreamingPermissions(this)) {
            pendingStartSession = true;
            PermissionManager.requestRequiredStreamingPermissions(this);
            return;
        }
        File outputFile = createRecordingFile();
        activeSessionId = createSessionId(outputFile);
        activeSessionDirectory = SessionStorage.getAppSessionDirectory(this);
        RecordingMetadataWriter metadataWriter = null;
        VideoFrameMarkerManager markerManager;
        try {
            metadataWriter = createMetadataWriter(activeSessionDirectory, outputFile.getName(), activeSessionId);
            markerManager = new VideoFrameMarkerManager(outputFile, activeSessionDirectory, activeSessionId, 30);
            recordingStopEventWritten = false;
            sessionStopEventWritten = false;
            metadataWriter.writeEvent(RecordingMetadataWriter.EVENT_SESSION_START, outputFile.getName());
        } catch (IOException exception) {
            if (metadataWriter != null) {
                try {
                    metadataWriter.close();
                } catch (IOException ignored) {
                    // The session failed to start; nothing else needs to be persisted.
                }
            }
            Toast.makeText(MainActivity.this, R.string.session_start_error_message, Toast.LENGTH_SHORT).show();
            activeSessionId = null;
            activeSessionDirectory = null;
            return;
        }
        recordingMetadataWriter = metadataWriter;
        videoFrameMarkerManager = markerManager;
        sessionStarting = true;
        updateActiveOutletStatus();
        hideSaveHint();
        startStopButton.setEnabled(false);
        if (!startNoOpStreaming()) {
            writeSessionStopEvent("Streaming start failed");
            closeVideoFrameMarkers();
            closeRecordingMetadata();
            activeSessionId = null;
            activeSessionDirectory = null;
            sessionStarting = false;
            startStopButton.setEnabled(true);
            return;
        }
        cameraPreviewController.startRecording(outputFile, new CameraPreviewController.RecordingListener() {
            @Override
            public void onRecordingStarted(File outputFile) {
                writeRecordingStartEvent(outputFile);
                startVideoFrameMarkers();
                sessionStarting = false;
                sessionActive = true;
                renderCameraPreviewState(true);
                renderSessionState(true);
            }

            @Override
            public void onRecordingSaved(File outputFile) {
                stopVideoFrameMarkers();
                renderSessionState(false);
                showSaveHint(outputFile.getName());
                closeRecordingMetadata();
                activeSessionId = null;
                activeSessionDirectory = null;
            }

            @Override
            public void onRecordingError(Throwable throwable) {
                sessionStarting = false;
                renderSessionState(false);
                writeRecordingStopEvent("Recording error");
                writeSessionStopEvent("Recording error");
                stopVideoFrameMarkers();
                stopNoOpStreaming();
                closeRecordingMetadata();
                activeSessionId = null;
                activeSessionDirectory = null;
                Toast.makeText(MainActivity.this, R.string.session_start_error_message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void stopSession(String note) {
        sessionStarting = false;
        if (!sessionActive && recordingMetadataWriter == null) {
            stopNoOpStreaming();
            renderSessionState(false);
            return;
        }
        writeRecordingStopEvent(note);
        writeSessionStopEvent(note);
        stopVideoFrameMarkers();
        cameraPreviewController.stopRecording();
        stopNoOpStreaming();
        renderSessionState(false);
    }

    private File createRecordingFile() {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return SessionStorage.getPublicVideoFile("SENDA_" + timestamp);
    }

    private String createSessionId(File videoFile) {
        String videoName = videoFile.getName();
        return videoName.endsWith(".mp4")
                ? videoName.substring(0, videoName.length() - 4)
                : videoName;
    }

    private RecordingMetadataWriter createMetadataWriter(File sessionDirectory, String videoName, String sessionId) throws IOException {
        String baseName = videoName.endsWith(".mp4")
                ? videoName.substring(0, videoName.length() - 4)
                : videoName;
        File metadataFile = new File(sessionDirectory, baseName + "_meta.csv");
        return new RecordingMetadataWriter(metadataFile, sessionId);
    }

    private void writeRecordingStopEvent(String note) {
        if (recordingMetadataWriter == null || recordingStopEventWritten) {
            return;
        }
        try {
            recordingMetadataWriter.writeEvent(RecordingMetadataWriter.EVENT_RECORDING_STOP, note);
            recordingStopEventWritten = true;
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
        }
    }

    private void writeRecordingStartEvent(File outputFile) {
        if (recordingMetadataWriter == null) {
            return;
        }
        try {
            recordingMetadataWriter.writeEvent(RecordingMetadataWriter.EVENT_RECORDING_START, outputFile.getName());
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
        }
    }

    private void writeSessionStopEvent(String note) {
        if (recordingMetadataWriter == null || sessionStopEventWritten) {
            return;
        }
        try {
            recordingMetadataWriter.writeEvent(RecordingMetadataWriter.EVENT_SESSION_STOP, note);
            sessionStopEventWritten = true;
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
        }
    }

    private void closeRecordingMetadata() {
        if (recordingMetadataWriter == null) {
            return;
        }
        try {
            recordingMetadataWriter.close();
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
        } finally {
            recordingMetadataWriter = null;
        }
    }

    private void startVideoFrameMarkers() {
        if (videoFrameMarkerManager == null) {
            return;
        }
        try {
            videoFrameMarkerManager.start();
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
        }
    }

    private void stopVideoFrameMarkers() {
        if (videoFrameMarkerManager == null) {
            return;
        }
        try {
            videoFrameMarkerManager.stop();
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
            closeVideoFrameMarkers();
        } finally {
            videoFrameMarkerManager = null;
        }
    }

    private void closeVideoFrameMarkers() {
        if (videoFrameMarkerManager == null) {
            return;
        }
        try {
            videoFrameMarkerManager.close();
        } catch (IOException ignored) {
            Toast.makeText(MainActivity.this, R.string.recording_error_message, Toast.LENGTH_SHORT).show();
        } finally {
            videoFrameMarkerManager = null;
        }
    }

    private boolean startNoOpStreaming() {
        Intent intent = StreamingForegroundService.startIntent(this, activeSessionId, activeSessionDirectory);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, intent);
            } else {
                startService(intent);
            }
        } catch (RuntimeException exception) {
            viewModel.setStreaming(false);
            Toast.makeText(this, R.string.streaming_start_error_message, Toast.LENGTH_SHORT).show();
            return false;
        }
        viewModel.setStreaming(true);
        return true;
    }

    private void stopNoOpStreaming() {
        Intent stopIntent = StreamingForegroundService.stopIntent(this);
        try {
            startService(stopIntent);
        } catch (RuntimeException ignored) {
            // The streaming service may already be gone.
        }
        try {
            stopService(stopIntent);
        } catch (RuntimeException ignored) {
            // The streaming service may already be gone.
        }
        viewModel.setStreaming(false);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CameraPermissionManager.REQUEST_CAMERA_PERMISSION) {
            if (CameraPermissionManager.hasCameraPermission(this)) {
                if (pendingStartSession) {
                    pendingStartSession = false;
                    startSession();
                } else {
                    startCameraPreview();
                }
            } else {
                pendingStartSession = false;
                Toast.makeText(this, R.string.camera_permission_required_message, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode == PermissionManager.REQUEST_STREAMING_PERMISSIONS
                && PermissionManager.hasRequiredStreamingPermissions(this)) {
            if (pendingStartSession) {
                pendingStartSession = false;
                startSession();
            }
        } else if (requestCode == PermissionManager.REQUEST_STREAMING_PERMISSIONS) {
            pendingStartSession = false;
            Toast.makeText(this, R.string.permission_required_message, Toast.LENGTH_SHORT).show();
        }
    }

    private void renderStreamingState(boolean streaming) {
        updateActiveOutletStatus();
    }

    private void renderCameraPreviewState(boolean previewRunning) {
        cameraPreviewButton.setText(previewRunning ? R.string.stop_camera_preview : R.string.start_camera_preview);
    }

    private void renderSessionState(boolean active) {
        sessionActive = active;
        updateActiveOutletStatus();
        recordingStatusTextView.setText(active ? R.string.recording_status_recording : R.string.recording_status_idle);
        startStopButton.setText(active ? R.string.stop_session : R.string.start_session);
        startRecordingButton.setEnabled(!active);
        stopRecordingButton.setEnabled(active);
        startStopButton.setEnabled(true);
    }

    private void showSaveHint(String fileName) {
        saveHintTextView.animate().cancel();
        saveHintTextView.setText(getString(R.string.video_saved, fileName));
        saveHintTextView.setAlpha(0.82f);
        saveHintTextView.setVisibility(View.VISIBLE);
        saveHintTextView.animate()
                .alpha(0f)
                .setStartDelay(2400L)
                .setDuration(600L)
                .withEndAction(() -> saveHintTextView.setVisibility(View.INVISIBLE))
                .start();
    }

    private void hideSaveHint() {
        saveHintTextView.animate().cancel();
        saveHintTextView.setAlpha(0f);
        saveHintTextView.setVisibility(View.INVISIBLE);
    }

    private void startActiveOutletStatusUpdates() {
        statusHandler.removeCallbacks(activeOutletStatusUpdater);
        activeOutletStatusUpdater.run();
    }

    private void stopActiveOutletStatusUpdates() {
        statusHandler.removeCallbacks(activeOutletStatusUpdater);
    }

    private void updateActiveOutletStatus() {
        if (statusTextView == null) {
            return;
        }
        statusTextView.setText(getString(R.string.active_lsl_outlets, LSL.getActiveOutletCount()));
    }
}
