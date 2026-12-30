package io.github.azenenen.burcore.api;

import java.util.Locale;
import java.util.Objects;
import org.bukkit.NamespacedKey;

/**
 * Creates the identifiers that Bur plugins exchange, for example {@code burpath:void}. The namespace is the name of
 * the plugin in lowercase. Everything here is safe on every thread.
 */
public final class BurKeys {

    private BurKeys() {
    }

    /**
     * Reads an identifier. Unlike {@link NamespacedKey#fromString(String)} it does not turn a missing namespace
     * into {@code minecraft}. Uppercase letters and spaces around it are corrected.
     *
     * @throws IllegalArgumentException if the namespace is missing or a character is not allowed
     */
    public static NamespacedKey parse(String text) {
        Objects.requireNonNull(text, "text");
        String normalized = normalize(text);
        int colon = normalized.indexOf(':');
        if (colon < 0) {
            throw new IllegalArgumentException("\"" + text + "\" has no namespace, it should look like burpath:void");
        }
        return create(normalized.substring(0, colon), normalized.substring(colon + 1), text);
    }

    /**
     * Puts an identifier together, for example from {@code BurPath} and {@code sun}.
     *
     * @throws IllegalArgumentException if a part is empty or a character is not allowed
     */
    public static NamespacedKey of(String namespace, String value) {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(value, "value");
        return create(normalize(namespace), normalize(value), namespace + ":" + value);
    }

    private static NamespacedKey create(String namespace, String value, String original) {
        if (namespace.isEmpty() || value.isEmpty()) {
            throw new IllegalArgumentException("\"" + original + "\" is incomplete, it should look like burpath:void");
        }
        try {
            return new NamespacedKey(namespace, value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("\"" + original + "\" may only contain a-z, 0-9, '.', '_', '-' and, "
                    + "after the colon, '/'", exception);
        }
    }

    private static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT);
    }
}
