# UltiLoader architecture

## The one constraint that shapes everything

Minecraft mods are compiled against one Minecraft version's internals. UltiLoader therefore targets a single
version, **1.21.1**, and solves the *loader* problem rather than the *version* problem.

1.21.1 is a sweet spot: Forge (52.x) and NeoForge (21.1.x) both run it on **Mojang mappings at runtime**, so a
Forge mod and a NeoForge mod see identical names for every vanilla class, method and field. Only references to the
*loader's own API* differ, and that is a bounded problem.

## Layers

```
            mods/ folder (any loader)
                    |
   +----------------+-----------------+------------------+
   | NeoForge jar   | Fabric/Quilt jar| Forge jar        |
   | loads natively | Sinytra Connector| UltiLoader       |
   |                | + Forgified FAPI | converter (once, |
   |                |                  | at install time) |
   +----------------+-----------------+--------+---------+
                    |                          |
              NeoForge 21.1.x  <----  ultiloader_forgecompat (runtime shims)
                    |
              Minecraft 1.21.1
```

## The Forge converter

Conversion happens once, when a mod is added, not at every launch. Per jar:

1. **Detect** the loader from metadata (`neoforge.mods.toml`, `fabric.mod.json`, `quilt.mod.json`, `mods.toml`,
   `mcmod.info`).
2. **Metadata**: `META-INF/mods.toml` becomes `META-INF/neoforge.mods.toml` by a line-level rewrite that keeps every
   unknown key: the `forge` dependency becomes `neoforge`, `mandatory` becomes `type`, a dependency on
   `ultiloader_forgecompat` is added, manifest `MixinConfigs` become `[[mixins]]` entries and an access transformer is
   declared if present.
3. **Bytecode**, per class, with ASM, driven by [`forge-1.21.1-to-neoforge-21.1.rules`](../converter/src/main/resources/ultiloader/forge-1.21.1-to-neoforge-21.1.rules):
   - *redirects* (matched on original Forge names): a Forge method whose NeoForge form differs becomes an
     `invokestatic` into a ForgeCompat shim, with the receiver as the first argument. Example: Forge's
     `IEventBus.post(Event): boolean` returns "was cancelled"; NeoForge's returns the event.
   - *class and package renames*: `net.minecraftforge.*` to `net.neoforged.*`, plus specific renames
     (`MinecraftForge` to `NeoForge`, `RegistryObject` to `DeferredHolder`, ...) and classes NeoForge removed to shims.
   - *cancellable events*: classes annotated `@Cancelable` gain `ICancellableEvent`.
   - *annotation enums*: `EventBusSubscriber.Bus.FORGE` becomes `GAME`.
   - *entrypoint*: a `@Mod` constructor taking `FMLJavaModLoadingContext` is made private and a public
     `(IEventBus, ModContainer)` constructor is added that builds the shim context and delegates to it. NeoForge
     injects exactly those parameter types and requires exactly one public constructor.
   - service files and jar-in-jar mods are converted recursively; jar signatures are dropped.
4. **Audit**: every reference into `net.neoforged.*` or the shims is checked against an index of the real NeoForge
   21.1 + ForgeCompat API, generated at build time from the actual jars. Anything that does not resolve is listed in
   the report and the verdict becomes `converted_partial`.

## ForgeCompat

A normal NeoForge mod (`ultiloader_forgecompat`). Two kinds of code:

- `shim/`: classes converted mods link against. Pure translations, no state.
- `bridge/`: listeners that re-post NeoForge events in Forge's shape (NeoForge's `ServerTickEvent.Pre/Post` become
  Forge's `TickEvent.ServerTickEvent` with `phase = START/END`).

## Adding Forge API coverage

1. Run the converter on real mods and collect the `unresolved` lists to see what matters most.
2. Add a shim in `forgecompat/src/main/java/dev/ultiloader/forgecompat/shim` that reproduces the Forge signature.
3. Add a `class` or `redirect` rule.
4. `./gradlew build`: the API index is regenerated from the new shims, so the audit picks them up automatically.
