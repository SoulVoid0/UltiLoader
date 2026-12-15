package dev.ultiloader.forgecompat.shim;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.javafmlmod.FMLModContainer;

/** Stand-in for Forge's {@code net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext}. */
public final class FMLJavaModLoadingContext {
    private final IEventBus modBus;
    private final ModContainer container;

    private FMLJavaModLoadingContext(IEventBus modBus, ModContainer container) {
        this.modBus = modBus;
        this.container = container;
    }

    /** Used by the constructor the converter adds to a Forge mod's {@code @Mod} class. */
    public static FMLJavaModLoadingContext create(IEventBus modBus, ModContainer container) {
        return new FMLJavaModLoadingContext(modBus, container);
    }

    /** Forge's static accessor; valid while the mod is being constructed, as on Forge. */
    public static FMLJavaModLoadingContext get() {
        ModContainer active = ModLoadingContext.get().getActiveContainer();
        return new FMLJavaModLoadingContext(active.getEventBus(), active);
    }

    public IEventBus getModEventBus() {
        return modBus;
    }

    public FMLModContainer getContainer() {
        if (container instanceof FMLModContainer fml) return fml;
        throw new IllegalStateException("Active mod container is not a Java FML container: " + container.getModId());
    }

    public void registerExtensionPoint(Class<?> type, java.util.function.Supplier<?> supplier) {
        ExtensionShims.registerExtensionPoint(container, type, supplier);
    }

    public void registerConfig(ModConfig.Type type, IConfigSpec spec) {
        container.registerConfig(type, spec);
    }

    public void registerConfig(ModConfig.Type type, IConfigSpec spec, String fileName) {
        container.registerConfig(type, spec, fileName);
    }
}
