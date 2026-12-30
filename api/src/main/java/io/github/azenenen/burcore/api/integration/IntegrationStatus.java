package io.github.azenenen.burcore.api.integration;

import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.Optional;

/**
 * What BurCore knows about another plugin at one moment. Immutable and safe on every thread. Only BurCore creates it;
 * later versions may add components.
 *
 * @param id            the name of the plugin in lowercase, for example {@code burpath}
 * @param plugin        the name of the plugin, for example {@code BurPath}
 * @param pluginVersion the version of the plugin. Empty if it is not installed
 * @param apiVersion    the version of its API. Empty if it has not announced one
 * @param state         whether its API can be used
 * @param reason        why it is in this state, in one sentence for administrators
 */
public record IntegrationStatus(String id, String plugin, Optional<String> pluginVersion,
                                Optional<ApiVersion> apiVersion, IntegrationState state, String reason) {
}
