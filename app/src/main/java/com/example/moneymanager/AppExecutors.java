package com.example.moneymanager;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class AppExecutors {
    private static final ExecutorService DISK_IO = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "cashlens-db");
        thread.setDaemon(true);
        return thread;
    });
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private AppExecutors() {}

    static void diskIO(Runnable task) {
        DISK_IO.execute(task);
    }

    static void mainThread(Runnable task) {
        MAIN_HANDLER.post(task);
    }
}
