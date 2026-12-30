package io.github.azenenen.burcore.api.version;

import java.util.Comparator;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The version of a public API, by the rules of semantic versioning. It is not the version of the plugin. Immutable
 * and safe on every thread.
 */
public record ApiVersion(int major, int minor, int patch) implements Comparable<ApiVersion> {

    private static final Pattern FORMAT = Pattern.compile("(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})");
    private static final Comparator<ApiVersion> ORDER = Comparator.comparingInt(ApiVersion::major)
            .thenComparingInt(ApiVersion::minor).thenComparingInt(ApiVersion::patch);

    /** @throws IllegalArgumentException if a number is negative */
    public ApiVersion {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("A version cannot have negative numbers");
        }
    }

    /**
     * Reads a version such as {@code 1.4.0}.
     *
     * @throws IllegalArgumentException if the text is anything but three numbers with dots between them
     */
    public static ApiVersion parse(String text) {
        Matcher matcher = FORMAT.matcher(Objects.requireNonNull(text, "text"));
        if (!matcher.matches()) {
            throw new IllegalArgumentException("\"" + text + "\" is not a version, it should look like 1.4.0");
        }
        return new ApiVersion(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3)));
    }

    /**
     * Whether something made for {@code required} works with this version: the same major version, and nothing older.
     * Before 1.0.0 every minor version may break things, so there it has to be the same as well.
     */
    public boolean supports(ApiVersion required) {
        return major == required.major && (major > 0 || minor == required.minor) && compareTo(required) >= 0;
    }

    @Override
    public int compareTo(ApiVersion other) {
        return ORDER.compare(this, other);
    }

    /** For example {@code 1.4.0}. */
    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
