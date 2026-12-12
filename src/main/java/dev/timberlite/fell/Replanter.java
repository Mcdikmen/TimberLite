package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.ReplantSource;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.tree.BlockPos;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Plants saplings on the stump after a tree is felled. */
public final class Replanter {

    private final TimberLitePlugin plugin;

    public Replanter(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    public void schedule(FellContext ctx) {
        PluginConfig.Replant cfg = plugin.settings().replant();
        Material sapling = ctx.tree().species().sapling();
        if (!cfg.enabled() || sapling == null || ctx.tree().base().isEmpty()) {
            return;
        }
        plugin.scheduling().runAt(ctx.tree().base().getFirst().center(ctx.world()), cfg.delay(), () -> plant(ctx, sapling, cfg));
    }

    private void plant(FellContext ctx, Material sapling, PluginConfig.Replant cfg) {
        BlockData data = sapling.createBlockData();
        List<Block> targets = new ArrayList<>();
        for (BlockPos pos : ctx.tree().base()) {
            Block block = pos.block(ctx.world());
            if (block.getType().isAir() && (!cfg.requireValidSoil() || block.canPlace(data))) {
                targets.add(block);
            }
        }
        if (targets.isEmpty()) {
            return;
        }
        if (cfg.source() == ReplantSource.INVENTORY) {
            Player player = ctx.player();
            ItemStack cost = new ItemStack(sapling, targets.size());
            if (!player.isOnline() || !player.getInventory().containsAtLeast(new ItemStack(sapling), targets.size())) {
                return;
            }
            player.getInventory().removeItem(cost);
        }
        for (Block block : targets) {
            block.setBlockData(data);
        }
    }
}
