package io.github.azenenen.burcore.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageOperation;
import java.util.Set;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class DamageModifierTest {

    private static final NamespacedKey ID = BurKeys.of("burpath", "bonus");

    @ParameterizedTest
    @EnumSource(DamageOperation.class)
    void refusesNumbersThatWouldBreakTheCalculation(DamageOperation operation) {
        for (double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
                1_000_001, -1_000_001}) {
            assertThrows(IllegalArgumentException.class, () -> DamageModifier.of(ID, operation, value));
        }
    }

    @ParameterizedTest
    @CsvSource({"SET_BASE, 0, -0.1", "MULTIPLY_TOTAL, -1, -1.1", "ADD, -1000000, -1000001",
            "MULTIPLY_BASE, -1000000, -1000001"})
    void everyOperationHasItsLowestValue(DamageOperation operation, double allowed, double refused) {
        assertEquals(allowed, DamageModifier.of(ID, operation, allowed).value());
        assertThrows(IllegalArgumentException.class, () -> DamageModifier.of(ID, operation, refused));
    }

    @Test
    void changesMakeACopy() {
        DamageModifier original = DamageModifier.of(ID, DamageOperation.ADD, 2);
        DamageModifier changed = original.withPriority(5).onlyWith("Fire", "melee").because("Tier 4");

        assertEquals(0, original.priority());
        assertEquals(Set.of(), original.requiredTags());
        assertEquals("", original.explanation());
        assertEquals(5, changed.priority());
        assertEquals(Set.of("fire", "melee"), changed.requiredTags());
        assertEquals("Tier 4", changed.explanation());
        assertThrows(UnsupportedOperationException.class, () -> changed.requiredTags().add("frost"));
    }

    @Test
    void refusesTagsThatNobodyCouldMatch() {
        DamageModifier modifier = DamageModifier.of(ID, DamageOperation.ADD, 2);
        assertThrows(IllegalArgumentException.class, () -> modifier.onlyWith("two words"));
        assertThrows(IllegalArgumentException.class, () -> modifier.onlyWith(""));
        assertEquals(Set.of("akashic:cursed"), modifier.onlyWith("akashic:cursed").requiredTags());
    }
}
