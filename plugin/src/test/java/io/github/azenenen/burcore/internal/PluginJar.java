package io.github.azenenen.burcore.internal;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.jar.JarFile;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.plugin.MockBukkitURLClassLoader;

/**
 * Loads a jar in the way a server does: classes come from the jar of the plugin first, and then from those of other
 * plugins. MockBukkit itself would take them from the class path of the tests.
 */
final class PluginJar extends MockBukkitURLClassLoader {

    private static final String API = "io.github.azenenen.burcore.api.";

    private final List<PluginJar> all;
    private final boolean ownApi;
    private final String mainClass;

    private PluginJar(File jar, ServerMock server, PluginDescriptionFile description, File data, List<PluginJar> all,
                      boolean ownApi, String mainClass) throws IOException {
        super(jar, ServerMock.class.getClassLoader(), server, description, data);
        this.all = all;
        this.ownApi = ownApi;
        this.mainClass = mainClass;
    }

    /**
     * Loads the plugin without starting it.
     *
     * @param ownApi    whether a copy of the BurCore API in this jar is used, instead of the one the tests use
     * @param mainClass a class of the tests that replaces the main class of the plugin, or {@code null}
     */
    static Plugin load(File jar, ServerMock server, List<PluginJar> all, boolean ownApi, String mainClass) {
        try (JarFile file = new JarFile(jar)) {
            PluginDescriptionFile description =
                    new PluginDescriptionFile(file.getInputStream(file.getEntry("plugin.yml")));
            File data = new File(server.getPluginManager().getParentTemporaryDirectory(), description.getName());
            PluginJar loader = new PluginJar(jar, server, description, data, all, ownApi, mainClass);
            all.add(loader);
            Plugin plugin = (Plugin) loader
                    .loadClass(mainClass == null ? description.getMainClass() : mainClass)
                    .getConstructor().newInstance();
            server.getPluginManager().registerLoadedPlugin(plugin);
            plugin.onLoad();
            return plugin;
        } catch (IOException | InvalidDescriptionException | ReflectiveOperationException exception) {
            throw new AssertionError("Cannot load " + jar, exception);
        }
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        Class<?> own = own(name);
        if (own != null) {
            return own;
        }
        for (PluginJar other : all) {
            Class<?> found = other == this ? null : other.own(name);
            if (found != null) {
                return found;
            }
        }
        return super.loadClass(name, resolve);
    }

    private Class<?> own(String name) throws ClassNotFoundException {
        if (name.equals(mainClass)) {
            return replacement();
        }
        if (name.startsWith(API) && !ownApi || findResource(name.replace('.', '/') + ".class") == null) {
            return null;
        }
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            return loaded != null ? loaded : findClass(name);
        }
    }

    private Class<?> replacement() throws ClassNotFoundException {
        synchronized (getClassLoadingLock(mainClass)) {
            Class<?> loaded = findLoadedClass(mainClass);
            if (loaded != null) {
                return loaded;
            }
            try (InputStream file =
                         PluginJar.class.getResourceAsStream("/" + mainClass.replace('.', '/') + ".class")) {
                byte[] bytes = file.readAllBytes();
                return defineClass(mainClass, bytes, 0, bytes.length);
            } catch (IOException exception) {
                throw new ClassNotFoundException(mainClass, exception);
            }
        }
    }
}
