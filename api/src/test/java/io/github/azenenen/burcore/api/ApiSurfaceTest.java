package io.github.azenenen.burcore.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Compares everything public with the list in src/test/resources/api.txt, so that nobody breaks other plugins by
 * accident. docs/API_VERSIONING.md says what to do when this fails.
 */
class ApiSurfaceTest {

    private static final Path EXPECTED = Path.of("src/test/resources/api.txt");

    @Test
    void theApiIsTheOneThatWasReleased() throws IOException, URISyntaxException, ClassNotFoundException {
        String actual = String.join("\n", surface()) + "\n";
        Path written = Path.of("build/api.txt");
        Files.createDirectories(written.getParent());
        Files.writeString(written, actual);

        assertEquals(Files.readString(EXPECTED).replace("\r\n", "\n"), actual,
                "The public API has changed. See docs/API_VERSIONING.md");
    }

    private static List<String> surface() throws IOException, URISyntaxException, ClassNotFoundException {
        Path root = Path.of(BurCoreApi.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<String> names;
        try (Stream<Path> files = Files.walk(root)) {
            names = files.map(file -> root.relativize(file).toString().replace('\\', '/'))
                    .filter(name -> name.endsWith(".class"))
                    .map(name -> name.substring(0, name.length() - 6).replace('/', '.')).sorted().toList();
        }
        List<String> result = new ArrayList<>();
        for (String name : names) {
            Class<?> type = Class.forName(name);
            if (Modifier.isPublic(type.getModifiers())) {
                result.add(type.toGenericString());
                result.addAll(members(type));
            }
        }
        return result;
    }

    private static List<String> members(Class<?> type) {
        List<String> members = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers())) {
                members.add("  " + field.toGenericString() + value(field));
            }
        }
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers())) {
                members.add("  " + constructor.toGenericString());
            }
        }
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()) && !method.isSynthetic()) {
                members.add("  " + method.toGenericString());
            }
        }
        members.sort(null);
        return members;
    }

    /** The compiler copies constants into other plugins, so their values are part of the API. */
    private static String value(Field field) {
        if (!Modifier.isStatic(field.getModifiers())
                || !field.getType().isPrimitive() && field.getType() != String.class) {
            return "";
        }
        try {
            return " = \"" + field.get(null) + "\"";
        } catch (IllegalAccessException exception) {
            throw new AssertionError(exception);
        }
    }
}
