package dev.ultiloader.forgecompat.shim;

import net.neoforged.fml.IExtensionPoint;

import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * Stand-in for Forge's {@code IExtensionPoint.DisplayTest}. NeoForge moved this to
 * the {@code displayTest} key of neoforge.mods.toml, so registering one is a no-op
 * (see {@link ExtensionShims}).
 */
public record DisplayTest(Supplier<String> suppliedVersion, BiPredicate<String, Boolean> remoteVersionTest) implements IExtensionPoint {
    public static final String IGNORESERVERONLY = "OHNOESTHEPOWERISOUT";
    public static final Supplier<DisplayTest> IGNORE_SERVER_VERSION = () -> new DisplayTest(IGNORESERVERONLY, (remote, isServer) -> true);
    public static final Supplier<DisplayTest> IGNORE_ALL_VERSION = () -> new DisplayTest("", (remote, isServer) -> true);

    public DisplayTest(String version, BiPredicate<String, Boolean> remoteVersionTest) {
        this(() -> version, remoteVersionTest);
    }
}
