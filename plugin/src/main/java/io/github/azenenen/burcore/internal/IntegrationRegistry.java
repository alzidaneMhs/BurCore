package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.integration.IntegrationChangeEvent;
import io.github.azenenen.burcore.api.integration.IntegrationState;
import io.github.azenenen.burcore.api.integration.IntegrationStatus;
import io.github.azenenen.burcore.api.integration.Integrations;
import io.github.azenenen.burcore.api.integration.ServiceHandle;
import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.event.server.ServiceEvent;
import org.bukkit.event.server.ServiceRegisterEvent;
import org.bukkit.event.server.ServiceUnregisterEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Follows the life of the other plugins. Everything is worked out when something changes, so that looking up a
 * service only reads a map.
 */
final class IntegrationRegistry implements Integrations, Listener {

    /** Shown in the status even if they are missing. Others appear once they announce an API. */
    private static final List<String> KNOWN = List.of("BurPath", "BurEnchant", "Akashic", "BurFinal");

    private record Announcement(Plugin plugin, Class<?> service, ApiVersion version, ApiVersion builtAgainst) {
    }

    /** @param instance {@code null} unless the plugin is available */
    private record Entry(IntegrationStatus status, Class<?> service, Object instance) {
    }

    private final Server server;
    private final Logger logger;
    private final ApiVersion coreVersion;
    private final boolean discoveryLog;
    private final Map<String, String> names = new TreeMap<>();
    private final Map<String, Announcement> announcements = new HashMap<>();
    private final Set<String> stopped = new HashSet<>();
    private boolean startupFinished;
    private volatile Map<String, Entry> entries = Map.of();
    private volatile boolean closed;

    IntegrationRegistry(Server server, Logger logger, ApiVersion coreVersion, boolean discoveryLog) {
        this.server = server;
        this.logger = logger;
        this.coreVersion = coreVersion;
        this.discoveryLog = discoveryLog;
    }

    void start() {
        KNOWN.forEach(name -> names.put(id(name), name));
        entries = examineAll();
    }

    /** From now on changes are worth a line in the log. */
    void startupFinished() {
        startupFinished = true;
    }

    /** Handles that other plugins still have lead nowhere from now on. */
    void close() {
        closed = true;
        entries = Map.of();
        announcements.clear();
    }

    @Override
    public void announce(Plugin provider, Class<?> service, ApiVersion version, ApiVersion builtAgainst) {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(builtAgainst, "builtAgainst");
        checkUsable(server, closed);
        if (!provider.isEnabled()) {
            throw new IllegalArgumentException(provider.getName() + " is not enabled. Announce the API in onEnable");
        }
        if (!service.isInterface()) {
            throw new IllegalArgumentException(service.getName() + " is not an interface");
        }
        String id = id(provider.getName());
        names.put(id, provider.getName());
        stopped.remove(id);
        announcements.put(id, new Announcement(provider, service, version, builtAgainst));
        refresh();
    }

    @Override
    public Collection<IntegrationStatus> all() {
        return entries.values().stream().map(Entry::status).toList();
    }

    @Override
    public IntegrationStatus status(String id) {
        String normalized = id(id);
        Entry entry = entries.get(normalized);
        if (entry != null) {
            return entry.status();
        }
        if (closed) {
            return new IntegrationStatus(normalized, id, Optional.empty(), Optional.empty(),
                    IntegrationState.DISABLED, "BurCore was disabled");
        }
        Plugin plugin = find(normalized);
        return status(normalized, plugin == null ? id : plugin.getName(), plugin, null,
                plugin == null ? IntegrationState.NOT_INSTALLED
                        : plugin.isEnabled() ? IntegrationState.SERVICE_MISSING : IntegrationState.NOT_ENABLED,
                plugin == null ? "Not installed"
                        : plugin.isEnabled() ? "Has not announced an API to BurCore" : "Is not running");
    }

