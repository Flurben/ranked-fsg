package dev.rankedfsg.filter;

import com.seedfinding.mcbiome.biome.Biome;
import com.seedfinding.mcbiome.biome.Biomes;
import com.seedfinding.mcbiome.source.BiomeSource;
import com.seedfinding.mcbiome.source.OverworldBiomeSource;
import com.seedfinding.mccore.rand.ChunkRand;
import com.seedfinding.mccore.state.Dimension;
import com.seedfinding.mccore.util.pos.BPos;
import com.seedfinding.mccore.util.pos.CPos;
import com.seedfinding.mccore.version.MCVersion;
import com.seedfinding.mcfeature.loot.ChestContent;
import com.seedfinding.mcfeature.loot.ILoot;
import com.seedfinding.mcfeature.loot.item.Item;
import com.seedfinding.mcfeature.loot.item.ItemStack;
import com.seedfinding.mcfeature.loot.item.Items;
import com.seedfinding.mcfeature.misc.SpawnPoint;
import com.seedfinding.mcfeature.structure.BastionRemnant;
import com.seedfinding.mcfeature.structure.BuriedTreasure;
import com.seedfinding.mcfeature.structure.DesertPyramid;
import com.seedfinding.mcfeature.structure.Fortress;
import com.seedfinding.mcfeature.structure.RegionStructure;
import com.seedfinding.mcfeature.structure.RuinedPortal;
import com.seedfinding.mcfeature.structure.Shipwreck;
import com.seedfinding.mcfeature.structure.Village;
import com.seedfinding.mcfeature.structure.generator.Generator;
import com.seedfinding.mcfeature.structure.generator.structure.BuriedTreasureGenerator;
import com.seedfinding.mcfeature.structure.generator.structure.DesertPyramidGenerator;
import com.seedfinding.mcfeature.structure.generator.structure.RuinedPortalGenerator;
import com.seedfinding.mcfeature.structure.generator.structure.ShipwreckGenerator;
import com.seedfinding.mcfeature.structure.generator.structure.VillageGenerator;
import com.seedfinding.mcterrain.TerrainGenerator;
import com.seedfinding.mcterrain.terrain.OverworldTerrainGenerator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BooleanSupplier;

/**
 * Seed filter modelled on the MCSR Ranked rules (wiki.mcsrranked.com/gameplay/seed), for vanilla 1.16.1.
 * Like Ranked, the overworld and the nether are filtered on independent seeds; the mod's worldgen hook gives the
 * nether its own seed ({@code NetherSeeds}).
 * One instance per thread: the library objects below are not thread-safe.
 */
public final class RankedFilter {
	public enum OverworldType { VILLAGE, SHIPWRECK, DESERT_TEMPLE, RUINED_PORTAL, BURIED_TREASURE }

	/** Exact village/bastion layout rules, run with Minecraft's own jigsaw code (supplied by the mod). */
	public interface StructureChecks {
		boolean village(long seed, int chunkX, int chunkZ);
		boolean bastion(long netherSeed, int chunkX, int chunkZ);
	}

	/** Null outside Minecraft (e.g. the plain benchmark): layout rules are then skipped. */
	public static volatile StructureChecks structureChecks;

	public static final class Result {
		public final long seed, netherSeed;
		public final OverworldType type;
		public final CPos overworldStructure, bastion, fortress;
		public final BPos spawn;

		Result(long seed, OverworldType type, CPos ow, BPos spawn, long netherSeed, CPos bastion, CPos fortress) {
			this.seed = seed; this.type = type; this.overworldStructure = ow; this.spawn = spawn;
			this.netherSeed = netherSeed; this.bastion = bastion; this.fortress = fortress;
		}

		@Override
		public String toString() {
			return String.format("seed=%d netherSeed=%d type=%s structure=%s spawn=%s bastion=%s fortress=%s",
				seed, netherSeed, type, block(overworldStructure), spawn, block(bastion), block(fortress));
		}

		private static String block(CPos c) { return "(" + (c.getX() << 4) + "," + (c.getZ() << 4) + ")"; }
	}

