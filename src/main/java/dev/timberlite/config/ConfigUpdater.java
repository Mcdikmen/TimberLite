package dev.timberlite.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/** Adds options that are missing from a user's file (with their comments) without touching existing values. */
public final class ConfigUpdater {

    private ConfigUpdater() {
    }

    /**
     * Merges the bundled resource into the file on disk.
     *
     * @return true if the file was changed
     */
    public static boolean merge(Plugin plugin, String resource, File file) {
        if (!file.exists()) {
            plugin.saveResource(resource, false);
            return false;
        }
        InputStream in = plugin.getResource(resource);
        if (in == null) {
            return false;
        }
        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        YamlConfiguration user = YamlConfiguration.loadConfiguration(file);

        boolean changed = false;
        for (String key : defaults.getKeys(true)) {
            if (user.contains(key)) {
                continue;
            }
            if (defaults.isConfigurationSection(key)) {
                user.createSection(key);
            } else {
                user.set(key, defaults.get(key));
            }
            user.setComments(key, defaults.getComments(key));
            user.setInlineComments(key, defaults.getInlineComments(key));
            changed = true;
        }
        if (defaults.contains("config-version")
                && user.getInt("config-version") != defaults.getInt("config-version")) {
            user.set("config-version", defaults.getInt("config-version"));
            changed = true;
        }
        if (changed) {
            try {
                user.save(file);
                plugin.getLogger().info("Added new options to " + file.getName());
            } catch (IOException e) {
                plugin.getLogger().warning("Could not update " + file.getName() + ": " + e.getMessage());
            }
        }
        return changed;
    }
}
