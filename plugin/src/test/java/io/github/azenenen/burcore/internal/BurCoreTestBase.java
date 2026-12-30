package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.azenenen.burcore.api.BurCoreApi;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Starts the real jar of BurCore on a simulated server. */
@SuppressWarnings({"unchecked", "removal"}) // ServerMock itself, and the only constructor for hits.
abstract class BurCoreTestBase {

    protected ServerMock server;
    protected World world;
    protected Plugin core;
    protected BurCoreApi api;
    protected boolean stopping;
    private final List<PluginJar> jars = new ArrayList<>();
    protected final List<LogRecord> log = new ArrayList<>();

    @BeforeEach
    void startServer() throws IOException {
        server = MockBukkit.mock(new ServerMock() {
            @Override
            public boolean isStopping() {
                return stopping;
            }
        });
        world = server.addSimpleWorld("world");
        beforeStart();
        core = load("burcore.jar");
        core.getLogger().addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                log.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        String config = config();
        if (config != null) {
            Files.createDirectories(core.getDataFolder().toPath());
            Files.writeString(core.getDataFolder().toPath().resolve("config.yml"), config);
        }
        server.getPluginManager().enablePlugin(core);
        api = server.getServicesManager().load(BurCoreApi.class);
    }

    @AfterEach
    void stopServer() throws IOException {
        MockBukkit.unmock();
        for (PluginJar jar : jars) {
            jar.close();
        }
    }

    /** Tests that cause problems on purpose remove them from the log. */
    @AfterEach
    void nothingFailedSilently() {
        assertEquals(List.of(), problems());
    }

    /** Lets a test load other plugins first. */
    protected void beforeStart() {
    }

    /** The content of config.yml, or {@code null} for the standard one. */
    protected String config() {
        return null;
    }

    /** Loads the jar whose path is in a system property, without starting it. */
    protected Plugin load(String property) {
        return load(new File(System.getProperty(property)), false, null);
    }

    /** See {@link PluginJar#load}. */
    protected Plugin load(File jar, boolean ownApi, String mainClass) {
        return PluginJar.load(jar, server, jars, ownApi, mainClass);
    }

    protected List<String> messages() {
        return log.stream().map(LogRecord::getMessage).toList();
    }

    protected List<String> problems() {
        return log.stream().filter(record -> record.getLevel().intValue() >= Level.WARNING.intValue())
                .map(LogRecord::getMessage).toList();
    }

    protected List<String> takeProblems() {
        List<String> problems = problems();
        log.clear();
        return problems;
    }

    protected PlayerMock join(String name) {
        PlayerMock player = new PlayerMock(server, name);
        server.addPlayer(player);
        return player;
    }

    protected LivingEntity zombie() {
        return (LivingEntity) world.spawnEntity(world.getSpawnLocation(), EntityType.ZOMBIE);
    }

    /** What a server does if a player really hits, unlike damage that a plugin deals in their name. */
    protected static EntityDamageEvent swing(PlayerMock player, LivingEntity victim, double damage) {
        new PrePlayerAttackEntityEvent(player, victim, true).callEvent();
        return melee(player, victim, damage);
    }

    protected static EntityDamageEvent melee(Entity attacker, LivingEntity victim, double damage) {
        return hit(attacker, attacker, victim, DamageCause.ENTITY_ATTACK, damage);
    }

    /** Calls the event that a server calls for a hit, and returns it with all changes. */
    protected static EntityDamageEvent hit(Entity attacker, Entity direct, Entity victim, DamageCause cause,
                                           double damage) {
        EntityDamageEvent event;
        if (attacker == null) {
            event = new EntityDamageEvent(victim, cause, DamageSource.builder(DamageType.GENERIC).build(), damage);
        } else {
            DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(attacker)
                    .withDirectEntity(direct).build();
            event = new EntityDamageByEntityEvent(direct, victim, cause, source, damage);
        }
        event.callEvent();
        return event;
    }
}
