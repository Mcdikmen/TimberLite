package dev.timberlite.config;

import dev.timberlite.config.Options.ActivationMode;
import dev.timberlite.config.Options.DropLocation;
import dev.timberlite.config.Options.Easing;
import dev.timberlite.config.Options.FallDirection;
import dev.timberlite.config.Options.FellMode;
import dev.timberlite.config.Options.LeavesMode;
import dev.timberlite.config.Options.Overflow;
import dev.timberlite.config.Options.PreviewMode;
import dev.timberlite.config.Options.ProgressDisplay;
import dev.timberlite.config.Options.ReplantSource;
import dev.timberlite.config.Options.SequentialOrder;
import dev.timberlite.config.Options.WorldListMode;
import dev.timberlite.tree.ScanSettings;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;

/** Typed, immutable view of config.yml. Invalid values fall back to defaults with a console warning. */
public record PluginConfig(
        General general,
        Activation activation,
        Tools tools,
        ScanSettings detection,
        Felling felling,
        Preview preview,
        Balance balance,
        Leaves leaves,
        Replant replant,
        Drops drops,
        boolean fireBreakEvents
) {

    public record General(String language, boolean perPlayerLocale, String prefix, boolean debug) {}

    public record Activation(ActivationMode mode, boolean defaultEnabled, Set<GameMode> gamemodes,
                             WorldListMode worldMode, Set<String> worlds, int cooldownTicks) {
        public boolean worldAllowed(String world) {
            boolean listed = worlds.contains(world.toLowerCase(Locale.ROOT));
            return worldMode == WorldListMode.WHITELIST ? listed : !listed;
        }
    }

    public record Tools(boolean useAxeTag, Set<Material> extraMaterials) {}

    public record Felling(FellMode mode,
                          int sequentialInterval, int sequentialPerStep, SequentialOrder sequentialOrder,
                          int animDuration, Easing easing, boolean animLeaves, int animMaxBlocks,
                          FallDirection direction, double fallingDamage, DropLocation dropLocation,
                          boolean soundEnabled, SoundSpec fallSound, SoundSpec landSound,
                          boolean particlesEnabled, Particle particle, int particlesPerLog) {}

    public record Preview(boolean enabled, PreviewMode defaultMode, double range, int interval,
                          int cacheSeconds, int maxBlocks, float outlineScale,
                          Color ok, Color heavy, Color blocked) {}

    public record Balance(int durabilityPerLog, boolean respectUnbreaking, boolean preventToolBreak,
                          float exhaustionPerLog, boolean heavyEnabled, int logsPerHit, int resetSeconds,
                          ProgressDisplay progressDisplay, int barLength, SoundSpec hitSound) {}

    public record Leaves(LeavesMode mode, int minDelay, int maxDelay) {}

    public record Replant(boolean enabled, ReplantSource source, int delay, boolean requireValidSoil) {}

    public record Drops(boolean autoPickup, Overflow overflow, boolean respectEnchantments, int experience) {}

    public static PluginConfig load(ConfigurationSection c, Logger log) {
        Reader r = new Reader(c, log);

        General general = new General(
                r.string("general.language", "en").toLowerCase(Locale.ROOT),
                r.bool("general.per-player-locale", false),
                r.string("general.prefix", "<dark_green>[<green>TimberLite</green>]</dark_green> "),
                r.bool("general.debug", false));

        Set<GameMode> gamemodes = EnumSet.noneOf(GameMode.class);
        for (String s : c.getStringList("activation.allowed-gamemodes")) {
            GameMode gm = r.parseEnum(GameMode.class, s, "activation.allowed-gamemodes");
            if (gm != null) {
                gamemodes.add(gm);
            }
        }
        if (!c.isList("activation.allowed-gamemodes")) {
            gamemodes.add(GameMode.SURVIVAL);
            gamemodes.add(GameMode.ADVENTURE);
        }
        Set<String> worlds = new HashSet<>();
        for (String w : c.getStringList("activation.worlds.list")) {
            worlds.add(w.toLowerCase(Locale.ROOT));
        }
        Activation activation = new Activation(
                r.enumValue("activation.mode", ActivationMode.SNEAK),
                r.bool("activation.default-enabled", true),
                gamemodes,
                r.enumValue("activation.worlds.mode", WorldListMode.BLACKLIST),
                worlds,
                r.integer("activation.cooldown-ticks", 0, 0));

        Set<Material> extra = EnumSet.noneOf(Material.class);
        for (String s : c.getStringList("tools.extra-materials")) {
            Material m = Material.matchMaterial(s);
            if (m == null) {
                log.warning("Unknown material in tools.extra-materials: " + s);
            } else {
                extra.add(m);
            }
        }
        Tools tools = new Tools(r.bool("tools.use-axe-tag", true), extra);

        ScanSettings detection = new ScanSettings(
                r.integer("detection.max-logs", 256, 1),
                r.integer("detection.max-leaves", 1024, 0),
                r.integer("detection.max-radius", 12, 1),
                r.integer("detection.max-height", 64, 1),
                r.integer("detection.min-natural-leaves", 4, 0),
                r.bool("detection.diagonal-search", true),
                r.bool("detection.include-wood-blocks", true),
                r.bool("detection.include-mangrove-roots", true),
                r.bool("detection.include-nether-trees", true),
                r.bool("detection.include-huge-mushrooms", true),
                r.bool("detection.track-placed-logs", true),
                r.bool("detection.only-from-base", false));

        Particle particle = r.particle("felling.effects.particles.type", "BLOCK");
        Felling felling = new Felling(
                r.enumValue("felling.mode", FellMode.ANIMATED),
                r.integer("felling.sequential.interval-ticks", 1, 1),
                r.integer("felling.sequential.blocks-per-step", 2, 1),
                r.enumValue("felling.sequential.order", SequentialOrder.TOP_DOWN),
                r.integer("felling.animated.duration-ticks", 25, 4),
                r.enumValue("felling.animated.easing", Easing.EASE_IN),
                r.bool("felling.animated.include-leaves", true),
                r.integer("felling.animated.max-animated-blocks", 400, 1),
                r.enumValue("felling.animated.direction", FallDirection.AWAY_FROM_PLAYER),
                Math.max(0, c.getDouble("felling.animated.falling-damage", 0.0)),
                r.enumValue("felling.animated.drop-location", DropLocation.LANDING),
                r.bool("felling.effects.sound.enabled", true),
                r.sound("felling.effects.sound.fall", "minecraft:block.wood.break", 1f, 0.6f),
                r.sound("felling.effects.sound.land", "minecraft:entity.generic.big_fall", 1f, 0.8f),
                r.bool("felling.effects.particles.enabled", true),
                particle == null ? Particle.BLOCK : particle,
                r.integer("felling.effects.particles.count-per-log", 6, 0));

        Preview preview = new Preview(
                r.bool("preview.enabled", true),
                r.enumValue("preview.default-mode", PreviewMode.SNEAK),
                Math.max(1.0, c.getDouble("preview.range", 6.0)),
                r.integer("preview.update-interval-ticks", 4, 1),
                r.integer("preview.cache-seconds", 2, 0),
                r.integer("preview.max-blocks", 128, 1),
                (float) Math.max(1.0, c.getDouble("preview.outline-scale", 1.002)),
                r.color("preview.colors.ok", "#55FF55"),
                r.color("preview.colors.heavy", "#FFD955"),
                r.color("preview.colors.blocked", "#FF5555"));

        Balance balance = new Balance(
                r.integer("balance.durability-per-log", 1, 0),
                r.bool("balance.respect-unbreaking", true),
                r.bool("balance.prevent-tool-break", true),
                (float) Math.max(0, c.getDouble("balance.exhaustion-per-log", 0.025)),
                r.bool("balance.heavy-trees.enabled", true),
                r.integer("balance.heavy-trees.logs-per-hit", 24, 1),
                r.integer("balance.heavy-trees.reset-after-seconds", 5, 1),
                r.enumValue("balance.heavy-trees.progress-display", ProgressDisplay.ACTION_BAR),
                r.integer("balance.heavy-trees.bar-length", 10, 1),
                r.sound("balance.heavy-trees.hit-sound", "minecraft:block.wood.hit", 1f, 0.5f));

        int minDelay = r.integer("leaves.fast-decay.min-delay-ticks", 10, 1);
        Leaves leaves = new Leaves(
                r.enumValue("leaves.mode", LeavesMode.FAST_DECAY),
                minDelay,
                Math.max(minDelay, r.integer("leaves.fast-decay.max-delay-ticks", 60, 1)));

        Replant replant = new Replant(
                r.bool("replant.enabled", true),
                r.enumValue("replant.source", ReplantSource.FREE),
                r.integer("replant.delay-ticks", 20, 1),
                r.bool("replant.require-valid-soil", true));

        Drops drops = new Drops(
                r.bool("drops.auto-pickup", false),
                r.enumValue("drops.overflow", Overflow.DROP),
                r.bool("drops.respect-enchantments", true),
                r.integer("drops.experience", 0, 0));

        return new PluginConfig(general, activation, tools, detection, felling, preview, balance, leaves,
                replant, drops, r.bool("compatibility.fire-break-events", true));
    }

    /** Small helper that reads values and warns about invalid ones. */
    private record Reader(ConfigurationSection c, Logger log) {

        String string(String path, String def) {
            return c.getString(path, def);
        }

        boolean bool(String path, boolean def) {
            return c.getBoolean(path, def);
        }

        int integer(String path, int def, int min) {
            int value = c.getInt(path, def);
            if (value < min) {
                log.warning(path + " must be at least " + min + " (was " + value + "), using " + min);
                return min;
            }
            return value;
        }

        <E extends Enum<E>> E enumValue(String path, E def) {
            String raw = c.getString(path);
            if (raw == null) {
                return def;
            }
            E value = parseEnum(def.getDeclaringClass(), raw, path);
            return value == null ? def : value;
        }

        <E extends Enum<E>> E parseEnum(Class<E> type, String raw, String path) {
            try {
                return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
            } catch (IllegalArgumentException e) {
                log.warning("Invalid value '" + raw + "' for " + path);
                return null;
            }
        }

        Particle particle(String path, String def) {
            String raw = c.getString(path, def).trim().toLowerCase(Locale.ROOT);
            NamespacedKey key = NamespacedKey.fromString(raw.contains(":") ? raw : "minecraft:" + raw);
            Particle particle = key == null ? null : Registry.PARTICLE_TYPE.get(key);
            if (particle == null) {
                log.warning("Unknown particle '" + raw + "' for " + path);
            }
            return particle;
        }

        SoundSpec sound(String path, String defName, float defVolume, float defPitch) {
            String name = c.getString(path + ".name", defName);
            Key key;
            try {
                key = Key.key(name);
            } catch (InvalidKeyException e) {
                log.warning("Invalid sound name '" + name + "' for " + path);
                key = Key.key(defName);
            }
            return new SoundSpec(key, (float) c.getDouble(path + ".volume", defVolume),
                    (float) c.getDouble(path + ".pitch", defPitch));
        }

        Color color(String path, String def) {
            String raw = c.getString(path, def).trim();
            try {
                return Color.fromRGB(Integer.parseInt(raw.startsWith("#") ? raw.substring(1) : raw, 16));
            } catch (IllegalArgumentException e) {
                log.warning("Invalid color '" + raw + "' for " + path + " (use #RRGGBB)");
                return Color.fromRGB(Integer.parseInt(def.substring(1), 16));
            }
        }
    }
}
