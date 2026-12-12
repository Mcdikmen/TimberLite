package dev.timberlite.util;

import dev.timberlite.config.PluginConfig;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;

/** Particle helpers driven by the {@code felling.effects} config. */
public final class Effects {

    private Effects() {
    }

    public static void particles(PluginConfig.Felling felling, Location at, BlockData data) {
        int count = felling.particlesPerLog();
        if (!felling.particlesEnabled() || count <= 0 || at.getWorld() == null) {
            return;
        }
        Particle particle = felling.particle();
        Class<?> dataType = particle.getDataType();
        if (dataType == BlockData.class) {
            at.getWorld().spawnParticle(particle, at, count, 0.3, 0.3, 0.3, 0, data);
        } else if (dataType == Void.class) {
            at.getWorld().spawnParticle(particle, at, count, 0.3, 0.3, 0.3, 0);
        }
    }
}
