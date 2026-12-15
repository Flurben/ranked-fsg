package dev.rankedfsg.layout;

import com.google.common.collect.ImmutableList;
import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.WorldPlans;
import dev.rankedfsg.filter.RankedFilter;
import dev.rankedfsg.mixin.LootableContainerBlockEntityAccessor;
import dev.rankedfsg.mixin.MinecraftServerAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldGenerationProgressListener;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.feature.StructureFeature;
import net.minecraft.world.level.UnmodifiableLevelProperties;
import net.minecraft.world.level.storage.LevelStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Checks the Ranked rules that depend on placed blocks (chest loot, stables gap gold, Nether open terrain) by
 * generating the relevant chunks of a candidate seed in throwaway worlds, before the real world is created.
 */
public final class Probe {
	private static final Set<Item> FOOD = new HashSet<>(Arrays.asList(Items.BREAD, Items.CARROT, Items.POTATO,
		Items.BAKED_POTATO, Items.APPLE, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_CARROT,
		Items.COOKED_COD, Items.COOKED_SALMON, Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN,
		Items.COOKED_MUTTON, Items.BEETROOT, Items.MELON_SLICE, Items.PUMPKIN_PIE, Items.WHEAT));
	private static final Identifier BRIDGE_CHEST = new Identifier("chests/bastion_bridge");

	/** What the last passing Nether check measured on this thread, for the log. */
	public static final ThreadLocal<String> LAST_BASTION = new ThreadLocal<>();

	private Probe() {}

	/** Overworld rules needing placed blocks (villages, ruined portals, shipwrecks). @return null if they pass, else the failed rule. */
	public static String checkOverworld(MinecraftServer server, long seed) throws IOException {
		WorldPlans.Plan plan = WorldPlans.get(seed);
		java.util.function.Function<ServerWorld, String> check;
		switch (plan.type) {
			case VILLAGE: check = w -> checkVillage(server, w, plan); break;
			case RUINED_PORTAL: check = w -> checkRuinedPortal(server, w, plan); break;
			case SHIPWRECK: check = w -> checkShipwreck(server, w, plan); break;
			case DESERT_TEMPLE: check = w -> checkDesertTemple(w, plan); break;
			default: return null; // fully checked in the filter
		}
		return inProbeWorld(server, seed, World.OVERWORLD, DimensionType.OVERWORLD_REGISTRY_KEY, DimensionOptions.OVERWORLD, check);
	}

	// ---------------------------------------------------------------- ruined portal

	/**
	 * Ranked ruined portal, on the real blocks (the filter's library guesses the frame and loot): a chest; a 2x3 portal
	 * frame without crying obsidian (it can't be part of a portal or be mined) finished with chest obsidian (80% of
	 * seeds) or with a bucket on lava nearby (20%); a light; food; 18+ iron nuggets left after crafting what is missing.
	 */
	static String checkRuinedPortal(MinecraftServer server, ServerWorld world, WorldPlans.Plan plan) {
		StructureStart<?> start = world.getChunk(plan.structureChunkX, plan.structureChunkZ, ChunkStatus.STRUCTURE_STARTS)
			.getStructureStart(StructureFeature.RUINED_PORTAL);
		if (start == null || !start.hasChildren()) return "ruined portal did not generate";
		BlockBox box = start.getBoundingBox();
		int reach = 8; // lava this close counts for a bucket enter
		List<ChunkPos> chunks = new ArrayList<>();
		for (int cx = (box.minX - reach) >> 4; cx <= (box.maxX + reach) >> 4; cx++)
			for (int cz = (box.minZ - reach) >> 4; cz <= (box.maxZ + reach) >> 4; cz++) chunks.add(new ChunkPos(cx, cz));
		List<ItemStack> loot = new ArrayList<>();
		boolean chest = false;
		java.util.Map<Long, Chunk> loaded = new java.util.HashMap<>();
		for (Chunk chunk : load(world, chunks, ChunkStatus.FEATURES)) {
			loaded.put(chunk.getPos().toLong(), chunk);
			for (BlockEntity be : blockEntities(chunk)) {
				if (!inXZ(box, be.getPos()) || !(be instanceof LootableContainerBlockEntity)) continue; // x/z only, as for shipwrecks
				Identifier table = ((LootableContainerBlockEntityAccessor) be).rankedfsg$getLootTableId();
				if (table == null || !table.getPath().contains("ruined_portal")) continue;
				chest = true;
				loot.addAll(roll(server, world, be));
			}
		}
		if (!chest) return "ruined portal has no chest";
		// read the generated chunks directly: the world would load them fully first
		java.util.function.Function<BlockPos, BlockState> blocks = pos -> {
			Chunk c = loaded.get(ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4));
			return c == null ? Blocks.AIR.getDefaultState() : c.getBlockState(pos);
		};

