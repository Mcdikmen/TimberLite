package dev.timberlite.tree;

import org.bukkit.Material;

/** Read-only access to blocks, so the scanner can be tested without a server. */
public interface BlockView {

    /** The block type, or {@link Material#AIR} if the position cannot be read safely. */
    Material type(int x, int y, int z);

    /** True if the block is a leaves block marked as persistent (placed by a player). */
    boolean isPersistentLeaf(int x, int y, int z);

    /** True if the block was placed by a player (placed-log tracking). */
    boolean isPlaced(int x, int y, int z);
}
