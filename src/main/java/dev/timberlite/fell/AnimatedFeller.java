package dev.timberlite.fell;

import dev.timberlite.TimberLitePlugin;
import dev.timberlite.config.Options.DropLocation;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.tree.BlockPos;
import dev.timberlite.tree.Tree;
import dev.timberlite.util.Effects;
import dev.timberlite.util.TaskHandle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Makes the tree fall over. The blocks are replaced by {@link BlockDisplay} entities that rotate
 * 90° around a pivot at the stump, then drop their items where they land.
 */
public final class AnimatedFeller implements Feller {

    private static final int STEP = 2;
    private static final Vector3f ONE = new Vector3f(1, 1, 1);

    private final TimberLitePlugin plugin;
    private final Set<FallingTree> active = ConcurrentHashMap.newKeySet();

    private record Part(BlockDisplay display, Vector3f offset, List<ItemStack> drops, BlockData data, boolean log) {}

    private static final class FallingTree {
        final FellContext ctx;
        final Location pivot;
        final Location stump;
        final List<Part> parts;
        final float axisX;
        final float axisZ;
        final Runnable done;
        int elapsed;
        TaskHandle task;

        FallingTree(FellContext ctx, Location pivot, Location stump, List<Part> parts, float axisX, float axisZ, Runnable done) {
            this.ctx = ctx;
            this.pivot = pivot;
            this.stump = stump;
            this.parts = parts;
            this.axisX = axisX;
            this.axisZ = axisZ;
            this.done = done;
        }
    }

