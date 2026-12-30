package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.github.azenenen.burcore.api.integration.IntegrationState;
import io.github.azenenen.burcore.api.version.ApiVersion;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Another plugin, in its own jar with its own class loader, uses BurCore. */
class ExampleTest extends BurCoreTestBase {

    @Test
    void anotherJarOffersAndContributes() {
        Plugin example = load("burcore.example");
        server.getPluginManager().enablePlugin(example);
        assertNotSame(getClass().getClassLoader(), example.getClass().getClassLoader());
        assertEquals(IntegrationState.AVAILABLE, api.integrations().status("BurCoreExample").state());
        RegisteredServiceProvider<?> service = server.getServicesManager().getRegistrations(example).iterator().next();
        assertSame(service.getProvider(), api.integrations().handle("BurCoreExample", service.getService(),
                ApiVersion.parse("1.0.0")).get().orElseThrow());

        PlayerMock player = join("Player");
        LivingEntity zombie = zombie();
        assertEquals(6, swing(player, zombie, 6).getDamage());
        player.setSneaking(true);
        assertEquals(9, swing(player, zombie, 6).getDamage());
        assertEquals(6, melee(player, zombie, 6).getDamage());
        assertEquals(6, hit(player, player, zombie, DamageCause.MAGIC, 6).getDamage());

        server.getPluginManager().disablePlugin(example);
        assertEquals(6, swing(player, zombie, 6).getDamage());
        assertEquals(IntegrationState.DISABLED, api.integrations().status("BurCoreExample").state());
    }

    /** What happens if somebody uses "implementation" and shades the API. */
    @Test
    void aPluginWithItsOwnCopyOfTheApiIsReported(@TempDir Path folder) throws IOException {
        Path shaded = folder.resolve("shaded.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(shaded))) {
            copy(new File(System.getProperty("burcore.example")), "", output);
            copy(new File(System.getProperty("burcore.jar")), "io/github/azenenen/burcore/api/", output);
        }
        Plugin example = load(shaded.toFile(), true, null);
        server.getPluginManager().enablePlugin(example);

        // It runs, but does not find BurCore, because its BurCoreApi is another class.
        assertEquals(IntegrationState.SERVICE_MISSING, api.integrations().status("BurCoreExample").state());
        assertEquals(List.of("BurCoreExample contains a copy of the BurCore API and can therefore not use BurCore. "
                + "Its author has to use compileOnly instead of packaging it."), takeProblems());
    }

    private static void copy(File from, String prefix, JarOutputStream to) throws IOException {
        try (JarFile jar = new JarFile(from)) {
            for (JarEntry entry : jar.stream().filter(one -> !one.isDirectory() && one.getName().startsWith(prefix)
                    && !one.getName().startsWith("META-INF")).toList()) {
                to.putNextEntry(new JarEntry(entry.getName()));
                jar.getInputStream(entry).transferTo(to);
                to.closeEntry();
            }
        }
    }
}
