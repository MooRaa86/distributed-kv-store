package com.omar.util;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

public final class ThreadUtil {

    private ThreadUtil() {}

    public static ThreadFactory daemonThreadFactory(String prefix) {
        AtomicInteger counter = new AtomicInteger(0);
        return r -> {
            Thread t = new Thread(r, prefix + "-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
    }

    public static ScheduledExecutorService newSingleThreadScheduledExecutor(String prefix) {
        return Executors.newSingleThreadScheduledExecutor(daemonThreadFactory(prefix));
    }

    public static ExecutorService newFixedThreadPool(int nThreads, String prefix) {
        return Executors.newFixedThreadPool(nThreads, daemonThreadFactory(prefix));
    }
}
