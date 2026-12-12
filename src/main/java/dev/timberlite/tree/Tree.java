package dev.timberlite.tree;

import java.util.List;

/**
 * A detected tree.
 *
 * @param species       tree type
 * @param origin        the log the player broke
 * @param logs          every trunk block including the origin, sorted bottom to top
 * @param leaves        natural leaves belonging to the tree
 * @param base          the lowest non-root logs (where saplings are replanted)
 * @param naturalLeaves number of natural leaves found
 */
public record Tree(TreeSpecies species, BlockPos origin, List<BlockPos> logs, List<BlockPos> leaves,
                   List<BlockPos> base, int naturalLeaves) {

    public int size() {
        return logs.size();
    }
}
