package io.github.azenenen.burcore.api.damage;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.ApiStatus;

/**
 * Collects what plugins know about a hit. Only use it until {@link DamageContributor#describe} returns. Name only
 * what is certain. The first plugin that names a weapon, Path or boss is right; others cannot replace it.
 */
@ApiStatus.NonExtendable
public interface DamageDetails {

    /** Names the custom weapon. */
    void weapon(NamespacedKey weapon);

    /** Adds a custom enchantment that matters for this hit. */
    void enchantment(NamespacedKey enchantment);

    /**
     * Names the Path and Tier of the attacker.
     *
     * @throws IllegalArgumentException if the Tier is negative
     */
    void path(NamespacedKey path, int tier);

    /**
     * Names the Path and Tier of the victim.
     *
     * @throws IllegalArgumentException if the Tier is negative
     */
    void victimPath(NamespacedKey path, int tier);

    /** Names the boss, and adds {@link DamageTags#BOSS}. */
    void boss(NamespacedKey boss);

    /**
     * Adds a tag.
     *
     * @throws IllegalArgumentException if it contains characters that are not allowed
     */
    void tag(String tag);
}
