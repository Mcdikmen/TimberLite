package dev.timberlite.config;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Language files in {@code plugins/TimberLite/lang/}. English is the base: any key missing from
 * another language falls back to the bundled en.yml.
 */
public final class Messages {

    private static final List<String> BUNDLED = List.of("en", "tr");

    private final Plugin plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private final Map<String, YamlConfiguration> languages = new HashMap<>();
    private String defaultLanguage = "en";
    private boolean perPlayerLocale;
    private Component prefix = Component.empty();

    public Messages(Plugin plugin) {
        this.plugin = plugin;
    }

    public void reload(PluginConfig.General general) {
        languages.clear();
        File dir = new File(plugin.getDataFolder(), "lang");
        for (String lang : BUNDLED) {
            ConfigUpdater.merge(plugin, "lang/" + lang + ".yml", new File(dir, lang + ".yml"));
        }

        YamlConfiguration base = new YamlConfiguration();
        InputStream in = plugin.getResource("lang/en.yml");
        if (in != null) {
            base = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }

        File[] files = dir.listFiles((d, name) -> name.endsWith(".yml"));
        if (files != null) {
            for (File file : files) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                yaml.setDefaults(base);
                String name = file.getName().substring(0, file.getName().length() - 4).toLowerCase(Locale.ROOT);
                languages.put(name, yaml);
            }
        }
        languages.putIfAbsent("en", base);

        defaultLanguage = general.language();
        if (!languages.containsKey(defaultLanguage)) {
            plugin.getLogger().warning("Language file lang/" + defaultLanguage + ".yml not found, using en");
            defaultLanguage = "en";
        }
        perPlayerLocale = general.perPlayerLocale();
        prefix = mm.deserialize(general.prefix());
    }

    private YamlConfiguration languageFor(CommandSender sender) {
        if (perPlayerLocale && sender instanceof Player player) {
            Locale locale = player.locale();
            YamlConfiguration exact = languages.get(locale.toString().toLowerCase(Locale.ROOT));
            if (exact != null) {
                return exact;
            }
            YamlConfiguration byLanguage = languages.get(locale.getLanguage().toLowerCase(Locale.ROOT));
            if (byLanguage != null) {
                return byLanguage;
            }
        }
        return languages.get(defaultLanguage);
    }

    /** The raw message text (MiniMessage string). */
    public String raw(CommandSender sender, String key) {
        String value = languageFor(sender).getString(key);
        return value == null ? key : value;
    }

    /** A message without the prefix, e.g. for the action bar. */
    public Component component(CommandSender sender, String key, TagResolver... resolvers) {
        return mm.deserialize(raw(sender, key), resolvers);
    }

    /** Sends a chat message with the configured prefix. */
    public void send(CommandSender sender, String key, TagResolver... resolvers) {
        sender.sendMessage(prefix.append(component(sender, key, resolvers)));
    }
}
