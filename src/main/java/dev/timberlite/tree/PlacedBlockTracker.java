package dev.timberlite.tree;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Remembers logs placed by players in the chunk's persistent data container,
 * so they survive restarts without a database.
 */
public final class PlacedBlockTracker {

    private final NamespacedKey key;

    public PlacedBlockTracker(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "placed_logs");
    }

    public void mark(Block block) {
        Chunk chunk = block.getChunk();
        Set<Long> set = read(chunk);
        if (set.add(local(block.getX(), block.getY(), block.getZ()))) {
            write(chunk, set);
        }
    }

    public void unmark(Block block) {
        Chunk chunk = block.getChunk();
        Set<Long> set = read(chunk);
        if (set.remove(local(block.getX(), block.getY(), block.getZ()))) {
            write(chunk, set);
        }
    }

    /** Checks a position, caching each chunk's data in {@code cache} for the duration of one scan. */
    public boolean isPlaced(World world, int x, int y, int z, Map<Long, Set<Long>> cache) {
        int cx = x >> 4;
        int cz = z >> 4;
        long chunkKey = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
        Set<Long> set = cache.computeIfAbsent(chunkKey, k -> read(world.getChunkAt(cx, cz)));
        return set.contains(local(x, y, z));
    }

    private Set<Long> read(Chunk chunk) {
        long[] data = chunk.getPersistentDataContainer().get(key, PersistentDataType.LONG_ARRAY);
        Set<Long> set = new HashSet<>();
        if (data != null) {
            for (long l : data) {
                set.add(l);
            }
        }
        return set;
    }

    private void write(Chunk chunk, Set<Long> set) {
        PersistentDataContainer pdc = chunk.getPersistentDataContainer();
        if (set.isEmpty()) {
            pdc.remove(key);
            return;
        }
        long[] data = new long[set.size()];
        int i = 0;
        for (long l : set) {
            data[i++] = l;
        }
        pdc.set(key, PersistentDataType.LONG_ARRAY, data);
    }

    private static long local(int x, int y, int z) {
        return ((long) (y + 4096) << 8) | ((long) (x & 15) << 4) | (z & 15);
    }
}
