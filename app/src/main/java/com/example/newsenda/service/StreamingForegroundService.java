package com.example.newsenda.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import android.net.wifi.WifiManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.example.newsenda.R;
import com.example.newsenda.ui.MainActivity;

import java.io.File;

public final class StreamingForegroundService extends Service {
    private static final String TAG = "StreamingService";
    public static final String ACTION_START = "com.example.newsenda.action.START_STREAMING";
    public static final String ACTION_STOP = "com.example.newsenda.action.STOP_STREAMING";
    private static final String EXTRA_SESSION_ID = "com.example.newsenda.extra.SESSION_ID";
    private static final String EXTRA_SESSION_DIRECTORY = "com.example.newsenda.extra.SESSION_DIRECTORY";

    private static final String CHANNEL_ID = "senda_streaming";
    private static final int NOTIFICATION_ID = 1001;

    private StreamingController streamingController;
    private WifiManager.MulticastLock multicastLock;

    public static Intent startIntent(Context context) {
        return new Intent(context, StreamingForegroundService.class).setAction(ACTION_START);
    }

    public static Intent startIntent(Context context, String sessionId, File sessionDirectory) {
        Intent intent = startIntent(context);
        intent.putExtra(EXTRA_SESSION_ID, sessionId);
        if (sessionDirectory != null) {
            intent.putExtra(EXTRA_SESSION_DIRECTORY, sessionDirectory.getAbsolutePath());
        }
        return intent;
    }

    public static Intent stopIntent(Context context) {
        return new Intent(context, StreamingForegroundService.class).setAction(ACTION_STOP);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        streamingController = new StreamingController(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            Log.d(TAG, "Received stop streaming action.");
            stopStreaming();
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            startForeground(NOTIFICATION_ID, buildNotification());
            acquireMulticastLock();
            streamingController.start(getSessionId(intent), getSessionDirectory(intent));
        } catch (RuntimeException exception) {
            Log.e(TAG, "Unable to start placeholder streaming.", exception);
            stopStreaming();
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private String getSessionId(Intent intent) {
        return intent == null ? null : intent.getStringExtra(EXTRA_SESSION_ID);
    }

    private File getSessionDirectory(Intent intent) {
        if (intent == null) {
            return null;
        }
        String directoryPath = intent.getStringExtra(EXTRA_SESSION_DIRECTORY);
        return directoryPath == null ? null : new File(directoryPath);
    }

    @Override
    public void onDestroy() {
        stopStreaming();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void stopStreaming() {
        if (streamingController != null) {
            streamingController.stop();
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        releaseMulticastLock();
        Log.d(TAG, "Streaming service stopped.");
    }

    private void acquireMulticastLock() {
        if (multicastLock != null && multicastLock.isHeld()) {
            return;
        }
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) {
            Log.e(TAG, "Unable to acquire multicast lock: WifiManager unavailable.");
            return;
        }
        multicastLock = wifiManager.createMulticastLock("NewSENDA_LSL_Multicast");
        multicastLock.setReferenceCounted(false);
        multicastLock.acquire();
        Log.d(TAG, "Acquired Wi-Fi multicast lock for LSL discovery.");
    }

    private void releaseMulticastLock() {
        if (multicastLock == null) {
            return;
        }
        if (multicastLock.isHeld()) {
            multicastLock.release();
            Log.d(TAG, "Released Wi-Fi multicast lock.");
        }
        multicastLock = null;
    }

    private Notification buildNotification() {
        Intent openAppIntent = new Intent(this, MainActivity.class);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                this,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this,
                1,
                stopIntent(this),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_streaming_notification)
                .setContentTitle(getString(R.string.streaming_notification_title))
                .setContentText(getString(R.string.streaming_notification_text))
                .setContentIntent(openAppPendingIntent)
                .setOngoing(true)
                .addAction(0, getString(R.string.stop_streaming), stopPendingIntent)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.streaming_notification_channel),
                NotificationManager.IMPORTANCE_LOW
        );
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(channel);
        }
    }
}
