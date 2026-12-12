package dev.timberlite.config;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.SoundCategory;

/** A configurable sound: {@code { name: "minecraft:...", volume: 1.0, pitch: 1.0 }}. */
public record SoundSpec(NamespacedKey key, float volume, float pitch) {

    public void play(Location at) {
        if (at.getWorld() == null) {
            return;
        }
        at.getWorld().playSound(at, key.toString(), SoundCategory.BLOCKS, volume, pitch);
    }
}
