package dev.timberlite.fell;

/** A way of bringing a tree down. */
public interface Feller {

    /**
     * Breaks the logs of the context.
     *
     * @param done called on the tree's region thread once every log is gone
     */
    void fell(FellContext context, Runnable done);

    /** Finishes running work immediately (plugin disable). */
    default void shutdown() {
    }
}
