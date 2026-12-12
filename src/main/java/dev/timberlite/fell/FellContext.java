package dev.timberlite.fell;

import dev.timberlite.tree.BlockPos;
import dev.timberlite.tree.Tree;
import java.util.List;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * Everything a {@link Feller} needs.
 *
 * @param logs      the logs to break, without the origin (vanilla breaks that one)
 * @param tool      snapshot of the axe, used for Fortune / Silk Touch drops
 * @param direction normalized horizontal direction the tree falls to
 */
public record FellContext(Player player, World world, Tree tree, List<BlockPos> logs, ItemStack tool, Vector direction) {
}
