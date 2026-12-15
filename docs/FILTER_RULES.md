# Filter rules

Every rule the mod uses to accept a seed, plus the changes it makes to a filtered world. Keep this file in step with
the code: a change to a rule updates its line here.

Tags:
- **[wiki]**: a rule from the MCSR Ranked wiki: the [seed page](https://wiki.mcsrranked.com/gameplay/seed), the
  [RNG page](https://wiki.mcsrranked.com/gameplay/rng) or the private-room rule list.
- **[mod]**: a number or behaviour taken from Ranked's released mod (6.1.1) where the wiki gives none. Reimplemented,
  not copied.
- **[ours]**: a threshold or approximation this mod chose where neither the wiki nor the mod gives one (Ranked's seed
  filter runs on its servers, so its thresholds aren't public).
- **[not checked]**: a wiki rule this mod doesn't enforce yet. There are none at the moment.

## How a seed is picked

1. **Start type.** One of the 5 overworld types, with equal odds (Ranked's private-room mix). A world keeps its type
   through rerolls. [wiki]
2. **Two independent halves.** The overworld seed and the Nether seed are filtered separately, and the Nether
   generates from its own seed, as in Ranked. [wiki]
3. **Library filter** (`filter/RankedFilter.java`). Structure positions, biomes, spawn and loot are checked with the
   SeedFinding libraries before any world exists. The library only approximates some of this (village chests,
   ruined portal frames, Ranked's loot changes), so:
4. **Probe** (`layout/Probe.java`). Before the real world is created, the deciding chunks generate in a throwaway
   world, with all of Ranked's world changes active, and the rules that need real blocks are checked there. A failing half is rerolled; the other half is kept.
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
- All 3 artificial lava pools place, or the blacksmith chest has 8+ obsidian (an enter with the blacksmith's lava).
  The probe runs Ranked's pool placement (below) on the real terrain. [wiki]
- Snowy and taiga villages are allowed. The wiki only allows them at 900+ Elo, and private rooms use the 1200+
  mix. [wiki]

### Desert temple

Library filter:
- Iron rule from the loot (above), plus some food in the chests. [wiki]
- A river biome within 6 chunks. [wiki]
- "Nearby access to wood": a biome that grows trees (forest, taiga, jungle, savanna, swamp, mountains or plains)
  within 5 chunks. [wiki; 5 chunks and the biome list ours]

Probe (real blocks):
- All 3 artificial lava pools place. [wiki]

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
- Food in the chest, or a biome with animals within 5 chunks plus flint and steel or a Fire Aspect sword to cook
  them. [wiki]
- 18+ iron nuggets left after crafting what's missing, counting the most Ranked's extra nugget pool can add (24).
  [wiki]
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
- Food in the chest, or flint and steel or a Fire Aspect sword plus a cow, mooshroom, pig, sheep, chicken or rabbit
  that world generation places within 5 chunks of the portal. [wiki]
- 18+ iron nuggets left after the flint and steel (9) and the bucket (27) if needed, from the real roll including
  Ranked's extra pool. [wiki]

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

These aren't filters: the mod changes the world to match Ranked's private-room defaults. Generation, spawning,
portal and loot changes apply to worlds with a filtered seed. The standardized randomness applies in every world
while `standardize_rng` is on, as Ranked does in all its worlds.

### World generation

- **Artificial lava pools** [wiki; numbers mod]. Queued while the spawn area generates and placed once when a new
  world is created:
  - Each village whose start chunk is within 500 blocks of 0,0 (on both axes) gets 3 pools, aimed 80-99 blocks out
    from its center. Each desert temple that close gets 3 pools 64-79 blocks out. Each jungle temple that close
    gets 4 pools 40-49 blocks out, which also set nearby leaves on fire. [jungle temples mod]
  - One pool per direction (north, south, east, west, in an order shuffled from the seed), offset sideways by a
    seeded amount. From that spot it steps one chunk at a time outward and back, then to the sides, until a spot
    works: within 300 blocks of the structure, 40+ blocks from its other pools, not in an ocean biome, not 10+
    blocks above the structure, and the ground under the pool not more than 6 blocks uneven.
  - The pool is a vanilla lava lake that settles through plants, snow and other soft blocks (not through water),
    clears ice, logs, leaves and plants above it, and only counts if lava was placed. A placed pool with no lava in
    it afterwards is generated again from Y100.
- **All lakes** (vanilla ones too) stay out of the area of any village or ruined portal piece. [mod]
- **No block entities near spawn** within 500 blocks of 0,0 on both axes: no dungeons, no chest minecarts or cave
  spider spawners in mineshafts, no chests in ocean ruins. [wiki; 500 mod]
- **Spawners:** zombie spawners become skeleton or spider spawners (50/50). [wiki]
- **Strongholds:** every stronghold has the same rooms and layout (generated as if it were at one chunk drawn from
  the seed), and the same end portal frames have eyes in each. [wiki; mod]
- **Vanilla fixes** [mod]: ruined portals that vanilla failed to place now generate, and their netherrack never
  replaces the chest (MC-182652); structures, lakes and netherrack never overwrite end portal frames or silverfish
  spawners (MC-198957); springs only check blocks in their own chunk; no nether fossil at chunk 0,0 (this one
  applies in every world); vines don't grow; an end gateway that finds no exit platform puts you 2 blocks higher;
  /locate and treasure maps find the truly nearest structure.

### Spawn and portals

- **Spawn:** the spawn spot is picked from a seeded stream. In the first 5 ticks the spawn area starts at the exact
  world spawn and grows a block at a time until a spot fits. [wiki; mod]
- **Starter animals:** when the first player spawns with no cow, sheep, pig or chicken within 64 blocks, a herd of
  3+ is spawned 1-2 chunks away, like vanilla's generation-time animals (up to 16 tries). [mod]
- **Nether entry** [wiki; mod]: the first trip is placed as if the portal were at the spawn point at Y64, and later
  trips from within 9 chunks of that first portal go the same way. Going back from near the spawn's Nether side
  returns you to the first portal. You arrive in the middle of the block.
- **New portals** [wiki; mod]: orientation from a seeded stream; nether trees count as air when looking for room.
  Until a player is in the overworld after a trip, holding pearls (or eyes) and blaze rods or powder (or eyes), a
  portal out of the Nether from Y48 or higher is searched for and built on the overworld surface.

### Mobs

- **Drowned** never spawn holding a trident. [wiki] With modified loot, twice as many get the held-item roll
  (fishing rods), and a trident they hold drops 1 in (6 - looting) times. [mod]
- **Elder guardians** never give mining fatigue. [wiki]
- **Ghasts** never spawn within 80 blocks (5 chunks, horizontally) of a player. [wiki]
- **Temples:** no monsters or bats spawn inside desert temples (or jungle temples). [wiki; jungle mod] No monster
  spawns with a door right above it. [mod]
- **Bastions:** no natural piglin, hoglin, zombified piglin or other dark-spawning monster spawns inside a bastion's
  area (its pieces grown 6 blocks sideways and 4 up and down) or up to 2 blocks above it; zombified piglins without
  a target don't path into bastion blocks. [wiki; areas mod]

### Loot tables (Ranked's modified loot)

- **Ruined portal chests** in the overworld get an extra 18-24 iron nuggets. [mod]
- **Wither skeleton skulls** drop twice as often: 5%, +2% per looting level. [mod]
- **Iron golems** always drop exactly 4 iron and nothing else. [wiki]
- **Village chests** take their loot seeds from a random seeded per chunk. [mod]
- **Suspicious stew** never gives poison. [wiki]

### Standardized randomness [wiki; streams and seeding mod]

One random stream per category, seeded from the world seed (each dimension has its own set) and saved with the
world, in the same order and seeding as Ranked:
- **Barters:** piglin barters roll from a seeded stream. In every 72 barters, 3 shuffled slots give 4-8 ender pearls
  and 6 give obsidian: a natural pearl or obsidian barter uses up a slot of its kind (a pearl with no slot left is
  rerolled), and reaching a slot that wasn't used up gives the guaranteed item instead.
- **Mob drops:** blazes, endermen, hoglins, chickens, sheep, cows, pigs, skeletons, shulkers, wither skeletons (per
  looting level), ghasts, and every other mob by loot table.
- **Block drops:** gravel flint, dead bush sticks, leaves, gilded blackstone, glowstone, melons and every other block
  by loot table; where dropped items appear and how they fly; TNT priming and explosions.
- **Items:** rotten flesh and other food effects, suspicious stew effects, sheep shearing, endermites from pearls
  (per dimension), eye of ender breaks (the 2nd throw never breaks).
- **Mobs:** villager trades, cat, wolf and horse taming, zombie villager curing, magma cube and slime splits.
  Sheep colour, baby animals and hoglins, and piglin gear are seeded by spawn position.
- **Spawners:** blaze spawn timing and picks, and the 4 spots each spawn tries (turned to match the fortress
  piece); magma cube spawn spots and sizes; other spawners by position.
- **Weather:** each rain or clear spell's length comes from a stream, and every rain is a thunderstorm. [mod]
- **Phantoms:** spawn timing and group size. [mod]
- **Dragon:** its own random is seeded from the world; perch and strafe rolls are standardized (it perches once the
  chance of not having perched falls to a seeded number, at least 0.1); path direction changes and node heights
  come from streams, with node heights 0-15 instead of 0-20; its starting direction is seeded.

### Ranked behaviour not copied

- **One-shot velocity fix** (Ranked caps End movement at the loaded-chunk edge): a vanilla bug fix that isn't on the
  wiki.
- **Woodlights, ghost-block and crash fixes:** off by default or not on the wiki.
- **Fortress spawn standardization:** removed from Ranked in 6.1.1.
- **Lava pool re-check timing:** Ranked re-checks its pools after the world is joined, when some pool chunks may
  have unloaded, which can add a second lake on top of a pool. This mod re-checks right after placing them.
- **Saved streams:** Ranked doesn't restore some keyed streams correctly after a reload; this mod saves and restores
  all of them.
