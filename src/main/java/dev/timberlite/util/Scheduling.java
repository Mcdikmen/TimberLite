package dev.timberlite.util;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * Paper/Folia compatible scheduling. On Paper every task runs on the main thread;
 * on Folia it runs on the thread that owns the location or entity.
 */
public final class Scheduling {

    private final Plugin plugin;

    public Scheduling(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Runs a task at a location after {@code delayTicks} (0 = next tick). */
    public void runAt(Location location, long delayTicks, Runnable task) {
        if (delayTicks <= 0) {
            Bukkit.getRegionScheduler().run(plugin, location, t -> task.run());
        } else {
            Bukkit.getRegionScheduler().runDelayed(plugin, location, t -> task.run(), delayTicks);
        }
    }

    /** Repeats a task at a location. Cancel it through the {@link ScheduledTask} passed to the consumer. */
    public ScheduledTask repeatAt(Location location, long delayTicks, long periodTicks, Consumer<ScheduledTask> task) {
        return Bukkit.getRegionScheduler().runAtFixedRate(plugin, location, task,
                Math.max(1, delayTicks), Math.max(1, periodTicks));
    }

    /** Repeats a task that follows an entity. {@code retired} runs if the entity is removed. */
    public @Nullable ScheduledTask repeatFor(Entity entity, long delayTicks, long periodTicks,
                                             Consumer<ScheduledTask> task, @Nullable Runnable retired) {
        return entity.getScheduler().runAtFixedRate(plugin, task, retired, Math.max(1, delayTicks), Math.max(1, periodTicks));
    }

    /** Runs a task for an entity after {@code delayTicks}. */
    public void runFor(Entity entity, long delayTicks, Runnable task) {
        entity.getScheduler().runDelayed(plugin, t -> task.run(), null, Math.max(1, delayTicks));
    }

    /** Removes an entity on the thread that owns it. */
    public void remove(Entity entity) {
        if (!plugin.isEnabled() || Bukkit.isOwnedByCurrentRegion(entity)) {
            entity.remove();
        } else {
            entity.getScheduler().run(plugin, t -> entity.remove(), null);
        }
    }
}
