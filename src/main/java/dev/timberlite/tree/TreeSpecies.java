package dev.timberlite.tree;

import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import static org.bukkit.Material.*;

/** Every tree type TimberLite understands. */
public enum TreeSpecies {
    OAK(Kind.OVERWORLD, set(OAK_LOG), set(OAK_WOOD), set(), set(OAK_LEAVES, AZALEA_LEAVES, FLOWERING_AZALEA_LEAVES), OAK_SAPLING),
    SPRUCE(Kind.OVERWORLD, set(SPRUCE_LOG), set(SPRUCE_WOOD), set(), set(SPRUCE_LEAVES), SPRUCE_SAPLING),
    BIRCH(Kind.OVERWORLD, set(BIRCH_LOG), set(BIRCH_WOOD), set(), set(BIRCH_LEAVES), BIRCH_SAPLING),
    JUNGLE(Kind.OVERWORLD, set(JUNGLE_LOG), set(JUNGLE_WOOD), set(), set(JUNGLE_LEAVES), JUNGLE_SAPLING),
    ACACIA(Kind.OVERWORLD, set(ACACIA_LOG), set(ACACIA_WOOD), set(), set(ACACIA_LEAVES), ACACIA_SAPLING),
    DARK_OAK(Kind.OVERWORLD, set(DARK_OAK_LOG), set(DARK_OAK_WOOD), set(), set(DARK_OAK_LEAVES), DARK_OAK_SAPLING),
    MANGROVE(Kind.OVERWORLD, set(MANGROVE_LOG), set(MANGROVE_WOOD), set(MANGROVE_ROOTS), set(MANGROVE_LEAVES), MANGROVE_PROPAGULE),
    CHERRY(Kind.OVERWORLD, set(CHERRY_LOG), set(CHERRY_WOOD), set(), set(CHERRY_LEAVES), CHERRY_SAPLING),
    // Pale oak was added in 1.21.4, so it is looked up by name and stays empty on older servers.
    PALE_OAK(Kind.OVERWORLD, set(named("PALE_OAK_LOG")), set(named("PALE_OAK_WOOD")), set(),
            set(named("PALE_OAK_LEAVES")), named("PALE_OAK_SAPLING")),
    CRIMSON(Kind.NETHER, set(CRIMSON_STEM), set(CRIMSON_HYPHAE), set(), set(NETHER_WART_BLOCK, SHROOMLIGHT), CRIMSON_FUNGUS),
    WARPED(Kind.NETHER, set(WARPED_STEM), set(WARPED_HYPHAE), set(), set(WARPED_WART_BLOCK, SHROOMLIGHT), WARPED_FUNGUS),
    HUGE_MUSHROOM(Kind.MUSHROOM, set(MUSHROOM_STEM), set(), set(), set(RED_MUSHROOM_BLOCK, BROWN_MUSHROOM_BLOCK), null);

    public enum Kind { OVERWORLD, NETHER, MUSHROOM }

    private final Kind kind;
    private final Set<Material> logs;
    private final Set<Material> woods;
    private final Set<Material> roots;
    private final Set<Material> leaves;
    private final @Nullable Material sapling;

    TreeSpecies(Kind kind, Set<Material> logs, Set<Material> woods, Set<Material> roots,
                Set<Material> leaves, @Nullable Material sapling) {
        this.kind = kind;
        this.logs = logs;
        this.woods = woods;
        this.roots = roots;
        this.leaves = leaves;
        this.sapling = sapling;
    }

    public Kind kind() {
        return kind;
    }

    public @Nullable Material sapling() {
        return sapling;
    }

    public boolean isEnabled(ScanSettings s) {
        return switch (kind) {
            case OVERWORLD -> true;
            case NETHER -> s.includeNetherTrees();
            case MUSHROOM -> s.includeHugeMushrooms();
        };
    }

    /** True if the material is a trunk block of this species under the given settings. */
    public boolean isLog(Material m, ScanSettings s) {
        return logs.contains(m)
                || (s.includeWoodBlocks() && woods.contains(m))
                || (s.includeMangroveRoots() && roots.contains(m));
    }

    public boolean isRoot(Material m) {
        return roots.contains(m);
    }

    public boolean isLeaf(Material m) {
        return leaves.contains(m);
    }

    /** The species whose trunk the material belongs to, or null. */
    public static @Nullable TreeSpecies fromLog(Material m, ScanSettings s) {
        for (TreeSpecies species : values()) {
            if (species.isEnabled(s) && species.isLog(m, s)) {
                return species;
            }
        }
        return null;
    }

    /** True if the material is a log of any species, ignoring settings (used for placed-log tracking). */
    public static boolean isAnyLog(Material m) {
        for (TreeSpecies species : values()) {
            if (species.logs.contains(m) || species.woods.contains(m) || species.roots.contains(m)) {
                return true;
            }
        }
        return false;
    }

    /** Null entries (materials missing on this server version) are skipped. */
    private static Set<Material> set(@Nullable Material... materials) {
        EnumSet<Material> set = EnumSet.noneOf(Material.class);
        for (Material material : materials) {
            if (material != null) {
                set.add(material);
            }
        }
        return set;
    }

    /** A material that only exists on newer server versions, or null. */
    private static @Nullable Material named(String name) {
        return Material.getMaterial(name);
    }
}
