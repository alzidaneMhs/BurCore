package io.github.azenenen.burcore.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.azenenen.burcore.api.version.ApiVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ApiVersionTest {

    @ParameterizedTest
    @CsvSource({
            "1.0.0, 1.0.0, true",
            "1.2.0, 1.0.0, true",
            "1.2.3, 1.2.4, false",
            "1.2.4, 1.2.3, true",
            "1.0.0, 1.1.0, false",
            "2.0.0, 1.0.0, false",
            "1.9.9, 2.0.0, false",
            "1.10.0, 1.9.0, true",
            "0.2.0, 0.1.0, false",
            "0.1.5, 0.1.2, true",
            "0.1.2, 0.1.5, false",
            "1.0.0, 0.9.0, false"})
    void runningVersionSupportsRequiredVersion(String running, String required, boolean expected) {
        assertEquals(expected, ApiVersion.parse(running).supports(ApiVersion.parse(required)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1", "1.0", "1.0.0.0", "1.0.0-beta", "v1.0.0", "-1.0.0", "1.0.0 ", "1.0.9999999999"})
    void anythingElseIsNoVersion(String text) {
        assertThrows(IllegalArgumentException.class, () -> ApiVersion.parse(text));
    }

    @Test
    void numbersCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new ApiVersion(1, -1, 0));
    }

    @Test
    void theVersionOfThisApiIsValid() {
        assertEquals(BurCoreApi.API_VERSION, ApiVersion.parse(BurCoreApi.API_VERSION).toString());
    }
}
