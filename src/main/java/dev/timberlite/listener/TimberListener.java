package dev.timberlite.listener;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.tree.TreeSpecies;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class TimberListener implements Listener {

    private final TimberLitePlugin plugin;

    public TimberListener(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    /** HIGH so protection plugins (which mostly run earlier) have already decided. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        plugin.fellService().onBreak(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakMonitor(BlockBreakEvent event) {
        if (plugin.settings().detection().trackPlacedLogs() && TreeSpecies.isAnyLog(event.getBlock().getType())) {
            plugin.placedTracker().unmark(event.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.settings().detection().trackPlacedLogs() && TreeSpecies.isAnyLog(event.getBlockPlaced().getType())) {
            plugin.placedTracker().mark(event.getBlockPlaced());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.preview().start(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.preview().stop(event.getPlayer());
        plugin.fellService().forget(event.getPlayer());
    }
}
