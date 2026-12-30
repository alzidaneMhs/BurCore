package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.damage.DamageContext;
import io.github.azenenen.burcore.api.damage.DamageDetails;
import io.github.azenenen.burcore.api.damage.DamageTags;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/** Collects what is known about a hit, and then turns into something nobody can change. */
final class HitDetails implements DamageDetails {

    private record PathAndTier(NamespacedKey path, int tier) {

        private PathAndTier {
            Objects.requireNonNull(path, "path");
            if (tier < 0) {
                throw new IllegalArgumentException("The Tier " + tier + " of " + path + " is negative");
            }
        }
    }

    record Context(long id, Optional<UUID> attacker, UUID victim, DamageCause cause, double baseDamage,
                   Optional<NamespacedKey> weapon, Set<NamespacedKey> enchantments, Optional<NamespacedKey> path,
                   OptionalInt pathTier, Optional<NamespacedKey> victimPath, OptionalInt victimPathTier,
                   Optional<NamespacedKey> boss, Set<String> tags, Instant time)
            implements DamageContext {
    }

    private final long id;
    private final HitScene scene;
    private final double base;
    private final Set<NamespacedKey> enchantments = new HashSet<>();
    private final Set<String> tags;
    private NamespacedKey weapon;
    private PathAndTier path;
    private PathAndTier victimPath;
    private NamespacedKey boss;
    private boolean finished;

    HitDetails(long id, HitScene scene, double base) {
        this.id = id;
        this.scene = scene;
        this.base = base;
        this.tags = new HashSet<>(tags(scene.cause()));
        if (scene.attacker().isEmpty()) {
            tags.add(DamageTags.ENVIRONMENTAL);
        }
        if (scene.swing()) {
            tags.add(DamageTags.SWING);
        }
    }

    @Override
    public void weapon(NamespacedKey newWeapon) {
        checkOpen();
        weapon = weapon == null ? Objects.requireNonNull(newWeapon, "weapon") : weapon;
    }

    @Override
    public void enchantment(NamespacedKey enchantment) {
        checkOpen();
        enchantments.add(Objects.requireNonNull(enchantment, "enchantment"));
    }

    @Override
    public void path(NamespacedKey newPath, int newTier) {
        checkOpen();
        PathAndTier named = new PathAndTier(newPath, newTier);
        path = path == null ? named : path;
    }

    @Override
    public void victimPath(NamespacedKey newPath, int newTier) {
        checkOpen();
        PathAndTier named = new PathAndTier(newPath, newTier);
        victimPath = victimPath == null ? named : victimPath;
    }

    @Override
    public void boss(NamespacedKey newBoss) {
        checkOpen();
        boss = boss == null ? Objects.requireNonNull(newBoss, "boss") : boss;
        tags.add(DamageTags.BOSS);
    }

    @Override
    public void tag(String tag) {
        checkOpen();
        tags.add(DamageTags.validate(tag));
    }

    Context finish() {
        finished = true;
        return new Context(id, scene.attacker().map(Entity::getUniqueId), scene.victim().getUniqueId(), scene.cause(),
                base, Optional.ofNullable(weapon), Set.copyOf(enchantments), key(path), tier(path), key(victimPath),
                tier(victimPath), Optional.ofNullable(boss), Set.copyOf(tags), Instant.now());
    }

    private static Optional<NamespacedKey> key(PathAndTier of) {
        return Optional.ofNullable(of).map(PathAndTier::path);
    }

    private static OptionalInt tier(PathAndTier of) {
        return of == null ? OptionalInt.empty() : OptionalInt.of(of.tier());
    }

    private void checkOpen() {
        if (finished) {
            throw new IllegalStateException("The hit can only be described until describe() returns");
        }
    }

    private static Set<String> tags(DamageCause cause) {
        return switch (cause) {
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK -> Set.of(DamageTags.PHYSICAL, DamageTags.MELEE);
            case PROJECTILE -> Set.of(DamageTags.PHYSICAL, DamageTags.PROJECTILE);
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> Set.of(DamageTags.FIRE);
            case FREEZE -> Set.of(DamageTags.FROST);
            case LIGHTNING -> Set.of(DamageTags.LIGHTNING);
            case VOID -> Set.of(DamageTags.VOID);
            case MAGIC, POISON, WITHER, DRAGON_BREATH, SONIC_BOOM, THORNS -> Set.of(DamageTags.MAGIC);
            default -> Set.of();
        };
    }
}
