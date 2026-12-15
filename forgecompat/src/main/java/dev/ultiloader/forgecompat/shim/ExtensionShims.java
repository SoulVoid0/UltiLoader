package dev.ultiloader.forgecompat.shim;

import dev.ultiloader.forgecompat.bridge.ClientExtensionBridge;
import net.neoforged.fml.IExtensionPoint;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.function.Supplier;

/** Forge {@code registerExtensionPoint} calls, translated to what NeoForge expects for each extension type. */
public final class ExtensionShims {
    private ExtensionShims() {}

    public static void registerExtensionPoint(ModLoadingContext ctx, Class<?> type, Supplier<?> supplier) {
        registerExtensionPoint(ctx.getActiveContainer(), type, supplier);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerExtensionPoint(ModContainer container, Class<?> type, Supplier<?> supplier) {
        if (type == DisplayTest.class) {
            return; // NeoForge reads displayTest from neoforge.mods.toml; there is nothing to register.
        }
        if (type == ConfigScreenFactory.class) {
            if (FMLEnvironment.dist.isClient()) ClientExtensionBridge.registerConfigScreen(container, supplier);
            return;
        }
        container.registerExtensionPoint((Class) type, (Supplier) supplier);
    }
}
