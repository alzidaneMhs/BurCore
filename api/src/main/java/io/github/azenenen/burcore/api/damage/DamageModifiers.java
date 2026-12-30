package io.github.azenenen.burcore.api.damage;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;

/**
 * Lets several plugins change the same damage in a fixed order without overwriting each other.
 *
 * <p>BurCore calculates once per damage event, first at the priority {@code HIGHEST}. A plugin must not change the same
 * thing a second time in its own listener. {@code /kill} is never changed.
 */
@ApiStatus.NonExtendable
public interface DamageModifiers {

    /**
     * Adds a contributor. A plugin can have several. BurCore removes them when the plugin is disabled. Main thread
     * only.
     *
     * @throws IllegalArgumentException if the plugin is not enabled or the contributor is already registered
     * @throws IllegalStateException    outside of the main thread, or after BurCore was disabled
     */
    void register(Plugin owner, DamageContributor contributor);

    /**
     * Removes a contributor. Does nothing if it is not registered. Main thread only.
     *
     * @throws IllegalStateException outside of the main thread
     */
    void unregister(DamageContributor contributor);
}
