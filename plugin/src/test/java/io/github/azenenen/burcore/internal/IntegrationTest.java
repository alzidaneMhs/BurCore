package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burcore.api.integration.IntegrationChangeEvent;
import io.github.azenenen.burcore.api.integration.IntegrationState;
import io.github.azenenen.burcore.api.integration.ServiceHandle;
import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class IntegrationTest extends BurCoreTestBase {

    interface PathService {
        String path();
    }

    interface OtherService {
    }

    private static final ApiVersion V1 = ApiVersion.parse("1.0.0");

    @Test
    void aMissingPluginIsJustMissing() {
        ServiceHandle<PathService> handle = handle();
        assertEquals(IntegrationState.NOT_INSTALLED, handle.state());
        assertEquals(Optional.empty(), handle.get());
    }

    @Test
    void aPluginThatHasNotStartedIsNotEnabled() {
        load("burcore.example");
        assertEquals(IntegrationState.NOT_ENABLED, api.integrations().status("BurCoreExample").state());
    }

    /** This is how BurPath, BurEnchant and Akashic are today. */
    @Test
    void aServiceAloneIsNotEnough() {
        Plugin path = plugin("BurPath");
        offer(path);
        assertEquals(IntegrationState.SERVICE_MISSING, handle().state());
        assertEquals(Optional.empty(), handle().get());
        assertEquals("1.0.0", api.integrations().status("burpath").pluginVersion().orElseThrow());
    }

    @Test
    void findsAnAnnouncedServiceInEitherOrder() {
        ServiceHandle<PathService> early = handle();
        Plugin path = plugin("BurPath");
        announce(path, "1.2.0", "1.0.0");
        assertEquals(IntegrationState.SERVICE_MISSING, early.state());
        PathService service = offer(path);
        assertEquals(IntegrationState.AVAILABLE, early.state());
        assertSame(service, early.get().orElseThrow());

        Plugin enchant = plugin("BurEnchant");
        PathService other = offer(enchant);
        announce(enchant, "1.0.0", "1.0.0");
        assertSame(other, api.integrations().handle("BurEnchant", PathService.class, V1).get().orElseThrow());
        assertSame(service, early.get().orElseThrow());
    }

    @Test
    void aStoppedPluginIsGoneAtOnce() {
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.0.0", "1.0.0");
        ServiceHandle<PathService> handle = handle();
        assertTrue(handle.get().isPresent());

        List<Boolean> seenWhileStopping = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onDisable(org.bukkit.event.server.PluginDisableEvent event) {
                seenWhileStopping.add(handle.get().isPresent());
            }
        }, core);
        server.getPluginManager().disablePlugin(path);

        assertEquals(List.of(false), seenWhileStopping);
        assertEquals(IntegrationState.DISABLED, handle.state());
        assertEquals(Optional.empty(), handle.get());
    }

    @Test
    void aPluginCanComeBack() {
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.0.0", "1.0.0");
        ServiceHandle<PathService> handle = handle();
        server.getPluginManager().disablePlugin(path);
        server.getPluginManager().enablePlugin(path);
        assertEquals(IntegrationState.SERVICE_MISSING, handle.state());

        PathService second = offer(path);
        announce(path, "1.0.0", "1.0.0");
        assertSame(second, handle.get().orElseThrow());
    }

    @Test
    void aWithdrawnServiceIsMissing() {
        Plugin path = plugin("BurPath");
        PathService service = offer(path);
        announce(path, "1.0.0", "1.0.0");
        server.getServicesManager().unregister(PathService.class, service);
        assertEquals(IntegrationState.SERVICE_MISSING, handle().state());
    }

    @Test
    void theSameInterfaceFromAnotherPluginDoesNotCount() {
        Plugin path = plugin("BurPath");
        announce(path, "1.0.0", "1.0.0");
        offer(plugin("Stranger"));
        assertEquals(IntegrationState.SERVICE_MISSING, handle().state());
    }

    @Test
    void refusesAProviderMadeForAnotherBurCore() {
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.0.0", "2.0.0");
        assertEquals(IntegrationState.API_INCOMPATIBLE, handle().state());
        assertEquals(Optional.empty(), handle().get());
        assertEquals(List.of("BurPath 1.0.0, API 1.0.0: API_INCOMPATIBLE - Was made for BurCore API 2.0.0, but 1.0.0 "
                + "is running"), takeProblems());
    }

    @Test
    void everyConsumerGetsTheVersionItNeedsOrNothing() {
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.2.0", "1.0.0");
        ServiceHandle<PathService> older = handle();
        ServiceHandle<PathService> newer =
                api.integrations().handle("burpath", PathService.class, ApiVersion.parse("1.3.0"));

        assertEquals(IntegrationState.AVAILABLE, older.state());
        assertEquals(IntegrationState.API_INCOMPATIBLE, newer.state());
        assertEquals(Optional.empty(), newer.get());
        assertEquals("Version 1.3.0 of its API is needed, but it offers 1.2.0", newer.reason());
    }

    @Test
    void anotherInterfaceThanTheAnnouncedOneIsMissing() {
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.0.0", "1.0.0");
        ServiceHandle<OtherService> wrong = api.integrations().handle("burpath", OtherService.class, V1);
        assertEquals(IntegrationState.SERVICE_MISSING, wrong.state());
        assertEquals(Optional.empty(), wrong.get());
        assertEquals("Offers PathService, not OtherService", wrong.reason());
    }

    @Test
    void newPluginsNeedNoChangeInBurCore() {
        Plugin quest = plugin("BurQuest");
        assertEquals(IntegrationState.SERVICE_MISSING, api.integrations().status("burquest").state());
        offer(quest);
        announce(quest, "1.0.0", "1.0.0");
        assertEquals(List.of("akashic", "burenchant", "burfinal", "burpath", "burquest"),
                api.integrations().all().stream().map(status -> status.id()).toList());
        assertEquals(IntegrationState.AVAILABLE, api.integrations().status("BurQuest").state());
    }

    @Test
    void tellsOthersAboutChanges() {
        List<String> changes = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onChange(IntegrationChangeEvent event) {
                // Listeners already see the new state.
                assertEquals(event.getCurrent(), api.integrations().status(event.getCurrent().id()));
                changes.add(event.getPrevious().state() + " > " + event.getCurrent().state());
            }
        }, core);
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.0.0", "1.0.0");
        server.getPluginManager().disablePlugin(path);
        assertEquals(List.of("NOT_INSTALLED > SERVICE_MISSING", "SERVICE_MISSING > AVAILABLE",
                "AVAILABLE > DISABLED"), changes);
    }

    @Test
    void writesChangesIntoTheLogOnlyWhileTheServerRuns() {
        Plugin path = plugin("BurPath");
        assertEquals(List.of(), messages());
        new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP).callEvent();
        log.clear();
        offer(path);
        announce(path, "1.0.0", "1.0.0");
        assertEquals(List.of("BurPath 1.0.0, API 1.0.0: AVAILABLE - Offers PathService"), messages());

        log.clear();
        stopping = true;
        server.getPluginManager().disablePlugin(path);
        assertEquals(List.of(), messages());
    }

    @Test
    void nothingIsLeftOverWhenBurCoreStops() {
        Plugin path = plugin("BurPath");
        offer(path);
        announce(path, "1.0.0", "1.0.0");
        ServiceHandle<PathService> handle = handle();
        server.getPluginManager().disablePlugin(core);
        assertEquals(Optional.empty(), handle.get());
        assertEquals(IntegrationState.DISABLED, handle.state());
        assertEquals("BurCore was disabled", handle.reason());
    }

    @Test
    void refusesWrongAnnouncements() {
        Plugin path = plugin("BurPath");
        assertThrows(IllegalArgumentException.class,
                () -> api.integrations().announce(path, String.class, V1, V1));
        server.getPluginManager().disablePlugin(path);
        assertThrows(IllegalArgumentException.class, () -> announce(path, "1.0.0", "1.0.0"));
    }

    @Test
    void otherThreadsCanLookButNotChange() {
        Plugin path = plugin("BurPath");
        PathService service = offer(path);
        announce(path, "1.0.0", "1.0.0");
        assertSame(service, CompletableFuture.supplyAsync(() -> handle().get().orElseThrow()).join());
        CompletionException refused = assertThrows(CompletionException.class,
                () -> CompletableFuture.runAsync(() -> announce(path, "1.0.0", "1.0.0")).join());
        assertEquals(IllegalStateException.class, refused.getCause().getClass());
    }

    @Test
    void snapshotsCannotBeChanged() {
        assertThrows(UnsupportedOperationException.class, () -> api.integrations().all().clear());
    }

    private static Plugin plugin(String name) {
        return MockBukkit.createMockPlugin(name, "1.0.0");
    }

    private ServiceHandle<PathService> handle() {
        return api.integrations().handle("BurPath", PathService.class, V1);
    }

    private PathService offer(Plugin plugin) {
        PathService service = plugin::getName;
        server.getServicesManager().register(PathService.class, service, plugin, ServicePriority.Normal);
        return service;
    }

    private void announce(Plugin plugin, String version, String builtAgainst) {
        api.integrations().announce(plugin, PathService.class, ApiVersion.parse(version),
                ApiVersion.parse(builtAgainst));
    }
}
