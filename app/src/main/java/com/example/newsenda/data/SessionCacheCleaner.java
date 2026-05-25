package com.example.newsenda.data;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SessionCacheCleaner {
    private SessionCacheCleaner() {
    }

    public static int clearAll(Context context) {
        return deleteSessionsExcept(context, Collections.emptySet());
    }

    public static int clearExceptMostRecent(Context context, int keepCount) {
        List<String> sessionIds = findMetaSessionIds(context);
        Collections.sort(sessionIds, Collections.reverseOrder());
        Set<String> keepSessionIds = new HashSet<>();
        int limit = Math.min(Math.max(0, keepCount), sessionIds.size());
        for (int i = 0; i < limit; i++) {
            keepSessionIds.add(sessionIds.get(i));
        }
        return deleteSessionsExcept(context, keepSessionIds);
    }

    private static List<String> findMetaSessionIds(Context context) {
        File directory = SessionStorage.getAppSessionDirectory(context);
        File[] files = directory.listFiles();
        if (files == null || files.length == 0) {
            return Collections.emptyList();
        }
        List<String> sessionIds = new ArrayList<>();
        for (File file : files) {
            if (file == null || !file.isFile() || !SessionStorage.isMetaCsv(file.getName())) {
                continue;
            }
            String sessionId = SessionStorage.sessionIdFromFileName(file.getName());
            if (sessionId != null) {
                sessionIds.add(sessionId);
            }
        }
        return sessionIds;
    }

    private static int deleteSessionsExcept(Context context, Set<String> keepSessionIds) {
        int deletedCount = 0;
        deletedCount += deleteAppSessionFiles(context, keepSessionIds);
        deletedCount += deleteGalleryVideosFromMediaStore(context, keepSessionIds);
        deletedCount += deleteGalleryVideoFiles(keepSessionIds);
        return deletedCount;
    }

    private static int deleteAppSessionFiles(Context context, Set<String> keepSessionIds) {
        File directory = SessionStorage.getAppSessionDirectory(context);
        File[] files = directory.listFiles();
        if (files == null || files.length == 0) {
            return 0;
        }
        int deletedCount = 0;
        for (File file : files) {
            if (file == null || !file.isFile()) {
                continue;
            }
            String sessionId = SessionStorage.sessionIdFromFileName(file.getName());
            if (sessionId == null || keepSessionIds.contains(sessionId)) {
                continue;
            }
            if (file.delete()) {
                deletedCount++;
            }
        }
        return deletedCount;
    }

    private static int deleteGalleryVideosFromMediaStore(Context context, Set<String> keepSessionIds) {
        ContentResolver resolver = context.getContentResolver();
        Uri collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? new String[]{
                MediaStore.Video.Media._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH
        }
                : new String[]{
                MediaStore.Video.Media._ID,
                MediaStore.MediaColumns.DISPLAY_NAME
        };
        int deletedCount = 0;
        try (Cursor cursor = resolver.query(
                collectionUri,
                projection,
                MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?",
                new String[]{"SENDA_%.mp4"},
                null
        )) {
            if (cursor == null) {
                return 0;
            }
            int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
            int relativePathColumn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    ? cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                    : -1;
            while (cursor.moveToNext()) {
                String displayName = cursor.getString(nameColumn);
                String sessionId = SessionStorage.sessionIdFromFileName(displayName);
                if (sessionId == null || keepSessionIds.contains(sessionId)) {
                    continue;
                }
                if (relativePathColumn >= 0 && !isNewSendaGalleryPath(cursor.getString(relativePathColumn))) {
                    continue;
                }
                Uri videoUri = ContentUris.withAppendedId(collectionUri, cursor.getLong(idColumn));
                try {
                    if (resolver.delete(videoUri, null, null) > 0) {
                        deletedCount++;
                    }
                } catch (SecurityException ignored) {
                    // If MediaStore denies deletion, the file path fallback below still gets a chance.
                }
            }
        } catch (RuntimeException exception) {
            return deletedCount;
        }
        return deletedCount;
    }

    private static boolean isNewSendaGalleryPath(String relativePath) {
        if (relativePath == null) {
            return false;
        }
        String expected = SessionStorage.getGalleryRelativePath();
        return relativePath.equals(expected) || relativePath.equals(expected + File.separator);
    }

    private static int deleteGalleryVideoFiles(Set<String> keepSessionIds) {
        File directory = SessionStorage.getPublicVideoDirectory();
        File[] files = directory.listFiles();
        if (files == null || files.length == 0) {
            return 0;
        }
        int deletedCount = 0;
        for (File file : files) {
            if (file == null || !file.isFile()) {
                continue;
            }
            String sessionId = SessionStorage.sessionIdFromFileName(file.getName());
            if (sessionId == null || keepSessionIds.contains(sessionId)) {
                continue;
            }
            if (file.delete()) {
                deletedCount++;
            }
        }
        return deletedCount;
    }
}
