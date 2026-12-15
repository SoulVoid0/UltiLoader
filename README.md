# UltiLoader

**Run Fabric, Quilt, Forge and NeoForge mods together in one Minecraft 1.21.1 instance.**

UltiLoader is a cross-loader mod platform built on NeoForge. Mods made for any of the four
modern loaders go into one `mods` folder and load side by side:

| Mod built for | How UltiLoader runs it |
|---|---|
| NeoForge | Natively. |
| Fabric | Through [Sinytra Connector](https://github.com/Sinytra/Connector) and [Forgified Fabric API](https://github.com/Sinytra/ForgifiedFabricAPI). |
| Quilt | Through Connector, for Quilt mods that only use the Fabric-compatible API. |
| Forge (1.21.1) | Converted to NeoForge by the **UltiLoader converter**, with the **ForgeCompat** runtime shims supplying Forge APIs that NeoForge removed or renamed. |

The easiest way to use it is the **UltiLoader edition of the Lucerna launcher** (the
[`lucerna-ultiloader`](https://github.com/soulvoid0/UltiLoader/tree/lucerna-ultiloader) branch, downloadable
from [Releases](https://github.com/soulvoid0/UltiLoader/releases)). It creates UltiLoader instances, installs
every component, and converts Forge mods automatically as you add them.

## What it can't do

UltiLoader does **not** run mods across Minecraft versions. A mod is compiled against the internals of one
Minecraft version, and those internals are rewritten between versions; translating them is a different and far
larger problem. Every mod must be built for **1.21.1**. The converter refuses mods that declare another version
instead of pretending.

Forge support is honest about its limits: each converted mod gets a verdict.

- `converted`: every Forge API reference in the mod was mapped to NeoForge or a ForgeCompat shim.
- `converted_partial`: some references have no equivalent yet (for example Forge's `ChannelBuilder` networking).
  The mod may load and crash when it reaches that code. The report lists exactly which APIs are missing.
- `unsupported`: wrong Minecraft version, a pre-1.13 Forge mod, or not a mod at all.

A static verdict is not a guarantee: `converted` means the references resolve against the real NeoForge
21.1 API, not that the mod has been play-tested.

## Components

| Path | What it is |
|---|---|
| [`converter/`](converter) | `ultiloader-converter.jar`: detects a mod's loader and converts Forge 1.21.1 jars to NeoForge. Plain Java + ASM, runs with `java -jar`. |
| [`forgecompat/`](forgecompat) | `ultiloader-forgecompat.jar`: a NeoForge mod holding the shims converted mods call (`FMLJavaModLoadingContext`, `ForgeRegistries`, `DistExecutor`, `TickEvent`, config-screen and display-test bridges, event and registry helpers). |
| [`ultiloader.json`](ultiloader.json) | The profile: pinned Minecraft, NeoForge, Connector and Forgified Fabric API versions. |
| [`docs/`](docs) | [Architecture](docs/ARCHITECTURE.md) and [compatibility](docs/COMPATIBILITY.md). |

## Converter CLI

```
java -jar ultiloader-converter.jar detect  <mod.jar>
java -jar ultiloader-converter.jar convert <forge-mod.jar> <out.jar>
```

Both print a JSON report (`loader`, `verdict`, `modIds`, `unresolved`, `problems`, nested jar-in-jar reports).
Exit codes: `0` ok, `1` usage, `2` I/O failure, `3` unsupported.

## Building

Needs JDK 21. Gradle is provided by the wrapper.

```
./gradlew build
```

This compiles ForgeCompat against NeoForge 21.1 (first run downloads and sets up Minecraft), indexes the NeoForge +
ForgeCompat API for the converter, builds the converter as a self-contained jar, and runs the tests. Outputs land in
`converter/build/libs/` and `forgecompat/build/libs/`.

## Releases

Tags named `core-v*` build and publish the converter and ForgeCompat jars with a `SHA256SUMS` file. Tags named
`launcher-v*` (on the `lucerna-ultiloader` branch) build the launcher for Windows, Linux (`.deb`, `.rpm`,
`.AppImage`) and macOS.

## License

AGPL-3.0. The Lucerna fork on the `lucerna-ultiloader` branch keeps Lucerna's GPL-3.0 license.
