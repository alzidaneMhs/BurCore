package io.github.azenenen.burcore.api.damage;

import java.util.Collection;

/**
 * Takes part in the calculation of damage. All methods run on the main thread, for every hit on a living creature, so
 * they have to be fast.
 *
 * <p>If a method throws, BurCore writes that into the log and leaves out its modifiers for this hit. Damage
 * that a contributor deals while it is asked is not calculated itself.
 */
public interface DamageContributor {

    /** When this contributor has its turn. Asked once, when it is registered. */
    DamageStage stage();

    /** Tells the others what this plugin knows about the hit. Runs for all contributors before any modifiers. */
    default void describe(DamageScene scene, DamageDetails details) {
    }

    /** Changes for this hit. Return an empty list if there are none. */
    Collection<DamageModifier> modifiers(DamageScene scene, DamageContext context);
}
