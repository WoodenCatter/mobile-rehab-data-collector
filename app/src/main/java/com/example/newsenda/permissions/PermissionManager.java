package com.example.newsenda.permissions;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.newsenda.data.SettingsRepository;
import com.example.newsenda.sensor.SensorTypeConfig;

import java.util.ArrayList;
import java.util.List;

public final class PermissionManager {
    public static final int REQUEST_STREAMING_PERMISSIONS = 2401;

    private PermissionManager() {
    }

    public static boolean hasRequiredStreamingPermissions(Context context) {
        return getMissingStreamingPermissions(context).isEmpty();
    }

    public static void requestRequiredStreamingPermissions(Activity activity) {
        List<String> permissions = getMissingStreamingPermissions(activity);
        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(activity, permissions.toArray(new String[0]), REQUEST_STREAMING_PERMISSIONS);
        }
    }

    private static List<String> getMissingStreamingPermissions(Context context) {
        List<String> permissions = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
                && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        SettingsRepository settingsRepository = new SettingsRepository(context);
        boolean stepCountEnabled = settingsRepository.getStreamSelection().isEnabled(SensorTypeConfig.STREAM_STEP_COUNT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && stepCountEnabled
                && ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ACTIVITY_RECOGNITION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        return permissions;
    }
}
