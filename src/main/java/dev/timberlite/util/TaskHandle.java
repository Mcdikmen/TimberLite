package dev.timberlite.util;

/** A scheduled task that can be cancelled, independent of the server's scheduler type. */
@FunctionalInterface
public interface TaskHandle {

    void cancel();
}
