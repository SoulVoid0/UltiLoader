package dev.ultiloader.forgecompat.shim;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import java.io.Serializable;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

/** Stand-in for Forge's {@code DistExecutor}, which NeoForge removed. Same semantics: the inner supplier is only resolved on the matching side. */
public final class DistExecutor {
    private DistExecutor() {}

    public interface SafeReferent {}
    public interface SafeRunnable extends SafeReferent, Runnable, Serializable {}
    public interface SafeCallable<T> extends SafeReferent, Callable<T>, Serializable {}
    public interface SafeSupplier<T> extends SafeReferent, Supplier<T>, Serializable {}

    public static <T> T callWhenOn(Dist dist, Supplier<Callable<T>> toRun) { return unsafeCallWhenOn(dist, toRun); }

    public static <T> T unsafeCallWhenOn(Dist dist, Supplier<Callable<T>> toRun) {
        if (dist != FMLEnvironment.dist) return null;
        try {
            return toRun.get().call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static <T> T safeCallWhenOn(Dist dist, Supplier<SafeCallable<T>> toRun) {
        if (dist != FMLEnvironment.dist) return null;
        try {
            return toRun.get().call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static void runWhenOn(Dist dist, Supplier<Runnable> toRun) { unsafeRunWhenOn(dist, toRun); }

    public static void unsafeRunWhenOn(Dist dist, Supplier<Runnable> toRun) {
        if (dist == FMLEnvironment.dist) toRun.get().run();
    }

    public static void safeRunWhenOn(Dist dist, Supplier<SafeRunnable> toRun) {
        if (dist == FMLEnvironment.dist) toRun.get().run();
    }

    public static <T> T runForDist(Supplier<Supplier<T>> clientTarget, Supplier<Supplier<T>> serverTarget) {
        return unsafeRunForDist(clientTarget, serverTarget);
    }

    public static <T> T unsafeRunForDist(Supplier<Supplier<T>> clientTarget, Supplier<Supplier<T>> serverTarget) {
        return (FMLEnvironment.dist.isClient() ? clientTarget : serverTarget).get().get();
    }

    public static <T> T safeRunForDist(Supplier<SafeSupplier<T>> clientTarget, Supplier<SafeSupplier<T>> serverTarget) {
        return (FMLEnvironment.dist.isClient() ? clientTarget : serverTarget).get().get();
    }
}
