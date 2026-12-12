package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.Overflow;
import dev.timberlite.config.PluginConfig;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Computes block drops and hands them out (to the ground or the player's inventory). */
public final class DropCollector {

    private final TimberLitePlugin plugin;

    public DropCollector(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    /** Drops of the block as if broken with the tool (respects Fortune / Silk Touch if enabled). */
    public List<ItemStack> dropsOf(Block block, @Nullable ItemStack tool, @Nullable Player player) {
        boolean enchantments = plugin.settings().drops().respectEnchantments();
        Collection<ItemStack> drops = enchantments && tool != null ? block.getDrops(tool, player) : block.getDrops();
        return new ArrayList<>(drops);
    }

    /** Breaks the block without vanilla drops and returns what it would have dropped. */
    public List<ItemStack> breakBlock(Block block, @Nullable ItemStack tool, @Nullable Player player) {
        List<ItemStack> drops = dropsOf(block, tool, player);
        block.setType(Material.AIR);
        return drops;
    }

    /** Gives items to the player (auto-pickup) or drops them at the location. */
    public void give(@Nullable Player player, Location at, Collection<ItemStack> items) {
        if (items.isEmpty() || at.getWorld() == null) {
            return;
        }
        PluginConfig.Drops cfg = plugin.settings().drops();
        if (cfg.autoPickup() && player != null && player.isOnline() && player.getWorld().equals(at.getWorld())) {
            Collection<ItemStack> leftover = player.getInventory().addItem(items.toArray(ItemStack[]::new)).values();
            if (cfg.overflow() == Overflow.DROP) {
                leftover.forEach(item -> at.getWorld().dropItemNaturally(at, item));
            }
            return;
        }
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir()) {
                at.getWorld().dropItemNaturally(at, item);
            }
        }
    }
}
