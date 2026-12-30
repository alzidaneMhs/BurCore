package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.azenenen.burcore.api.BurKeys;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageOperation;
import io.github.azenenen.burcore.api.damage.DamageStage;
import io.github.azenenen.burcore.internal.DamageCalculator.Step;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DamageCalculatorTest {

    @Test
    void everyOperationDoesWhatItSays() {
        assertEquals(10, calculate(10));
        assertEquals(12.5, calculate(10, step(DamageStage.PLAYER, DamageOperation.ADD, 2.5)));
        assertEquals(12, calculate(10, step(DamageStage.PLAYER, DamageOperation.MULTIPLY_BASE, 0.2)), 1e-9);
        assertEquals(7.5, calculate(10, step(DamageStage.PLAYER, DamageOperation.MULTIPLY_TOTAL, -0.25)));
        assertEquals(4, calculate(10, step(DamageStage.WEAPON, DamageOperation.SET_BASE, 4)));
    }

    @Test
    void stagesRunInTheDocumentedOrder() {
        // ((10 + 2) * 1.5 + 4) * 0.5, and not any other order of these four.
        assertEquals(11, calculate(10,
                step(DamageStage.TARGET, DamageOperation.MULTIPLY_TOTAL, -0.5),
                step(DamageStage.PLAYER, DamageOperation.ADD, 4),
                step(DamageStage.ENCHANTMENT, DamageOperation.MULTIPLY_TOTAL, 0.5),
                step(DamageStage.WEAPON, DamageOperation.ADD, 2)));
    }

    @Test
    void multiplyBaseIgnoresWhatWasAddedBefore() {
        // 10 + 5 + 10 * 0.5, not (10 + 5) * 1.5.
        assertEquals(20, calculate(10,
                step(DamageStage.WEAPON, DamageOperation.ADD, 5),
                step(DamageStage.PLAYER, DamageOperation.MULTIPLY_BASE, 0.5)));
    }

    @Test
    void aNewBaseComesFirstWhateverItsPriority() {
        // Base 20, then 20 + 3 + 20 * 0.5.
        assertEquals(33, calculate(10,
                step(DamageStage.WEAPON, DamageOperation.ADD, 3),
                step(DamageStage.PLAYER, DamageOperation.MULTIPLY_BASE, 0.5),
                step(DamageStage.WEAPON, DamageOperation.SET_BASE, 20, 100)));
    }

    @Test
    void prioritiesDecideWithinAStage() {
        assertEquals(30, calculate(10,
                step(DamageStage.PLAYER, DamageOperation.MULTIPLY_TOTAL, 1, 2),
                step(DamageStage.PLAYER, DamageOperation.ADD, 5, 1)));
        assertEquals(25, calculate(10,
                step(DamageStage.PLAYER, DamageOperation.MULTIPLY_TOTAL, 1, 1),
                step(DamageStage.PLAYER, DamageOperation.ADD, 5, 2)));
    }

    @Test
    void theOrderTheyComeInMakesNoDifference() {
        List<Step> steps = new ArrayList<>();
        Random random = new Random(1);
        for (int index = 0; index < 12; index++) {
            steps.add(new Step(DamageStage.values()[index % 4], DamageModifier.of(BurKeys.of("test", "m" + index),
                    index % 3 == 0 ? DamageOperation.ADD : index % 3 == 1 ? DamageOperation.MULTIPLY_BASE
                            : DamageOperation.MULTIPLY_TOTAL, random.nextDouble()).withPriority(index % 2)));
        }
        double expected = DamageCalculator.calculate(7.3, new ArrayList<>(steps), null);
        for (int round = 0; round < 200; round++) {
            Collections.shuffle(steps, random);
            assertEquals(expected, DamageCalculator.calculate(7.3, new ArrayList<>(steps), null));
        }
    }

    @Test
    void damageStaysWithinItsLimits() {
        assertEquals(0, calculate(10, step(DamageStage.PLAYER, DamageOperation.ADD, -50)));
        assertEquals(0, calculate(10, step(DamageStage.TARGET, DamageOperation.MULTIPLY_TOTAL, -1)));
        Step[] many = new Step[100];
        Arrays.setAll(many, index -> step(DamageStage.PLAYER, DamageOperation.MULTIPLY_TOTAL, 1_000_000));
        assertEquals(1_000_000, calculate(10, many));
        many[99] = step(DamageStage.TARGET, DamageOperation.MULTIPLY_TOTAL, -1);
        assertEquals(0, calculate(10, many));
        // What was larger before is not cut.
        assertEquals(Float.MAX_VALUE, calculate(Float.MAX_VALUE, step(DamageStage.PLAYER, DamageOperation.ADD, 5)));
    }

    private static double calculate(double base, Step... steps) {
        return DamageCalculator.calculate(base, new ArrayList<>(List.of(steps)), null);
    }

    private static Step step(DamageStage stage, DamageOperation operation, double value) {
        return step(stage, operation, value, 0);
    }

    private static Step step(DamageStage stage, DamageOperation operation, double value, int priority) {
        return new Step(stage, DamageModifier.of(BurKeys.of("test", operation.name()), operation, value)
                .withPriority(priority));
    }
}
