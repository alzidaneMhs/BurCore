package io.github.azenenen.burcore.api.integration;

import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.Collection;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;

/** Tells which Bur plugins are there and whether their APIs can be used. */
@ApiStatus.NonExtendable
public interface Integrations {

    /**
     * Announces the API of your plugin, in {@code onEnable}. The service itself goes into Bukkit's
     * {@code ServicesManager}, before or after this. BurCore forgets the announcement when your plugin is disabled.
     * A second announcement replaces the first. Main thread only.
     *
     * @param provider     your plugin, which has to be enabled
     * @param service      the interface that you register in the {@code ServicesManager}
     * @param version      the version of your API, not of your plugin
     * @param builtAgainst always {@code ApiVersion.parse(BurCoreApi.API_VERSION)}
     * @throws IllegalArgumentException if the plugin is not enabled or the service is not an interface
     * @throws IllegalStateException    outside of the main thread, or after BurCore was disabled
     */
    void announce(Plugin provider, Class<?> service, ApiVersion version, ApiVersion builtAgainst);

    /** All known plugins, sorted by ID. An unmodifiable snapshot. Safe on every thread. */
    Collection<IntegrationStatus> all();

    /**
     * The state of one plugin, also of one that is not part of {@link #all()}. Safe on every thread.
     *
     * @param id the name of the plugin. Uppercase and lowercase make no difference
     */
    IntegrationStatus status(String id);

    /**
     * Creates access to the service of another plugin. This also works before the plugin is there. Safe on every
     * thread.
     *
     * @param id       the name of the plugin. Uppercase and lowercase make no difference
     * @param service  the interface of the service
     * @param required the version of that API you compiled against
     */
    <T> ServiceHandle<T> handle(String id, Class<T> service, ApiVersion required);
}
