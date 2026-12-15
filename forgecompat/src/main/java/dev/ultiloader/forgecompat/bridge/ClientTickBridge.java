package dev.ultiloader.forgecompat.bridge;

import dev.ultiloader.forgecompat.shim.event.TickEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Client-only half of {@link TickBridge}. */
public final class ClientTickBridge {
    private ClientTickBridge() {}

    public static void register(IEventBus game) {
        game.addListener((ClientTickEvent.Pre e) -> game.post(new TickEvent.ClientTickEvent(TickEvent.Phase.START)));
        game.addListener((ClientTickEvent.Post e) -> game.post(new TickEvent.ClientTickEvent(TickEvent.Phase.END)));
        game.addListener((RenderFrameEvent.Pre e) -> game.post(new TickEvent.RenderTickEvent(TickEvent.Phase.START, e.getPartialTick())));
        game.addListener((RenderFrameEvent.Post e) -> game.post(new TickEvent.RenderTickEvent(TickEvent.Phase.END, e.getPartialTick())));
    }
}
