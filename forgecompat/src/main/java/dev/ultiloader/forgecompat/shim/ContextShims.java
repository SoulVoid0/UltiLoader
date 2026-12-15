package dev.ultiloader.forgecompat.shim;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;

/** Forge {@code ModLoadingContext} methods that NeoForge moved onto {@code ModContainer}. */
public final class ContextShims {
    private ContextShims() {}

    public static ModContainer getContainer(ModLoadingContext ctx) {
        return ctx.getActiveContainer();
    }

    public static void registerConfig(ModLoadingContext ctx, ModConfig.Type type, IConfigSpec spec) {
        ctx.getActiveContainer().registerConfig(type, spec);
    }

    public static void registerConfig(ModLoadingContext ctx, ModConfig.Type type, IConfigSpec spec, String fileName) {
        ctx.getActiveContainer().registerConfig(type, spec, fileName);
    }
}
