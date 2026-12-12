package dev.timberlite.util;

import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

/** Spigot and Paper: everything runs on the main thread through the Bukkit scheduler. */
final class BukkitScheduling implements Scheduling {

    private final Plugin plugin;

    BukkitScheduling(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Lets a repeating task cancel itself before the {@link BukkitTask} is known. */
    private static final class Handle implements TaskHandle {
        private BukkitTask task;
        private boolean cancelled;

        @Override
        public void cancel() {
            cancelled = true;
            if (task != null) {
                task.cancel();
            }
        }
    }

    private static boolean isGone(Entity entity) {
        // A dead player is still online and keeps its tasks, like on Folia.
        return entity instanceof Player player ? !player.isOnline() : !entity.isValid();
    }

    @Override
    public void runAt(Location location, long delayTicks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(plugin, task, Math.max(1, delayTicks));
    }

    @Override
    public TaskHandle repeatAt(Location location, long delayTicks, long periodTicks, Consumer<TaskHandle> task) {
        Handle handle = new Handle();
        handle.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!handle.cancelled) {
                task.accept(handle);
            }
        }, Math.max(1, delayTicks), Math.max(1, periodTicks));
        return handle;
    }

    @Override
    public @Nullable TaskHandle repeatFor(Entity entity, long delayTicks, long periodTicks,
                                          Consumer<TaskHandle> task, @Nullable Runnable retired) {
        Handle handle = new Handle();
        handle.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (handle.cancelled) {
                return;
            }
            if (isGone(entity)) {
                handle.cancel();
                if (retired != null) {
                    retired.run();
                }
                return;
            }
            task.accept(handle);
        }, Math.max(1, delayTicks), Math.max(1, periodTicks));
        return handle;
    }

    @Override
    public void runFor(Entity entity, long delayTicks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!isGone(entity)) {
                task.run();
            }
        }, Math.max(1, delayTicks));
    }

    @Override
    public void remove(Entity entity) {
        entity.remove();
    }

    @Override
    public boolean isOwned(Location location) {
        return Bukkit.isPrimaryThread();
    }

    @Override
    public boolean isOwned(World world, int chunkX, int chunkZ) {
        return Bukkit.isPrimaryThread();
    }
}
