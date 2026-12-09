package com.lexilearn.app.utils;

import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Serializes database work and returns results to the UI thread. */
public final class DatabaseExecutor {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private DatabaseExecutor() { }

    public interface Task<T> { T run() throws Exception; }
    public interface Callback<T> { void onResult(T value, Exception error); }

    public static <T> void submit(Task<T> task, Callback<T> callback) {
        IO.execute(() -> {
            T value = null;
            Exception error = null;
            try { value = task.run(); } catch (Exception exception) { error = exception; }
            final T result = value;
            final Exception failure = error;
            MAIN.post(() -> callback.onResult(result, failure));
        });
    }
}