    @Override
    public <T> ServiceHandle<T> handle(String id, Class<T> service, ApiVersion required) {
        return new Handle<>(id(id), Objects.requireNonNull(service, "service"),
                Objects.requireNonNull(required, "required"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEnable(PluginEnableEvent event) {
        String id = id(event.getPlugin().getName());
        if (names.containsKey(id)) {
            stopped.remove(id);
            refresh();
        }
    }

    /** Runs while the plugin still counts as enabled, so that nobody uses its service from here on. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDisable(PluginDisableEvent event) {
        String id = id(event.getPlugin().getName());
        if (names.containsKey(id)) {
            stopped.add(id);
            announcements.remove(id);
            refresh();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onService(ServiceRegisterEvent event) {
        serviceChanged(event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onService(ServiceUnregisterEvent event) {
        serviceChanged(event);
    }

    private void serviceChanged(ServiceEvent event) {
        if (announcements.containsKey(id(event.getProvider().getPlugin().getName()))) {
            refresh();
        }
    }

    private void refresh() {
        Map<String, Entry> before = entries;
        Map<String, Entry> after = examineAll();
        entries = after;
        List<IntegrationChangeEvent> changes = new ArrayList<>();
        after.forEach((id, entry) -> {
            IntegrationStatus current = entry.status();
            IntegrationStatus previous = before.containsKey(id) ? before.get(id).status()
                    : new IntegrationStatus(id, current.plugin(), current.pluginVersion(), Optional.empty(),
                            IntegrationState.SERVICE_MISSING, "Has not announced an API to BurCore");
            if (!current.equals(previous)) {
                changes.add(new IntegrationChangeEvent(previous, current));
            }
        });
        // Listeners may cause the next change, so the new state is complete before they hear of this one.
        changes.forEach(change -> {
            log(change.getCurrent());
            server.getPluginManager().callEvent(change);
        });
    }

    private void log(IntegrationStatus status) {
        String text = Diagnostics.describe(status);
        if (status.state() == IntegrationState.API_INCOMPATIBLE) {
            logger.warning(text);
        } else if (startupFinished && discoveryLog && !server.isStopping()) {
            logger.info(text);
        }
    }

    private Map<String, Entry> examineAll() {
        Map<String, Entry> result = new TreeMap<>();
        names.forEach((id, name) -> result.put(id, examine(id, name)));
        return Collections.unmodifiableMap(result);
    }

    private Entry examine(String id, String name) {
        Plugin plugin = find(id);
        Announcement announcement = announcements.get(id);
        if (plugin == null) {
            return entry(id, name, null, announcement, IntegrationState.NOT_INSTALLED, "Not installed");
        }
        if (stopped.contains(id)) {
            return entry(id, name, plugin, announcement, IntegrationState.DISABLED, "Was turned off");
        }
        if (!plugin.isEnabled()) {
            return entry(id, name, plugin, announcement, IntegrationState.NOT_ENABLED, "Has not started yet");
        }
        if (announcement == null) {
            return entry(id, name, plugin, null, IntegrationState.SERVICE_MISSING,
                    "Runs, but has not announced an API to BurCore");
        }
        if (!coreVersion.supports(announcement.builtAgainst())) {
            return entry(id, name, plugin, announcement, IntegrationState.API_INCOMPATIBLE, "Was made for BurCore API "
                    + announcement.builtAgainst() + ", but " + coreVersion + " is running");
        }
        Object instance = instance(announcement);
        if (instance == null) {
            return entry(id, name, plugin, announcement, IntegrationState.SERVICE_MISSING, "Announced "
                    + announcement.service().getSimpleName() + ", but does not offer it as a service");
        }
        return new Entry(status(id, name, plugin, announcement, IntegrationState.AVAILABLE,
                "Offers " + announcement.service().getSimpleName()), announcement.service(), instance);
    }

    /** Only a service that comes from the plugin itself counts. Another plugin could offer the same interface. */
    private Object instance(Announcement announcement) {
        for (RegisteredServiceProvider<?> service : server.getServicesManager()
                .getRegistrations(announcement.plugin())) {
            if (service.getService() == announcement.service()) {
                return service.getProvider();
            }
        }
        return null;
    }

    private static Entry entry(String id, String name, Plugin plugin, Announcement announcement,
                               IntegrationState state, String reason) {
        return new Entry(status(id, name, plugin, announcement, state, reason),
                announcement == null ? null : announcement.service(), null);
    }

    private static IntegrationStatus status(String id, String name, Plugin plugin, Announcement announcement,
                                            IntegrationState state, String reason) {
        return new IntegrationStatus(id, name,
                Optional.ofNullable(plugin).map(found -> found.getPluginMeta().getVersion()),
                Optional.ofNullable(announcement).map(Announcement::version), state, reason);
    }

    private Plugin find(String id) {
        for (Plugin plugin : server.getPluginManager().getPlugins()) {
            if (id(plugin.getName()).equals(id)) {
                return plugin;
            }
        }
        return null;
    }

    static String id(String pluginName) {
        return pluginName.toLowerCase(Locale.ROOT);
    }

    /** For the methods of the API that change something. */
    static void checkUsable(Server server, boolean closed) {
        if (!server.isPrimaryThread()) {
            throw new IllegalStateException("BurCore can only be changed on the main thread");
        }
        if (closed) {
            throw new IllegalStateException("BurCore was disabled");
        }
    }

    private final class Handle<T> implements ServiceHandle<T> {

        private final String id;
        private final Class<T> service;
        private final ApiVersion required;

        private Handle(String id, Class<T> service, ApiVersion required) {
            this.id = id;
            this.service = service;
            this.required = required;
        }

        @Override
        public Optional<T> get() {
            Entry entry = entries.get(id);
            return usable(entry) ? Optional.of(service.cast(entry.instance())) : Optional.empty();
        }

        @Override
        public IntegrationState state() {
            Entry entry = entries.get(id);
            if (entry == null || entry.instance() == null) {
                return status(id).state();
            }
            return usable(entry) ? IntegrationState.AVAILABLE
                    : entry.service() == service ? IntegrationState.API_INCOMPATIBLE : IntegrationState.SERVICE_MISSING;
        }

        @Override
        public String reason() {
            Entry entry = entries.get(id);
            if (entry == null || entry.instance() == null || usable(entry)) {
                return status(id).reason();
            }
            if (entry.service() == service) {
                return "Version " + required + " of its API is needed, but it offers "
                        + entry.status().apiVersion().orElseThrow();
            }
            if (entry.service().getName().equals(service.getName())) {
                return "There are two copies of " + service.getName() + ". Only the jar of "
                        + entry.status().plugin() + " may contain it";
            }
            return "Offers " + entry.service().getSimpleName() + ", not " + service.getSimpleName();
        }

        private boolean usable(Entry entry) {
            return entry != null && entry.instance() != null && entry.service() == service
                    && entry.status().apiVersion().orElseThrow().supports(required);
        }
    }
}
