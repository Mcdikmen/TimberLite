package dev.timberlite.preview;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.PreviewMode;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.fell.FellService;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.tree.ScanResult;
import dev.timberlite.tree.Tree;
import dev.timberlite.tree.TreeSpecies;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shows a glowing outline around the tree a player is looking at. The outline entities are hidden
 * from everyone except that player.
 */
public final class PreviewService {

    private static final class Session {
        ScheduledTask task;
        UUID world;
        BlockPos target;
        long scannedAt;
        final List<BlockDisplay> outlines = new ArrayList<>();
    }

    private final TimberLitePlugin plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public PreviewService(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    public void startAll() {
        Bukkit.getOnlinePlayers().forEach(this::start);
    }

    public void start(Player player) {
        stop(player);
        PluginConfig.Preview cfg = plugin.settings().preview();
        if (!cfg.enabled()) {
            return;
        }
        Session session = new Session();
        sessions.put(player.getUniqueId(), session);
        session.task = plugin.scheduling().repeatFor(player, 1, cfg.interval(),
                task -> tick(player, session), () -> clear(session));
    }

    public void stop(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session != null) {
            if (session.task != null) {
                session.task.cancel();
            }
            clear(session);
        }
    }

    public void restartAll() {
        Bukkit.getOnlinePlayers().forEach(this::start);
    }

    public void shutdown() {
        for (Session session : sessions.values()) {
            if (session.task != null) {
                session.task.cancel();
            }
            clear(session);
        }
        sessions.clear();
    }

    private void tick(Player player, Session session) {
        PluginConfig.Preview cfg = plugin.settings().preview();
        FellService fell = plugin.fellService();
        ItemStack tool = player.getInventory().getItemInMainHand();
        PreviewMode mode = plugin.playerSettings().preview(player);

        if (mode == PreviewMode.OFF
                || (mode == PreviewMode.SNEAK && !player.isSneaking())
                || !player.hasPermission("timberlite.preview")
                || !fell.canUse(player, tool, false)) {
            clear(session);
            return;
        }

        Block target = player.getTargetBlockExact((int) Math.ceil(cfg.range()), FluidCollisionMode.NEVER);
        if (target == null || TreeSpecies.fromLog(target.getType(), plugin.settings().detection()) == null) {
            clear(session);
            return;
        }

        BlockPos pos = BlockPos.of(target);
        long now = System.currentTimeMillis();
        if (pos.equals(session.target) && player.getWorld().getUID().equals(session.world)
                && now - session.scannedAt < cfg.cacheSeconds() * 1000L) {
            return;
        }

        ScanResult result = fell.scan(target);
        clear(session);
        session.target = pos;
        session.world = player.getWorld().getUID();
        session.scannedAt = now;
        if (!result.isOk() || result.tree() == null) {
            return;
        }
        Tree tree = result.tree();
        Color color = switch (fell.verdict(player, tool, tree)) {
            case OK -> cfg.ok();
            case HEAVY -> cfg.heavy();
            case BLOCKED -> cfg.blocked();
        };
        spawnOutlines(player, session, tree, color, cfg);
    }

    private void spawnOutlines(Player player, Session session, Tree tree, Color color, PluginConfig.Preview cfg) {
        World world = player.getWorld();
        float scale = cfg.outlineScale();
        float shift = (1 - scale) / 2;
        Transformation transformation = new Transformation(new Vector3f(shift, shift, shift), new Quaternionf(),
                new Vector3f(scale, scale, scale), new Quaternionf());
        int count = 0;
        for (BlockPos pos : tree.logs()) {
            if (count++ >= cfg.maxBlocks()) {
                break;
            }
            if (!Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) {
                continue;
            }
            Block block = pos.block(world);
            BlockDisplay display = world.spawn(pos.location(world), BlockDisplay.class, d -> {
                d.setVisibleByDefault(false);
                d.setPersistent(false);
                d.setBlock(block.getBlockData());
                d.setTransformation(transformation);
                d.setGlowing(true);
                d.setGlowColorOverride(color);
                d.setBrightness(new Display.Brightness(15, 15));
            });
            player.showEntity(plugin, display);
            session.outlines.add(display);
        }
    }

    private void clear(Session session) {
        session.target = null;
        if (session.outlines.isEmpty()) {
            return;
        }
        for (BlockDisplay display : session.outlines) {
            plugin.scheduling().remove(display);
        }
        session.outlines.clear();
    }
}
