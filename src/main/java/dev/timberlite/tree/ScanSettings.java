package dev.timberlite.tree;

/** Tree detection limits and switches (config section {@code detection}). */
public record ScanSettings(
        int maxLogs,
        int maxLeaves,
        int maxRadius,
        int maxHeight,
        int minNaturalLeaves,
        boolean diagonalSearch,
        boolean includeWoodBlocks,
        boolean includeMangroveRoots,
        boolean includeNetherTrees,
        boolean includeHugeMushrooms,
        boolean trackPlacedLogs,
        boolean onlyFromBase
) {

    public static ScanSettings defaults() {
        return new ScanSettings(256, 1024, 12, 64, 4, true, true, true, true, true, true, false);
    }
}
