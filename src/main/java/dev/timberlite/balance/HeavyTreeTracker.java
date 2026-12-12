package dev.timberlite.balance;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.tree.Tree;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** Tracks the "chopping" progress of heavy trees that need several hits. */
public final class HeavyTreeTracker {

    private record Progress(UUID world, BlockPos key, int hits, long lastHit) {}

    private final TimberLitePlugin plugin;
    private final Map<UUID, Progress> progress = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> bars = new ConcurrentHashMap<>();

    public HeavyTreeTracker(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Hits needed to fell the tree, or 1 if it is not heavy. */
    public int hitsNeeded(Tree tree) {
        PluginConfig.Balance b = plugin.settings().balance();
        return b.heavyEnabled() ? Math.max(1, (int) Math.ceil(tree.size() / (double) b.logsPerHit())) : 1;
    }

    /**
     * Registers a hit.
     *
     * @return true if this hit completes the chopping and the tree should fall
     */
    public boolean hit(Player player, Tree tree, int needed) {
        PluginConfig.Balance b = plugin.settings().balance();
        long now = System.currentTimeMillis();
        long resetMillis = b.resetSeconds() * 1000L;
        BlockPos key = tree.base().isEmpty() ? tree.logs().getFirst() : tree.base().getFirst();
        UUID world = player.getWorld().getUID();

        Progress previous = progress.get(player.getUniqueId());
        int hits = previous != null && previous.key().equals(key) && previous.world().equals(world)
                && now - previous.lastHit() <= resetMillis ? previous.hits() + 1 : 1;

        if (hits >= needed) {
            clear(player);
            return true;
        }
        progress.put(player.getUniqueId(), new Progress(world, key, hits, now));
        show(player, hits / (double) needed, b);
        return false;
    }

    private void show(Player player, double ratio, PluginConfig.Balance b) {
        String percent = String.valueOf((int) Math.round(ratio * 100));
        switch (b.progressDisplay()) {
            case ACTION_BAR -> {
                int filled = (int) Math.round(ratio * b.barLength());
                Component filledPart = plugin.messages().component(player, "heavy-bar-filled");
                Component emptyPart = plugin.messages().component(player, "heavy-bar-empty");
                Component bar = Component.empty();
                for (int i = 0; i < b.barLength(); i++) {
                    bar = bar.append(i < filled ? filledPart : emptyPart);
                }
                plugin.messages().actionBar(player, plugin.messages().component(player, "heavy-progress",
                        Placeholder.component("bar", bar), Placeholder.unparsed("percent", percent)));
            }
            case BOSS_BAR -> {
                Component name = plugin.messages().component(player, "heavy-bossbar", Placeholder.unparsed("percent", percent));
                BossBar bar = bars.computeIfAbsent(player.getUniqueId(),
                        id -> BossBar.bossBar(name, 0f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10));
                bar.name(name);
                bar.progress((float) Math.clamp(ratio, 0.0, 1.0));
                plugin.messages().showBossBar(player, bar);
                long hitTime = progress.get(player.getUniqueId()).lastHit();
                plugin.scheduling().runFor(player, b.resetSeconds() * 20L + 1, () -> {
                    Progress current = progress.get(player.getUniqueId());
                    if (current == null || current.lastHit() == hitTime) {
                        clear(player);
                    }
                });
            }
            case NONE -> {
            }
        }
    }

    public void clear(Player player) {
        progress.remove(player.getUniqueId());
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) {
            plugin.messages().hideBossBar(player, bar);
        }
    }
}
