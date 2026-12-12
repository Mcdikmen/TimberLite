package dev.timberlite.util;

import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * Scheduling that works on Spigot, Paper and Folia. On Spigot and Paper every task runs on the main
 * thread; on Folia it runs on the thread that owns the location or entity.
 */
public interface Scheduling {

    String FOLIA_MARKER = "io.papermc.paper.threadedregions.RegionizedServer";
    String FOLIA_IMPLEMENTATION = "dev.timberlite.util.folia.FoliaScheduling";

    /** Picks the Folia schedulers on Folia and the Bukkit scheduler everywhere else. */
    static Scheduling create(Plugin plugin) {
        if (!isFolia()) {
            return new BukkitScheduling(plugin);
        }
        // The Folia implementation is compiled against the Paper API, so it is loaded by name only on Folia.
        try {
            return Class.forName(FOLIA_IMPLEMENTATION)
                    .asSubclass(Scheduling.class)
                    .getConstructor(Plugin.class)
                    .newInstance(plugin);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not load the Folia scheduler", e);
        }
    }

    static boolean isFolia() {
        try {
            Class.forName(FOLIA_MARKER);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** Runs a task at a location after {@code delayTicks} (0 = next tick). */
    void runAt(Location location, long delayTicks, Runnable task);

    /** Repeats a task at a location. Cancel it through the {@link TaskHandle} passed to the consumer. */
    TaskHandle repeatAt(Location location, long delayTicks, long periodTicks, Consumer<TaskHandle> task);

    /** Repeats a task that follows an entity. {@code retired} runs if the entity is removed. */
    @Nullable TaskHandle repeatFor(Entity entity, long delayTicks, long periodTicks,
                                   Consumer<TaskHandle> task, @Nullable Runnable retired);

    /** Runs a task for an entity after {@code delayTicks}. It is skipped if the entity is gone by then. */
    void runFor(Entity entity, long delayTicks, Runnable task);

    /** Removes an entity on the thread that owns it. */
    void remove(Entity entity);

    /** True if the current thread may touch blocks at this location. */
    boolean isOwned(Location location);

    /** True if the current thread may touch blocks in this chunk. */
    boolean isOwned(World world, int chunkX, int chunkZ);
}
