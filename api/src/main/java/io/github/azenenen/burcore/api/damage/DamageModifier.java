package io.github.azenenen.burcore.api.damage;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.bukkit.NamespacedKey;

/**
 * One change to the damage of a hit. Immutable and safe on every thread, so a modifier that never changes can be
 * created once and returned for every hit.
 */
public final class DamageModifier {

    /** The largest value, in both directions. */
    public static final double MAX_VALUE = 1_000_000;

    private final NamespacedKey id;
    private final DamageOperation operation;
    private final double value;
    private final int priority;
    private final Set<String> requiredTags;
    private final String explanation;

    private DamageModifier(NamespacedKey id, DamageOperation operation, double value, int priority,
                           Set<String> requiredTags, String explanation) {
        this.id = id;
        this.operation = operation;
        this.value = value;
        this.priority = priority;
        this.requiredTags = requiredTags;
        this.explanation = explanation;
    }

    /**
     * Creates a modifier with the priority 0.
     *
     * @param id its namespace has to be the name of the plugin that contributes it. In one calculation every ID
     *           counts once
     * @throws IllegalArgumentException if the value is not a number, infinite, larger than {@link #MAX_VALUE}, less
     *                                  than 0 for {@link DamageOperation#SET_BASE}, or less than -1 for
     *                                  {@link DamageOperation#MULTIPLY_TOTAL}
     */
    public static DamageModifier of(NamespacedKey id, DamageOperation operation, double value) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(operation, "operation");
        double lowest = switch (operation) {
            case SET_BASE -> 0;
            case MULTIPLY_TOTAL -> -1;
            case ADD, MULTIPLY_BASE -> -MAX_VALUE;
        };
        // Written this way round because every comparison with NaN is false.
        if (!(value >= lowest && value <= MAX_VALUE)) {
            throw new IllegalArgumentException(id + ": " + value + " is not allowed for " + operation
                    + ", it has to be between " + lowest + " and " + MAX_VALUE);
        }
        return new DamageModifier(id, operation, value, 0, Set.of(), "");
    }

    /** Within a stage, lower priorities are applied first. */
    public DamageModifier withPriority(int newPriority) {
        return new DamageModifier(id, operation, value, newPriority, requiredTags, explanation);
    }

    /**
     * Applies the modifier only to damage that has all of these tags.
     *
     * @throws IllegalArgumentException if a tag contains characters that are not allowed
     */
    public DamageModifier onlyWith(String... tags) {
        Set<String> valid = new HashSet<>();
        for (String tag : tags) {
            valid.add(DamageTags.validate(tag));
        }
        return new DamageModifier(id, operation, value, priority, Set.copyOf(valid), explanation);
    }

    /** Adds a short text for the debug log, for example {@code Tier 4}. */
    public DamageModifier because(String newExplanation) {
        return new DamageModifier(id, operation, value, priority, requiredTags,
                Objects.requireNonNull(newExplanation, "newExplanation"));
    }

    /** The namespace is the plugin it comes from. */
    public NamespacedKey id() {
        return id;
    }

    public DamageOperation operation() {
        return operation;
    }

    public double value() {
        return value;
    }

    public int priority() {
        return priority;
    }

    /** Unmodifiable. Empty if it applies to all damage. */
    public Set<String> requiredTags() {
        return requiredTags;
    }

    /** Empty if there is none. */
    public String explanation() {
        return explanation;
    }

    @Override
    public String toString() {
        return id + " " + operation + " " + value + (explanation.isEmpty() ? "" : " (" + explanation + ")");
    }
}
