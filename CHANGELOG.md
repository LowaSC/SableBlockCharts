# Changelog

## 0.2.0 · Minecraft 1.21.1 · NeoForge

- Cave maps now clip each structure to the selected 16-block layer. The fullscreen map and minimap track independent cave heights, including negative Y.
- Switching cave levels at the same zoom now refreshes the layer even if JourneyMap keeps the previous height in its cached UI state.
- Surface maps retain their own switch for covered parts. Existing preferences carry over from 0.1.4.
- Overlapping builds now share a per-column height check. Moving or unloading the top build reveals the one below.
- The two switches use localized English and Russian tooltips. Their click areas follow the Minecraft GUI scale.
- Stationary builds reuse their projection when their blocks and pose stay unchanged. Block scans are spread across client ticks, and the surface cover check updates even for a parked craft.
- Create and Copycats+ material integrations are optional at runtime. Supported copycat materials can contribute their texture colours.
- Added an in-game mod icon, an offline JDK 21 build, geometry and settings tests, and checks against JourneyMap's overlay filters.

The tested combination is NeoForge 21.1.268, JourneyMap 6.0.11, Sable 2.0.7, Create 6.0.10 and Copycats+ 3.0.11. Install only one version of Sable Block Charts in the client.
