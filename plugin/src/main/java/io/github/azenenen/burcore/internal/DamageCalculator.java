package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageOperation;
import io.github.azenenen.burcore.api.damage.DamageStage;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** The arithmetic. The same modifiers give the same result, no matter in which order they come in. */
final class DamageCalculator {

    record Step(DamageStage stage, DamageModifier modifier) {
    }

    private static final Comparator<Step> ORDER = Comparator.comparing(Step::stage)
            .thenComparing(step -> step.modifier().operation() != DamageOperation.SET_BASE)
            .thenComparingInt(step -> step.modifier().priority())
            .thenComparing(step -> step.modifier().operation())
            .thenComparing(step -> step.modifier().id().namespace())
            .thenComparing(step -> step.modifier().id().value());

    private DamageCalculator() {
    }

    /**
     * @param steps is sorted by this method
     * @param log   receives a line for every step, or {@code null}
     * @return at least 0, and not more than the larger one of the base damage and {@link DamageModifier#MAX_VALUE}
     */
    static double calculate(double originalBase, List<Step> steps, Consumer<String> log) {
        steps.sort(ORDER);
        // /kill and other plugins may use more than the limit on purpose.
        double limit = Math.max(originalBase, DamageModifier.MAX_VALUE);
        double base = originalBase;
        double total = originalBase;
        for (Step step : steps) {
            double value = step.modifier().value();
            switch (step.modifier().operation()) {
                case SET_BASE -> {
                    base = value;
                    total = value;
                }
                case ADD -> total += value;
                case MULTIPLY_BASE -> total += base * value;
                case MULTIPLY_TOTAL -> total *= 1 + value;
            }
            // After every step, because infinity times zero is not a number.
            total = Math.clamp(total, -limit, limit);
            if (log != null) {
                log.accept("  " + step.stage() + " " + step.modifier() + " -> " + total);
            }
        }
        return Math.max(0, total);
    }
}
