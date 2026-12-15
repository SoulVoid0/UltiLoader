package dev.ultiloader.forgecompat.bridge;

import dev.ultiloader.forgecompat.shim.ConfigScreenFactory;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import java.util.function.Supplier;

/** Client-only: touches client classes, so it is only loaded on the physical client. */
public final class ClientExtensionBridge {
    private ClientExtensionBridge() {}

    public static void registerConfigScreen(ModContainer container, Supplier<?> supplier) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (IConfigScreenFactory) (mod, parent) -> {
            ConfigScreenFactory factory = (ConfigScreenFactory) supplier.get();
            return factory.screenFunction().apply(Minecraft.getInstance(), parent);
        });
    }
}
