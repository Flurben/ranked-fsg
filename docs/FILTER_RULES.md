# Filter rules

Every rule the mod uses to accept a seed, plus the changes it makes to a filtered world. Keep this file in step with
the code: a change to a rule updates its line here.

Tags:
- **[wiki]**: a rule from the [MCSR Ranked seed page](https://wiki.mcsrranked.com/gameplay/seed).
- **[ours]**: a threshold or approximation this mod chose where the wiki gives no number.
- **[not checked]**: a wiki rule this mod doesn't enforce yet. There are none at the moment: every rule on the
  wiki's seed page is enforced. The wiki's separate RNG page isn't covered by this file.

## How a seed is picked

1. **Start type.** One of the 5 overworld types, with equal odds (Ranked's private-room mix). A world keeps its type
   through rerolls. [wiki]
2. **Two independent halves.** The overworld seed and the Nether seed are filtered separately, and the Nether
   generates from its own seed, as in Ranked. [wiki]
3. **Library filter** (`filter/RankedFilter.java`). Structure positions, biomes, spawn and loot are checked with the
   SeedFinding libraries before any world exists. The library only approximates some of this (village chests,
   ruined portal frames), so:
4. **Probe** (`layout/Probe.java`). Before the real world is created, the deciding chunks generate in a throwaway
   world and the rules that need real blocks are checked there. A failing half is rerolled; the other half is kept.
   After 40 rerolls the last seed is used anyway. [ours]

## Overworld

### All types

| Rule | Value | Source |
|---|---|---|
| Structure within this many chunks of the true spawn | village 7, shipwreck 4, desert temple 5, ruined portal 3, buried treasure 5 | [wiki] |
| Iron | at least 7 iron, or 4 iron + 3 diamonds (nuggets count as 1/9 ingot) | [wiki] |

### Village

Library filter:
- Not a zombie village, since it would have no iron golem. [ours]
- A river or frozen river biome within 6 chunks of the village center. [wiki]

Probe (real blocks):
- A blacksmith building: weaponsmith, toolsmith or armorer. [wiki]
- Iron from chests plus the golem's 4 is at least 7, or there are 3+ diamonds, or 10+ obsidian in chests. [wiki]
- Food: a hay bale in the village, or food in a chest. [wiki]
- Taiga villages need 10+ obsidian in chests. [wiki]
- Snowy and taiga villages are allowed. The wiki only allows them at 900+ Elo, and private rooms use the 1200+
  mix. [wiki]

### Desert temple

Library filter:
- Iron rule from the loot (above), plus some food in the chests. [wiki]
- A river biome within 6 chunks. [wiki]
- "Nearby access to wood": a biome that grows trees (forest, taiga, jungle, savanna, swamp, mountains or plains)
  within 5 chunks. [wiki; 5 chunks and the biome list ours]

### Shipwreck

Library filter:
- Iron rule, and some food (a pre-check on predicted loot). [wiki]
- 2 magma ravines within 10 chunks, not in frozen ocean. A ravine counts once it carves 16+ blocks at y=10. [wiki,
  threshold ours]
- No other shipwreck or buried treasure within 10 chunks of spawn. [wiki, radius ours]

Probe (real blocks):
- "Chests will not be buried (mostly)": the iron rule and the food rule must be met from chests that aren't
  buried. Other chests may be buried. A chest is buried when, going up from it, natural ground (sand, gravel, dirt,
  stone, clay, sandstone, grass) comes before water or air; ship planks in between don't count. [wiki; the test and
  "mostly" reading ours]
- Food in the food chest (the supply chest). [wiki]

### Buried treasure

Library filter:
- Iron rule. No food rule. [wiki]
- 2 magma ravines within 10 chunks, as for shipwrecks. [wiki]
- No other buried treasure or shipwreck within 10 chunks of spawn. [wiki, radius ours]

### Ruined portal

Library filter (a pre-check):
- Not underground and not on the ocean floor. [ours]
- A light: flint and steel or a fire charge, or flint plus 9 nuggets to craft one. [wiki]
- Food in the chest, or animals within 5 chunks plus flint and steel or a Fire Aspect sword to cook them.
  Animals are approximated by a biome with passive mobs within 5 chunks. [wiki; biome approximation ours]
- 18+ iron nuggets left after crafting what's missing. [wiki]
- The seed's 80/20 enter draw (below), checked on the library's guessed frame. A frame with crying obsidian
  counts as needing a whole new portal (10 obsidian). [ours, to skip seeds the probe would reject]

Probe (real blocks; this is the deciding check):
- The portal has a chest. [wiki]
- The frame can be finished into a 2x3 portal that reuses existing frame obsidian. No crying obsidian in the frame
  and no obsidian in the opening, because neither can be mined early. [ours]
- Enterable with obsidian or bucket, 80/20: each seed draws its enter type. An obsidian enter needs the chest
  obsidian to finish the frame. A bucket enter needs the chest to fall short, and lava source blocks within 8 blocks
  of the portal for the rest (one per missing obsidian). [wiki: 80/20; 8 blocks ours]
- Light, as above.
- Food, as above, using the real loot.
- 18+ iron nuggets left after the flint and steel (9) and the bucket (27) if needed. [wiki]

## Nether

Library filter:
- The intended bastion is the closest to 0,0, within 14 chunks of 0,0, and at least 10 chunks closer than any other
  bastion. [wiki]
- The fortress origin is within 16 chunks of that bastion. [wiki]
- Both structures pass their biome checks.
- Bastion type: housing, stables or bridge. Treasure bastions are rejected because the wiki lists no rules for
  them. [wiki]
- Stables: 2 good gaps, or 1 good gap and the triple-chest rampart. [wiki]

Probe (real blocks):
- 3+ iron and 5+ obsidian in the ramparts' chests. Housing counts every chest. In a bridge, the iron may also come
  from the lodestone chest, but the obsidian must come from the ramparts. [wiki]
- Stables good gaps really contain gold blocks. [wiki]
- Open terrain from the Nether entry (spawn / 8, y=64) to the bastion, and from the bastion to the fortress. [wiki]
  What counts as open is ours: along the line, at least 50% of steps have 2 air blocks within 12 blocks up or down,
  and no solid stretch is longer than 32 blocks. [ours]

## Changes to a filtered world

These aren't filters; the mod changes the generated world or game randomness to match Ranked.

Worldgen:
- **Lava pools (village and desert temple):** 3 vanilla lava lakes, placed once when a new world is created. Each
  aims for a ring around the structure (village 5 chunks, temple 3 chunks) and may move within village 3-8 chunks or
  temple 2-7 chunks. Water-biome chunks are tried last. Wherever vanilla refuses a lake (water, a village chunk,
  uneven ground), or the lake would cut into a tree or village building, the pool tries the next spot. Pools stay 3+
  chunks apart. [wiki, distances ours] The wiki allows a village to have no pools when its blacksmith holds 8+
  obsidian; this mod always adds them, which is at least as good for the player.
- **Nothing with a block entity near spawn:** no dungeons, ocean ruins or mineshafts start within 10 chunks of
  spawn. [wiki, radius ours]
- **Spawners:** zombie spawners become skeleton or spider spawners. [wiki]
- **Strongholds:** every stronghold has the same rooms, and the filled end portal frames are the same in each.
  [wiki]

Portals:
- A new Nether portal is built at the scaled position at y=64, or y=30 if the Nether is solid from y=31 to y=64.
  The first portal back to the overworld from Nether y=48 or higher is built on the surface. [wiki]

Spawning and mobs:
- **Spawn:** players spawn exactly at the world spawn, with no random spread. [wiki]
- **Drowned and guardians:** drowned never spawn with a trident, and elder guardians never give mining fatigue.
  [wiki]
- **Ghasts:** never spawn within 5 chunks of a player. [wiki]
- **Structures:** no monsters or bats in desert temples. Bastions get no monsters beyond the ones generated with
  them. [wiki]

Standardized randomness (one stream per category, seeded by the world seed and saved with it) [wiki]:
- **Loot and drops:** block drops (flint, apples, sticks, gilded blackstone, glowstone dust); mob drops (blaze
  rods, ender pearls, animal and hoglin food); iron golems always drop 4 iron.
- **Barters and trades:** piglin barters, with obsidian about 35% more likely; villager trades.
- **Items and effects:** eye of ender breaks; endermites from pearls; food side effects; sheep wool; suspicious stew
  never gives poison.
- **Mobs:** natural mob spawns; blaze and magma cube spawner timing; magma cube splits.
- **Dragon:** perch, strafe and target heights (0-15 instead of 0-20).
