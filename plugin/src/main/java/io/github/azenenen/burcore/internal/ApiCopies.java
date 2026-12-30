package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.BurCoreApi;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.Plugin;

/**
 * Finds plugins that packaged the API into their own jar. For Java their copy is a different class with the same
 * name, so they would never find BurCore, without any error message.
 */
final class ApiCopies implements Listener {

    private static final String CLASS_FILE = BurCoreApi.class.getName().replace('.', '/') + ".class";

    private final Server server;
    private final Logger logger;
    private final Set<String> found = new TreeSet<>();

    ApiCopies(Server server, Logger logger) {
        this.server = server;
        this.logger = logger;
    }

    void start() {
        for (Plugin plugin : server.getPluginManager().getPlugins()) {
            if (plugin.isEnabled()) {
                check(plugin);
            }
        }
    }

    @EventHandler
    public void onEnable(PluginEnableEvent event) {
        check(event.getPlugin());
    }

    /** Names of plugins with a copy. */
    Set<String> found() {
        return Collections.unmodifiableSet(found);
    }

    private void check(Plugin plugin) {
        if (hasFile(plugin) && loadsOwnClass(plugin) && found.add(plugin.getName())) {
            logger.warning(plugin.getName() + " contains a copy of the BurCore API and can therefore not use BurCore. "
                    + "Its author has to use compileOnly instead of packaging it.");
        }
    }

    /** The class loader of a plugin only finds files in the jar of that plugin. */
    private static boolean hasFile(Plugin plugin) {
        try (InputStream file = plugin.getResource(CLASS_FILE)) {
            return file != null;
        } catch (IOException exception) {
            return false;
        }
    }

    private static boolean loadsOwnClass(Plugin plugin) {
        try {
            return Class.forName(BurCoreApi.class.getName(), false, plugin.getClass().getClassLoader())
                    != BurCoreApi.class;
        } catch (ClassNotFoundException | LinkageError exception) {
            return false;
        }
    }
}
