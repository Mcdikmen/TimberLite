package dev.timberlite.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class TreeScannerTest {

    /** In-memory world for tests. */
    private static final class FakeWorld implements BlockView {
        final Map<BlockPos, Material> blocks = new HashMap<>();
        final Set<BlockPos> persistentLeaves = new HashSet<>();
        final Set<BlockPos> placed = new HashSet<>();

        void set(int x, int y, int z, Material m) {
            blocks.put(new BlockPos(x, y, z), m);
        }

        void column(int x, int z, int fromY, int toY, Material m) {
            for (int y = fromY; y <= toY; y++) {
                set(x, y, z, m);
            }
        }

        /** Fills a box with leaves where there is no other block yet. */
        void canopy(int cx, int cy, int cz, int radius, int height, Material leaves) {
            for (int x = cx - radius; x <= cx + radius; x++) {
                for (int y = cy; y < cy + height; y++) {
                    for (int z = cz - radius; z <= cz + radius; z++) {
                        blocks.putIfAbsent(new BlockPos(x, y, z), leaves);
                    }
                }
            }
        }

        @Override
        public Material type(int x, int y, int z) {
            return blocks.getOrDefault(new BlockPos(x, y, z), Material.AIR);
        }

        @Override
        public boolean isPersistentLeaf(int x, int y, int z) {
            return persistentLeaves.contains(new BlockPos(x, y, z));
        }

        @Override
        public boolean isPlaced(int x, int y, int z) {
            return placed.contains(new BlockPos(x, y, z));
        }
    }

    private final TreeScanner scanner = new TreeScanner();
    private final ScanSettings settings = ScanSettings.defaults();

    private static FakeWorld oakTree() {
        FakeWorld world = new FakeWorld();
        world.column(0, 0, 0, 5, Material.OAK_LOG);
        world.canopy(0, 3, 0, 2, 4, Material.OAK_LEAVES);
        return world;
    }

    @Test
    void detectsSimpleOak() {
        ScanResult result = scanner.scan(oakTree(), new BlockPos(0, 0, 0), settings);

        assertTrue(result.isOk());
        Tree tree = result.tree();
        assertNotNull(tree);
        assertEquals(TreeSpecies.OAK, tree.species());
        assertEquals(6, tree.size());
        assertEquals(new BlockPos(0, 0, 0), tree.logs().getFirst(), "logs are sorted bottom to top");
        assertEquals(1, tree.base().size());
        assertTrue(tree.leaves().size() >= settings.minNaturalLeaves());
    }

    @Test
    void breakingMiddleLogKeepsStump() {
        ScanResult result = scanner.scan(oakTree(), new BlockPos(0, 2, 0), settings);

        assertTrue(result.isOk());
        assertEquals(4, result.tree().size(), "logs below the broken one are not part of the fell");
    }

    @Test
    void logHouseWithoutLeavesIsNotATree() {
        FakeWorld world = new FakeWorld();
        for (int x = 0; x < 5; x++) {
            world.column(x, 0, 0, 3, Material.SPRUCE_LOG);
        }

        assertEquals(ScanResult.Status.NOT_NATURAL, scanner.scan(world, new BlockPos(0, 0, 0), settings).status());
    }

    @Test
    void persistentLeavesDoNotCountAsNatural() {
        FakeWorld world = oakTree();
        world.blocks.forEach((pos, m) -> {
            if (m == Material.OAK_LEAVES) {
                world.persistentLeaves.add(pos);
            }
        });

        assertEquals(ScanResult.Status.NOT_NATURAL, scanner.scan(world, new BlockPos(0, 0, 0), settings).status());
    }

    @Test
    void placedLogAbortsTheScan() {
        FakeWorld world = oakTree();
        world.placed.add(new BlockPos(0, 4, 0));

        assertEquals(ScanResult.Status.PLACED, scanner.scan(world, new BlockPos(0, 0, 0), settings).status());
    }

    @Test
    void tooManyLogsIsRejected() {
        FakeWorld world = new FakeWorld();
        world.column(0, 0, 0, 40, Material.OAK_LOG);
        world.canopy(0, 38, 0, 2, 3, Material.OAK_LEAVES);
        ScanSettings small = new ScanSettings(20, 1024, 12, 64, 4, true, true, true, true, true, true, false);

        assertEquals(ScanResult.Status.TOO_BIG, scanner.scan(world, new BlockPos(0, 0, 0), small).status());
    }

    @Test
    void acaciaDiagonalBranchIsFollowed() {
        FakeWorld world = new FakeWorld();
        world.column(0, 0, 0, 3, Material.ACACIA_LOG);
        world.set(1, 4, 1, Material.ACACIA_LOG); // diagonal only
        world.set(2, 5, 2, Material.ACACIA_LOG);
        world.canopy(2, 6, 2, 2, 1, Material.ACACIA_LEAVES);

        ScanResult result = scanner.scan(world, new BlockPos(0, 0, 0), settings);
        assertTrue(result.isOk());
        assertEquals(6, result.tree().size());
    }

    @Test
    void doesNotMixSpecies() {
        FakeWorld world = oakTree();
        world.column(1, 0, 0, 5, Material.BIRCH_LOG);

        ScanResult result = scanner.scan(world, new BlockPos(0, 0, 0), settings);
        assertTrue(result.isOk());
        assertEquals(6, result.tree().size(), "the birch next to the oak is not felled");
    }

    @Test
    void darkOakHasFourBaseLogs() {
        FakeWorld world = new FakeWorld();
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                world.column(x, z, 0, 6, Material.DARK_OAK_LOG);
            }
        }
        world.canopy(0, 5, 0, 3, 3, Material.DARK_OAK_LEAVES);

        ScanResult result = scanner.scan(world, new BlockPos(0, 0, 0), settings);
        assertTrue(result.isOk());
        assertEquals(28, result.tree().size());
        assertEquals(4, result.tree().base().size());
    }

    @Test
    void crimsonFungusUsesWartBlocksAsLeaves() {
        FakeWorld world = new FakeWorld();
        world.column(0, 0, 0, 5, Material.CRIMSON_STEM);
        world.canopy(0, 4, 0, 2, 3, Material.NETHER_WART_BLOCK);

        ScanResult result = scanner.scan(world, new BlockPos(0, 0, 0), settings);
        assertTrue(result.isOk());
        assertEquals(TreeSpecies.CRIMSON, result.species());
    }

    @Test
    void netherTreesCanBeDisabled() {
        FakeWorld world = new FakeWorld();
        world.column(0, 0, 0, 5, Material.CRIMSON_STEM);
        world.canopy(0, 4, 0, 2, 3, Material.NETHER_WART_BLOCK);
        ScanSettings noNether = new ScanSettings(256, 1024, 12, 64, 4, true, true, true, false, true, true, false);

        assertEquals(ScanResult.Status.NOT_A_LOG, scanner.scan(world, new BlockPos(0, 0, 0), noNether).status());
    }

    @Test
    void onlyFromBaseRejectsUpperLogs() {
        ScanSettings fromBase = new ScanSettings(256, 1024, 12, 64, 4, true, true, true, true, true, true, true);

        assertEquals(ScanResult.Status.NOT_BASE, scanner.scan(oakTree(), new BlockPos(0, 2, 0), fromBase).status());
        assertTrue(scanner.scan(oakTree(), new BlockPos(0, 0, 0), fromBase).isOk());
    }

    @Test
    void nonLogIsIgnored() {
        assertEquals(ScanResult.Status.NOT_A_LOG, scanner.scan(oakTree(), new BlockPos(5, 0, 5), settings).status());
    }
}
