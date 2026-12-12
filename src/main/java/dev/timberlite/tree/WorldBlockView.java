package dev.timberlite.tree;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import dev.timberlite.util.Scheduling;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;

/**
 * {@link BlockView} backed by a live world. Positions in unloaded chunks, or (on Folia) in chunks
 * owned by another region thread, read as air so a scan never loads chunks or crosses threads.
 */
public final class WorldBlockView implements BlockView {

    private final World world;
    private final PlacedBlockTracker tracker;
    private final Scheduling scheduling;
    private final Map<Long, Set<Long>> placedCache = new HashMap<>();

    public WorldBlockView(World world, PlacedBlockTracker tracker, Scheduling scheduling) {
        this.scheduling = scheduling;
        this.world = world;
        this.tracker = tracker;
    }

    private boolean readable(int x, int y, int z) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return false;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        return world.isChunkLoaded(cx, cz) && scheduling.isOwned(world, cx, cz);
    }

    @Override
    public Material type(int x, int y, int z) {
        return readable(x, y, z) ? world.getType(x, y, z) : Material.AIR;
    }

    @Override
    public boolean isPersistentLeaf(int x, int y, int z) {
        if (!readable(x, y, z)) {
            return false;
        }
        BlockData data = world.getBlockData(x, y, z);
        return data instanceof Leaves leaves && leaves.isPersistent();
    }

    @Override
    public boolean isPlaced(int x, int y, int z) {
        return readable(x, y, z) && tracker.isPlaced(world, x, y, z, placedCache);
    }
}
