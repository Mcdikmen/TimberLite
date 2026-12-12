package dev.timberlite.tree;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Immutable block coordinate. */
public record BlockPos(int x, int y, int z) {

    public static BlockPos of(Block block) {
        return new BlockPos(block.getX(), block.getY(), block.getZ());
    }

    public BlockPos offset(int dx, int dy, int dz) {
        return new BlockPos(x + dx, y + dy, z + dz);
    }

    /** Packs the position into a single long (26 bits x, 26 bits z, 12 bits y). */
    public long pack() {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    public Block block(World world) {
        return world.getBlockAt(x, y, z);
    }

    /** Location of the block's minimum corner. */
    public Location location(World world) {
        return new Location(world, x, y, z);
    }

    /** Location of the block's center. */
    public Location center(World world) {
        return new Location(world, x + 0.5, y + 0.5, z + 0.5);
    }
}
