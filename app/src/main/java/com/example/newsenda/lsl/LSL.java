package com.example.newsenda.lsl;

import android.os.SystemClock;
import android.os.Build;
import android.util.Log;

import com.sun.jna.Library;
import com.sun.jna.LastErrorException;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.util.LinkedHashMap;
import java.util.Map;

public final class LSL {
    private static final String TAG = "LSL";
    public static final String CHANNEL_FORMAT_FLOAT32 = "float32";
    public static final String CHANNEL_FORMAT_STRING = "string";
    private static final int CHANNEL_FORMAT_UNDEFINED = 0;
    private static final int CHANNEL_FORMAT_FLOAT32_NATIVE = 1;
    private static final int CHANNEL_FORMAT_STRING_NATIVE = 3;
    private static final int DEFAULT_CHUNK_SIZE = 0;
    private static final int DEFAULT_MAX_BUFFERED_SECONDS = 1;
    private static final int DEFAULT_OUTLET_FLAGS = 0;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;
    private static int activeOutletCount;
    private static String lastError = "none";
    private static final Map<String, String> streamCreationResults = new LinkedHashMap<>();

    private LSL() {
    }

    public static boolean isNativeLoaded() {
        return NativeBridge.isLoaded();
    }

    public static synchronized int getActiveOutletCount() {
        return activeOutletCount;
    }

    public static synchronized String getLastError() {
        return lastError;
    }

    public static synchronized String getStreamCreationResults() {
        if (streamCreationResults.isEmpty()) {
            return "none";
        }
        StringBuilder builder = new StringBuilder();
        for (String result : streamCreationResults.values()) {
            builder.append(result).append('\n');
        }
        return builder.toString().trim();
    }

    public static final class StreamInfo {
        private final LslStreamConfig config;
        private Pointer handle;

        public StreamInfo(LslStreamConfig config) {
            this.config = config;
            if (!isValidStreamConfig(config)) {
                recordStreamCreationResult(config, "skipped_invalid_config", null, null, false);
                handle = null;
                return;
            }
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            if (library == null) {
                recordStreamCreationResult(config, "skipped_native_unavailable", null, null, false);
                handle = null;
                return;
            }
            int nativeChannelFormat = toNativeChannelFormat(config.getChannelFormat());
            Log.d(TAG, "lsl_create_streaminfo start"
                    + " name=" + config.getName()
                    + " type=" + config.getType()
                    + " channelCount=" + config.getChannelCount()
                    + " nominalRate=" + config.getNominalSamplingRate()
                    + " channelFormat=" + config.getChannelFormat()
                    + " nativeChannelFormat=" + nativeChannelFormat
                    + " sourceId=" + createSourceId(config));
            try {
                handle = library.lsl_create_streaminfo(
                        config.getName(),
                        config.getType(),
                        config.getChannelCount(),
                        config.getNominalSamplingRate(),
                        nativeChannelFormat,
                        createSourceId(config)
                );
            } catch (LastErrorException exception) {
                recordJnaError("lsl_create_streaminfo LastErrorException for " + config.getName(), exception);
                handle = null;
            } catch (RuntimeException exception) {
                recordRuntimeError("lsl_create_streaminfo RuntimeException for " + config.getName(), exception);
                handle = null;
            }
            Log.d(TAG, "lsl_create_streaminfo result"
                    + " name=" + config.getName()
                    + " pointer=" + pointerValue(handle)
                    + " nativeLastError=" + Native.getLastError()
                    + " lslLastError=" + readNativeLastError(library));
            if (handle == null || Pointer.nativeValue(handle) == 0L) {
                recordNativeFailure("lsl_create_streaminfo returned null/0 for " + config.getName(), library);
                recordStreamCreationResult(config, "streaminfo_null", handle, null, false);
                handle = null;
            }
        }

        public LslStreamConfig getConfig() {
            return config;
        }

        private Pointer getHandle() {
            if (handle == null || Pointer.nativeValue(handle) == 0L) {
                return null;
            }
            return handle;
        }

        private void close() {
            if (handle == null || Pointer.nativeValue(handle) == 0L) {
                return;
            }
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            if (library != null) {
                try {
                    library.lsl_destroy_streaminfo(handle);
                } catch (LastErrorException exception) {
                    recordJnaError("lsl_destroy_streaminfo LastErrorException for " + config.getName(), exception);
                } catch (RuntimeException exception) {
                    recordRuntimeError("lsl_destroy_streaminfo RuntimeException for " + config.getName(), exception);
                }
            }
            handle = null;
        }
    }