	private static final MCVersion V = MCVersion.v1_16_1;
	private static final long MASK_48 = (1L << 48) - 1;
	/** Full seeds tried per structure seed (upper 16 bits); after that a fresh structure seed is cheaper. */
	private static final int UPPER_TRIES = 64;
	/** Vanilla 1.16 spawn lands within ~16 chunks of 0,0; widen the cheap pre-check by that much. */
	private static final int SPAWN_SLACK = 16;

	private static final Set<Item> FOOD = new HashSet<>(Arrays.asList(Items.BREAD, Items.CARROT, Items.POTATO,
		Items.BAKED_POTATO, Items.SUSPICIOUS_STEW, Items.APPLE, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE,
		Items.GOLDEN_CARROT, Items.COOKED_COD, Items.COOKED_SALMON, Items.COOKED_BEEF, Items.COOKED_PORKCHOP,
		Items.COOKED_CHICKEN, Items.PUMPKIN_PIE));

	/** Throughput counters for the benchmark: 48-bit structure seeds and full 64-bit seeds examined. */
	public static final LongAdder STRUCTURE_SEEDS = new LongAdder(), FULL_SEEDS = new LongAdder();

	/** Land biome categories with passive food mobs (the ruined portal "animals nearby" rule). */
	private static final Set<Biome.Category> ANIMAL_BIOMES = new HashSet<>(Arrays.asList(Biome.Category.PLAINS,
		Biome.Category.FOREST, Biome.Category.TAIGA, Biome.Category.SAVANNA, Biome.Category.EXTREME_HILLS,
		Biome.Category.JUNGLE, Biome.Category.SWAMP, Biome.Category.ICY, Biome.Category.MUSHROOM, Biome.Category.DESERT)); // desert: rabbits

	private final ChunkRand rand = new ChunkRand();
	private final BastionRemnant bastion = new BastionRemnant(V);
	private final Fortress fortress = new Fortress(V);
	private final Village village = new Village(V);
	private final Shipwreck shipwreck = new Shipwreck(V);
	private final DesertPyramid desertPyramid = new DesertPyramid(V);
	private final RuinedPortal ruinedPortal = new RuinedPortal(Dimension.OVERWORLD, V);
	private final BuriedTreasure buriedTreasure = new BuriedTreasure(V);
	/**
	 * Ranked private-room seed mix (there is no Elo here): all five start types equally likely, snowy and taiga
	 * villages included.
	 */
	public static OverworldType pickType(Random random) {
		return OverworldType.values()[random.nextInt(OverworldType.values().length)];
	}

	/** Searches until both halves pass or {@code cancelled} returns true (then returns null). */
	public Result find(OverworldType type, Random random, BooleanSupplier cancelled) {
		return find(type, random, cancelled, null, true, true);
	}

	/**
	 * Searches only the halves asked for, taking the other half from {@code keep}: the overworld and Nether seeds are
	 * independent, so a world that failed on one side keeps its verified other side.
	 */
	public Result find(OverworldType type, Random random, BooleanSupplier cancelled, Result keep, boolean newOverworld, boolean newNether) {
		Object[] ow = newOverworld ? null : new Object[]{keep.seed, keep.overworldStructure, keep.spawn}; // {seed, structure, spawn}
		Object[] nether = newNether ? null : new Object[]{keep.netherSeed, keep.bastion, keep.fortress}; // {seed, bastion, fortress}
		while (!cancelled.getAsBoolean()) {
			if (ow == null) ow = tryOverworld(random.nextLong() & MASK_48, type, random);
			if (nether == null) nether = tryNether(random.nextLong() & MASK_48, random);
			if (ow != null && nether != null) {
				return new Result((Long) ow[0], type, (CPos) ow[1], (BPos) ow[2], (Long) nether[0], (CPos) nether[1], (CPos) nether[2]);
			}
		}
		return null;
	}

	private Object[] tryOverworld(long ss, OverworldType type, Random random) {
		STRUCTURE_SEEDS.increment();
		// Structure candidates near 0,0 depend only on the lower 48 bits; biomes, loot and spawn need all 64.
		List<CPos> candidates = overworldCandidates(ss, type);
		if (candidates.isEmpty()) return null;
		int start = random.nextInt(1 << 16);
		for (int i = 0; i < UPPER_TRIES; i++) {
			long seed = ((long) ((start + i) & 0xFFFF) << 48) | ss;
			Object[] r = checkOverworld(seed, type, candidates);
			if (r != null) return r;
		}
		return null;
	}

