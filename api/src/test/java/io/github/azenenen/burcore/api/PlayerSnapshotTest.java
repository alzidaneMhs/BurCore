package io.github.azenenen.burcore.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burcore.api.player.PlayerSnapshot;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class PlayerSnapshotTest {

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void staysAsItWas() {
        ServerMock server = MockBukkit.mock();
        PlayerMock player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(new Location(player.getWorld(), 1, 70, 3, 90, 10));

        PlayerSnapshot snapshot = PlayerSnapshot.of(player);
        player.teleport(new Location(player.getWorld(), 100, 100, 100));
        player.setGameMode(GameMode.CREATIVE);

        assertEquals(player.getUniqueId(), snapshot.player());
        assertEquals(player.getWorld().getKey(), snapshot.world());
        assertEquals(1, snapshot.x());
        assertEquals(70, snapshot.y());
        assertEquals(3, snapshot.z());
        assertEquals(90, snapshot.yaw());
        assertEquals(10, snapshot.pitch());
        assertEquals(GameMode.SURVIVAL, snapshot.gameMode());
        assertTrue(snapshot.online());
    }
}
