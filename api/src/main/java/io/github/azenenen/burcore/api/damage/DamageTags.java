package io.github.azenenen.burcore.api.damage;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Words that describe damage. They do nothing on their own. BurCore sets those that follow from the cause Minecraft
 * names, and contributors can add more, also words of their own such as {@code akashic:cursed}.
 */
public final class DamageTags {

    /** Set by BurCore for melee hits, sweeps and projectiles. */
    public static final String PHYSICAL = "physical";
    /** Set by BurCore for potions, thorns, the sonic boom of a Warden and other magic. */
    public static final String MAGIC = "magic";
    /** Set by BurCore for fire, lava, magma blocks and campfires. */
    public static final String FIRE = "fire";
    /** Set by BurCore for powder snow. */
    public static final String FROST = "frost";
    /** Set by BurCore for falling out of the world. */
    public static final String VOID = "void";
    /** Set by BurCore for lightning. */
    public static final String LIGHTNING = "lightning";
    /** Set by BurCore for arrows, tridents and other projectiles. */
    public static final String PROJECTILE = "projectile";
    /**
     * Set by BurCore for melee hits and sweeps. Also for damage that a plugin deals in the name of a player, such as
     * an enchantment that hurts every second. Use {@link #SWING} for what only real blows may do.
     */
    public static final String MELEE = "melee";
    /**
     * Set by BurCore, together with {@link #MELEE}, if a player really struck this victim with what they hold. Not for
     * sweeps, creatures, or damage that a plugin deals in the name of a player.
     */
    public static final String SWING = "swing";
    /** Set by BurCore if nobody caused the damage. */
    public static final String ENVIRONMENTAL = "environmental";
    /** Set by BurCore once a contributor has named a boss. */
    public static final String BOSS = "boss";

    private static final Pattern FORMAT = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_.-]+");

    private DamageTags() {
    }

    /**
     * Returns the tag in lowercase.
     *
     * @throws IllegalArgumentException if it contains characters that are not allowed
     */
    public static String validate(String tag) {
        String normalized = tag.toLowerCase(Locale.ROOT);
        if (!FORMAT.matcher(normalized).matches()) {
            throw new IllegalArgumentException("\"" + tag + "\" is not a tag, it should look like fire or akashic:cursed");
        }
        return normalized;
    }
}