	private Object[] tryNether(long ss, Random random) {
		STRUCTURE_SEEDS.increment();
		CPos[] layout = netherLayout(ss);
		if (layout == null) return null;
		int start = random.nextInt(1 << 16);
		for (int i = 0; i < UPPER_TRIES; i++) {
			long seed = ((long) ((start + i) & 0xFFFF) << 48) | ss;
			FULL_SEEDS.increment();
			BiomeSource biomes = BiomeSource.of(Dimension.NETHER, V, seed);
			if (bastion.canSpawn(layout[0], biomes) && fortress.canSpawn(layout[1], biomes)
				&& (structureChecks == null || structureChecks.bastion(seed, layout[0].getX(), layout[0].getZ()))) {
				return new Object[]{seed, layout[0], layout[1]};
			}
		}
		return null;
	}

	/**
	 * Ranked: the intended bastion is the closest to 0,0, within 14 chunks, and at least 10 chunks closer than any
	 * other bastion; a fortress starts within 16 chunks of it. Bastions and fortresses share one region grid.
	 */
	CPos[] netherLayout(long ss) {
		List<CPos> bastions = new ArrayList<>(), fortresses = new ArrayList<>();
		for (int rx = -2; rx <= 1; rx++) {
			for (int rz = -2; rz <= 1; rz++) {
				// getInRegion returns null when the region rolled the other structure type
				CPos b = bastion.getInRegion(ss, rx, rz, rand);
				if (b != null) bastions.add(b);
				else fortresses.add(fortress.getInRegion(ss, rx, rz, rand));
			}
		}
		CPos best = null;
		double bestDist = Double.MAX_VALUE, second = Double.MAX_VALUE;
		for (CPos b : bastions) {
			double d = dist(b, 0, 0);
			if (d < bestDist) { second = bestDist; bestDist = d; best = b; }
			else if (d < second) second = d;
		}
		if (best == null || bestDist > 14 || second - bestDist < 10) return null;
		for (CPos f : fortresses) {
			if (dist(f, best.getX(), best.getZ()) <= 16) return new CPos[]{best, f};
		}
		return null;
	}

	private static final int[] RADIUS = {7, 4, 5, 3, 5}; // chunks from spawn, per OverworldType

	List<CPos> overworldCandidates(long ss, OverworldType type) {
		int r = RADIUS[type.ordinal()] + SPAWN_SLACK;
		RegionStructure<?, ?> s = structure(type);
		int regionBlocks = s.getSpacing(); // chunks per region
		int lo = Math.floorDiv(-r, regionBlocks), hi = Math.floorDiv(r, regionBlocks);
		List<CPos> out = new ArrayList<>();
		for (int rx = lo; rx <= hi; rx++) {
			for (int rz = lo; rz <= hi; rz++) {
				CPos p = s.getInRegion(ss, rx, rz, rand);
				if (p != null && dist(p, 0, 0) <= r) out.add(p);
			}
		}
		return out;
	}

	private Object[] checkOverworld(long seed, OverworldType type, List<CPos> candidates) {
		FULL_SEEDS.increment();
		BiomeSource owBiomes = BiomeSource.of(Dimension.OVERWORLD, V, seed);
		RegionStructure<?, ?> s = structure(type);
		List<CPos> valid = new ArrayList<>();
		for (CPos c : candidates) {
			if (s.canSpawn(c, owBiomes)) valid.add(c);
		}
		if (valid.isEmpty()) return null;

		TerrainGenerator terrain = TerrainGenerator.of(Dimension.OVERWORLD, owBiomes);
		List<CPos> looted = new ArrayList<>();
		for (CPos c : valid) {
			if (lootOk(type, seed, c, terrain) && surroundingsOk(type, seed, c, owBiomes)) looted.add(c);
		}
		if (looted.isEmpty()) return null;

		// Most expensive step last: the true spawn point (biome search + surface check).
		BPos spawn = SpawnPoint.getSpawn((OverworldTerrainGenerator) terrain);
		int radius = RADIUS[type.ordinal()];
		for (CPos c : looted) {
			if (dist(c, spawn.getX() >> 4, spawn.getZ() >> 4) <= radius && noRivalsNearSpawn(type, seed, c, spawn, owBiomes)
				&& (type != OverworldType.VILLAGE || structureChecks == null || structureChecks.village(seed, c.getX(), c.getZ()))) {
				return new Object[]{seed, c, spawn};
			}
		}
		return null;
	}

