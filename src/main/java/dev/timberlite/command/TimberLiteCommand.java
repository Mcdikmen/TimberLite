package dev.timberlite.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.PreviewMode;
import dev.timberlite.tree.ScanResult;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Locale;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.FluidCollisionMode;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /timberlite} (alias {@code /tl}). */
public final class TimberLiteCommand {

    private TimberLiteCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> build(TimberLitePlugin plugin) {
        return Commands.literal("timberlite")
                .requires(src -> src.getSender().hasPermission("timberlite.use"))
                .executes(ctx -> help(plugin, ctx.getSource().getSender()))
                .then(Commands.literal("toggle")
                        .requires(src -> src.getSender().hasPermission("timberlite.toggle"))
                        .executes(ctx -> toggle(plugin, ctx.getSource().getSender())))
                .then(Commands.literal("preview")
                        .requires(src -> src.getSender().hasPermission("timberlite.preview"))
                        .executes(ctx -> help(plugin, ctx.getSource().getSender()))
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (PreviewMode mode : PreviewMode.values()) {
                                        builder.suggest(mode.name().toLowerCase(Locale.ROOT));
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> preview(plugin, ctx.getSource().getSender(),
                                        StringArgumentType.getString(ctx, "mode")))))
                .then(Commands.literal("info")
                        .requires(src -> src.getSender().hasPermission("timberlite.admin"))
                        .executes(ctx -> info(plugin, ctx.getSource().getSender())))
                .then(Commands.literal("reload")
                        .requires(src -> src.getSender().hasPermission("timberlite.admin"))
                        .executes(ctx -> {
                            plugin.reloadAll();
                            plugin.messages().send(ctx.getSource().getSender(), "reload-done");
                            return Command.SINGLE_SUCCESS;
                        }))
                .build();
    }

    private static int help(TimberLitePlugin plugin, CommandSender sender) {
        sender.sendMessage(plugin.messages().component(sender, "help",
                Placeholder.unparsed("version", plugin.getPluginMeta().getVersion())));
        if (sender instanceof Player player) {
            String state = plugin.playerSettings().isEnabled(player) ? "state-on" : "state-off";
            plugin.messages().send(player, "status",
                    Placeholder.component("state", plugin.messages().component(player, state)),
                    Placeholder.unparsed("mode", modeName(plugin, player, plugin.playerSettings().preview(player))));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int toggle(TimberLitePlugin plugin, CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return 0;
        }
        boolean enabled = !plugin.playerSettings().isEnabled(player);
        plugin.playerSettings().setEnabled(player, enabled);
        plugin.messages().send(player, enabled ? "toggle-on" : "toggle-off");
        return Command.SINGLE_SUCCESS;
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
        return Command.SINGLE_SUCCESS;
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
        return Command.SINGLE_SUCCESS;
    }

    private static String modeName(TimberLitePlugin plugin, Player player, PreviewMode mode) {
        return plugin.messages().raw(player, "mode-" + mode.name().toLowerCase(Locale.ROOT));
    }
}
