package io.github.azenenen.burcore.api.player;

import java.time.Instant;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

/**
 * Where a player was at one moment, for work outside of the main thread. Immutable and safe on every thread. It holds
 * no world and no player, so keeping it does not keep them in memory.
 *
 * @param takenAt when the snapshot was made
 */
public record PlayerSnapshot(UUID player, NamespacedKey world, double x, double y, double z, float yaw, float pitch,
                             GameMode gameMode, boolean online, Instant takenAt) {

    /** Makes a snapshot. Main thread only. */
    public static PlayerSnapshot of(Player player) {
        Location location = player.getLocation();
        return new PlayerSnapshot(player.getUniqueId(), player.getWorld().getKey(), location.getX(), location.getY(),
                location.getZ(), location.getYaw(), location.getPitch(), player.getGameMode(), player.isOnline(),
                Instant.now());
    }
}
