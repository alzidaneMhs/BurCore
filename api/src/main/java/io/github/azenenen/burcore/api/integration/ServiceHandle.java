package io.github.azenenen.burcore.api.integration;

import java.util.Optional;
import org.jetbrains.annotations.ApiStatus;

/**
 * Access to the service of another plugin that always reflects the current state. Keep the handle as long as you like,
 * but never the service: ask again each time. That is cheap enough for every hit in a fight.
 *
 * <p>The handle is safe on every thread. Whether the service is, its plugin has to tell.
 */
@ApiStatus.NonExtendable
public interface ServiceHandle<T> {

    /** The service, or empty unless the state is {@link IntegrationState#AVAILABLE}. */
    Optional<T> get();

    /** The state for this consumer, which includes the version it asked for. */
    IntegrationState state();

    /** Why it is in this state, in one sentence for administrators. */
    String reason();
}
