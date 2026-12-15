package dev.ultiloader.forgecompat.shim;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;

/** Forge event-bus methods whose NeoForge form differs. */
public final class EventShims {
    private EventShims() {}

    /** Forge's {@code IEventBus.post} returns whether the event was cancelled. */
    public static boolean post(IEventBus bus, Event event) {
        bus.post(event);
        return event instanceof ICancellableEvent c && c.isCanceled();
    }

    public static void setCanceled(Event event, boolean canceled) {
        if (event instanceof ICancellableEvent c) c.setCanceled(canceled);
        else if (canceled) throw new UnsupportedOperationException("Attempted to cancel a non-cancellable event: " + event.getClass().getName());
    }

    public static boolean isCanceled(Event event) {
        return event instanceof ICancellableEvent c && c.isCanceled();
    }

    public static boolean isCancelable(Event event) {
        return event instanceof ICancellableEvent;
    }

    public static void cancel(Event event) {
        setCanceled(event, true);
    }
}