    public AnimatedFeller(TimberLitePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void fell(FellContext ctx, Runnable done) {
        PluginConfig.Felling cfg = plugin.settings().felling();
        World world = ctx.world();
        Tree tree = ctx.tree();
        BlockPos base = tree.base().isEmpty() ? tree.origin() : tree.base().getFirst();

        float dx = (float) ctx.direction().getX();
        float dz = (float) ctx.direction().getZ();
        // Pivot on the ground at the edge of the stump, on the side the tree falls to.
        Location pivot = new Location(world, base.x() + 0.5 + dx * 0.5, base.y(), base.z() + 0.5 + dz * 0.5);
        Location stump = base.center(world);

        int budget = cfg.animMaxBlocks();
        List<Part> parts = new ArrayList<>();
        for (BlockPos pos : ctx.logs()) {
            if (budget <= 0) {
                plugin.drops().give(ctx.player(), pos.center(world),
                        plugin.drops().breakBlock(pos.block(world), ctx.tool(), ctx.player()));
                continue;
            }
            Block block = pos.block(world);
            if (tree.species().isLog(block.getType(), plugin.settings().detection())) {
                parts.add(createPart(ctx, block, pivot, true));
                budget--;
            }
        }
        if (cfg.animLeaves()) {
            for (BlockPos pos : tree.leaves()) {
                if (budget <= 0) {
                    break;
                }
                Block block = pos.block(world);
                if (tree.species().isLeaf(block.getType())
                        && !(block.getBlockData() instanceof Leaves leaves && leaves.isPersistent())) {
                    parts.add(createPart(ctx, block, pivot, false));
                    budget--;
                }
            }
        }

        if (cfg.soundEnabled()) {
            cfg.fallSound().play(stump);
        }
        // Rotation axis = up × direction, so the top of the tree turns towards the fall direction.
        FallingTree falling = new FallingTree(ctx, pivot, stump, parts, dz, -dx, done);
        active.add(falling);
        falling.task = plugin.scheduling().repeatAt(pivot, STEP, STEP, task -> tick(falling, task));
    }

    private Part createPart(FellContext ctx, Block block, Location pivot, boolean log) {
        BlockData data = block.getBlockData();
        List<ItemStack> drops = plugin.drops().breakBlock(block, ctx.tool(), ctx.player());
        Vector3f offset = new Vector3f(
                (float) (block.getX() - pivot.getX()),
                (float) (block.getY() - pivot.getY()),
                (float) (block.getZ() - pivot.getZ()));
        BlockDisplay display = ctx.world().spawn(pivot, BlockDisplay.class, d -> {
            d.setBlock(data);
            d.setPersistent(false);
            d.setTransformation(new Transformation(new Vector3f(offset), new Quaternionf(), ONE, new Quaternionf()));
        });
        return new Part(display, offset, drops, data, log);
    }

    private void tick(FallingTree tree, TaskHandle task) {
        PluginConfig.Felling cfg = plugin.settings().felling();
        tree.elapsed += STEP;
        if (tree.elapsed > cfg.animDuration()) {
            task.cancel();
            finish(tree, true);
            return;
        }
        double t = Math.min(1.0, tree.elapsed / (double) cfg.animDuration());
        Quaternionf rotation = rotation(tree, (float) (cfg.easing().apply(t) * Math.PI / 2));
        for (Part part : tree.parts) {
            if (!part.display().isValid()) {
                continue;
            }
            Vector3f translation = rotation.transform(new Vector3f(part.offset()));
            part.display().setInterpolationDelay(0);
            part.display().setInterpolationDuration(STEP);
            part.display().setTransformation(new Transformation(translation, new Quaternionf(rotation), ONE, new Quaternionf()));
        }
    }

    private static List<LivingEntity> nearbyLiving(World world, Location at, double radius) {
        List<LivingEntity> living = new ArrayList<>();
        for (Entity entity : world.getNearbyEntities(at, radius, radius, radius, e -> e instanceof LivingEntity)) {
            living.add((LivingEntity) entity);
        }
        return living;
    }

    private static Quaternionf rotation(FallingTree tree, float angle) {
        return new Quaternionf().rotationAxis(angle, tree.axisX, 0, tree.axisZ);
    }

    private void finish(FallingTree tree, boolean effects) {
        active.remove(tree);
        PluginConfig.Felling cfg = plugin.settings().felling();
        World world = tree.pivot.getWorld();
        Quaternionf landed = rotation(tree, (float) (Math.PI / 2));
        Set<LivingEntity> hit = new HashSet<>();
        int particleBudget = 300;
        double highest = 0;

        for (Part part : tree.parts) {
            Vector3f center = landed.transform(new Vector3f(part.offset()).add(0.5f, 0.5f, 0.5f));
            Location landing = tree.pivot.clone().add(center.x, Math.max(center.y, 0.5), center.z);
            highest = Math.max(highest, part.offset().y);

            boolean landingSafe = world.isChunkLoaded(landing.getBlockX() >> 4, landing.getBlockZ() >> 4)
                    && plugin.scheduling().isOwned(landing);
            Location dropAt = cfg.dropLocation() == DropLocation.LANDING && landingSafe ? landing : tree.stump;
            plugin.drops().give(tree.ctx.player(), dropAt, part.drops());

            if (effects && landingSafe && part.log()) {
                if (particleBudget > 0) {
                    Effects.particles(cfg, landing, part.data());
                    particleBudget -= cfg.particlesPerLog();
                }
                if (cfg.fallingDamage() > 0) {
                    for (LivingEntity entity : nearbyLiving(world, landing, 0.8)) {
                        if (!entity.equals(tree.ctx.player()) && hit.add(entity)) {
                            entity.damage(cfg.fallingDamage(), tree.ctx.player());
                        }
                    }
                }
            }
            plugin.scheduling().remove(part.display());
        }

        if (effects && cfg.soundEnabled()) {
            double reach = highest / 2;
            Location landSound = tree.pivot.clone().add(tree.ctx.direction().clone().multiply(reach));
            cfg.landSound().play(landSound);
        }
        tree.done.run();
    }

    @Override
    public void shutdown() {
        for (FallingTree tree : List.copyOf(active)) {
            if (tree.task != null) {
                tree.task.cancel();
            }
            try {
                finish(tree, false);
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Could not finish a falling tree on shutdown: " + e.getMessage());
            }
        }
        active.clear();
    }
}
