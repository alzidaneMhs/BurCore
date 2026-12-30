package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burcore.api.BurKeys;
import io.github.azenenen.burcore.api.damage.DamageContext;
import io.github.azenenen.burcore.api.damage.DamageContributor;
import io.github.azenenen.burcore.api.damage.DamageDetails;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageOperation;
import io.github.azenenen.burcore.api.damage.DamageScene;
import io.github.azenenen.burcore.api.damage.DamageStage;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class DamageTest extends BurCoreTestBase {

    /** A contributor out of lambdas. */
    private record Contributor(DamageStage stage, BiConsumer<DamageScene, DamageDetails> description,
                               BiFunction<DamageScene, DamageContext, Collection<DamageModifier>> answer)
            implements DamageContributor {

        @Override
        public void describe(DamageScene scene, DamageDetails details) {
            description.accept(scene, details);
        }

        @Override
        public Collection<DamageModifier> modifiers(DamageScene scene, DamageContext context) {
            return answer.apply(scene, context);
        }
    }

    private Plugin path;
    private Plugin akashic;
    private PlayerMock player;
    private LivingEntity zombie;

    @BeforeEach
    void createPlugins() {
        path = MockBukkit.createMockPlugin("BurPath", "1.0.0");
        akashic = MockBukkit.createMockPlugin("Akashic", "1.0.0");
        player = join("Player");
        zombie = zombie();
    }

    @Test
    void withoutContributorsNothingChanges() {
        assertEquals(6, melee(player, zombie, 6).getDamage());
    }

    @Test
    void severalPluginsChangeTheSameHitInOrder() {
        // Registered the wrong way round on purpose.
        contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.MULTIPLY_TOTAL, 0.5));
        contribute(akashic, DamageStage.WEAPON, modifier("akashic:edge", DamageOperation.ADD, 4));
        assertEquals(15, melee(player, zombie, 6).getDamage());
    }

    @Test
    void changesByOtherListenersAreTheBaseAndDeadlyChecksSeeTheResult() {
        List<Double> seen = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.HIGH)
            public void likeBurEnchant(EntityDamageEvent event) {
                event.setDamage(event.getDamage() + 4);
            }

            @EventHandler(priority = EventPriority.HIGHEST)
            public void likeTheCheckForDeadlyDamage(EntityDamageEvent event) {
                seen.add(event.getDamage());
            }
        }, akashic);
        contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.MULTIPLY_TOTAL, 1));
        assertEquals(20, melee(player, zombie, 6).getDamage());
        assertEquals(List.of(20.0), seen);
    }

    @Test
    void contributorsShareWhatTheyKnow() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
        List<DamageContext> contexts = new ArrayList<>();
        register(path, DamageStage.PLAYER, (scene, details) -> {
            details.path(BurKeys.parse("burpath:void"), 4);
            details.victimPath(BurKeys.parse("burpath:frost"), 2);
        }, (scene, context) -> {
                    contexts.add(context);
                    return List.of();
                });
        register(akashic, DamageStage.WEAPON, (scene, details) -> {
            assertEquals(Material.NETHERITE_SWORD, scene.weapon().orElseThrow().getType());
            details.weapon(BurKeys.parse("akashic:abyssal_blade"));
            details.enchantment(BurKeys.parse("burenchant:inferno"));
            details.boss(BurKeys.parse("burfinal:abyssal_monarch"));
            details.tag("Void");
        }, (scene, context) -> List.of());
        swing(player, zombie, 6);

        DamageContext context = contexts.getFirst();
        assertEquals(Optional.of(player.getUniqueId()), context.attacker());
        assertEquals(zombie.getUniqueId(), context.victim());
        assertEquals(DamageCause.ENTITY_ATTACK, context.cause());
        assertEquals(6, context.baseDamage());
        assertEquals(Optional.of(BurKeys.parse("akashic:abyssal_blade")), context.weapon());
        assertEquals(Set.of(BurKeys.parse("burenchant:inferno")), context.enchantments());
        assertEquals(Optional.of(BurKeys.parse("burpath:void")), context.path());
        assertEquals(OptionalInt.of(4), context.pathTier());
        assertEquals(Optional.of(BurKeys.parse("burpath:frost")), context.victimPath());
        assertEquals(OptionalInt.of(2), context.victimPathTier());
        assertEquals(Optional.of(BurKeys.parse("burfinal:abyssal_monarch")), context.boss());
        assertEquals(Set.of("physical", "melee", "swing", "void", "boss"), context.tags());
        assertThrows(UnsupportedOperationException.class, () -> context.tags().add("fire"));
        assertThrows(UnsupportedOperationException.class, () -> context.enchantments().clear());
    }

    @Test
    void whatNobodyKnowsStaysEmpty() {
        List<DamageContext> contexts = new ArrayList<>();
        register(path, DamageStage.PLAYER, (scene, details) -> assertTrue(scene.weapon().isEmpty()),
                (scene, context) -> {
                    contexts.add(context);
                    return List.of();
                });
        hit(null, null, zombie, DamageCause.LAVA, 4);
        hit(null, null, zombie, DamageCause.LAVA, 4);

        DamageContext context = contexts.getFirst();
        assertEquals(Optional.empty(), context.attacker());
        assertEquals(Optional.empty(), context.weapon());
        assertEquals(Optional.empty(), context.path());
        assertEquals(OptionalInt.empty(), context.pathTier());
        assertEquals(Optional.empty(), context.victimPath());
        assertEquals(OptionalInt.empty(), context.victimPathTier());
        assertEquals(Optional.empty(), context.boss());
        assertEquals(Set.of("fire", "environmental"), context.tags());
        assertNotEquals(context.id(), contexts.get(1).id());
    }

    @Test
    void theFirstToNameAWeaponOrPathIsRight() {
        List<DamageContext> contexts = new ArrayList<>();
        register(akashic, DamageStage.WEAPON, (scene, details) -> details.weapon(BurKeys.parse("akashic:first")),
                (scene, context) -> List.of());
        register(path, DamageStage.PLAYER, (scene, details) -> {
            details.weapon(BurKeys.parse("burpath:second"));
            details.path(BurKeys.parse("burpath:sun"), 1);
            details.path(BurKeys.parse("burpath:void"), 5);
            details.victimPath(BurKeys.parse("burpath:frost"), 2);
            details.victimPath(BurKeys.parse("burpath:stone"), 3);
        }, (scene, context) -> {
            contexts.add(context);
            return List.of();
        });
        melee(player, zombie, 6);
        assertEquals("akashic:first", contexts.getFirst().weapon().orElseThrow().toString());
        assertEquals("burpath:sun", contexts.getFirst().path().orElseThrow().toString());
        assertEquals(1, contexts.getFirst().pathTier().orElseThrow());
        assertEquals("burpath:frost", contexts.getFirst().victimPath().orElseThrow().toString());
        assertEquals(2, contexts.getFirst().victimPathTier().orElseThrow());
    }

    @Test
    void tagsLimitModifiers() {
        contribute(path, DamageStage.PLAYER,
                modifier("burpath:sun", DamageOperation.ADD, 3).onlyWith("fire"),
                modifier("burpath:both", DamageOperation.ADD, 10).onlyWith("fire", "melee"));
        assertEquals(6, melee(player, zombie, 6).getDamage());
        assertEquals(9, hit(null, null, zombie, DamageCause.LAVA, 6).getDamage());
    }

    @Test
    void onlyRealBlowsAreSwings() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:blow", DamageOperation.ADD, 3).onlyWith("swing"));
        assertEquals(9, swing(player, zombie, 6).getDamage());
        assertEquals(6, melee(player, zombie, 6).getDamage(), "a blow counts once");
        assertEquals(6, melee(zombie, player, 6).getDamage(), "creatures");

        new PrePlayerAttackEntityEvent(player, zombie, true).callEvent();
        assertEquals(6, melee(player, zombie(), 6).getDamage(), "somebody else");
        assertEquals(6, melee(join("Other"), zombie, 6).getDamage(), "by somebody else");
        assertEquals(6, hit(player, player, zombie, DamageCause.ENTITY_SWEEP_ATTACK, 6).getDamage());
        server.getScheduler().performOneTick();
        assertEquals(6, melee(player, zombie, 6).getDamage(), "too late");
        assertEquals(9, swing(player, zombie, 6).getDamage());

        new PrePlayerAttackEntityEvent(player, zombie, false).callEvent();
        assertEquals(6, melee(player, zombie, 6).getDamage(), "not going to attack");
    }

    @Test
    void theWeaponIsOnlyWhatReallyHit() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
        zombie.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        List<Optional<Material>> weapons = new ArrayList<>();
        register(path, DamageStage.PLAYER,
                (scene, details) -> weapons.add(scene.weapon().map(ItemStack::getType)),
                (scene, context) -> List.of());
        swing(player, zombie, 6);
        hit(player, player, zombie, DamageCause.ENTITY_SWEEP_ATTACK, 6);
        melee(zombie, player, 6);
        melee(player, zombie, 6);
        hit(player, player, zombie, DamageCause.MAGIC, 6);
        assertEquals(List.of(Optional.of(Material.NETHERITE_SWORD), Optional.of(Material.NETHERITE_SWORD),
                Optional.of(Material.IRON_AXE), Optional.empty(), Optional.empty()), weapons);
    }

    @Test
    void spearsAreSwingsWithoutBeingAnnounced() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:blow", DamageOperation.ADD, 3).onlyWith("swing"));
        assertEquals(9, spear(player, zombie).getDamage());
        assertEquals(6, spear(zombie, player).getDamage());
    }

    /** BurEnchant does this with some enchantments, before BurCore has calculated the blow. */
    @Test
    void damageInTheMiddleOfABlowDoesNotTakeItsPlace() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:blow", DamageOperation.ADD, 3).onlyWith("swing"));
        List<Double> inner = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            private boolean running;

            @EventHandler(priority = EventPriority.HIGH)
            public void hurtAgain(EntityDamageEvent event) {
                if (!running) {
                    running = true;
                    inner.add(melee(player, zombie, 1).getDamage());
                }
            }
        }, akashic);
        assertEquals(9, swing(player, zombie, 6).getDamage());
        assertEquals(List.of(1.0), inner);
    }

    @Test
    void theDamageOfAbilitiesIsMagic() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:ward", DamageOperation.ADD, -3).onlyWith("magic"));
        for (DamageCause cause : List.of(DamageCause.MAGIC, DamageCause.SONIC_BOOM, DamageCause.THORNS)) {
            assertEquals(3, hit(player, player, zombie, cause, 6).getDamage(), cause.name());
        }
    }

    @Test
    void theSameModifierCountsOnce() {
        DamageModifier bonus = modifier("burpath:bonus", DamageOperation.ADD, 3);
        contribute(path, DamageStage.PLAYER, bonus, bonus);
        contribute(path, DamageStage.PLAYER, bonus);
        assertEquals(9, melee(player, zombie, 6).getDamage());
    }

    @Test
    void damageDealtByAContributorDoesNotStartOver() {
        List<Double> inner = new ArrayList<>();
        register(path, DamageStage.PLAYER, (scene, details) -> { }, (scene, context) -> {
            inner.add(melee(player, zombie, 1).getDamage());
            return List.of(modifier("burpath:bonus", DamageOperation.ADD, 3));
        });
        assertEquals(9, melee(player, zombie, 6).getDamage());
        assertEquals(List.of(1.0), inner);
        // The guard is open again.
        assertEquals(9, melee(player, zombie, 6).getDamage());
    }

    @Test
    void aBrokenContributorDoesNotTakeOthersDown() {
        contribute(akashic, DamageStage.WEAPON, modifier("akashic:edge", DamageOperation.ADD, 4));
        register(path, DamageStage.PLAYER, (scene, details) -> { }, (scene, context) -> {
            throw new NoSuchMethodError("made for another version");
        });
        for (int count = 0; count < 5; count++) {
            assertEquals(10, melee(player, zombie, 6).getDamage());
        }
        assertEquals(List.of("BurPath failed to give its modifiers. The hit is calculated without it. Further mistakes "
                + "are not logged for a minute."), takeProblems());
    }

    @Test
    void aContributorThatCannotDescribeTheHitIsLeftOut() {
        register(path, DamageStage.PLAYER, (scene, details) -> details.path(BurKeys.parse("burpath:sun"), -1),
                (scene, context) -> List.of(modifier("burpath:bonus", DamageOperation.ADD, 3)));
        assertEquals(6, melee(player, zombie, 6).getDamage());
        assertTrue(takeProblems().getFirst().startsWith("BurPath failed to describe a hit"));
    }

    @Test
    void detailsCannotBeKept() {
        List<DamageDetails> kept = new ArrayList<>();
        register(path, DamageStage.PLAYER, (scene, details) -> kept.add(details), (scene, context) -> List.of());
        melee(player, zombie, 6);
        assertThrows(IllegalStateException.class, () -> kept.getFirst().tag("fire"));
    }

    @Test
    void refusesModifiersInTheNameOfOthersAndLateBases() {
        contribute(path, DamageStage.PLAYER, modifier("akashic:edge", DamageOperation.ADD, 100),
                modifier("burpath:base", DamageOperation.SET_BASE, 100),
                modifier("burpath:bonus", DamageOperation.ADD, 1));
        assertEquals(7, melee(player, zombie, 6).getDamage());
        assertTrue(takeProblems().getFirst().contains("akashic:edge, which has to start with burpath:"));
    }

    @Test
    void mistakesAreLoggedAgainAfterAMinute() {
        AtomicLong now = new AtomicLong(-5);
        DamagePipeline pipeline = new DamagePipeline(server, new Swings(server), core.getLogger(), false, now::get);
        pipeline.register(path, new Contributor(DamageStage.PLAYER, (scene, details) -> { }, (scene, context) -> null));
        EntityDamageEvent event = melee(player, zombie, 6);
        pipeline.onDamage(event);
        now.addAndGet(59_000_000_000L);
        pipeline.onDamage(event);
        assertEquals(1, takeProblems().size());
        now.addAndGet(1_000_000_000L);
        pipeline.onDamage(event);
        assertEquals(1, takeProblems().size());
        assertEquals(3, pipeline.problems().get("BurPath"));
    }

    @Test
    void aStoppedPluginNoLongerContributes() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.ADD, 3));
        assertEquals(9, melee(player, zombie, 6).getDamage());
        server.getPluginManager().disablePlugin(path);
        assertEquals(6, melee(player, zombie, 6).getDamage());
        assertThrows(IllegalArgumentException.class,
                () -> contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.ADD, 3)));
    }

    @Test
    void contributorsCanLeaveAndCannotJoinTwice() {
        DamageContributor contributor =
                contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.ADD, 3));
        assertThrows(IllegalArgumentException.class, () -> api.damage().register(path, contributor));
        api.damage().unregister(contributor);
        api.damage().unregister(contributor);
        assertEquals(6, melee(player, zombie, 6).getDamage());
    }

    @Test
    void somethingsAreNeverChanged() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:immune", DamageOperation.MULTIPLY_TOTAL, -1));
        assertEquals(0, melee(player, zombie, 6).getDamage());
        assertEquals(6, hit(null, null, zombie, DamageCause.KILL, 6).getDamage());
        LivingEntity stand = (LivingEntity) world.spawnEntity(world.getSpawnLocation(), EntityType.ARMOR_STAND);
        assertEquals(6, melee(player, stand, 6).getDamage());
    }

    @Test
    void cancelledHitsAreNotCalculated() {
        List<DamageContext> contexts = new ArrayList<>();
        register(path, DamageStage.PLAYER, (scene, details) -> { }, (scene, context) -> {
            contexts.add(context);
            return List.of();
        });
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void protect(EntityDamageEvent event) {
                event.setCancelled(true);
            }
        }, akashic);
        melee(player, zombie, 6);
        assertEquals(List.of(), contexts);
    }

    @Test
    void nothingCalculatesAfterBurCoreStopped() {
        contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.ADD, 3));
        server.getPluginManager().disablePlugin(core);
        assertEquals(6, melee(player, zombie, 6).getDamage());
        assertThrows(IllegalStateException.class,
                () -> contribute(path, DamageStage.PLAYER, modifier("burpath:bonus", DamageOperation.ADD, 3)));
    }

    @SuppressWarnings("removal") // The only constructor for hits.
    private static EntityDamageEvent spear(LivingEntity attacker, LivingEntity victim) {
        EntityDamageEvent event = new EntityDamageByEntityEvent(attacker, victim, DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.SPEAR).withCausingEntity(attacker).withDirectEntity(attacker).build(), 6);
        event.callEvent();
        return event;
    }

    private static DamageModifier modifier(String id, DamageOperation operation, double value) {
        return DamageModifier.of(BurKeys.parse(id), operation, value);
    }

    private DamageContributor contribute(Plugin owner, DamageStage stage, DamageModifier... modifiers) {
        return register(owner, stage, (scene, details) -> { }, (scene, context) -> List.of(modifiers));
    }

    private DamageContributor register(Plugin owner, DamageStage stage,
                                       BiConsumer<DamageScene, DamageDetails> description,
                                       BiFunction<DamageScene, DamageContext, Collection<DamageModifier>> answer) {
        DamageContributor contributor = new Contributor(stage, description, answer);
        api.damage().register(owner, contributor);
        return contributor;
    }
}
