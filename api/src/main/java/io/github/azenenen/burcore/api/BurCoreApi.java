package io.github.azenenen.burcore.api;

import io.github.azenenen.burcore.api.damage.DamageModifiers;
import io.github.azenenen.burcore.api.integration.Integrations;
import io.github.azenenen.burcore.api.version.ApiVersion;
import org.jetbrains.annotations.ApiStatus;

/**
 * The entry to BurCore. Obtain it in {@code onEnable} with
 * {@code Bukkit.getServicesManager().load(BurCoreApi.class)}, which returns {@code null} without BurCore.
 *
 * <p>Only touch classes of this API in a class of your own that is not loaded while BurCore is missing.
 * Never package them into your jar.
 */
@ApiStatus.NonExtendable
public interface BurCoreApi {

    /**
     * The version of this API. The compiler copies this constant into your plugin, so there it stays the version
     * you compiled against. The version that is running is {@link #version()}.
     */
    String API_VERSION = "1.0.0";

    /** The version of the API that is running. Safe on every thread. */
    ApiVersion version();

    /** Finds other Bur plugins and tells them about yours. */
    Integrations integrations();

    /** Changes the damage of hits together with other plugins. */
    DamageModifiers damage();
}
