package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burcore.api.BurKeys;
import io.github.azenenen.burcore.api.damage.DamageContext;
import io.github.azenenen.burcore.api.damage.DamageContributor;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageScene;
import io.github.azenenen.burcore.api.damage.DamageStage;
import io.github.azenenen.burcore.api.integration.IntegrationState;
import io.github.azenenen.burcore.api.integration.IntegrationStatus;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.entity.ZombieMock;

/** BurCore together with the real jars of the other plugins, which connect to it on their own. */
class EcosystemTest extends BurCoreTestBase {

    private final List<String> errors = new ArrayList<>();

    /** The plugins close menus when they stop, and the simulated players do not have the inventory they look at. */
    @AfterEach
    void playersLeave() {
        List.copyOf(server.getOnlinePlayers()).forEach(player -> ((PlayerMock) player).disconnect());
    }

    @ParameterizedTest
    @ValueSource(strings = {"BurEnchant", "Akashic", "BurPath"})
    void everyPluginRunsAloneWithBurCore(String name) {
        Plugin plugin = start(name);
        assertTrue(plugin.isEnabled());
        assertEquals(List.of(), errors);

        for (IntegrationStatus status : api.integrations().all()) {
            assertEquals(status.plugin().equals(name) ? IntegrationState.AVAILABLE
                    : IntegrationState.NOT_INSTALLED, status.state());
        }
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(IntegrationState.DISABLED, api.integrations().status(name).state());
        assertEquals(List.of(), errors);
    }

