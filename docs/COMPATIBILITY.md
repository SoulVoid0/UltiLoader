# Compatibility

Measured with converter 0.1.0 against the 15 most-downloaded Forge 1.21.1 mods on Modrinth (2026-12-15).
These verdicts are static: every Forge reference resolves against the real NeoForge 21.1.268 + ForgeCompat API.
They have not been play-tested yet.

| Mod | Verdict | Missing APIs |
|---|---|---|
| 3D Skin Layers | converted | |
| Cloth Config | converted | |
| Collective | native (NeoForge build) | |
| Dynamic FPS | converted | |
| Entity Model Features | converted | |
| Entity Culling | converted | |
| Entity Texture Features | converted | |
| Forge Config API Port | converted | |
| ImmediatelyFast | converted | |
| Not Enough Animations | converted | |
| GeckoLib | converted_partial | Forge networking (`ChannelBuilder`, `CustomPayloadEvent`) |
| Simple Voice Chat | converted_partial | `GenericEvent`, Forge GUI overlay layers, networking |
| Xaero's Minimap | converted_partial | `ModLoadingStage`, `TextureStitchEvent.Post`; also Forge JS coremods |
| Xaero's World Map | converted_partial | same as Minimap |
| JEI (1.21.0 build) | unsupported | declares Minecraft `[1.21, 1.21.1)` |

## Not supported

- Mods for any Minecraft version other than 1.21.1.
- Forge JavaScript coremods (`META-INF/coremods.json`): NeoForge removed the system.
- Quilt mods that depend on Quilt-only APIs (QSL beyond the Fabric API surface).
- Fabric mods that Sinytra Connector itself cannot load (heavy mixins into code NeoForge patches).

## Planned Forge coverage

Networking (`SimpleChannel`/`ChannelBuilder` to NeoForge payloads), `GenericEvent`, GUI overlay layers,
`TextureStitchEvent`, `ModLoadingStage`.
