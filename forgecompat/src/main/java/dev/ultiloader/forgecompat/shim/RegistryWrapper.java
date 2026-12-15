package dev.ultiloader.forgecompat.shim;

import com.mojang.serialization.Codec;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

/** {@link IForgeRegistry} view of a vanilla registry. */
final class RegistryWrapper<V> implements IForgeRegistry<V> {
    private final Registry<V> registry;

    RegistryWrapper(Registry<V> registry) { this.registry = registry; }

    @Override @SuppressWarnings("unchecked")
    public ResourceKey<Registry<V>> getRegistryKey() { return (ResourceKey<Registry<V>>) registry.key(); }
    @Override public ResourceLocation getRegistryName() { return registry.key().location(); }
    @Override public boolean containsKey(ResourceLocation key) { return registry.containsKey(key); }
    @Override public boolean containsValue(V value) { return registry.getKey(value) != null; }
    @Override public boolean isEmpty() { return registry.size() == 0; }
    @Override public V getValue(ResourceLocation key) { return registry.get(key); }
    @Override public ResourceLocation getKey(V value) { return registry.getKey(value); }
    @Override public ResourceLocation getDefaultKey() {
        return registry instanceof DefaultedRegistry<V> d ? d.getDefaultKey() : null;
    }
    @Override public Optional<ResourceKey<V>> getResourceKey(V value) { return registry.getResourceKey(value); }
    @Override public Set<ResourceLocation> getKeys() { return registry.keySet(); }
    @Override public Collection<V> getValues() {
        List<V> out = new ArrayList<>(registry.size());
        registry.forEach(out::add);
        return Collections.unmodifiableList(out);
    }
    @Override public Set<Map.Entry<ResourceKey<V>, V>> getEntries() { return registry.entrySet(); }
    @Override public Codec<V> getCodec() { return registry.byNameCodec(); }
    @Override @SuppressWarnings({"unchecked", "rawtypes"})
    public Optional<Holder<V>> getHolder(ResourceKey<V> key) { return (Optional) registry.getHolder(key); }
    @Override @SuppressWarnings({"unchecked", "rawtypes"})
    public Optional<Holder<V>> getHolder(ResourceLocation key) { return (Optional) registry.getHolder(key); }
    @Override public Optional<Holder<V>> getHolder(V value) { return Optional.of(registry.wrapAsHolder(value)); }
    @Override public Optional<Holder.Reference<V>> getDelegate(ResourceKey<V> key) { return registry.getHolder(key); }
    @Override public Holder.Reference<V> getDelegateOrThrow(ResourceKey<V> key) { return registry.getHolderOrThrow(key); }
    @Override public Optional<Holder.Reference<V>> getDelegate(ResourceLocation key) { return registry.getHolder(key); }
    @Override public Holder.Reference<V> getDelegateOrThrow(ResourceLocation key) {
        return registry.getHolder(key).orElseThrow(() -> new IllegalStateException("Missing registry entry " + key));
    }
    @Override public Optional<Holder.Reference<V>> getDelegate(V value) {
        return registry.getResourceKey(value).flatMap(registry::getHolder);
    }
    @Override public Holder.Reference<V> getDelegateOrThrow(V value) {
        return getDelegate(value).orElseThrow(() -> new IllegalStateException("Unregistered value " + value));
    }
    @Override public void register(String key, V value) {
        throw new UnsupportedOperationException("Direct registry writes are not supported; use DeferredRegister");
    }
    @Override public void register(ResourceLocation key, V value) { register(key.toString(), value); }
    @Override public Iterator<V> iterator() { return registry.iterator(); }
}
