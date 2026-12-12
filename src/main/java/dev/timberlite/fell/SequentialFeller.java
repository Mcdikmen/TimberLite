package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.SequentialOrder;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.util.Effects;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

/** Breaks logs one step at a time, top-down or bottom-up. */
public final class SequentialFeller implements Feller {

    private final TimberLitePlugin plugin;

    public SequentialFeller(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void fell(FellContext ctx, Runnable done) {
        PluginConfig.Felling cfg = plugin.settings().felling();
        List<BlockPos> order = new ArrayList<>(ctx.logs()); // logs are sorted bottom to top
        if (cfg.sequentialOrder() == SequentialOrder.TOP_DOWN) {
            Collections.reverse(order);
        }
        Iterator<BlockPos> it = order.iterator();
        plugin.scheduling().repeatAt(ctx.tree().origin().center(ctx.world()), 1, cfg.sequentialInterval(), task -> {
            for (int i = 0; i < cfg.sequentialPerStep() && it.hasNext(); i++) {
                BlockPos pos = it.next();
                Block block = pos.block(ctx.world());
                if (!ctx.tree().species().isLog(block.getType(), plugin.settings().detection())) {
                    i--; // skip without spending the step
                    continue;
                }
                BlockData data = block.getBlockData();
                plugin.drops().give(ctx.player(), pos.center(ctx.world()),
                        plugin.drops().breakBlock(block, ctx.tool(), ctx.player()));
                Effects.particles(cfg, pos.center(ctx.world()), data);
                if (cfg.soundEnabled()) {
                    cfg.fallSound().play(pos.center(ctx.world()));
                }
            }
            if (!it.hasNext()) {
                task.cancel();
                done.run();
            }
        });
    }
}
