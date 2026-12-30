package io.github.azenenen.burcore.api.integration;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus;

/**
 * Called on the main thread after a plugin became available, unavailable or changed its state in another way. It
 * cannot be cancelled. {@link ServiceHandle} follows such changes without it.
 */
public final class IntegrationChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final IntegrationStatus previous;
    private final IntegrationStatus current;

    @ApiStatus.Internal
    public IntegrationChangeEvent(IntegrationStatus previous, IntegrationStatus current) {
        this.previous = previous;
        this.current = current;
    }

    public IntegrationStatus getPrevious() {
        return previous;
    }

    public IntegrationStatus getCurrent() {
        return current;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
