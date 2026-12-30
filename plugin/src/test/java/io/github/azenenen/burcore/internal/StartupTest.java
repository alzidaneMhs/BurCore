package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burcore.api.BurCoreApi;
import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.server.ServerLoadEvent;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class StartupTest extends BurCoreTestBase {

    @Test
    void offersItsApiAsAService() {
        assertNotNull(api);
        assertEquals(ApiVersion.parse(BurCoreApi.API_VERSION), api.version());
    }

    @Test
    void doesNothingOnItsOwn() {
        assertTrue(server.getScheduler().getPendingTasks().isEmpty());
    }

    @Test
    void takesItsApiBackWhenItStops() {
        server.getPluginManager().disablePlugin(core);
        assertNull(server.getServicesManager().load(BurCoreApi.class));
        assertThrows(IllegalStateException.class,
                () -> api.integrations().announce(core, Runnable.class, api.version(), api.version()));
    }

    @Test
    void reportsWhatItFoundOnceTheServerIsReady() {
        assertEquals(List.of(), messages());
        new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP).callEvent();

        assertEquals("BurCore 1.0.0, API 1.0.0, on ServerMock 1.21.11", messages().getFirst());
        assertTrue(messages().contains("BurFinal: NOT_INSTALLED - Not installed"), messages().toString());
        assertTrue(messages().contains("Damage: no plugin contributes"), messages().toString());
    }

    @Test
    void showsTheStatusToAdministratorsOnly() {
        PlayerMock player = join("Player");
        player.performCommand("burcore status");
        assertEquals("You are not allowed to do that.", text(player));
        assertNull(player.nextComponentMessage());

        player.setOp(true);
        player.performCommand("burcore status");
        assertEquals("BurCore 1.0.0, API 1.0.0, on ServerMock 1.21.11", text(player));
        assertEquals("Akashic: NOT_INSTALLED - Not installed", text(player));
        assertEquals("BurEnchant: NOT_INSTALLED - Not installed", text(player));
        assertEquals("BurFinal: NOT_INSTALLED - Not installed", text(player));
        assertEquals("BurPath: NOT_INSTALLED - Not installed", text(player));
        assertEquals("Damage: no plugin contributes", text(player));
        assertNull(player.nextComponentMessage());
        assertEquals(List.of("status"), server.getCommandTabComplete(player, "burcore st"));
    }

    @Test
    void mentionsServicesThatNobodyAnnounced() {
        var path = MockBukkit.createMockPlugin("BurPath", "1.0.0");
        server.getServicesManager().register(Runnable.class, () -> { }, path,
                org.bukkit.plugin.ServicePriority.Normal);
        new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP).callEvent();
        assertTrue(messages().contains("BurPath 1.0.0: SERVICE_MISSING - Runs, but has not announced an API to BurCore "
                + "(registered services: Runnable)"), messages().toString());
    }

    @Test
    void wrongSettingsAreReportedAndReplaced() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("burcore.debug", "maybe");
        config.set("burcore.integrations.discovery-log", false);
        List<String> warnings = new java.util.ArrayList<>();
        Logger logger = new Logger("test", null) {
            @Override
            public void warning(String message) {
                warnings.add(message);
            }
        };

        Settings settings = Settings.read(config, logger);
        assertFalse(settings.debug());
        assertFalse(settings.discoveryLog());
        assertEquals(List.of("config.yml: burcore.debug has to be true or false, not \"maybe\". Using false."),
                warnings);
    }

    private static String text(PlayerMock player) {
        return PlainTextComponentSerializer.plainText().serialize(player.nextComponentMessage());
    }
}