		int missing = PortalFrame.missingObsidian(blocks, box);
		if (missing < 0) return "ruined portal frame can't be finished (crying obsidian)";
		int nuggets = count(loot, Items.IRON_NUGGET), cost = 0;
		boolean light = count(loot, Items.FLINT_AND_STEEL) > 0 || count(loot, Items.FIRE_CHARGE) > 0;
		if (!light) {
			if (count(loot, Items.FLINT) == 0) return "ruined portal has no light";
			cost += 9; // flint and steel
		}
		int obsidian = count(loot, Items.OBSIDIAN);
		// Ranked: "enterable with obsidian or bucket (80/20)"; each seed draws which enter it guarantees
		boolean bucketEnter = RankedFilter.ruinedPortalBucketEnter(world.getSeed());
		if (!bucketEnter && obsidian < missing) return "ruined portal (obsidian enter) needs " + missing + " obsidian, chest has " + obsidian;
		if (bucketEnter) {
			if (obsidian >= missing) return "ruined portal (bucket enter) already has the obsidian";
			int lava = PortalFrame.lavaSources(blocks, box, reach);
			if (lava < missing - obsidian) return "ruined portal (bucket enter) needs " + (missing - obsidian) + " lava, " + lava + " nearby";
			cost += 27; // bucket
		}
		// Ranked: food in a chest, or animals within 5 chunks plus flint and steel or a fire aspect sword
		boolean cook = count(loot, Items.FLINT_AND_STEEL) > 0 || loot.stream().anyMatch(st -> st.getItem() instanceof net.minecraft.item.SwordItem
			&& net.minecraft.enchantment.EnchantmentHelper.getLevel(net.minecraft.enchantment.Enchantments.FIRE_ASPECT, st) > 0);
		if (loot.stream().noneMatch(st -> FOOD.contains(st.getItem())) && !(cook && animalsNear(world, box)))
			return "ruined portal has no food and no way to cook animals nearby";
		if (nuggets < 18 + cost) return "ruined portal chest: " + nuggets + " iron nuggets, needs " + (18 + cost);
		if (Boolean.getBoolean("rankedfsg.audit")) RankedFsg.LOG.info("probe ruined portal: {} obsidian missing, chest {} obsidian, {} nuggets", missing, obsidian, nuggets);
		return null;
	}

	/** Bastion chests, stables gaps and Nether open terrain. @return null if they pass, else the failed rule. */
	public static String checkNether(MinecraftServer server, long seed) throws IOException {
		WorldPlans.Plan plan = WorldPlans.get(seed);
		return inProbeWorld(server, seed, World.NETHER, DimensionType.THE_NETHER_REGISTRY_KEY, DimensionOptions.NETHER,
			w -> checkNether(server, w, plan));
	}

	private static String inProbeWorld(MinecraftServer server, long seed, net.minecraft.util.registry.RegistryKey<World> key,
			net.minecraft.util.registry.RegistryKey<DimensionType> typeKey, net.minecraft.util.registry.RegistryKey<DimensionOptions> dimKey,
			java.util.function.Function<ServerWorld, String> check) throws IOException {
		Path dir = RankedFsg.scratchDir().resolve("probe");
		LevelStorage.Session session = LevelStorage.create(dir).createSession("probe-" + Long.toHexString(seed) + "-" + key.getValue().getPath());
		try {
			GeneratorOptions options = server.getSaveProperties().getGeneratorOptions();
			ServerWorld world = probeWorld(server, session, key, typeKey, options.getDimensionMap().get(dimKey), seed);
			try {
				return check.apply(world);
			} finally {
				// worldgen queues follow-up tasks (e.g. village POIs) on the server thread; run them while the probe
				// world is still open, or they would later wait forever on its closed storage
				while (world.getChunkManager().executeQueuedTasks() || server.getTaskCount() > 0) {
					server.runTasks(() -> server.getTaskCount() == 0);
				}
				world.close();
			}
		} finally {
			Path root = session.getDirectory(net.minecraft.util.WorldSavePath.ROOT);
			session.close();
			try (Stream<Path> files = Files.walk(root)) {
				files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			}
		}
	}

	private static ServerWorld probeWorld(MinecraftServer server, LevelStorage.Session session, net.minecraft.util.registry.RegistryKey<World> key,
			net.minecraft.util.registry.RegistryKey<DimensionType> typeKey, DimensionOptions dim, long seed) {
		UnmodifiableLevelProperties props = new UnmodifiableLevelProperties(server.getSaveProperties(), server.getSaveProperties().getMainWorldProperties());
		return new ServerWorld(server, ((MinecraftServerAccessor) server).rankedfsg$getWorkerExecutor(), session, props, key, typeKey,
			dim.getDimensionType(), NO_PROGRESS, dim.getChunkGenerator(), false, BiomeAccess.hashSeed(seed), ImmutableList.of(), false);
	}

	private static final WorldGenerationProgressListener NO_PROGRESS = new WorldGenerationProgressListener() {
		@Override public void start(ChunkPos spawnPos) {}
		@Override public void setChunkStatus(ChunkPos pos, ChunkStatus status) {}
		@Override public void stop() {}
	};

	// ---------------------------------------------------------------- desert temple

	/** Ranked desert temple: its 3 artificial lava pools place (chests and terrain are checked in the filter). */
	static String checkDesertTemple(ServerWorld world, WorldPlans.Plan plan) {
		ChunkPos chunk = new ChunkPos(plan.structureChunkX, plan.structureChunkZ);
		load(world, java.util.Collections.singletonList(chunk), ChunkStatus.FEATURES);
		int pools = dev.rankedfsg.ranked.LavaLakes.placedNear(world, new BlockPos(chunk.getStartX(), 0, chunk.getStartZ()));
		return pools < 3 ? "desert temple: " + Math.max(pools, 0) + " of 3 lava pools placed" : null;
	}

	// ---------------------------------------------------------------- village

	/**
	 * Ranked village: a blacksmith; at least 7 iron (or 4 iron + 3 diamonds) counting the iron golem's 4, or 10+
	 * obsidian in chests (then the golem's iron is enough); food; taiga villages always have 10+ obsidian; its 3
	 * artificial lava pools place, unless the blacksmith has 8+ obsidian (an enter with the blacksmith's lava).
	 */
	static String checkVillage(MinecraftServer server, ServerWorld world, WorldPlans.Plan plan) {
		StructureStart<?> start = world.getChunk(plan.structureChunkX, plan.structureChunkZ, ChunkStatus.STRUCTURE_STARTS)
			.getStructureStart(StructureFeature.VILLAGE);
		if (start == null || !start.hasChildren()) return "village did not generate";
		List<String> pieces = Layouts.pieceNames(start);
		if (!Layouts.villageLayoutOk(pieces)) return "village has no blacksmith";
		boolean taiga = pieces.stream().anyMatch(p -> p.contains("village/taiga/"));

		if (!Layouts.villageChestsCanPass(server.getStructureManager(), pieces)) return "village has no chest that can pass";

		// only chests that can decide the result need generating: the blacksmith chests, plus every chest for food
		// when no template has hay bales (template hay is placed as-is)
		boolean hay = pieces.stream().anyMatch(p -> Layouts.template(server.getStructureManager(), p).hay);
		java.util.Map<BlockPos, String> tables = new java.util.HashMap<>();
		java.util.Map<BlockPos, String> owners = containerOwners(server, start, tables);
		java.util.Set<ChunkPos> needed = new java.util.LinkedHashSet<>();
		owners.keySet().forEach(pos -> {
			if (!hay || Layouts.IRON_TABLES.contains(tables.get(pos))) needed.add(new ChunkPos(pos));
		});
		List<ItemStack> loot = new ArrayList<>();
		int blacksmithObsidian = 0;
		for (Chunk chunk : load(world, new ArrayList<>(needed), ChunkStatus.FEATURES)) {
			for (BlockEntity be : blockEntities(chunk)) {
				if (!owners.containsKey(be.getPos())) continue;
				List<ItemStack> items = roll(server, world, be);
				loot.addAll(items);
				if (Layouts.OBSIDIAN_TABLE.equals(tables.get(be.getPos()))) blacksmithObsidian += count(items, Items.OBSIDIAN);
				if (Boolean.getBoolean("rankedfsg.audit")) { // dev: lets a test compare against chests broken in-game
					RankedFsg.LOG.info("probe chest {} {} {} {}: {} iron, {} diamonds, {} obsidian", be.getPos().getX(), be.getPos().getY(), be.getPos().getZ(),
						owners.get(be.getPos()), iron(items), count(items, Items.DIAMOND), count(items, Items.OBSIDIAN));
				}
			}
		}
		int iron = iron(loot), diamonds = count(loot, Items.DIAMOND), obsidian = count(loot, Items.OBSIDIAN);
		boolean food = hay || loot.stream().anyMatch(s -> FOOD.contains(s.getItem()));
		if (blacksmithObsidian < 8) { // Ranked: 3 artificial lava pools, or 8+ blacksmith obsidian for an enter with its lava
			load(world, java.util.Collections.singletonList(new ChunkPos(plan.structureChunkX, plan.structureChunkZ)), ChunkStatus.FEATURES);
			int pools = dev.rankedfsg.ranked.LavaLakes.placedNear(world, start.getPos());
			if (pools < 3) return "village: " + Math.max(pools, 0) + " of 3 lava pools placed, blacksmith has " + blacksmithObsidian + " obsidian";
		}
		if (taiga && obsidian < 10) return "taiga village with " + obsidian + " obsidian";
		boolean ironOk = iron + 4 >= 7 || diamonds >= 3 || obsidian >= 10;
		if (!ironOk) return "village chests: " + iron + " iron, " + diamonds + " diamonds, " + obsidian + " obsidian";
		if (!food) return "village has no food";
		return null;
	}

	/** Animals whose meat cooks into food. */
	private static final Set<String> FOOD_ANIMALS = new HashSet<>(Arrays.asList("minecraft:cow", "minecraft:mooshroom",
		"minecraft:pig", "minecraft:sheep", "minecraft:chicken", "minecraft:rabbit"));

	/**
	 * "Animals within 5 chunks": the animals world generation places in the chunks up to 5 away from the portal's,
	 * nearest chunks first. A biome pre-check skips the generation when no biome that close has animals.
	 */
	private static boolean animalsNear(ServerWorld world, BlockBox box) {
		net.minecraft.world.biome.source.BiomeSource biomes = world.getChunkManager().getChunkGenerator().getBiomeSource();
		int cx = (box.minX + box.maxX) / 2, cz = (box.minZ + box.maxZ) / 2;
		boolean biome = false;
		for (int dx = -88; dx <= 88 && !biome; dx += 8) for (int dz = -88; dz <= 88 && !biome; dz += 8) {
			biome = ANIMAL_BIOMES.contains(biomes.getBiomeForNoiseGen((cx + dx) >> 2, 0, (cz + dz) >> 2).getCategory());
		}
		if (!biome) return false;
		int chunkX = cx >> 4, chunkZ = cz >> 4;
		for (int ring = 0; ring <= 5; ring++) {
			List<ChunkPos> chunks = new ArrayList<>();
			for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) chunks.add(new ChunkPos(chunkX + dx, chunkZ + dz));
			}
			for (Chunk chunk : load(world, chunks, ChunkStatus.SPAWN)) {
				if (!(chunk instanceof net.minecraft.world.chunk.ProtoChunk)) continue;
				for (net.minecraft.nbt.CompoundTag entity : ((net.minecraft.world.chunk.ProtoChunk) chunk).getEntities()) {
					if (FOOD_ANIMALS.contains(entity.getString("id"))) return true;
				}
			}
		}
		return false;
	}

	private static final Set<net.minecraft.world.biome.Biome.Category> ANIMAL_BIOMES = new HashSet<>(Arrays.asList(
		net.minecraft.world.biome.Biome.Category.PLAINS, net.minecraft.world.biome.Biome.Category.FOREST,
		net.minecraft.world.biome.Biome.Category.TAIGA, net.minecraft.world.biome.Biome.Category.SAVANNA,
		net.minecraft.world.biome.Biome.Category.EXTREME_HILLS, net.minecraft.world.biome.Biome.Category.JUNGLE,
		net.minecraft.world.biome.Biome.Category.SWAMP, net.minecraft.world.biome.Biome.Category.ICY,
		net.minecraft.world.biome.Biome.Category.MUSHROOM, net.minecraft.world.biome.Biome.Category.DESERT)); // desert: rabbits

	private static boolean inXZ(BlockBox box, BlockPos pos) {
		return pos.getX() >= box.minX && pos.getX() <= box.maxX && pos.getZ() >= box.minZ && pos.getZ() <= box.maxZ;
	}

	// ---------------------------------------------------------------- shipwreck

	/**
	 * Ranked shipwreck, on the real chests: 7+ iron (or 4 iron + 3 diamonds) and food in the food (supply) chest, from
	 * chests that aren't buried (Ranked: "chests will not be buried (mostly)"; buried extras are allowed).
	 */
	static String checkShipwreck(MinecraftServer server, ServerWorld world, WorldPlans.Plan plan) {
		StructureStart<?> start = world.getChunk(plan.structureChunkX, plan.structureChunkZ, ChunkStatus.STRUCTURE_STARTS)
			.getStructureStart(StructureFeature.SHIPWRECK);
		if (start == null || !start.hasChildren()) return "shipwreck did not generate";
		BlockBox box = start.getBoundingBox();
		List<ChunkPos> chunks = new ArrayList<>();
		for (int cx = box.minX >> 4; cx <= box.maxX >> 4; cx++) for (int cz = box.minZ >> 4; cz <= box.maxZ >> 4; cz++) chunks.add(new ChunkPos(cx, cz));
		java.util.Map<Long, Chunk> loaded = new java.util.HashMap<>();
		List<BlockEntity> chests = new ArrayList<>();
		for (Chunk chunk : load(world, chunks, ChunkStatus.FEATURES)) {
			loaded.put(chunk.getPos().toLong(), chunk);
			for (BlockEntity be : blockEntities(chunk)) {
				// x/z only: the start's box keeps its height from before the wreck was lowered onto the ground
				if (!inXZ(box, be.getPos()) || !(be instanceof LootableContainerBlockEntity)) continue;
				Identifier table = ((LootableContainerBlockEntityAccessor) be).rankedfsg$getLootTableId();
				if (table != null && table.getPath().contains("shipwreck")) chests.add(be);
			}
		}
		if (chests.isEmpty()) return "shipwreck has no chests";
		java.util.function.Function<BlockPos, BlockState> blocks = pos -> {
			Chunk c = loaded.get(ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4));
			return c == null ? Blocks.AIR.getDefaultState() : c.getBlockState(pos);
		};
		List<ItemStack> loot = new ArrayList<>();
		boolean food = false;
		int buried = 0;
		for (BlockEntity be : chests) {
			if (buried(blocks, be.getPos())) { buried++; continue; }
			List<ItemStack> items = roll(server, world, be);
			loot.addAll(items);
			String table = ((LootableContainerBlockEntityAccessor) be).rankedfsg$getLootTableId().getPath();
			if (table.contains("supply") && items.stream().anyMatch(st -> FOOD.contains(st.getItem()) || st.getItem() == Items.SUSPICIOUS_STEW)) food = true;
		}
		int iron = iron(loot), diamonds = count(loot, Items.DIAMOND);
		String where = buried == 0 ? "" : " (" + buried + " of " + chests.size() + " chests buried)";
		if (!(iron >= 7 || (iron >= 4 && diamonds >= 3))) return "shipwreck open chests: " + iron + " iron, " + diamonds + " diamonds" + where;
		if (!food) return "shipwreck has no food in an open supply chest" + where;
		return null;
	}

	/**
	 * Buried: going up from the chest, natural ground (sand, gravel, dirt, stone, clay) comes before water or air.
	 * Ship blocks (planks, logs) in between don't count; they can be broken through.
	 */
	static boolean buried(java.util.function.Function<BlockPos, BlockState> blocks, BlockPos chest) {
		for (int dy = 1; dy <= 16; dy++) {
			BlockState s = blocks.apply(chest.up(dy));
			if (s.isAir() || s.getFluidState().isIn(net.minecraft.tag.FluidTags.WATER)) return false;
			if (s.isIn(net.minecraft.tag.BlockTags.SAND) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.STONE)
				|| s.isOf(Blocks.CLAY) || s.isOf(Blocks.SANDSTONE) || s.isOf(Blocks.RED_SANDSTONE) || s.isOf(Blocks.GRASS_BLOCK)) return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- nether

	/**
	 * Ranked bastion: 3+ iron and 5+ obsidian in the ramparts' chests (housing: any chest; bridge: the lodestone chest
	 * counts); stables good gaps must still hold gold. Then open terrain from the Nether entry to the bastion and
	 * from the bastion to the fortress.
	 */
	/** Ranked counts every housing chest, rampart chests, and the bridge's own chest. */
	private static boolean countsForBastion(Layouts.BastionType type, String piece, String table) {
		return type == Layouts.BastionType.HOUSING || piece.contains("/ramparts/")
			|| (type == Layouts.BastionType.BRIDGE && BRIDGE_CHEST.toString().equals(table));
	}

	static String checkNether(MinecraftServer server, ServerWorld world, WorldPlans.Plan plan) {
		StructureStart<?> start = world.getChunk(plan.bastionChunkX, plan.bastionChunkZ, ChunkStatus.STRUCTURE_STARTS)
			.getStructureStart(StructureFeature.BASTION_REMNANT);
		if (start == null || !start.hasChildren()) return "bastion did not generate";
		List<String> pieces = Layouts.pieceNames(start);
		if (!Layouts.bastionLayoutOk(pieces)) return "bastion layout " + Layouts.bastionType(pieces);
		Layouts.BastionType type = Layouts.bastionType(pieces);

		List<ItemStack> loot = new ArrayList<>(), ironLoot = new ArrayList<>(); // ironLoot: counts for iron only
		int goodGaps = 0;
		// generate only the chunks holding counted chests and stables gaps, not the whole bastion
		java.util.Map<BlockPos, String> tables = new java.util.HashMap<>();
		java.util.Map<BlockPos, String> owners = containerOwners(server, start, tables);
		java.util.Set<ChunkPos> needed = new java.util.LinkedHashSet<>();
		owners.forEach((pos, piece) -> {
			if (countsForBastion(type, piece, tables.get(pos))) needed.add(new ChunkPos(pos));
		});
		for (StructurePiece p : start.getChildren()) {
			if (!Layouts.pieceName(p).contains(Layouts.GOOD_GAP)) continue;
			BlockBox g = p.getBoundingBox();
			for (int x = g.minX >> 4; x <= g.maxX >> 4; x++) for (int z = g.minZ >> 4; z <= g.maxZ >> 4; z++) needed.add(new ChunkPos(x, z));
		}
		List<Chunk> chunks = load(world, new ArrayList<>(needed), ChunkStatus.FEATURES);
		for (Chunk chunk : chunks) {
			for (BlockEntity be : blockEntities(chunk)) {
				String piece = owners.get(be.getPos());
				if (!(be instanceof LootableContainerBlockEntity) || piece == null) continue;
				Identifier table = ((LootableContainerBlockEntityAccessor) be).rankedfsg$getLootTableId();
				if (countsForBastion(type, piece, table == null ? null : table.toString())) {
					List<ItemStack> items = roll(server, world, be);
					// Ranked: in a bridge, only the iron may come from the lodestone chest
					boolean ironOnly = type == Layouts.BastionType.BRIDGE && !piece.contains("/ramparts/");
					if (ironOnly) ironLoot.addAll(items); else loot.addAll(items);
					if (Boolean.getBoolean("rankedfsg.audit")) { // dev: lets a test compare against chests broken in-game
						RankedFsg.LOG.info("probe chest {} {}: {} iron, {} obsidian", be.getPos().getX() + " " + be.getPos().getY() + " " + be.getPos().getZ(), piece, iron(items), count(items, Items.OBSIDIAN));
					}
				}
			}
		}
		for (StructurePiece p : start.getChildren()) {
			if (!Layouts.pieceName(p).contains(Layouts.GOOD_GAP)) continue;
			int gold = 0;
			for (Chunk chunk : chunks) gold += countBlocks(chunk, p.getBoundingBox(), Blocks.GOLD_BLOCK.getDefaultState());
			if (gold > 0) goodGaps++;
		}
		if (type == Layouts.BastionType.STABLES) {
			boolean triple = pieces.stream().anyMatch(p -> p.contains(Layouts.TRIPLE_RAMPART_STABLES));
			if (!(goodGaps >= 2 || (goodGaps >= 1 && triple))) return "stables with " + goodGaps + " good gaps";
		}
		int iron = iron(loot) + iron(ironLoot), obsidian = count(loot, Items.OBSIDIAN);
		if (iron < 3 || obsidian < 5) return type + " bastion rampart chests: " + iron + " iron, " + obsidian + " obsidian";
		LAST_BASTION.set(type + " bastion, rampart chests " + iron + " iron, " + obsidian + " obsidian" + (type == Layouts.BastionType.STABLES ? ", " + goodGaps + " good gaps" : ""));

		BlockBox b = start.getBoundingBox();
		double[] bastion = {(b.minX + b.maxX) / 2.0, (b.minY + b.maxY) / 2.0, (b.minZ + b.maxZ) / 2.0};
		double[] entry = {Math.floor(plan.spawnX / 8.0), 64, Math.floor(plan.spawnZ / 8.0)}; // Ranked standardizes entry by spawn
		if (!OpenTerrain.open(world, entry, bastion)) return "no open terrain from the Nether entry to the bastion (" + OpenTerrain.LAST.get() + ")";
		StructureStart<?> fortress = world.getChunk(plan.fortressChunkX, plan.fortressChunkZ, ChunkStatus.STRUCTURE_STARTS)
			.getStructureStart(StructureFeature.FORTRESS);
		if (fortress == null || !fortress.hasChildren()) return "fortress did not generate";
		BlockBox f = fortress.getChildren().get(0).getBoundingBox(); // the fortress start piece
		double[] fort = {(f.minX + f.maxX) / 2.0, (f.minY + f.maxY) / 2.0, (f.minZ + f.maxZ) / 2.0};
		if (!OpenTerrain.open(world, bastion, fort)) return "no open terrain from the bastion to the fortress (" + OpenTerrain.LAST.get() + ")";
		return null;
	}

	// ---------------------------------------------------------------- helpers


	/**
	 * Container positions each piece's own template places (piece bounding boxes overlap, so a box test cannot tell
	 * which piece a chest belongs to). Same transform the jigsaw code uses for the template's jigsaw blocks.
	 */
	private static java.util.Map<BlockPos, String> containerOwners(MinecraftServer server, StructureStart<?> start) {
		return containerOwners(server, start, new java.util.HashMap<>());
	}

	/** @param tables filled with each container's loot table id, as the template sets it */
	private static java.util.Map<BlockPos, String> containerOwners(MinecraftServer server, StructureStart<?> start, java.util.Map<BlockPos, String> tables) {
		java.util.Map<BlockPos, String> owners = new java.util.HashMap<>();
		for (StructurePiece p : start.getChildren()) {
			if (!(p instanceof net.minecraft.structure.PoolStructurePiece)) continue;
			net.minecraft.structure.PoolStructurePiece pp = (net.minecraft.structure.PoolStructurePiece) p;
			java.util.regex.Matcher m = Layouts.TEMPLATE.matcher(Layouts.pieceName(p));
			if (!m.find()) continue;
			net.minecraft.structure.Structure template = server.getStructureManager().getStructureOrBlank(new Identifier(m.group(1)));
			net.minecraft.structure.StructurePlacementData data = new net.minecraft.structure.StructurePlacementData().setRotation(pp.getRotation());
			for (net.minecraft.block.Block container : new net.minecraft.block.Block[]{Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL}) {
				for (net.minecraft.structure.Structure.StructureBlockInfo info : template.getInfosForBlock(pp.getPos(), data, container, true)) {
					owners.put(info.pos, m.group(1));
					if (info.tag != null) tables.put(info.pos, info.tag.getString("LootTable"));
				}
			}
		}
		return owners;
	}

	/** Generates every chunk the box touches up to decoration (chests and their loot seeds exist by then). */
	/** Requests all chunks at once and pumps the server's chunk tasks until they are done, so generation runs in parallel. */
	static List<Chunk> load(ServerWorld world, List<ChunkPos> positions, ChunkStatus status) {
		net.minecraft.server.world.ServerChunkManager manager = world.getChunkManager();
		List<java.util.concurrent.CompletableFuture<com.mojang.datafixers.util.Either<Chunk, net.minecraft.server.world.ChunkHolder.Unloaded>>> futures = new ArrayList<>();
		for (ChunkPos p : positions) futures.add(((dev.rankedfsg.mixin.ServerChunkManagerInvoker) manager).rankedfsg$getChunkFuture(p.x, p.z, status, true));
		java.util.concurrent.CompletableFuture<Void> all = java.util.concurrent.CompletableFuture.allOf(futures.toArray(new java.util.concurrent.CompletableFuture[0]));
		while (!all.isDone()) {
			if (!manager.executeQueuedTasks()) java.util.concurrent.locks.LockSupport.parkNanos(200_000);
		}
		List<Chunk> out = new ArrayList<>();
		for (int i = 0; i < futures.size(); i++) {
			ChunkPos p = positions.get(i);
			out.add(futures.get(i).join().left().orElseThrow(() -> new IllegalStateException("Probe chunk " + p + " did not load")));
		}
		return out;
	}

	private static Iterable<BlockEntity> blockEntities(Chunk chunk) {
		List<BlockEntity> out = new ArrayList<>();
		for (BlockPos p : chunk.getBlockEntityPositions()) {
			BlockEntity be = chunk.getBlockEntity(p);
			if (be != null) out.add(be);
		}
		return out;
	}

	/** What a player gets on opening it: the chest's own loot table and stored loot seed, luck 0. */
	private static List<ItemStack> roll(MinecraftServer server, ServerWorld world, BlockEntity be) {
		if (!(be instanceof LootableContainerBlockEntity)) return new ArrayList<>();
		LootableContainerBlockEntityAccessor a = (LootableContainerBlockEntityAccessor) be;
		if (a.rankedfsg$getLootTableId() == null) return new ArrayList<>();
		// a treasure map needs the overworld's map ids, and that chest never holds iron or food
		if (a.rankedfsg$getLootTableId().equals(net.minecraft.loot.LootTables.SHIPWRECK_MAP_CHEST)) return new ArrayList<>();
		return server.getLootManager().getTable(a.rankedfsg$getLootTableId()).generateLoot(new LootContext.Builder(world)
			.parameter(LootContextParameters.POSITION, be.getPos())
			.random(a.rankedfsg$getLootTableSeed())
			.build(LootContextTypes.CHEST));
	}

	private static int countBlocks(Chunk chunk, BlockBox box, BlockState state) {
		int n = 0;
		ChunkPos cp = chunk.getPos();
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int x = Math.max(box.minX, cp.getStartX()); x <= Math.min(box.maxX, cp.getEndX()); x++) {
			for (int z = Math.max(box.minZ, cp.getStartZ()); z <= Math.min(box.maxZ, cp.getEndZ()); z++) {
				for (int y = Math.max(box.minY, 0); y <= Math.min(box.maxY, 255); y++) {
					if (chunk.getBlockState(m.set(x, y, z)) == state) n++;
				}
			}
		}
		return n;
	}

	static int iron(List<ItemStack> items) {
		return count(items, Items.IRON_INGOT) + count(items, Items.IRON_BLOCK) * 9 + count(items, Items.IRON_NUGGET) / 9;
	}

	static int count(List<ItemStack> items, Item item) {
		int n = 0;
		for (ItemStack s : items) if (s.getItem() == item) n += s.getCount();
		return n;
	}
}
