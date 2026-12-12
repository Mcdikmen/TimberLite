package dev.timberlite.util.folia;

import dev.timberlite.util.Scheduling;
import dev.timberlite.util.TaskHandle;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/** Folia: tasks run on the region thread that owns the location or entity. Loaded only on Folia. */
public final class FoliaScheduling implements Scheduling {

    private final Plugin plugin;

    public FoliaScheduling(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void runAt(Location location, long delayTicks, Runnable task) {
        if (delayTicks <= 0) {
            Bukkit.getRegionScheduler().run(plugin, location, t -> task.run());
        } else {
            Bukkit.getRegionScheduler().runDelayed(plugin, location, t -> task.run(), delayTicks);
        }
    }

    @Override
    public TaskHandle repeatAt(Location location, long delayTicks, long periodTicks, Consumer<TaskHandle> task) {
        return Bukkit.getRegionScheduler().runAtFixedRate(plugin, location, t -> task.accept(t::cancel),
                Math.max(1, delayTicks), Math.max(1, periodTicks))::cancel;
    }

    @Override
    public @Nullable TaskHandle repeatFor(Entity entity, long delayTicks, long periodTicks,
                                          Consumer<TaskHandle> task, @Nullable Runnable retired) {
        var scheduled = entity.getScheduler().runAtFixedRate(plugin, t -> task.accept(t::cancel), retired,
                Math.max(1, delayTicks), Math.max(1, periodTicks));
        return scheduled == null ? null : scheduled::cancel;
    }

    @Override
    public void runFor(Entity entity, long delayTicks, Runnable task) {
        entity.getScheduler().runDelayed(plugin, t -> task.run(), null, Math.max(1, delayTicks));
    }

    @Override
    public void remove(Entity entity) {
        if (!plugin.isEnabled() || Bukkit.isOwnedByCurrentRegion(entity)) {
            entity.remove();
        } else {
            entity.getScheduler().run(plugin, t -> entity.remove(), null);
        }
    }

    @Override
    public boolean isOwned(Location location) {
        return Bukkit.isOwnedByCurrentRegion(location);
    }

    @Override
    public boolean isOwned(World world, int chunkX, int chunkZ) {
        return Bukkit.isOwnedByCurrentRegion(world, chunkX, chunkZ);
    }
}
