package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.balance.HeavyTreeTracker;
import dev.timberlite.config.Options.ActivationMode;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.tree.ScanResult;
import dev.timberlite.tree.Tree;
import dev.timberlite.tree.TreeScanner;
import dev.timberlite.tree.WorldBlockView;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

/** Decides whether a log break fells a tree, and runs the felling. */
public final class FellService {

    /** How the preview outline should look for a tree. */
    public enum Verdict { OK, HEAVY, BLOCKED }

    private final TimberLitePlugin plugin;
    private final TreeScanner scanner = new TreeScanner();
    private final HeavyTreeTracker heavy;
    private final LeafHandler leafHandler;
    private final Replanter replanter;
    private final InstantFeller instant;
    private final SequentialFeller sequential;
    private final AnimatedFeller animated;
    /** Players whose break events we are firing ourselves; our listener ignores them. */
    private final Set<UUID> internal = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> cooldownUntil = new ConcurrentHashMap<>();

    public FellService(TimberLitePlugin plugin) {
        this.plugin = plugin;
        this.heavy = new HeavyTreeTracker(plugin);
        this.leafHandler = new LeafHandler(plugin);
        this.replanter = new Replanter(plugin);
        this.instant = new InstantFeller(plugin);
        this.sequential = new SequentialFeller(plugin);
        this.animated = new AnimatedFeller(plugin);
    }

    public ScanResult scan(Block block) {
        WorldBlockView view = new WorldBlockView(block.getWorld(), plugin.placedTracker(), plugin.scheduling());
        return scanner.scan(view, BlockPos.of(block), plugin.settings().detection());
    }

    public boolean isTool(ItemStack item) {
        PluginConfig.Tools tools = plugin.settings().tools();
        return (tools.useAxeTag() && Tag.ITEMS_AXES.isTagged(item.getType())) || tools.extraMaterials().contains(item.getType());
    }

    /** Checks player state, permission, world, game mode and tool (and the sneak rule if requested). */
    public boolean canUse(Player player, ItemStack tool, boolean checkActivation) {
        PluginConfig.Activation cfg = plugin.settings().activation();
        if (!plugin.playerSettings().isEnabled(player)
                || !player.hasPermission("timberlite.use")
                || !cfg.gamemodes().contains(player.getGameMode())
                || !cfg.worldAllowed(player.getWorld().getName())
                || !isTool(tool)) {
            return false;
        }
        if (!checkActivation) {
            return true;
        }
        return cfg.mode() == ActivationMode.ALWAYS
                || (cfg.mode() == ActivationMode.SNEAK) == player.isSneaking();
    }

    public Verdict verdict(Player player, ItemStack tool, Tree tree) {
        if (!hasDurability(player, tool, tree.size() - 1)) {
            return Verdict.BLOCKED;
        }
        if (heavy.hitsNeeded(tree) > 1 && !player.hasPermission("timberlite.bypass.heavy")) {
            return Verdict.HEAVY;
        }
        return Verdict.OK;
    }

    /** Entry point from the block break listener. */
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (internal.contains(player.getUniqueId())) {
            return;
        }
        PluginConfig cfg = plugin.settings();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (!canUse(player, tool, true)) {
            return;
        }
        Block block = event.getBlock();
        ScanResult result = scan(block);
        if (!result.isOk() || result.tree() == null || result.tree().size() <= 1) {
            return;
        }
        Tree tree = result.tree();

        // Cooldown
        long now = System.currentTimeMillis();
        if (cfg.activation().cooldownTicks() > 0 && !player.hasPermission("timberlite.bypass.cooldown")) {
            Long until = cooldownUntil.get(player.getUniqueId());
            if (until != null && until > now) {
                plugin.messages().send(player, "cooldown",
                        Placeholder.unparsed("seconds", String.format(Locale.ROOT, "%.1f", (until - now) / 1000.0)));
                return;
            }
        }

        // Durability
        if (!hasDurability(player, tool, tree.size() - 1)) {
            plugin.messages().send(player, "tool-too-weak");
            return;
        }

        // Heavy trees need several hits
        int needed = heavy.hitsNeeded(tree);
        if (needed > 1 && !player.hasPermission("timberlite.bypass.heavy") && !heavy.hit(player, tree, needed)) {
            event.setCancelled(true);
            cfg.balance().hitSound().play(block.getLocation().add(0.5, 0.5, 0.5));
            return;
        }

        // Let protection plugins veto and loggers record every extra log
        List<BlockPos> logs = new ArrayList<>(tree.logs());
        logs.remove(tree.origin());
        if (cfg.fireBreakEvents()) {
            boolean partial = false;
            internal.add(player.getUniqueId());
            try {
                Iterator<BlockPos> it = logs.iterator();
                while (it.hasNext()) {
                    BlockBreakEvent extra = new BlockBreakEvent(it.next().block(block.getWorld()), player);
                    Bukkit.getPluginManager().callEvent(extra);
                    if (extra.isCancelled()) {
                        it.remove();
                        partial = true;
                    }
                }
            } finally {
                internal.remove(player.getUniqueId());
            }
            if (partial) {
                plugin.messages().send(player, "partially-protected");
            }
        }
        if (logs.isEmpty()) {
            return;
        }

