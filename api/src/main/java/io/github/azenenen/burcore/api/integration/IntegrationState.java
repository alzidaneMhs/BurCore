package io.github.azenenen.burcore.api.integration;

/** Whether the API of another plugin can be used. Only {@link #AVAILABLE} means yes. */
public enum IntegrationState {

    /** The plugin is not on this server, or could not be loaded. */
    NOT_INSTALLED,

    /** The plugin is there, but has not started yet. */
    NOT_ENABLED,

    /** The plugin runs, but has not announced an API to BurCore, or does not offer the service it announced. */
    SERVICE_MISSING,

    /** The API is there, but in a version that does not fit. */
    API_INCOMPATIBLE,

    /** The plugin runs, offers its service, and the versions fit. */
    AVAILABLE,

    /** The plugin ran and was turned off, by itself, by an error or because the server stops. */
    DISABLED
}
