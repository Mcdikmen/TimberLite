package dev.timberlite.config;

/** Enum options used in config.yml. */
public final class Options {

    private Options() {
    }

    public enum ActivationMode { ALWAYS, SNEAK, STAND }

    public enum FellMode { INSTANT, SEQUENTIAL, ANIMATED }

    public enum SequentialOrder { TOP_DOWN, BOTTOM_UP }

    public enum Easing {
        LINEAR, EASE_IN, EASE_IN_OUT;

        public double apply(double t) {
            return switch (this) {
                case LINEAR -> t;
                case EASE_IN -> t * t * t;
                case EASE_IN_OUT -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
            };
        }
    }

    public enum FallDirection { AWAY_FROM_PLAYER, TOWARDS_PLAYER, RANDOM }

    public enum DropLocation { LANDING, BASE }

    public enum PreviewMode { ALWAYS, SNEAK, OFF }

    public enum ProgressDisplay { ACTION_BAR, BOSS_BAR, NONE }

    public enum LeavesMode { NONE, FAST_DECAY, BREAK }

    public enum ReplantSource { FREE, INVENTORY }

    public enum Overflow { DROP, DELETE }

    public enum WorldListMode { BLACKLIST, WHITELIST }
}
