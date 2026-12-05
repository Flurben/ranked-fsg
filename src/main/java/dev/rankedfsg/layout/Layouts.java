package dev.rankedfsg.layout;

import dev.rankedfsg.filter.RankedFilter;
import net.minecraft.datafixer.Schemas;
import net.minecraft.resource.DefaultResourcePack;
import net.minecraft.resource.ReloadableResourceManagerImpl;
import net.minecraft.resource.ResourceType;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructureManager;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.ChunkGeneratorType;
import net.minecraft.world.gen.chunk.SurfaceChunkGenerator;
import net.minecraft.world.gen.feature.ConfiguredStructureFeature;
import net.minecraft.world.gen.feature.StructureFeature;
import net.minecraft.world.level.storage.LevelStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Village and bastion layouts from the seed, using Minecraft's own jigsaw code (exact: jigsaw assembly only reads the
 * seed and terrain height, never placed blocks). Chest contents are not knowable here; {@link Probe} checks those.
 */
public final class Layouts implements RankedFilter.StructureChecks {
	public enum BastionType { HOUSING, STABLES, BRIDGE, TREASURE }

	private static LevelStorage.Session session;
	private static final ThreadLocal<StructureManager> MANAGERS = ThreadLocal.withInitial(Layouts::newManager);

	private Layouts() {}

	/** Call once, after Minecraft's registries are up. {@code scratch} holds an empty save folder for templates. */
	public static synchronized RankedFilter.StructureChecks create(Path scratch) throws IOException {
		if (session == null) {
			// one folder per game process, so several instances can share a game folder; holds only a lock file
			String name = "templates-" + Long.toHexString(new java.util.Random().nextLong());
			session = LevelStorage.create(scratch).createSession(name);
			scratch.resolve(name).resolve("session.lock").toFile().deleteOnExit();
			scratch.resolve(name).toFile().deleteOnExit();
		}
		// DirectionTransformation fills its direction map lazily without locking: fill every one now, on one thread
		for (net.minecraft.util.math.DirectionTransformation t : net.minecraft.util.math.DirectionTransformation.values()) {
			for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) t.map(d);
		}
		// register the static jigsaw pools on one thread before the search threads use them
		net.minecraft.structure.VillageGenerator.init();
		net.minecraft.structure.BastionRemnantGenerator.init();
		return new Layouts();
	}

	private static synchronized StructureManager newManager() { // Session.getDirectory is not thread-safe
		ReloadableResourceManagerImpl resources = new ReloadableResourceManagerImpl(ResourceType.SERVER_DATA);
		resources.addPack(new DefaultResourcePack("minecraft"));
		return new StructureManager(resources, session, Schemas.getFixer());
	}

	@Override
	public boolean village(long seed, int chunkX, int chunkZ) {
		List<String> pieces = pieceNames(start(GeneratorOptions.createOverworldGenerator(seed), StructureFeature.VILLAGE, chunkX, chunkZ, seed));
		return villageLayoutOk(pieces);
	}

	@Override
	public boolean bastion(long netherSeed, int chunkX, int chunkZ) {
		return bastionLayoutOk(pieceNames(start(netherGenerator(netherSeed), StructureFeature.BASTION_REMNANT, chunkX, chunkZ, netherSeed)));
	}

	public static SurfaceChunkGenerator netherGenerator(long seed) {
		return new SurfaceChunkGenerator(MultiNoiseBiomeSource.Preset.NETHER.getBiomeSource(seed), seed, ChunkGeneratorType.Preset.NETHER.getChunkGeneratorType());
	}

	/** Builds the structure start exactly as ChunkGenerator.setStructureStarts would, without a world. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	static StructureStart<?> start(ChunkGenerator generator, StructureFeature<?> feature, int chunkX, int chunkZ, long seed) {
		Biome biome = generator.getBiomeSource().getBiomeForNoiseGen((chunkX << 2) + 2, 0, (chunkZ << 2) + 2);
		for (ConfiguredStructureFeature<?, ?> c : biome.method_28413()) {
			if (c.field_24835 != feature) continue;
			StructureStart start = ((StructureFeature) feature).getStructureStartFactory().create(feature, chunkX, chunkZ, BlockBox.empty(), 0, seed);
			start.init(generator, MANAGERS.get(), chunkX, chunkZ, biome, c.field_24836);
			return start;
		}
		return null;
	}

	public static List<String> pieceNames(StructureStart<?> start) {
		List<String> names = new ArrayList<>();
		if (start == null) return names;
		for (StructurePiece p : start.getChildren()) names.add(pieceName(p));
		return names;
	}

	/** e.g. "Single[Left[minecraft:bastion/hoglin_stable/walls/side_wall_1]]" */
	public static String pieceName(StructurePiece p) {
		return p instanceof PoolStructurePiece ? ((PoolStructurePiece) p).getPoolElement().toString() : p.getClass().getSimpleName();
	}

	/** Ranked: villages always have a blacksmith building (weaponsmith, toolsmith or armorer). */
	public static boolean villageLayoutOk(List<String> pieces) {
		for (String p : pieces) if (p.contains("weaponsmith") || p.contains("toolsmith") || p.contains("armorer")) return true;
		return false;
	}

	public static BastionType bastionType(List<String> pieces) {
		if (pieces.isEmpty()) return null;
		String first = pieces.get(0);
		if (first.contains("bastion/units")) return BastionType.HOUSING;
		if (first.contains("bastion/hoglin_stable")) return BastionType.STABLES;
		if (first.contains("bastion/bridge")) return BastionType.BRIDGE;
		if (first.contains("bastion/treasure")) return BastionType.TREASURE;
		return null;
	}

	/** Stables "gaps" are its two side walls; side_wall_1 holds gold (a good gap), side_wall_0 a chest (a bad gap). */
	public static final String GOOD_GAP = "bastion/hoglin_stable/walls/side_wall_1", TRIPLE_RAMPART_STABLES = "bastion/hoglin_stable/ramparts/ramparts_1";

	/**
	 * Ranked bastion layout: housing, stables or bridge (the wiki lists no treasure rules); stables need 2 good gaps,
	 * or 1 good gap and a triple-chest rampart.
	 */
	public static boolean bastionLayoutOk(List<String> pieces) {
		BastionType type = bastionType(pieces);
		if (type == null || type == BastionType.TREASURE) return false;
		if (type != BastionType.STABLES) return true;
		long gaps = pieces.stream().filter(p -> p.contains(GOOD_GAP)).count();
		boolean triple = pieces.stream().anyMatch(p -> p.contains(TRIPLE_RAMPART_STABLES));
		return gaps >= 2 || (gaps >= 1 && triple);
	}
}
