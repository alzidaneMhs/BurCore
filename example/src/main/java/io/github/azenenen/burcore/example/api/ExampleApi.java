package io.github.azenenen.burcore.example.api;

import org.bukkit.entity.Player;

/** The API of this plugin. It does not depend on BurCore. */
public interface ExampleApi {

    /** Whether the hits of a player are stronger at the moment. */
    boolean isFocused(Player player);
}