    public static class StreamOutlet {
        private final StreamInfo streamInfo;
        private Pointer handle;
        private boolean closed;

        public StreamOutlet(StreamInfo streamInfo) {
            this.streamInfo = streamInfo;
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            Pointer streamInfoHandle = streamInfo.getHandle();
            if (library == null || streamInfoHandle == null) {
                handle = null;
                closed = true;
                return;
            }
            LslStreamConfig config = streamInfo.getConfig();
            Log.d(TAG, "lsl_create_outlet start"
                    + " name=" + config.getName()
                    + " type=" + config.getType()
                    + " channelCount=" + config.getChannelCount()
                    + " nominalRate=" + config.getNominalSamplingRate()
                    + " channelFormat=" + config.getChannelFormat()
                    + " streamInfoPointer=" + pointerValue(streamInfoHandle)
                    + " chunkSize=" + DEFAULT_CHUNK_SIZE
                    + " maxBuffered=" + DEFAULT_MAX_BUFFERED_SECONDS);
            try {
                handle = library.lsl_create_outlet(
                        streamInfoHandle,
                        DEFAULT_CHUNK_SIZE,
                        DEFAULT_MAX_BUFFERED_SECONDS
                );
            } catch (LastErrorException exception) {
                recordJnaError("lsl_create_outlet LastErrorException for " + config.getName(), exception);
                handle = null;
            } catch (RuntimeException exception) {
                recordRuntimeError("lsl_create_outlet RuntimeException for " + config.getName(), exception);
                handle = null;
            }
            if (handle == null || Pointer.nativeValue(handle) == 0L) {
                recordNativeFailure("lsl_create_outlet returned null/0 for " + config.getName()
                        + "; trying lsl_create_outlet_ex fallback", library);
                handle = createOutletExFallback(library, streamInfoHandle, config);
            }
            Log.d(TAG, "lsl_create_outlet result"
                    + " name=" + config.getName()
                    + " pointer=" + pointerValue(handle)
                    + " created=" + (handle != null && Pointer.nativeValue(handle) != 0L)
                    + " nativeLastError=" + Native.getLastError()
                    + " lslLastError=" + readNativeLastError(library));
            if (handle == null || Pointer.nativeValue(handle) == 0L) {
                recordNativeFailure("lsl_create_outlet and lsl_create_outlet_ex both returned null/0 for " + config.getName(), library);
                recordStreamCreationResult(config, "outlet_null", streamInfoHandle, handle, false);
                streamInfo.close();
                handle = null;
                closed = true;
            } else {
                incrementActiveOutletCount(config.getName());
                recordStreamCreationResult(config, "active", streamInfoHandle, handle, true);
            }
        }

        public void pushSample(float[] sample) {
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            if (library != null) {
                pushSampleAtLslTime(sample, safeLocalClock(library));
            }
        }

        public void pushSample(float[] sample, long timestampNanos) {
            pushSampleAtLslTime(sample, toLslTimestampSeconds(timestampNanos));
        }

        public void pushChunk(float[] chunk) {
            // Audio push_chunk is intentionally left for the next LSL integration stage.
        }

        public void pushStringSample(String[] sample) {
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            if (library != null) {
                pushStringSampleAtLslTime(sample, safeLocalClock(library));
            }
        }

        public void pushStringSample(String[] sample, long timestampNanos) {
            pushStringSampleAtLslTime(sample, toLslTimestampSeconds(timestampNanos));
        }

        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            boolean hadOutletHandle = handle != null && Pointer.nativeValue(handle) != 0L;
            if (handle != null && Pointer.nativeValue(handle) != 0L) {
                LslNativeLibrary library = NativeBridge.libraryOrNull();
                if (library != null) {
                    try {
                        library.lsl_destroy_outlet(handle);
                    } catch (LastErrorException exception) {
                        recordJnaError("lsl_destroy_outlet LastErrorException for " + streamInfo.getConfig().getName(), exception);
                    } catch (RuntimeException exception) {
                        recordRuntimeError("lsl_destroy_outlet RuntimeException for " + streamInfo.getConfig().getName(), exception);
                    }
                }
                handle = null;
            }
            if (hadOutletHandle) {
                decrementActiveOutletCount(streamInfo.getConfig().getName());
                recordStreamCreationResult(streamInfo.getConfig(), "closed", null, null, false);
            }
            streamInfo.close();
        }