	/**
	 * Ranked: villages and desert temples have a river within 6 chunks, and desert temples "nearby access to wood";
	 * ocean starts have 2 magma ravines within 10.
	 */
	private boolean surroundingsOk(OverworldType type, long seed, CPos c, BiomeSource biomes) {
		switch (type) {
			case VILLAGE: return biomeWithin(biomes, c, 6, b -> b == Biomes.RIVER || b == Biomes.FROZEN_RIVER);
			case DESERT_TEMPLE: return biomeWithin(biomes, c, 6, b -> b == Biomes.RIVER || b == Biomes.FROZEN_RIVER)
				&& biomeWithin(biomes, c, WOOD_CHUNKS, b -> TREE_BIOMES.contains(b.getCategory()));
			case SHIPWRECK: case BURIED_TREASURE: return magmaRavines(seed, biomes, c, 10) >= 2;
			default: return true;
		}
	}

	/** "Nearby" for the desert temple's wood: a biome with trees this close. [ours: the wiki gives no distance] */
	static final int WOOD_CHUNKS = 5;
	/** Biome categories that grow trees (plains trees are sparse but there). */
	private static final Set<Biome.Category> TREE_BIOMES = new HashSet<>(Arrays.asList(Biome.Category.FOREST,
		Biome.Category.TAIGA, Biome.Category.JUNGLE, Biome.Category.SAVANNA, Biome.Category.SWAMP,
		Biome.Category.EXTREME_HILLS, Biome.Category.PLAINS));

