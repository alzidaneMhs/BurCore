package io.github.azenenen.burcore.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BurKeysTest {

    @Test
    void readsAndCorrectsIdentifiers() {
        assertEquals(new NamespacedKey("burpath", "void"), BurKeys.parse(" BurPath:Void "));
        assertEquals(new NamespacedKey("burpath", "sun"), BurKeys.of("BurPath", "sun"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "void", ":void", "burpath:", "burpath:the void", "burpath:a:b", "bur/path:void"})
    void refusesWhatIsNoIdentifier(String text) {
        assertThrows(IllegalArgumentException.class, () -> BurKeys.parse(text));
    }
}
