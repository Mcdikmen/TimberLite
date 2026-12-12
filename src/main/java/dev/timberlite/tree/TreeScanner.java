package dev.timberlite.tree;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;

/**
 * Finds the tree a log belongs to.
 *
 * <p>Phase 1 walks connected logs of the same species (breadth first, within the configured limits).
 * Phase 2 collects the natural leaves around them, up to the vanilla leaf distance of 6.
 * A tree must have enough natural leaves, which keeps player builds safe.
 */
public final class TreeScanner {

    private static final int LEAF_DISTANCE = 6;
    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int[][] ALL_NEIGHBOURS;

    static {
        List<int[]> dirs = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        dirs.add(new int[]{dx, dy, dz});
                    }
                }
            }
        }
        ALL_NEIGHBOURS = dirs.toArray(int[][]::new);
    }

    public ScanResult scan(BlockView view, BlockPos origin, ScanSettings s) {
        Material originType = view.type(origin.x(), origin.y(), origin.z());
        TreeSpecies species = TreeSpecies.fromLog(originType, s);
        if (species == null) {
            return ScanResult.fail(ScanResult.Status.NOT_A_LOG, null);
        }
        if (s.trackPlacedLogs() && view.isPlaced(origin.x(), origin.y(), origin.z())) {
            return ScanResult.fail(ScanResult.Status.PLACED, species);
        }
        if (s.onlyFromBase() && species.isLog(view.type(origin.x(), origin.y() - 1, origin.z()), s)) {
            return ScanResult.fail(ScanResult.Status.NOT_BASE, species);
        }

        // Phase 1: logs
        int[][] dirs = s.diagonalSearch() ? ALL_NEIGHBOURS : FACES;
        List<BlockPos> logs = new ArrayList<>();
        Set<Long> logSet = new HashSet<>();
        Set<Long> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        logs.add(origin);
        logSet.add(origin.pack());
        visited.add(origin.pack());
        queue.add(origin);

        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (int[] d : dirs) {
                BlockPos n = p.offset(d[0], d[1], d[2]);
                if (Math.abs(n.x() - origin.x()) > s.maxRadius()
                        || Math.abs(n.z() - origin.z()) > s.maxRadius()
                        || n.y() - origin.y() > s.maxHeight()) {
                    continue;
                }
                if (!visited.add(n.pack())) {
                    continue;
                }
                Material type = view.type(n.x(), n.y(), n.z());
                if (!species.isLog(type, s)) {
                    continue;
                }
                // Never go below the broken log, except through mangrove roots.
                if (n.y() < origin.y() && !species.isRoot(type)) {
                    continue;
                }
                if (s.trackPlacedLogs() && view.isPlaced(n.x(), n.y(), n.z())) {
                    return ScanResult.fail(ScanResult.Status.PLACED, species);
                }
                logs.add(n);
                logSet.add(n.pack());
                if (logs.size() > s.maxLogs()) {
                    return ScanResult.fail(ScanResult.Status.TOO_BIG, species);
                }
                queue.add(n);
            }
        }

        // Phase 2: natural leaves
        List<BlockPos> leaves = new ArrayList<>();
        Set<Long> seen = new HashSet<>(logSet);
        ArrayDeque<BlockPos> leafQueue = new ArrayDeque<>();
        ArrayDeque<Integer> depthQueue = new ArrayDeque<>();
        outer:
        for (BlockPos log : logs) {
            for (int[] d : FACES) {
                BlockPos n = log.offset(d[0], d[1], d[2]);
                if (seen.add(n.pack()) && isNaturalLeaf(view, species, n)) {
                    leaves.add(n);
                    if (leaves.size() >= s.maxLeaves()) {
                        break outer;
                    }
                    leafQueue.add(n);
                    depthQueue.add(1);
                }
            }
        }
        while (!leafQueue.isEmpty() && leaves.size() < s.maxLeaves()) {
            BlockPos p = leafQueue.poll();
            int depth = depthQueue.poll();
            if (depth >= LEAF_DISTANCE) {
                continue;
            }
            for (int[] d : FACES) {
                BlockPos n = p.offset(d[0], d[1], d[2]);
                if (seen.add(n.pack()) && isNaturalLeaf(view, species, n)) {
                    leaves.add(n);
                    if (leaves.size() >= s.maxLeaves()) {
                        break;
                    }
                    leafQueue.add(n);
                    depthQueue.add(depth + 1);
                }
            }
        }

        if (leaves.size() < s.minNaturalLeaves()) {
            return ScanResult.fail(ScanResult.Status.NOT_NATURAL, species);
        }

        logs.sort(Comparator.comparingInt(BlockPos::y));
        List<BlockPos> base = findBase(view, species, logs);
        return ScanResult.ok(new Tree(species, origin, List.copyOf(logs), List.copyOf(leaves), base, leaves.size()));
    }

    private static boolean isNaturalLeaf(BlockView view, TreeSpecies species, BlockPos p) {
        return species.isLeaf(view.type(p.x(), p.y(), p.z())) && !view.isPersistentLeaf(p.x(), p.y(), p.z());
    }

    /** The lowest trunk logs that are not roots. */
    private static List<BlockPos> findBase(BlockView view, TreeSpecies species, List<BlockPos> sortedLogs) {
        int minY = Integer.MAX_VALUE;
        for (BlockPos log : sortedLogs) {
            if (!species.isRoot(view.type(log.x(), log.y(), log.z()))) {
                minY = Math.min(minY, log.y());
            }
        }
        List<BlockPos> base = new ArrayList<>();
        for (BlockPos log : sortedLogs) {
            if (log.y() == minY && !species.isRoot(view.type(log.x(), log.y(), log.z()))) {
                base.add(log);
            }
        }
        return List.copyOf(base);
    }
}
