package dev.timberlite.tree;

import org.jetbrains.annotations.Nullable;

/** Outcome of a tree scan. {@link #tree()} is only set when the status is {@link Status#OK}. */
public record ScanResult(Status status, @Nullable TreeSpecies species, @Nullable Tree tree) {

    public enum Status { OK, NOT_A_LOG, PLACED, TOO_BIG, NOT_NATURAL, NOT_BASE }

    public static ScanResult fail(Status status, @Nullable TreeSpecies species) {
        return new ScanResult(status, species, null);
    }

    public static ScanResult ok(Tree tree) {
        return new ScanResult(Status.OK, tree.species(), tree);
    }

    public boolean isOk() {
        return status == Status.OK;
    }
}
