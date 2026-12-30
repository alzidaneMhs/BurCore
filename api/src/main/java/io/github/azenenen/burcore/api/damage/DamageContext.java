package io.github.azenenen.burcore.api.damage;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.jetbrains.annotations.ApiStatus;

/**
 * Everything that is known about a hit before the modifiers are asked for. Immutable and safe on every thread. What no
 * contributor has named is empty. Later versions may add methods.
 */
@ApiStatus.NonExtendable
public interface DamageContext {

    /** Different for every calculation until the server restarts. */
    long id();

    /** Who caused the damage, also with a projectile. Empty if nobody did. */
    Optional<UUID> attacker();

    UUID victim();

    DamageCause cause();

    /**
     * The damage when BurCore starts, before armor and other protection. Changes that plugins made directly to
     * Bukkit's event are part of it.
     */
    double baseDamage();

    /** The custom weapon, for example {@code akashic:echo_saber}. */
    Optional<NamespacedKey> weapon();

    /** Custom enchantments that matter for this hit. Unmodifiable. */
    Set<NamespacedKey> enchantments();

    /** The Path of the attacker, for example {@code burpath:sun}. */
    Optional<NamespacedKey> path();

    /** The Tier of the attacker. Present exactly if {@link #path()} is. */
    OptionalInt pathTier();

    /** The Path of the victim, for example {@code burpath:frost}. */
    Optional<NamespacedKey> victimPath();

    /** The Tier of the victim. Present exactly if {@link #victimPath()} is. */
    OptionalInt victimPathTier();

    /** The boss that takes part, for example {@code burfinal:abyssal_monarch}. */
    Optional<NamespacedKey> boss();

    /** See {@link DamageTags}. Unmodifiable. */
    Set<String> tags();

    Instant time();
}
