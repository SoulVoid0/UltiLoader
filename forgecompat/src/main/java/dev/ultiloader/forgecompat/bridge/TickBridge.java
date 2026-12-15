package dev.ultiloader.forgecompat.bridge;

import dev.ultiloader.forgecompat.shim.event.TickEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Re-posts NeoForge's Pre/Post tick events as Forge-shaped {@link TickEvent}s for converted mods. */
public final class TickBridge {
    private TickBridge() {}

    public static void register(IEventBus game) {
        game.addListener((ServerTickEvent.Pre e) -> game.post(new TickEvent.ServerTickEvent(e::hasTime, e.getServer(), TickEvent.Phase.START)));
        game.addListener((ServerTickEvent.Post e) -> game.post(new TickEvent.ServerTickEvent(e::hasTime, e.getServer(), TickEvent.Phase.END)));
        game.addListener((LevelTickEvent.Pre e) -> game.post(new TickEvent.LevelTickEvent(side(e.getLevel().isClientSide), e.getLevel(), e::hasTime, TickEvent.Phase.START)));
        game.addListener((LevelTickEvent.Post e) -> game.post(new TickEvent.LevelTickEvent(side(e.getLevel().isClientSide), e.getLevel(), e::hasTime, TickEvent.Phase.END)));
        game.addListener((PlayerTickEvent.Pre e) -> game.post(new TickEvent.PlayerTickEvent(e.getEntity(), TickEvent.Phase.START)));
        game.addListener((PlayerTickEvent.Post e) -> game.post(new TickEvent.PlayerTickEvent(e.getEntity(), TickEvent.Phase.END)));
    }

    private static LogicalSide side(boolean client) {
        return client ? LogicalSide.CLIENT : LogicalSide.SERVER;
    }
}