        public StreamInfo getStreamInfo() {
            return streamInfo;
        }

        public boolean isActive() {
            return getHandle() != null;
        }

        private void pushSampleAtLslTime(float[] sample, double timestampSeconds) {
            if (sample == null || sample.length == 0) {
                return;
            }
            Pointer outletHandle = getHandle();
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            if (outletHandle != null && library != null) {
                try {
                    int result = library.lsl_push_sample_ft(outletHandle, sample, timestampSeconds);
                    Log.d(TAG, "lsl_push_sample_ft"
                            + " name=" + streamInfo.getConfig().getName()
                            + " type=" + streamInfo.getConfig().getType()
                            + " channelCount=" + streamInfo.getConfig().getChannelCount()
                            + " nominalRate=" + streamInfo.getConfig().getNominalSamplingRate()
                            + " channelFormat=" + streamInfo.getConfig().getChannelFormat()
                            + " outletPointer=" + pointerValue(outletHandle)
                            + " timestamp=" + timestampSeconds
                            + " sampleLength=" + sample.length
                            + " result=" + result
                            + " nativeLastError=" + Native.getLastError()
                            + " lslLastError=" + readNativeLastError(library));
                    if (result != 0) {
                        recordNativeFailure("lsl_push_sample_ft returned error code " + result
                                + " for " + streamInfo.getConfig().getName(), library);
                    }
                } catch (LastErrorException exception) {
                    recordJnaError("lsl_push_sample_ft LastErrorException for " + streamInfo.getConfig().getName(), exception);
                } catch (RuntimeException exception) {
                    recordRuntimeError("lsl_push_sample_ft RuntimeException for " + streamInfo.getConfig().getName(), exception);
                }
            }
        }

        private void pushStringSampleAtLslTime(String[] sample, double timestampSeconds) {
            if (sample == null || sample.length == 0) {
                return;
            }
            Pointer outletHandle = getHandle();
            LslNativeLibrary library = NativeBridge.libraryOrNull();
            if (outletHandle != null && library != null) {
                try {
                    int result = library.lsl_push_sample_strt(outletHandle, sample, timestampSeconds);
                    Log.d(TAG, "lsl_push_sample_strt"
                            + " name=" + streamInfo.getConfig().getName()
                            + " type=" + streamInfo.getConfig().getType()
                            + " channelCount=" + streamInfo.getConfig().getChannelCount()
                            + " nominalRate=" + streamInfo.getConfig().getNominalSamplingRate()
                            + " channelFormat=" + streamInfo.getConfig().getChannelFormat()
                            + " outletPointer=" + pointerValue(outletHandle)
                            + " timestamp=" + timestampSeconds
                            + " sampleLength=" + sample.length
                            + " result=" + result
                            + " nativeLastError=" + Native.getLastError()
                            + " lslLastError=" + readNativeLastError(library));
                    if (result != 0) {
                        recordNativeFailure("lsl_push_sample_strt returned error code " + result
                                + " for " + streamInfo.getConfig().getName(), library);
                    }
                } catch (LastErrorException exception) {
                    recordJnaError("lsl_push_sample_strt LastErrorException for " + streamInfo.getConfig().getName(), exception);
                } catch (RuntimeException exception) {
                    recordRuntimeError("lsl_push_sample_strt RuntimeException for " + streamInfo.getConfig().getName(), exception);
                }
            }
        }

