package dev.timberlite.config;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;

/** A configurable sound: {@code { name: "minecraft:...", volume: 1.0, pitch: 1.0 }}. */
public record SoundSpec(Key key, float volume, float pitch) {

    public void play(Location at) {
        if (at.getWorld() == null) {
            return;
        }
        at.getWorld().playSound(Sound.sound(key, Sound.Source.BLOCK, volume, pitch), at.getX(), at.getY(), at.getZ());
    }
}
