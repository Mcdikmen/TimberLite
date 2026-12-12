package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.tree.TreeSpecies;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.event.block.LeavesDecayEvent;

/** Handles the leaves of a felled tree according to {@code leaves.mode}. */
public final class LeafHandler {

    /** Leaves at this distance (or more) from any log decay in vanilla. */
    private static final int DECAY_DISTANCE = 7;

    private final TimberLitePlugin plugin;

    public LeafHandler(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    public void handle(FellContext ctx) {
        PluginConfig.Leaves cfg = plugin.settings().leaves();
        List<BlockPos> leaves = ctx.tree().leaves();
        if (leaves.isEmpty()) {
            return;
        }
        switch (cfg.mode()) {
            case NONE -> {
            }
            case BREAK -> breakAll(ctx, leaves);
            case FAST_DECAY -> fastDecay(ctx, leaves, cfg);
        }
    }

    private void breakAll(FellContext ctx, List<BlockPos> leaves) {
        World world = ctx.world();
        TreeSpecies species = ctx.tree().species();
        for (BlockPos pos : leaves) {
            if (!plugin.scheduling().isOwned(world, pos.x() >> 4, pos.z() >> 4)) {
                continue;
            }
            Block block = pos.block(world);
            if (species.isLeaf(block.getType()) && !isPersistent(block)) {
                plugin.drops().give(ctx.player(), pos.center(world), plugin.drops().breakBlock(block, ctx.tool(), ctx.player()));
            }
        }
    }

    /** Spreads natural decay of the remaining leaves over a random delay. */
    private void fastDecay(FellContext ctx, List<BlockPos> leaves, PluginConfig.Leaves cfg) {
        World world = ctx.world();
        TreeSpecies species = ctx.tree().species();
        List<BlockPos> queue = new ArrayList<>(leaves);
        Collections.shuffle(queue);
        int[] delays = new int[queue.size()];
        for (int i = 0; i < delays.length; i++) {
            delays[i] = ThreadLocalRandom.current().nextInt(cfg.minDelay(), cfg.maxDelay() + 1);
        }
        int[] tick = {0};
        plugin.scheduling().repeatAt(ctx.tree().origin().center(world), 1, 1, task -> {
            tick[0]++;
            boolean remaining = false;
            for (int i = 0; i < queue.size(); i++) {
                BlockPos pos = queue.get(i);
                if (pos == null) {
                    continue;
                }
                if (delays[i] > tick[0]) {
                    remaining = true;
                    continue;
                }
                queue.set(i, null);
                if (!plugin.scheduling().isOwned(world, pos.x() >> 4, pos.z() >> 4)
                        || !world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)) {
                    continue;
                }
                Block block = pos.block(world);
                if (!species.isLeaf(block.getType())) {
                    continue;
                }
                // Non-leaves blocks (wart blocks, mushroom caps) have no distance: break them directly.
                if (block.getBlockData() instanceof Leaves data) {
                    if (data.isPersistent() || data.getDistance() < DECAY_DISTANCE) {
                        continue;
                    }
                }
                LeavesDecayEvent decay = new LeavesDecayEvent(block);
                Bukkit.getPluginManager().callEvent(decay);
                if (!decay.isCancelled()) {
                    // Silent, like vanilla leaf decay; drops (saplings, apples) follow the loot table.
                    block.breakNaturally();
                }
            }
            if (!remaining) {
                task.cancel();
            }
        });
    }

    private static boolean isPersistent(Block block) {
        return block.getBlockData() instanceof Leaves leaves && leaves.isPersistent();
    }
}
