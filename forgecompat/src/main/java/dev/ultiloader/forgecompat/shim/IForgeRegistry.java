package dev.ultiloader.forgecompat.shim;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Stand-in for Forge's {@code IForgeRegistry}, backed by a vanilla {@link Registry}. */
public interface IForgeRegistry<V> extends Iterable<V> {
    ResourceKey<Registry<V>> getRegistryKey();
    ResourceLocation getRegistryName();
    boolean containsKey(ResourceLocation key);
    boolean containsValue(V value);
    boolean isEmpty();
    V getValue(ResourceLocation key);
    ResourceLocation getKey(V value);
    ResourceLocation getDefaultKey();
    Optional<ResourceKey<V>> getResourceKey(V value);
    Set<ResourceLocation> getKeys();
    Collection<V> getValues();
    Set<Map.Entry<ResourceKey<V>, V>> getEntries();
    Codec<V> getCodec();
    Optional<Holder<V>> getHolder(ResourceKey<V> key);
    Optional<Holder<V>> getHolder(ResourceLocation key);
    Optional<Holder<V>> getHolder(V value);
    Optional<Holder.Reference<V>> getDelegate(ResourceKey<V> key);
    Holder.Reference<V> getDelegateOrThrow(ResourceKey<V> key);
    Optional<Holder.Reference<V>> getDelegate(ResourceLocation key);
    Holder.Reference<V> getDelegateOrThrow(ResourceLocation key);
    Optional<Holder.Reference<V>> getDelegate(V value);
    Holder.Reference<V> getDelegateOrThrow(V value);
    void register(String key, V value);
    void register(ResourceLocation key, V value);
}