	static boolean biomeWithin(BiomeSource biomes, CPos c, int chunks, java.util.function.Predicate<Biome> match) {
		// biome grid is 4 blocks per cell; structure centre is the middle of its chunk
		int cx = (c.getX() << 2) + 2, cz = (c.getZ() << 2) + 2, r = chunks * 4;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) continue;
				if (match.test(biomes.getBiomeForNoiseGen(cx + dx, 0, cz + dz))) return true;
			}
		}
		return false;
	}

	/** A ravine counts as a magma ravine when it carves this many y=10 blocks (25% each turn to magma: P(none) < 1%). */
	static final int MAGMA_LEVEL_BLOCKS = 16;

	/** Magma ravines whose start chunk is within {@code chunks} of c; frozen oceans excluded, as in Ranked. */
	int magmaRavines(long seed, BiomeSource biomes, CPos c, int chunks) {
		int n = 0;
		for (int x = c.getX() - chunks; x <= c.getX() + chunks; x++) {
			for (int z = c.getZ() - chunks; z <= c.getZ() + chunks; z++) {
				if (dist(new CPos(x, z), c.getX(), c.getZ()) > chunks) continue;
				if (RavineSim.magmaLevelBlocks(seed, x, z, (tx, tz) -> warmOcean(biomes, tx, tz)) >= MAGMA_LEVEL_BLOCKS) n++;
			}
		}
		return n;
	}

	private static boolean warmOcean(BiomeSource biomes, int chunkX, int chunkZ) {
		Biome b = biomes.getBiomeForNoiseGen(chunkX << 2, 0, chunkZ << 2); // vanilla reads the carved chunk's corner
		return b.getCategory() == Biome.Category.OCEAN && b != Biomes.FROZEN_OCEAN && b != Biomes.DEEP_FROZEN_OCEAN;
	}

	/** Ranked: shipwreck and buried treasure seeds have no other shipwreck or buried treasure near spawn. */
	private boolean noRivalsNearSpawn(OverworldType type, long seed, CPos target, BPos spawn, BiomeSource biomes) {
		if (type != OverworldType.SHIPWRECK && type != OverworldType.BURIED_TREASURE) return true;
		CPos s = new CPos(spawn.getX() >> 4, spawn.getZ() >> 4);
		for (RegionStructure<?, ?> st : new RegionStructure<?, ?>[]{shipwreck, buriedTreasure}) {
			int sp = st.getSpacing(), r = 10;
			for (int rx = Math.floorDiv(s.getX() - r, sp); rx <= Math.floorDiv(s.getX() + r, sp); rx++) {
				for (int rz = Math.floorDiv(s.getZ() - r, sp); rz <= Math.floorDiv(s.getZ() + r, sp); rz++) {
					CPos p = st.getInRegion(seed, rx, rz, rand);
					if (p != null && !(st == structure(type) && p.equals(target)) && dist(p, s.getX(), s.getZ()) <= r && st.canSpawn(p, biomes)) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private boolean lootOk(OverworldType type, long seed, CPos c, TerrainGenerator terrain) {
		switch (type) {
			case VILLAGE:
				// shortcut: the library cannot generate village chests, so the blacksmith/iron rule is not checked.
				// Zombie villages are rejected because they have no iron golem.
				return !village.isZombieVillage(seed, c, rand);
			case SHIPWRECK: {
				ShipwreckGenerator g = new ShipwreckGenerator(V);
				return g.generate(terrain, c, rand) && ironAndFood(loot(shipwreck, seed, g), true);
			}
			case DESERT_TEMPLE: {
				DesertPyramidGenerator g = new DesertPyramidGenerator(V);
				return g.generate(terrain, c, rand) && ironAndFood(loot(desertPyramid, seed, g), true);
			}
			case BURIED_TREASURE: {
				BuriedTreasureGenerator g = new BuriedTreasureGenerator(V);
				return g.generate(terrain, c, rand) && ironAndFood(loot(buriedTreasure, seed, g), false);
			}
			case RUINED_PORTAL: {
				RuinedPortalGenerator g = new RuinedPortalGenerator(V);
				return g.generate(terrain, c, rand) && ruinedPortalOk(seed, g, loot(ruinedPortal, seed, g), animalsNear(terrain.getBiomeSource(), c));
			}
		}
		return false;
	}

	static void printMagmaRavines(long seed, int chunkX, int chunkZ) {
		RankedFilter f = new RankedFilter();
		BiomeSource b = BiomeSource.of(Dimension.OVERWORLD, V, seed);
		for (int x = chunkX - 10; x <= chunkX + 10; x++) for (int z = chunkZ - 10; z <= chunkZ + 10; z++) {
			int blocks = RavineSim.magmaLevelBlocks(seed, x, z, (tx, tz) -> warmOcean(b, tx, tz));
			int any = RavineSim.magmaLevelBlocks(seed, x, z, (tx, tz) -> true);
			if (any > 0 || blocks > 0) {
				System.out.println("ravine origin " + x + "," + z + " y10 blocks in ocean=" + blocks + " (any biome " + any + ")");
				StringBuilder sb = new StringBuilder("  positions:");
				for (long p : RavineSim.magmaLevelPositions(seed, x, z, (tx, tz) -> true)) sb.append(' ').append((int) (p >> 32)).append(',').append((int) p);
				System.out.println(sb);
			}
		}
	}

	static void printRuinedPortalLoot(long seed, int chunkX, int chunkZ) {
		RankedFilter f = new RankedFilter();
		TerrainGenerator terrain = TerrainGenerator.of(Dimension.OVERWORLD, BiomeSource.of(Dimension.OVERWORLD, V, seed));
		RuinedPortalGenerator g = new RuinedPortalGenerator(V);
		System.out.println("generated=" + g.generate(terrain, new CPos(chunkX, chunkZ), f.rand) + " location=" + g.getLocation() + " chests=" + g.getChestsPos());
		for (ChestContent c : f.ruinedPortal.getLoot(seed, g, f.rand, false)) System.out.println(c.getPos() + " " + c.getItems());
		System.out.println("minimal portal: " + g.getMinimalPortal());
		System.out.println("passes: " + ruinedPortalOk(seed, g, f.loot(f.ruinedPortal, seed, g), animalsNear(terrain.getBiomeSource(), new CPos(chunkX, chunkZ))));
	}

	private List<ItemStack> loot(ILoot feature, long seed, Generator g) {
		List<ItemStack> all = new ArrayList<>();
		List<ChestContent> chests = feature.getLoot(seed, g, rand, false);
		if (chests != null) for (ChestContent c : chests) all.addAll(c.getItems());
		return all;
	}

	/** Ranked: at least 7 iron, or 4 iron + 3 diamonds; plus food where required. */
	static boolean ironAndFood(List<ItemStack> items, boolean needFood) {
		int iron = count(items, Items.IRON_INGOT) + count(items, Items.IRON_NUGGET) / 9;
		int diamonds = count(items, Items.DIAMOND);
		boolean ironOk = iron >= 7 || (iron >= 4 && diamonds >= 3);
		return ironOk && (!needFood || items.stream().anyMatch(s -> FOOD.contains(s.getItem())));
	}

	/** Ranked ruined portal food: "animals within 5 chunks", approximated by a biome with passive mobs that close. */
	static boolean animalsNear(BiomeSource biomes, CPos c) {
		return biomeWithin(biomes, c, 5, b -> ANIMAL_BIOMES.contains(b.getCategory()));
	}

	/** Ranked: ruined portals are "enterable with obsidian or bucket (80/20)"; which one this seed guarantees. */
	public static boolean ruinedPortalBucketEnter(long seed) {
		return new Random(seed ^ 0x5EEDL).nextInt(5) == 0;
	}

	/** Most iron nuggets Ranked's extra ruined portal loot pool adds (18-24); the probe counts the real roll. */
	static final int EXTRA_NUGGETS_MAX = 24;

	/**
	 * Ranked: a light source, enterable with chest obsidian (80% of seeds) or a bucket (20%), food, and 18+ iron
	 * nuggets left over after crafting what is still missing (flint and steel = 9 nuggets, bucket = 27). Ranked's
	 * modified loot adds 18-24 nuggets to every overworld ruined portal chest; this pre-check assumes the most.
	 */
	static boolean ruinedPortalOk(long seed, RuinedPortalGenerator g, List<ItemStack> items, boolean animalsNear) {
		RuinedPortalGenerator.Location loc = g.getLocation();
		if (loc == RuinedPortalGenerator.Location.UNDERGROUND || loc == RuinedPortalGenerator.Location.ON_OCEAN_FLOOR) return false;
		int nuggets = count(items, Items.IRON_NUGGET) + EXTRA_NUGGETS_MAX;
		boolean light = count(items, Items.FLINT_AND_STEEL) > 0 || count(items, Items.FIRE_CHARGE) > 0;
		int cost = 0;
		if (!light) {
			if (count(items, Items.FLINT) == 0) return false;
			cost += 9;
		}
		long framePresent = g.getMinimalPortal().stream().filter(p -> p.getFirst().getName().equals("obsidian")).count();
		int missing = (int) Math.max(0, 10 - framePresent); // 10 = portal frame without corners
		// crying obsidian can't be mined early or be part of a portal: treat that frame as unusable (a new portal)
		if (g.getMinimalPortal().stream().anyMatch(p -> p.getFirst().getName().equals("crying_obsidian"))) missing = 10;
		// pre-check of the probe's enter rule on the library's guessed frame (the probe decides on the real blocks)
		boolean enoughObsidian = count(items, Items.OBSIDIAN) >= missing;
		if (ruinedPortalBucketEnter(seed) == enoughObsidian) return false;
		if (!enoughObsidian) cost += 27; // finish it with a bucket of water on lava instead
		// Ranked: food in the chest, or animals within 5 chunks plus flint and steel or a fire aspect sword to cook them
		boolean cook = count(items, Items.FLINT_AND_STEEL) > 0 || items.stream().anyMatch(st -> st.getItem().getName().endsWith("_sword")
			&& st.getItem().getEnchantments().stream().anyMatch(e -> e.getFirst().equals("fire_aspect")));
		boolean food = items.stream().anyMatch(st -> FOOD.contains(st.getItem())) || (cook && animalsNear);
		return food && nuggets >= 18 + cost;
	}

	private static int count(List<ItemStack> items, Item item) {
		int n = 0;
		for (ItemStack s : items) if (s.getItem().equals(item)) n += s.getCount();
		return n;
	}

	private RegionStructure<?, ?> structure(OverworldType type) {
		switch (type) {
			case VILLAGE: return village;
			case SHIPWRECK: return shipwreck;
			case DESERT_TEMPLE: return desertPyramid;
			case RUINED_PORTAL: return ruinedPortal;
			default: return buriedTreasure;
		}
	}

	private static double dist(CPos p, int x, int z) {
		double dx = p.getX() - x, dz = p.getZ() - z;
		return Math.sqrt(dx * dx + dz * dz);
	}
}
