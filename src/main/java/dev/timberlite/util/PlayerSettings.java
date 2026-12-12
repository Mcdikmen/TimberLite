package dev.timberlite.util;

import dev.timberlite.config.Options.PreviewMode;
import dev.timberlite.config.PluginConfig;
import java.util.Locale;
import java.util.function.Supplier;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Per-player preferences stored in the player's persistent data container. */
public final class PlayerSettings {

    private final NamespacedKey enabledKey;
    private final NamespacedKey previewKey;
    private final Supplier<PluginConfig> config;

    public PlayerSettings(Plugin plugin, Supplier<PluginConfig> config) {
        this.enabledKey = new NamespacedKey(plugin, "enabled");
        this.previewKey = new NamespacedKey(plugin, "preview");
        this.config = config;
    }

    public boolean isEnabled(Player player) {
        Byte value = player.getPersistentDataContainer().get(enabledKey, PersistentDataType.BYTE);
        return value == null ? config.get().activation().defaultEnabled() : value == 1;
    }

    public void setEnabled(Player player, boolean enabled) {
        player.getPersistentDataContainer().set(enabledKey, PersistentDataType.BYTE, (byte) (enabled ? 1 : 0));
    }

    public PreviewMode preview(Player player) {
        String value = player.getPersistentDataContainer().get(previewKey, PersistentDataType.STRING);
        if (value != null) {
            try {
                return PreviewMode.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // fall through to the default
            }
        }
        return config.get().preview().defaultMode();
    }

    public void setPreview(Player player, PreviewMode mode) {
        player.getPersistentDataContainer().set(previewKey, PersistentDataType.STRING, mode.name());
    }
}
