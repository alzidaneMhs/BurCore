package io.github.azenenen.burcore.api.damage;

/** What a {@link DamageModifier} does with its value. Fractions work as in Bukkit's attribute modifiers. */
public enum DamageOperation {

    /**
     * Replaces the base damage with the value. Only for contributors of the stage {@link DamageStage#WEAPON}, and
     * always before everything else. If there are several, the last one counts.
     */
    SET_BASE,

    /** Adds the value, in half hearts. */
    ADD,

    /** Adds a fraction of the base damage: {@code 0.2} is 20% of it more, {@code -0.2} is 20% of it less. */
    MULTIPLY_BASE,

    /** Changes the damage so far by a fraction: {@code 0.2} is 20% more, {@code -0.2} is 20% less, {@code -1} is none. */
    MULTIPLY_TOTAL
}
