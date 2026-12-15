package dev.ultiloader.forgecompat.shim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.IExtensionPoint;

import java.util.function.BiFunction;
import java.util.function.Function;

/** Stand-in for Forge's {@code ConfigScreenHandler.ConfigScreenFactory}; bridged to NeoForge's {@code IConfigScreenFactory}. */
public record ConfigScreenFactory(BiFunction<Minecraft, Screen, Screen> screenFunction) implements IExtensionPoint {
    public ConfigScreenFactory(Function<Screen, Screen> screenFunction) {
        this((mc, parent) -> screenFunction.apply(parent));
    }
}
