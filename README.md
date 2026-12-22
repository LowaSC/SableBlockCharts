# Sable Block Charts

Track loaded Sable builds on JourneyMap's fullscreen map and minimap. Zoom in to see a wing, an open deck or the gap between two rotors. The outline follows the build as it turns.

**Minecraft Java 1.21.1 · NeoForge · Client only · MIT**

## Install

1. Use Minecraft 1.21.1 with Java 21 and NeoForge 21.1.228 or newer in the 21.1 series. The tested loader is 21.1.268.
2. Install [Sable 2.0.7](https://modrinth.com/mod/sable/version/vmXpTRHT) and [JourneyMap 6.0.11](https://modrinth.com/mod/journeymap/version/qolm27Hq) for NeoForge. Follow the dependency instructions for each.
3. Download [`SableBlockCharts-0.2.0+mc1.21.1-neoforge.jar`](https://github.com/LowaSC/SableBlockCharts/releases/download/v0.2.0/SableBlockCharts-0.2.0%2Bmc1.21.1-neoforge.jar) and put it in your client's `mods` folder. Remove older copies of Sable Block Charts first. The server does not need this add-on.

[Create 6.0.10](https://modrinth.com/mod/create/version/UjX6dr61) and [Create: Copycats+ 3.0.11](https://modrinth.com/mod/copycats/version/zLlVJXf0) enable material sampling for supported copycat blocks. They are optional at runtime. Add-ons that build vehicles can have their own requirements.

## Read the map

Open JourneyMap with your configured fullscreen key. Look in the top left for the two switches on the second row.

| Switch | Default | Effect |
| --- | --- | --- |
| Blue aircraft | On | Toggle the Sable layer on both maps. |
| Tunnel | Off | Include parts hidden below terrain or a roof on surface maps. |

On a cave map the selected 16-block height interval determines which parts appear. For example, section −1 covers Y −16 through −1. A ship at Y 80 stays off that layer. The minimap and fullscreen map can show different levels. The tunnel switch affects surface maps only.

Settings are stored locally in `config/sablecharts.properties`. Existing `enabled` and `showCovered` preferences from 0.1.4 work as they are. English and Russian tooltips are included.

The JourneyMap dependency is pinned to 6.0.11. Its cached API state can retain the previous height when only the cave level changes. This version reads the current selection from the public map state of each view. Check both views in-game before updating the dependency.

## Scope

- The layer follows Sable sub-levels currently tracked by the client. A normal static build, an unloaded craft or a structure managed only by another physics engine has no Sable overlay.
- The projection uses one colour per world column and approximates blocks as oriented cubes. When several Sable builds overlap, the highest sample in each column wins. Thin models, transparent blocks, animated parts, resource packs and multipart copycats may look different in the world.
- Surface cover uses the local motion-blocking height where terrain is loaded. On cave maps a block is drawn only where its volume intersects the selected slice. JourneyMap's own cave availability and image-overlay permissions still apply.
- Poses are checked every two client ticks. Block samples refresh every ten client ticks, staggered across structures. Shape or material changes can therefore take a moment to appear.
- Oversize sub-levels are skipped. The projected texture including margins must fit in 1024 × 1024 pixels. A sub-level can contain at most 1,048,576 sampled blocks. There is no web-map layer.

## Screenshots

![Sable builds on the fullscreen map with the layer off and on](docs/comparison.png)

![Minimap at night with three builds tracked](docs/mini-night.png)

## Build from source

Use a full JDK 21 from the root of this folder. The geometry and configuration tests work without Minecraft.

```text
java Build.java check
```

For the full build, point the first argument at a launcher's libraries folder containing the mapped NeoForge 21.1.268 client and the second at a directory containing the four compile-time mods. Either location may contain spaces. See `Build.java` for the precise library filenames and embedded dependencies.

```text
java Build.java "<launcher libraries>" "<compile mods>"
```

| Compile-time file | Version |
| --- | --- |
| `sable-neoforge-1.21.1-2.0.7.jar` | 2.0.7 |
| `journeymap-neoforge-1.21.1-6.0.11.jar` | 6.0.11 |
| `create-1.21.1-6.0.10.jar` | 6.0.10 |
| `copycats-3.0.11+mc.1.21.1-neoforge.jar` | 3.0.11 |

The Copycats+ filename with a hyphen in place of `+` is also accepted. All four files are needed to compile the integration classes. The build performs no downloads. It extracts the required nested libraries to a temporary directory, runs the core and JourneyMap API tests, then writes a deterministic JAR to `build/` and prints its SHA-256. No game classes, dependencies, test fixtures or configuration files are packaged.

## Credits and license

Sable Block Charts by LowaSC. See [LICENSE](LICENSE) and [CHANGELOG.md](CHANGELOG.md). Independent add-on using [JourneyMap's API](https://github.com/TeamJM/journeymap-api) and [Sable](https://modrinth.com/mod/sable). The MIT license covers the code in this project. The mod icon is a detail from an in-game map. Minecraft and the referenced mods remain the work of their respective creators.

The screenshots feature the [Beluga Quadcopter](https://createmod.com/schematics/beluga-quadcopter) built by [Mysda](https://createmod.com/author/mysda). The schematic is not included with the mod.
