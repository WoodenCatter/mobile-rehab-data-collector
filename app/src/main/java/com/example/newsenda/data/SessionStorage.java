package com.example.newsenda.data;

import android.content.Context;
import android.database.Cursor;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SessionStorage {
    public static final String GALLERY_DIRECTORY_NAME = "NewSENDA";

    private static final Pattern SESSION_FILE_PATTERN =
            Pattern.compile("^(SENDA_\\d{8}_\\d{6})(.*)$");

    private SessionStorage() {
    }

    public static File getAppSessionDirectory(Context context) {
        File moviesDirectory = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        return moviesDirectory == null ? context.getFilesDir() : moviesDirectory;
    }

    public static File getPublicVideoDirectory() {
        return new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                GALLERY_DIRECTORY_NAME
        );
    }

    public static File getPublicVideoFile(String sessionId) {
        return new File(getPublicVideoDirectory(), sessionId + ".mp4");
    }

    public static String getGalleryRelativePath() {
        return Environment.DIRECTORY_MOVIES + File.separator + GALLERY_DIRECTORY_NAME;
    }

    public static File findVideoFile(Context context, String sessionId) {
        File publicVideoFile = getPublicVideoFile(sessionId);
        if (publicVideoExistsInMediaStore(context, sessionId) || publicVideoFile.isFile()) {
            return publicVideoFile;
        }
        return findLegacyVideoFile(getAppSessionDirectory(context), sessionId);
    }

    public static File findVideoFileFromDirectory(File appSessionDirectory, String sessionId) {
        File publicVideoFile = getPublicVideoFile(sessionId);
        if (publicVideoFile.isFile()) {
            return publicVideoFile;
        }
        return findLegacyVideoFile(appSessionDirectory, sessionId);
    }

    private static File findLegacyVideoFile(File appSessionDirectory, String sessionId) {
        File legacyAppVideoFile = new File(appSessionDirectory, sessionId + ".mp4");
        return legacyAppVideoFile.isFile() ? legacyAppVideoFile : null;
    }

    private static boolean publicVideoExistsInMediaStore(Context context, String sessionId) {
        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.Video.Media._ID, MediaStore.MediaColumns.DISPLAY_NAME},
                MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                new String[]{sessionId + ".mp4"},
                null
        )) {
            return cursor != null && cursor.moveToFirst();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public static String sessionIdFromFileName(String fileName) {
        if (fileName == null) {
            return null;
        }
        Matcher matcher = SESSION_FILE_PATTERN.matcher(fileName);
        return matcher.matches() ? matcher.group(1) : null;
    }

    public static boolean isSessionFile(String fileName) {
        return sessionIdFromFileName(fileName) != null;
    }

    public static boolean isMetaCsv(String fileName) {
        String sessionId = sessionIdFromFileName(fileName);
        return sessionId != null && fileName.equals(sessionId + "_meta.csv");
    }
}
