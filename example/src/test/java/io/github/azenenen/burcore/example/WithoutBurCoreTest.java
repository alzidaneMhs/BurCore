package io.github.azenenen.burcore.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

/** Loads the real jar in a place where no class of BurCore exists. */
class WithoutBurCoreTest {

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void startsAndOffersItsOwnApi() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("io.github.azenenen.burcore.api.BurCoreApi"), "This test proves nothing");
        ServerMock server = MockBukkit.mock();

        Plugin example = MockBukkit.loadJar(new File(System.getProperty("burcore.example")));
        server.getPluginManager().enablePlugin(example);

        assertTrue(example.isEnabled());
        assertEquals(1, server.getServicesManager().getRegistrations(example).size());
    }
}