        ItemStack toolSnapshot = tool.clone();
        applyCosts(player, logs.size());
        if (cfg.activation().cooldownTicks() > 0) {
            cooldownUntil.put(player.getUniqueId(), now + cfg.activation().cooldownTicks() * 50L);
        }

        FellContext ctx = new FellContext(player, block.getWorld(), tree, List.copyOf(logs), toolSnapshot,
                fallDirection(player, block));
        Feller feller = switch (cfg.felling().mode()) {
            case INSTANT -> instant;
            case SEQUENTIAL -> sequential;
            case ANIMATED -> animated;
        };
        feller.fell(ctx, () -> afterFell(ctx));
        if (cfg.general().debug()) {
            plugin.getLogger().info(player.getName() + " felled " + tree.species() + " (" + logs.size() + " extra logs, "
                    + tree.leaves().size() + " leaves) at " + tree.origin());
        }
    }

    private void afterFell(FellContext ctx) {
        leafHandler.handle(ctx);
        replanter.schedule(ctx);
        int xp = plugin.settings().drops().experience();
        if (xp > 0) {
            Location at = ctx.tree().origin().center(ctx.world());
            ctx.world().spawn(at, ExperienceOrb.class, orb -> orb.setExperience(xp));
        }
    }

    /** True if the axe survives breaking {@code extraLogs} more logs (after the vanilla break). */
    private boolean hasDurability(Player player, ItemStack tool, int extraLogs) {
        PluginConfig.Balance cfg = plugin.settings().balance();
        if (!cfg.preventToolBreak() || cfg.durabilityPerLog() <= 0 || player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        ItemMeta meta = tool.getItemMeta();
        if (!(meta instanceof Damageable damageable) || meta.isUnbreakable()) {
            return true;
        }
        int max = damageable.hasMaxDamage() ? damageable.getMaxDamage() : tool.getType().getMaxDurability();
        if (max <= 0) {
            return true;
        }
        int remaining = max - damageable.getDamage() - 1;
        return (long) extraLogs * cfg.durabilityPerLog() < remaining;
    }

    private void applyCosts(Player player, int extraLogs) {
        PluginConfig.Balance cfg = plugin.settings().balance();
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        int damage = extraLogs * cfg.durabilityPerLog();
        if (damage > 0) {
            damageTool(player, damage, cfg.respectUnbreaking());
        }
        if (cfg.exhaustionPerLog() > 0) {
            player.setExhaustion(player.getExhaustion() + extraLogs * cfg.exhaustionPerLog());
        }
    }

    /** Damages the axe in the main hand like vanilla does, so other plugins see a {@link PlayerItemDamageEvent}. */
    private void damageTool(Player player, int damage, boolean respectUnbreaking) {
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (!(tool.getItemMeta() instanceof Damageable meta) || meta.isUnbreakable()) {
            return;
        }
        if (respectUnbreaking) {
            // Vanilla: each point of damage is used with a chance of 1 / (Unbreaking level + 1).
            int level = tool.getEnchantmentLevel(Enchantment.UNBREAKING);
            int kept = 0;
            for (int i = 0; i < damage; i++) {
                if (level <= 0 || ThreadLocalRandom.current().nextInt(level + 1) == 0) {
                    kept++;
                }
            }
            damage = kept;
        }
        if (damage <= 0) {
            return;
        }
        PlayerItemDamageEvent event = new PlayerItemDamageEvent(player, tool, damage);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || event.getDamage() <= 0) {
            return;
        }
        int max = meta.hasMaxDamage() ? meta.getMaxDamage() : tool.getType().getMaxDurability();
        if (meta.getDamage() + event.getDamage() >= max) {
            Bukkit.getPluginManager().callEvent(new PlayerItemBreakEvent(player, tool));
            player.getInventory().setItemInMainHand(null);
            player.playEffect(EntityEffect.BREAK_EQUIPMENT_MAIN_HAND);
        } else {
            meta.setDamage(meta.getDamage() + event.getDamage());
            tool.setItemMeta(meta);
        }
    }

    private Vector fallDirection(Player player, Block block) {
        Vector away = block.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(player.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 1.0E-4) {
            away = player.getLocation().getDirection().setY(0);
        }
        if (away.lengthSquared() < 1.0E-4) {
            away = new Vector(1, 0, 0);
        }
        away.normalize();
        return switch (plugin.settings().felling().direction()) {
            case AWAY_FROM_PLAYER -> away;
            case TOWARDS_PLAYER -> away.multiply(-1);
            case RANDOM -> {
                double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
                yield new Vector(Math.cos(angle), 0, Math.sin(angle));
            }
        };
    }

    /** Clears per-player state (on quit). */
    public void forget(Player player) {
        heavy.clear(player);
        cooldownUntil.remove(player.getUniqueId());
    }

    public void shutdown() {
        animated.shutdown();
        sequential.shutdown();
        instant.shutdown();
    }
}