        private Pointer getHandle() {
            if (closed || handle == null || Pointer.nativeValue(handle) == 0L) {
                return null;
            }
            return handle;
        }
    }

    private static int toNativeChannelFormat(String channelFormat) {
        if (CHANNEL_FORMAT_FLOAT32.equals(channelFormat)) {
            return CHANNEL_FORMAT_FLOAT32_NATIVE;
        }
        if (CHANNEL_FORMAT_STRING.equals(channelFormat)) {
            return CHANNEL_FORMAT_STRING_NATIVE;
        }
        return CHANNEL_FORMAT_UNDEFINED;
    }

    private static boolean isValidStreamConfig(LslStreamConfig config) {
        boolean markerStream = CHANNEL_FORMAT_STRING.equals(config.getChannelFormat());
        if (config.getChannelCount() <= 0) {
            recordInvalidConfig(config, "channel count must be > 0");
            return false;
        }
        if (toNativeChannelFormat(config.getChannelFormat()) == CHANNEL_FORMAT_UNDEFINED) {
            recordInvalidConfig(config, "unsupported channel format " + config.getChannelFormat());
            return false;
        }
        if (!markerStream && config.getNominalSamplingRate() <= 0.0) {
            recordInvalidConfig(config, "non-marker nominal rate must be > 0");
            return false;
        }
        return true;
    }

    private static void recordInvalidConfig(LslStreamConfig config, String reason) {
        String message = "Skipping LSL stream " + config.getName() + ": " + reason;
        setLastError(message);
        Log.e(TAG, message);
    }

    private static String createSourceId(LslStreamConfig config) {
        return sanitizeSourceId("NewSENDA_" + config.getStreamId() + "_" + Build.FINGERPRINT);
    }

    private static String sanitizeSourceId(String sourceId) {
        return sourceId.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    private static double toLslTimestampSeconds(long elapsedRealtimeNanos) {
        LslNativeLibrary library = NativeBridge.libraryOrNull();
        if (library == null) {
            return 0.0;
        }
        if (elapsedRealtimeNanos <= 0L) {
            return safeLocalClock(library);
        }
        double nowLslSeconds = safeLocalClock(library);
        long nowElapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos();
        return nowLslSeconds - ((nowElapsedRealtimeNanos - elapsedRealtimeNanos) / NANOS_PER_SECOND);
    }

    private interface LslNativeLibrary extends Library {
        Pointer lsl_create_streaminfo(
                String name,
                String type,
                int channelCount,
                double nominalSamplingRate,
                int channelFormat,
                String sourceId
        );

        Pointer lsl_create_outlet(Pointer streamInfo, int chunkSize, int maxBuffered);

        Pointer lsl_create_outlet_ex(Pointer streamInfo, int chunkSize, int maxBuffered, int flags);

        int lsl_push_sample_ft(Pointer outlet, float[] data, double timestamp);

        int lsl_push_sample_strt(Pointer outlet, String[] data, double timestamp);

        double lsl_local_clock();

        int lsl_protocol_version();

        int lsl_library_version();

        String lsl_last_error();

        void lsl_destroy_outlet(Pointer outlet);

        void lsl_destroy_streaminfo(Pointer streamInfo);
    }

    private static final class NativeBridge {
        private static LslNativeLibrary library;
        private static boolean loadAttempted;

        private NativeBridge() {
        }

        private static synchronized LslNativeLibrary libraryOrNull() {
            if (loadAttempted) {
                return library;
            }
            loadAttempted = true;
            try {
                library = Native.loadLibrary("lsl", LslNativeLibrary.class);
                setLastError("none");
                Log.d(TAG, "Loaded liblsl.so through JNA."
                        + " protocolVersion=" + library.lsl_protocol_version()
                        + " libraryVersion=" + library.lsl_library_version());
            } catch (Throwable error) {
                recordThrowable("Unable to load liblsl.so through JNA. Falling back to no-op LSL.", error);
                library = null;
            }
            return library;
        }

        private static boolean isLoaded() {
            return libraryOrNull() != null;
        }
    }

    private static String pointerValue(Pointer pointer) {
        if (pointer == null) {
            return "null";
        }
        return "0x" + Long.toHexString(Pointer.nativeValue(pointer));
    }

    private static String readNativeLastError(LslNativeLibrary library) {
        if (library == null) {
            return "native library unavailable";
        }
        try {
            String nativeError = library.lsl_last_error();
            return nativeError == null || nativeError.length() == 0 ? "none" : nativeError;
        } catch (Throwable error) {
            return "unable to read lsl_last_error: " + error.getClass().getSimpleName()
                    + ": " + error.getMessage();
        }
    }

    private static double safeLocalClock(LslNativeLibrary library) {
        try {
            return library.lsl_local_clock();
        } catch (LastErrorException exception) {
            recordJnaError("lsl_local_clock LastErrorException", exception);
            return 0.0;
        } catch (RuntimeException exception) {
            recordRuntimeError("lsl_local_clock RuntimeException", exception);
            return 0.0;
        }
    }

    private static Pointer createOutletExFallback(
            LslNativeLibrary library,
            Pointer streamInfoHandle,
            LslStreamConfig config
    ) {
        Log.d(TAG, "lsl_create_outlet_ex fallback start"
                + " name=" + config.getName()
                + " streamInfoPointer=" + pointerValue(streamInfoHandle)
                + " chunkSize=" + DEFAULT_CHUNK_SIZE
                + " maxBuffered=" + DEFAULT_MAX_BUFFERED_SECONDS
                + " flags=" + DEFAULT_OUTLET_FLAGS);
        Pointer fallbackHandle = null;
        try {
            fallbackHandle = library.lsl_create_outlet_ex(
                    streamInfoHandle,
                    DEFAULT_CHUNK_SIZE,
                    DEFAULT_MAX_BUFFERED_SECONDS,
                    DEFAULT_OUTLET_FLAGS
            );
        } catch (LastErrorException exception) {
            recordJnaError("lsl_create_outlet_ex LastErrorException for " + config.getName(), exception);
        } catch (RuntimeException exception) {
            recordRuntimeError("lsl_create_outlet_ex RuntimeException for " + config.getName(), exception);
        }
        Log.d(TAG, "lsl_create_outlet_ex fallback result"
                + " name=" + config.getName()
                + " pointer=" + pointerValue(fallbackHandle)
                + " created=" + (fallbackHandle != null && Pointer.nativeValue(fallbackHandle) != 0L)
                + " nativeLastError=" + Native.getLastError()
                + " lslLastError=" + readNativeLastError(library));
        return fallbackHandle;
    }

    private static synchronized void incrementActiveOutletCount(String streamName) {
        activeOutletCount++;
        Log.d(TAG, "Active LSL outlets count=" + activeOutletCount + " after create " + streamName);
    }

    private static synchronized void decrementActiveOutletCount(String streamName) {
        if (activeOutletCount > 0) {
            activeOutletCount--;
        }
        Log.d(TAG, "Active LSL outlets count=" + activeOutletCount + " after close " + streamName);
    }

    private static synchronized void setLastError(String message) {
        lastError = message == null || message.length() == 0 ? "none" : message;
    }

    private static synchronized void recordStreamCreationResult(
            LslStreamConfig config,
            String status,
            Pointer streamInfoPointer,
            Pointer outletPointer,
            boolean active
    ) {
        String result = config.getName()
                + " status=" + status
                + " channelCount=" + config.getChannelCount()
                + " nominalRate=" + config.getNominalSamplingRate()
                + " format=" + config.getChannelFormat()
                + " streamInfoPointer=" + pointerValue(streamInfoPointer)
                + " outletPointer=" + pointerValue(outletPointer)
                + " active=" + active;
        streamCreationResults.put(config.getName(), result);
        Log.d(TAG, "LSL stream creation result: " + result);
    }

    private static void recordNativeFailure(String message, LslNativeLibrary library) {
        String fullMessage = message
                + "; Native.getLastError=" + Native.getLastError()
                + "; lsl_last_error=" + readNativeLastError(library);
        setLastError(fullMessage);
        Log.e(TAG, fullMessage);
    }

    private static void recordJnaError(String message, LastErrorException exception) {
        String fullMessage = message
                + "; errorCode=" + exception.getErrorCode()
                + "; Native.getLastError=" + Native.getLastError()
                + "; message=" + exception.getMessage();
        setLastError(fullMessage);
        Log.e(TAG, fullMessage, exception);
    }

    private static void recordRuntimeError(String message, RuntimeException exception) {
        String fullMessage = message
                + "; Native.getLastError=" + Native.getLastError()
                + "; message=" + exception.getMessage();
        setLastError(fullMessage);
        Log.e(TAG, fullMessage, exception);
    }

    private static void recordThrowable(String message, Throwable throwable) {
        String fullMessage = message
                + "; Native.getLastError=" + Native.getLastError()
                + "; message=" + throwable.getMessage();
        setLastError(fullMessage);
        Log.e(TAG, fullMessage, throwable);
    }
}
