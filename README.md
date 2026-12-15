# Ranked FSG

A Fabric mod for Minecraft 1.16.1 that gives singleplayer and co-op worlds MCSR Ranked-style filtered seeds and
standardized RNG. It is not affiliated with MCSR Ranked; Ranked's own mod is closed source, so the rules here are
rebuilt from its public documentation and the behaviour of its released mod (6.1.1). No Ranked code is included.

## What it does

- **Filtered seeds** using Ranked's private-room mix: village, shipwreck, desert temple, ruined portal or buried
  treasure start (equally likely), with a bastion and fortress close to the Nether entry. Seeds are searched with the
  [SeedFinding](https://github.com/SeedFinding) libraries and then checked against the real placed blocks (village
  and bastion layout, chest loot, ruined portal frames, open Nether terrain) before the world loads. A separate
  Nether seed is used. Every rule is listed in [docs/FILTER_RULES.md](docs/FILTER_RULES.md).
- **Ranked's world changes** (its private-room defaults): artificial lava pools around villages and desert/jungle
  temples, no block entities from dungeons, ocean ruins or mineshafts near spawn, skeleton/spider instead of zombie
  spawners, the same layout and eyes in every stronghold, modified portals and spawn, no monsters in desert temples
  or bastions, Ranked's loot table changes. Ocean starts are filtered for nearby magma ravines.
- **Standardized RNG** seeded from the world, as on Ranked's RNG page: piglin barters (with the pearl and obsidian
  guarantee), mob and block drops, trades, eye breaks, spawners, weather, the dragon and more, saved with the world
  so reloads continue the same sequences.

## Install

Fabric Loader 0.15+ on Minecraft 1.16.1. Drop `ranked-fsg-<version>.jar` into `mods/`.

- **Singleplayer:** install [Atum](https://github.com/contariaa/atum) 2.7 or newer (and SpeedrunAPI). The diamond
  boots button to the right of Singleplayer starts a run with Ranked-filtered seeds; Atum's gold boots button on the
  left keeps giving normal seeds. In a Ranked run, Atum's reset hotkey or the diamond boots button next to Save and
  Quit to Title in the pause menu makes the next filtered world, and Save and Quit goes back to the title screen.
- **Co-op, hosted from singleplayer:** the host adds [e4mc Retro](https://modrinth.com/mod/e4mc-retro), clicks
  Open to LAN and shares the address it prints. Friends join with plain 1.16.1.
- **Co-op, dedicated server:** put the mod on the server and leave `level-seed` blank; a new world gets a filtered
  seed. Players don't need the mod.

## Config

`config/ranked-fsg.properties` (written on first launch):

| Key | Default | Meaning |
|---|---|---|
| `threads` | CPU cores | Seed-search threads |
| `filter_server_seed` | `true` | Dedicated servers filter a blank `level-seed` |
| `standardize_rng` | `true` | Ranked's standardized RNG (drops, barters, eyes, dragon, spawn, portals) |

## Building

JDK 17: `./gradlew build` puts the jar in `build/libs/`. `./gradlew benchFilter -Pcount=10` times the seed search.
For `runClient` with Atum, put the SpeedrunAPI 2.1+ jar in `devmods/` (see `build.gradle`); any other mod jars in
`devmods/` load too. `./gradlew runClient -Pautoreset=3` makes Atum reset three times on its own.
