package io.github.azenenen.burcore.internal;

import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;

/** The content of config.yml. */
record Settings(boolean debug, boolean discoveryLog) {

    static Settings read(ConfigurationSection config, Logger logger) {
        return new Settings(read(config, logger, "burcore.debug", false),
                read(config, logger, "burcore.integrations.discovery-log", true));
    }

    private static boolean read(ConfigurationSection config, Logger logger, String path, boolean standard) {
        Object value = config.get(path, standard);
        if (value instanceof Boolean valid) {
            return valid;
        }
        logger.warning("config.yml: " + path + " has to be true or false, not \"" + value + "\". Using " + standard
                + ".");
        return standard;
    }
}
