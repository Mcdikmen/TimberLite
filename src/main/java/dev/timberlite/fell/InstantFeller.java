package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.util.Effects;
import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;

/** Breaks every log in the same tick. */
public final class InstantFeller implements Feller {

    private final TimberLitePlugin plugin;

    public InstantFeller(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void fell(FellContext ctx, Runnable done) {
        for (BlockPos pos : ctx.logs()) {
            Block block = pos.block(ctx.world());
            if (!ctx.tree().species().isLog(block.getType(), plugin.settings().detection())) {
                continue;
            }
            BlockData data = block.getBlockData();
            List<ItemStack> drops = plugin.drops().breakBlock(block, ctx.tool(), ctx.player());
            plugin.drops().give(ctx.player(), pos.center(ctx.world()), drops);
            Effects.particles(plugin.settings().felling(), pos.center(ctx.world()), data);
        }
        done.run();
    }
}
