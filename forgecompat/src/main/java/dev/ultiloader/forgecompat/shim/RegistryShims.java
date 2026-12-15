package dev.ultiloader.forgecompat.shim;

import net.minecraft.core.Holder;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Forge {@code DeferredRegister} / {@code RegistryObject} methods, expressed on NeoForge's {@code DeferredHolder}. */
public final class RegistryShims {
    private RegistryShims() {}

    public static <T> DeferredRegister<T> create(IForgeRegistry<T> registry, String namespace) {
        return DeferredRegister.create(registry.getRegistryKey(), namespace);
    }

    public static boolean isPresent(DeferredHolder<?, ?> h) {
        return h.isBound();
    }

    @SuppressWarnings("unchecked")
    public static void ifPresent(DeferredHolder<?, ?> h, Consumer<?> action) {
        if (h.isBound()) ((Consumer<Object>) action).accept(h.get());
    }

    public static Object orElse(DeferredHolder<?, ?> h, Object other) {
        return h.isBound() ? h.get() : other;
    }

    public static Object orElseGet(DeferredHolder<?, ?> h, Supplier<?> other) {
        return h.isBound() ? h.get() : other.get();
    }

    public static Object orElseThrow(DeferredHolder<?, ?> h, Supplier<? extends RuntimeException> error) {
        if (h.isBound()) return h.get();
        throw error.get();
    }

    @SuppressWarnings("unchecked")
    public static Optional<?> map(DeferredHolder<?, ?> h, Function<?, ?> mapper) {
        return h.isBound() ? Optional.ofNullable(((Function<Object, Object>) mapper).apply(h.get())) : Optional.empty();
    }

    public static Optional<Holder<?>> getHolder(DeferredHolder<?, ?> h) {
        return h.isBound() ? Optional.of(h) : Optional.empty();
    }

    public static Stream<?> stream(DeferredHolder<?, ?> h) {
        return h.isBound() ? Stream.of(h.get()) : Stream.empty();
    }
}