    @Test
    void allPluginsRunTogether() {
        for (String name : List.of("BurEnchant", "Akashic", "BurPath")) {
            assertTrue(start(name).isEnabled(), name);
        }
        assertEquals(List.of(), errors);

        new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP).callEvent();
        assertEquals(List.of(
                "BurCore 1.0.0, API 1.0.0, on ServerMock 1.21.11",
                "Akashic 0.1.0, API 1.0.0: AVAILABLE - Offers AkashicApi",
                "BurEnchant 0.1.0, API 1.0.0: AVAILABLE - Offers BurEnchantApi",
                "BurFinal: NOT_INSTALLED - Not installed",
                "BurPath 1.0.0, API 1.0.0: AVAILABLE - Offers BurPathApi",
                "Damage: Akashic (WEAPON), BurEnchant (ENCHANTMENT), BurPath (PLAYER)"), messages());
    }

    /** As if its connection was not there. The tests of BurFinal itself run its real jar together with BurCore. */
    @Test
    void aBurFinalThatDoesNotUseBurCoreIsNoProblem() {
        for (String name : List.of("BurEnchant", "Akashic", "BurPath")) {
            start(name);
        }
        MockBukkit.createMockPlugin("BurFinal", "0.1.0");
        new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP).callEvent();
        assertTrue(messages().contains("BurFinal 0.1.0: SERVICE_MISSING - Runs, but has not announced an API to BurCore"),
                messages().toString());
        for (String name : List.of("BurEnchant", "Akashic", "BurPath")) {
            assertEquals(IntegrationState.AVAILABLE, api.integrations().status(name).state());
        }
        assertEquals(List.of(), errors);
    }

    /** The reason for "loadbefore" in plugin.yml. If this order changes, plugins check outdated damage. */
    @Test
    @SuppressWarnings("deprecation") // PluginMeta names it differently and MockBukkit does not have it.
    void burCoreCalculatesBeforeTheChecksForDeadlyDamage() {
        assertEquals(List.of("BurPath", "BurEnchant", "Akashic"), core.getDescription().getLoadBefore());
        for (String name : List.of("BurEnchant", "Akashic", "BurPath")) {
            assertTrue(start(name).getDescription().getSoftDepend().contains("BurCore"), name);
        }
        TreeMap<EventPriority, List<String>> order = new TreeMap<>();
        for (RegisteredListener listener : EntityDamageEvent.getHandlerList().getRegisteredListeners()) {
            order.computeIfAbsent(listener.getPriority(), priority -> new ArrayList<>())
                    .add(listener.getPlugin().getName());
        }
        assertEquals("BurCore", order.get(EventPriority.HIGHEST).getFirst());
        assertTrue(order.get(EventPriority.HIGHEST).containsAll(List.of("BurEnchant", "BurPath")), order.toString());
        assertTrue(order.get(EventPriority.NORMAL).containsAll(List.of("Akashic", "BurPath")), order.toString());
        assertTrue(order.get(EventPriority.HIGH).contains("BurEnchant"), order.toString());
        assertTrue(order.get(EventPriority.LOW).contains("BurPath"), order.toString());
    }

    /** An enchantment and BurCore change the same hit, and neither of them twice. */
    @Test
    void enchantmentsAndModifiersCountOnceEach() throws ReflectiveOperationException {
        Plugin enchant = start("BurEnchant");
        ItemStack sword = enchanted(enchant, "burenchant:berserker");
        PlayerMock player = join("Player");
        player.getInventory().setItemInMainHand(sword);
        player.setHealth(4);

        double enchanted = swing(player, zombie(), 10).getDamage();
        assertTrue(enchanted > 10, "The enchantment did nothing");

        Plugin example = load("burcore.example");
        server.getPluginManager().enablePlugin(example);
        player.setSneaking(true);
        assertEquals(enchanted * 1.5, swing(player, zombie(), 10).getDamage(), 1e-9);
        assertEquals(List.of(), errors);
    }

    /** Corruption hurts every second in the name of the player, which looks like another blow with the sword. */
    @Test
    void whatAnEnchantmentDoesLaterIsNoSwing() throws ReflectiveOperationException {
        Plugin enchant = start("BurEnchant");
        server.getPluginManager().enablePlugin(load("burcore.example"));
        PlayerMock player = join("Player");
        player.getInventory().setItemInMainHand(enchanted(enchant, "burenchant:plaguebringer"));
        player.setSneaking(true);
        List<Double> damage = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onDamage(EntityDamageEvent event) {
                damage.add(event.getDamage());
            }
        }, core);

        assertEquals(9, swing(player, realisticZombie(), 6).getDamage());
        server.getScheduler().performTicks(41);
        assertEquals(List.of(9.0, 2.0, 2.0), damage);
        assertEquals(List.of(), errors);
    }

    /** Damage by a plugin causes an event, as on a real server. The simulated one only takes the health. */
    private LivingEntity realisticZombie() {
        ZombieMock zombie = new ZombieMock(server, UUID.randomUUID()) {
            private double lastDamage;

            @Override
            public void damage(double amount, Entity source) {
                super.damage(melee(source, this, amount).getDamage(), source);
            }

            @Override
            public double getLastDamage() {
                return lastDamage;
            }

            @Override
            public void setLastDamage(double damage) {
                lastDamage = damage;
            }
        };
        zombie.setLocation(world.getSpawnLocation());
        server.registerEntity(zombie);
        return zombie;
    }

    /** What every plugin knows about one blow arrives in the same place. */
    @Test
    void everybodyTellsWhatTheyKnowAboutAHit() throws ReflectiveOperationException {
        Plugin enchant = start("BurEnchant");
        Plugin akashic = start("Akashic");
        Plugin path = start("BurPath");
        PlayerMock attacker = walking(path, "Attacker", "sun", 4);
        PlayerMock victim = walking(path, "Victim", "frost", 2);
        List<DamageContext> hits = observe();
        ItemStack saber = (ItemStack) ((Optional<?>) call(akashic, "createWeapon", BurKeys.parse("akashic:echo_saber")))
                .orElseThrow();
        attacker.getInventory().setItemInMainHand(enchanted(enchant, "burenchant:berserker", saber));

        swing(attacker, victim, 6);
        DamageContext blow = hits.getFirst();
        assertEquals(Optional.of(BurKeys.parse("akashic:echo_saber")), blow.weapon());
        assertEquals(Set.of(BurKeys.parse("burenchant:berserker")), blow.enchantments());
        assertEquals(Optional.of(BurKeys.parse("burpath:sun")), blow.path());
        assertEquals(OptionalInt.of(4), blow.pathTier());
        assertEquals(Optional.of(BurKeys.parse("burpath:frost")), blow.victimPath());
        assertEquals(OptionalInt.of(2), blow.victimPathTier());

        hits.clear();
        melee(attacker, victim, 6);
        assertEquals(Optional.empty(), hits.getFirst().weapon(), "damage in the name of the player");
        assertEquals(Set.of(), hits.getFirst().enchantments());
        assertEquals(Optional.of(BurKeys.parse("burpath:sun")), hits.getFirst().path());

        hits.clear();
        melee(zombie(), victim, 6);
        assertEquals(Optional.empty(), hits.getFirst().path());
        assertEquals(Optional.of(BurKeys.parse("burpath:frost")), hits.getFirst().victimPath());
        assertEquals(List.of(), errors);
    }

    /** Minecraft does not announce the stab of a spear like the blow of a sword. */
    @Test
    @SuppressWarnings("removal") // The only constructor for hits.
    void theStabOfASpearNamesTheSpear() throws ReflectiveOperationException {
        Plugin akashic = start("Akashic");
        PlayerMock player = walking(start("BurPath"), "Attacker", "storm", 3);
        player.getInventory().setItemInMainHand((ItemStack) ((Optional<?>) call(akashic, "createWeapon",
                BurKeys.parse("akashic:skypiercer"))).orElseThrow());
        List<DamageContext> hits = observe();
        new EntityDamageByEntityEvent(player, zombie(), DamageCause.ENTITY_ATTACK, DamageSource.builder(DamageType.SPEAR)
                .withCausingEntity(player).withDirectEntity(player).build(), 6).callEvent();
        assertEquals(Optional.of(BurKeys.parse("akashic:skypiercer")), hits.getFirst().weapon());
        assertTrue(hits.getFirst().tags().contains("swing"));
        assertEquals(Optional.of(BurKeys.parse("burpath:storm")), hits.getFirst().path());
        assertEquals(List.of(), errors);
    }

    /** The connections only inform. Whoever installs BurCore gets the same balance as before. */
    @Test
    void theConnectionsDoNotChangeDamage() throws ReflectiveOperationException {
        Plugin enchant = start("BurEnchant");
        start("Akashic");
        PlayerMock attacker = walking(start("BurPath"), "Attacker", "sun", 5);
        attacker.getInventory().setItemInMainHand(enchanted(enchant, "burenchant:berserker"));
        attacker.setHealth(4);
        double with = swing(attacker, zombie(), 6).getDamage();
        assertTrue(with > 6, "Neither the enchantment nor the Path did anything");
        server.getPluginManager().disablePlugin(core);
        assertEquals(with, swing(attacker, zombie(), 6).getDamage());
        assertEquals(List.of(), errors);
    }

    /** A player whom an administrator has given a Path. The database of BurPath works in the background. */
    private PlayerMock walking(Plugin burPath, String name, String path, int tier) throws ReflectiveOperationException {
        PlayerMock player = new PlayerMock(server, name) {
            @Override
            public float getAttackCooldown() {
                return 1;
            }
        };
        server.addPlayer(player);
        player.setOp(true);
        until(() -> server.dispatchCommand(server.getConsoleSender(), "burpath admin setpath " + name + " " + path),
                () -> profile(burPath, player).contains("pathId=" + path + ","));
        until(() -> server.dispatchCommand(server.getConsoleSender(), "burpath admin settier " + name + " " + tier),
                () -> profile(burPath, player).contains("tier=" + tier + ","));
        return player;
    }

    private String profile(Plugin burPath, PlayerMock player) {
        try {
            return call(burPath, "profile", player).toString();
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    /** Repeats a command until it has worked, because the player may still be loading. */
    private void until(Runnable command, BooleanSupplier done) {
        long end = System.nanoTime() + 10_000_000_000L;
        for (int round = 0; !done.getAsBoolean(); round++) {
            assertTrue(System.nanoTime() < end, "BurPath did not answer");
            if (round % 50 == 0) {
                command.run();
            }
            LockSupport.parkNanos(2_000_000);
            server.getScheduler().performOneTick();
        }
    }

    private List<DamageContext> observe() {
        List<DamageContext> hits = new ArrayList<>();
        api.damage().register(MockBukkit.createMockPlugin("Observer"), new DamageContributor() {
            @Override
            public DamageStage stage() {
                return DamageStage.TARGET;
            }

            @Override
            public Collection<DamageModifier> modifiers(DamageScene scene, DamageContext context) {
                hits.add(context);
                return List.of();
            }
        });
        return hits;
    }

    /** Calls the API of a plugin, whose classes only its own jar has. */
    private Object call(Plugin plugin, String method, Object... arguments) throws ReflectiveOperationException {
        RegisteredServiceProvider<?> service = server.getServicesManager().getRegistrations(plugin).iterator().next();
        Method found = Arrays.stream(service.getService().getMethods())
                .filter(one -> one.getName().equals(method)).findFirst().orElseThrow();
        return found.invoke(service.getProvider(), arguments);
    }

    private ItemStack enchanted(Plugin enchant, String id) throws ReflectiveOperationException {
        return enchanted(enchant, id, new ItemStack(Material.DIAMOND_SWORD));
    }

    private ItemStack enchanted(Plugin enchant, String id, ItemStack item) throws ReflectiveOperationException {
        return (ItemStack) ((Optional<?>) call(enchant, "apply", item, BurKeys.parse(id), 1)).orElseThrow();
    }

    private Plugin start(String name) {
        File jar = Arrays.stream(System.getProperty("burcore.ecosystem").split(File.pathSeparator)).map(File::new)
                .filter(file -> file.getName().startsWith(name + "-")).findFirst().orElseThrow();
        assertTrue(jar.isFile(), jar + " is missing. Build " + name + " first");
        Plugin plugin = load(jar, false,
                name.equals("BurPath") ? "io.github.azenenen.burpath.SimulatedBurPath" : null);
        plugin.getLogger().addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel() == Level.SEVERE) {
                    errors.add(name + ": " + record.getMessage() + " " + record.getThrown());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        server.getPluginManager().enablePlugin(plugin);
        return plugin;
    }
}
