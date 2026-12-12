package dev.timberlite.command;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.PreviewMode;
import dev.timberlite.tree.ScanResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.FluidCollisionMode;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** {@code /timberlite} (alias {@code /tl}), declared in plugin.yml. */
public final class TimberLiteCommand implements TabExecutor {

    private static final int SINGLE_SUCCESS = 1;

    private final TimberLitePlugin plugin;

    public TimberLiteCommand(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("timberlite.use")) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            help(plugin, sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String permission = permissionFor(sub);
        if (permission == null) {
            help(plugin, sender);
            return true;
        }
        if (!sender.hasPermission(permission)) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        switch (sub) {
            case "toggle" -> toggle(plugin, sender);
            case "preview" -> {
                if (args.length < 2) {
                    help(plugin, sender);
                } else {
                    preview(plugin, sender, args[1]);
                }
            }
            case "info" -> info(plugin, sender);
            case "reload" -> {
                plugin.reloadAll();
                plugin.messages().send(sender, "reload-done");
            }
            default -> help(plugin, sender);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (!sender.hasPermission("timberlite.use")) {
            return options;
        }
        if (args.length == 1) {
            for (String sub : List.of("toggle", "preview", "info", "reload")) {
                if (sender.hasPermission(permissionFor(sub))) {
                    options.add(sub);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("preview") && sender.hasPermission("timberlite.preview")) {
            for (PreviewMode mode : PreviewMode.values()) {
                options.add(mode.name().toLowerCase(Locale.ROOT));
            }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.startsWith(typed));
        return options;
    }

    private static String permissionFor(String sub) {
        return switch (sub) {
            case "toggle" -> "timberlite.toggle";
            case "preview" -> "timberlite.preview";
            case "info", "reload" -> "timberlite.admin";
            default -> null;
        };
    }

    private static int help(TimberLitePlugin plugin, CommandSender sender) {
        plugin.messages().sendRaw(sender, plugin.messages().component(sender, "help",
                Placeholder.unparsed("version", plugin.getDescription().getVersion())));
        if (sender instanceof Player player) {
            String state = plugin.playerSettings().isEnabled(player) ? "state-on" : "state-off";
            plugin.messages().send(player, "status",
                    Placeholder.component("state", plugin.messages().component(player, state)),
                    Placeholder.unparsed("mode", modeName(plugin, player, plugin.playerSettings().preview(player))));
        }
        return SINGLE_SUCCESS;
    }

    private static int toggle(TimberLitePlugin plugin, CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return 0;
        }
        boolean enabled = !plugin.playerSettings().isEnabled(player);
        plugin.playerSettings().setEnabled(player, enabled);
        plugin.messages().send(player, enabled ? "toggle-on" : "toggle-off");
        return SINGLE_SUCCESS;
    }

    private static int preview(TimberLitePlugin plugin, CommandSender sender, String raw) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return 0;
        }
        if (!plugin.settings().preview().enabled()) {
            plugin.messages().send(player, "preview-disabled");
            return 0;
        }
        PreviewMode mode;
        try {
            mode = PreviewMode.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return help(plugin, sender);
        }
        plugin.playerSettings().setPreview(player, mode);
        plugin.messages().send(player, "preview-mode", Placeholder.unparsed("mode", modeName(plugin, player, mode)));
        return SINGLE_SUCCESS;
    }

    private static int info(TimberLitePlugin plugin, CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return 0;
        }
        Block target = player.getTargetBlockExact((int) Math.ceil(plugin.settings().preview().range()), FluidCollisionMode.NEVER);
        if (target == null) {
            plugin.messages().send(player, "info-none");
            return 0;
        }
        ScanResult result = plugin.fellService().scan(target);
        String statusKey = "status-" + result.status().name().toLowerCase(Locale.ROOT).replace('_', '-');
        int logs = result.tree() == null ? 0 : result.tree().size();
        int leaves = result.tree() == null ? 0 : result.tree().leaves().size();
        int natural = result.tree() == null ? 0 : result.tree().naturalLeaves();
        plugin.messages().send(player, "info-result",
                Placeholder.component("status", plugin.messages().component(player, statusKey)),
                Placeholder.unparsed("species", result.species() == null ? "-" : result.species().name().toLowerCase(Locale.ROOT)),
                Placeholder.unparsed("logs", String.valueOf(logs)),
                Placeholder.unparsed("leaves", String.valueOf(leaves)),
                Placeholder.unparsed("natural", String.valueOf(natural)));
        return SINGLE_SUCCESS;
    }

    private static String modeName(TimberLitePlugin plugin, Player player, PreviewMode mode) {
        return plugin.messages().raw(player, "mode-" + mode.name().toLowerCase(Locale.ROOT));
    }
}
