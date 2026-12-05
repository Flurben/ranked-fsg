package dev.rankedfsg;

import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Ranked-style standardized RNG: each category draws from its own stream seeded by the overworld seed, so the same
 * seed gives the same drops in the same order (shared by everyone on a co-op server). Stream positions are saved
 * with the world (data/ranked_fsg_rng.dat), so quitting and reloading continues the same sequences.
 */
public final class RankedRng {
	/** Ranked: obsidian barters about 35% more likely. Vanilla 1.16.1 obsidian weight is 40/459. */
	private static final double OBSIDIAN_BOOST = 0.35 * (40.0 / 459) / (1 - 40.0 / 459);
	private static final int BARTER_BLOCK = 72, PEARL_TRADES = 3, MIN_OBSIDIAN_TRADES = 6;

	private static MinecraftServer server;
	private static State state;
	private static final Deque<List<ItemStack>> barters = new ArrayDeque<>();
	private static final Map<String, SpotRandom> spotRandoms = new HashMap<>();

	private RankedRng() {}

	/** java.util.Random's exact LCG, with its state readable so it can be saved. */
	public static final class StateRandom extends Random {
		private static final long MULT = 0x5DEECE66DL, MASK = (1L << 48) - 1;
		long s; // set by setSeed(), which Random's constructor calls

		public StateRandom(long seed) { super(seed); }

		static StateRandom ofState(long s) {
			StateRandom r = new StateRandom(0);
			r.s = s;
			return r;
		}

		@Override
		public synchronized void setSeed(long seed) {
			s = (seed ^ MULT) & MASK;
		}

		@Override
		protected int next(int bits) {
			s = (s * MULT + 0xBL) & MASK;
			return (int) (s >>> (48 - bits));
		}
	}

	/** Saved per world: every stream's LCG state, the barter block in progress and the eye throw count. */
	static final class State extends PersistentState {
		final Map<String, StateRandom> streams = new HashMap<>();
		long barterBlockStart = -1; // barter stream state when the current block of 72 was generated
		int barterIndex;
		int eyeThrows;
		boolean overworldPortalPlaced;
		// dragon: running "not yet happened" probabilities and their standardized thresholds (-1 = draw a new one)
		double perchP = 1, perchU = -1, strafeP = 1, strafeU = -1;

		State() { super("ranked_fsg_rng"); }

		@Override
		public void fromTag(CompoundTag tag) {
			CompoundTag s = tag.getCompound("streams");
			for (String k : s.getKeys()) streams.put(k, StateRandom.ofState(s.getLong(k)));
			barterBlockStart = tag.contains("barterBlockStart") ? tag.getLong("barterBlockStart") : -1;
			barterIndex = tag.getInt("barterIndex");
			eyeThrows = tag.getInt("eyeThrows");
			overworldPortalPlaced = tag.getBoolean("overworldPortalPlaced");
			if (tag.contains("perchP")) {
				perchP = tag.getDouble("perchP"); perchU = tag.getDouble("perchU");
				strafeP = tag.getDouble("strafeP"); strafeU = tag.getDouble("strafeU");
			}
		}

		@Override
		public CompoundTag toTag(CompoundTag tag) {
			CompoundTag s = new CompoundTag();
			streams.forEach((k, r) -> s.putLong(k, r.s));
			tag.put("streams", s);
			tag.putLong("barterBlockStart", barterBlockStart);
			tag.putInt("barterIndex", barterIndex);
			tag.putInt("eyeThrows", eyeThrows);
			tag.putBoolean("overworldPortalPlaced", overworldPortalPlaced);
			tag.putDouble("perchP", perchP); tag.putDouble("perchU", perchU);
			tag.putDouble("strafeP", strafeP); tag.putDouble("strafeU", strafeU);
			return tag;
		}

		@Override
		public boolean isDirty() {
			return true; // stream states change on every draw; the file is tiny
		}
	}

	private static void sync(ServerWorld world) {
		if (world.getServer() != server) { // another world/server session: load its saved state
			server = world.getServer();
			state = server.getWorld(World.OVERWORLD).getPersistentStateManager().getOrCreate(State::new, "ranked_fsg_rng");
			barters.clear();
			spotRandoms.clear();
		}
	}

	public static synchronized Random stream(ServerWorld world, String name) {
		sync(world);
		long seed = server.getSaveProperties().getGeneratorOptions().getSeed(); // overworld seed, like Ranked's RNG seed
		return state.streams.computeIfAbsent(name, n -> new StateRandom(seed ^ (n.hashCode() * 0x9E3779B97F4A7C15L)));
	}

	/** Ranked: the second eye of ender never breaks; the rest break at the vanilla 1-in-5 rate, from the seed. */
	public static synchronized int eyeRoll(ServerWorld world, int bound) {
		Random r = stream(world, "eye");
		return state.eyeThrows++ == 1 ? bound - 1 : r.nextInt(bound);
	}

	/**
	 * Ranked dragon perch: perch once the probability of not having perched yet (vanilla rolls 1 in bound each time)
	 * drops below a standardized random number, or below 0.1.
	 */
	public static synchronized boolean dragonPerch(ServerWorld world, int bound) {
		Random r = stream(world, "dragon/perch");
		if (state.perchU < 0) state.perchU = r.nextDouble();
		state.perchP *= 1.0 - 1.0 / bound;
		if (state.perchP < state.perchU || state.perchP < 0.1) {
			state.perchP = 1;
			state.perchU = -1;
			return true;
		}
		return false;
	}

	/** Ranked dragon strafe: same threshold model; {@code chance} is vanilla's chance to strafe at this check. */
	public static synchronized boolean dragonStrafe(ServerWorld world, double chance) {
		Random r = stream(world, "dragon/strafe");
		if (state.strafeU < 0) state.strafeU = r.nextDouble();
		state.strafeP *= 1.0 - chance;
		if (state.strafeP < state.strafeU) {
			state.strafeP = 1;
			state.strafeU = -1;
			return true;
		}
		return false;
	}

	/** True once per world: the first portal built in the overworld from the Nether (Ranked's blind portal rule). */
	public static synchronized boolean firstOverworldPortal(ServerWorld world) {
		sync(world);
		if (state.overworldPortalPlaced) return false;
		state.overworldPortalPlaced = true;
		return true;
	}

	/**
	 * Spawner RNG (Ranked: positions and timings standardized, up to 4 spots per spawner, blocked spots spawn
	 * nothing). Attempt i of each spawn cycle always uses spot i, fixed per spawner by the seed and its position.
	 */
	public static synchronized Random spawner(ServerWorld world, net.minecraft.util.math.BlockPos pos) {
		String key = "spawner/" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
		Random base = stream(world, key); // also resets the caches below when the server changed
		long seed = server.getSaveProperties().getGeneratorOptions().getSeed();
		// one SpotRandom per spawner: it tracks where it is inside a spawn attempt across separate field reads
		return spotRandoms.computeIfAbsent(key, k -> new SpotRandom((StateRandom) base, new Random(seed ^ pos.asLong() ^ 0x5B0751L)));
	}

	/** Serves MobSpawnerLogic's position draws (dx, dx, dy, dz, dz) from fixed spots; everything else from the stream. */
	static final class SpotRandom extends Random {
		private final StateRandom base;
		private final double[][] spots = new double[4][];
		private int phase, attempt;
		private double[] spot;

		SpotRandom(StateRandom base, Random spotRandom) {
			this.base = base;
			for (int i = 0; i < 4; i++) {
				// the same draws vanilla makes: (next - next) * range for x and z, nextInt(3) for y
				spots[i] = new double[]{spotRandom.nextDouble() - spotRandom.nextDouble(), spotRandom.nextInt(3), spotRandom.nextDouble() - spotRandom.nextDouble()};
			}
		}

		@Override
		public double nextDouble() {
			switch (phase) {
				case 0: spot = spots[attempt++ % 4]; phase = 1; return Math.max(spot[0], 0); // x = (a - b) * range
				case 1: phase = 2; return Math.max(-spot[0], 0);
				case 3: phase = 4; return Math.max(spot[2], 0);
				case 4: phase = 0; return Math.max(-spot[2], 0);
				default: return base.nextDouble();
			}
		}

		@Override
		public int nextInt(int bound) {
			if (phase == 2 && bound == 3) { phase = 3; return (int) spot[1]; }
			attempt = 0; // any other draw is the end-of-cycle delay or entry pick: next cycle starts at spot 0
			return base.nextInt(bound);
		}

		@Override public float nextFloat() { return base.nextFloat(); }
		@Override public int nextInt() { return base.nextInt(); }
		@Override public long nextLong() { return base.nextLong(); }
		@Override public boolean nextBoolean() { return base.nextBoolean(); }
	}

	/** Natural mob spawning: one reproducible stream per chunk, group and game tick (Ranked: spawns by position). */
	public static synchronized Random naturalSpawn(ServerWorld world, int chunkX, int chunkZ, int group) {
		sync(world);
		long seed = server.getSaveProperties().getGeneratorOptions().getSeed();
		return new Random(seed ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L) ^ ((long) group << 56) ^ (world.getTime() * 0x9E3779B97F4A7C15L));
	}

	/** Ranked: barters come in blocks of 72 with exactly 3 pearl trades and at least 6 obsidian trades. */
	public static synchronized List<ItemStack> nextBarter(PiglinEntity piglin) {
		ServerWorld world = (ServerWorld) piglin.world;
		StateRandom r = (StateRandom) stream(world, "barter");
		if (barters.isEmpty()) {
			if (state.barterBlockStart >= 0 && state.barterIndex > 0 && state.barterIndex < BARTER_BLOCK) {
				// reloaded mid-block: rebuild the same block from its saved start and skip what was already traded
				r.s = state.barterBlockStart;
				barters.addAll(barterBlock(world, piglin, r));
				for (int i = 0; i < state.barterIndex; i++) barters.poll();
			} else {
				state.barterBlockStart = r.s;
				state.barterIndex = 0;
				barters.addAll(barterBlock(world, piglin, r));
			}
		}
		state.barterIndex++;
		return barters.poll();
	}

	private static List<List<ItemStack>> barterBlock(ServerWorld world, PiglinEntity piglin, Random r) {
		LootTable table = world.getServer().getLootManager().getTable(LootTables.PIGLIN_BARTERING_GAMEPLAY);
		List<List<ItemStack>> block = new ArrayList<>();
		for (int i = 0; i < BARTER_BLOCK; i++) block.add(roll(table, world, piglin, r));

		for (int i = 0; i < BARTER_BLOCK; i++) {
			if (!has(block.get(i), Items.OBSIDIAN) && !has(block.get(i), Items.ENDER_PEARL) && r.nextDouble() < OBSIDIAN_BOOST) {
				block.set(i, rollUntil(table, world, piglin, r, l -> has(l, Items.OBSIDIAN)));
			}
		}
		while (count(block, Items.ENDER_PEARL) > PEARL_TRADES) {
			block.set(randomIndex(block, r, l -> has(l, Items.ENDER_PEARL)), rollUntil(table, world, piglin, r, l -> !has(l, Items.ENDER_PEARL)));
		}
		while (count(block, Items.ENDER_PEARL) < PEARL_TRADES) {
			block.set(randomIndex(block, r, RankedRng::plain), rollUntil(table, world, piglin, r, l -> has(l, Items.ENDER_PEARL)));
		}
		while (count(block, Items.OBSIDIAN) < MIN_OBSIDIAN_TRADES) {
			block.set(randomIndex(block, r, RankedRng::plain), rollUntil(table, world, piglin, r, l -> has(l, Items.OBSIDIAN)));
		}
		return block;
	}

	private static boolean plain(List<ItemStack> l) {
		return !has(l, Items.OBSIDIAN) && !has(l, Items.ENDER_PEARL);
	}

	private static List<ItemStack> roll(LootTable table, ServerWorld world, PiglinEntity piglin, Random r) {
		return table.generateLoot(new LootContext.Builder(world)
			.parameter(LootContextParameters.THIS_ENTITY, piglin)
			.random(r)
			.build(LootContextTypes.BARTER));
	}

	private static List<ItemStack> rollUntil(LootTable table, ServerWorld world, PiglinEntity piglin, Random r, Predicate<List<ItemStack>> want) {
		for (int i = 0; i < 10_000; i++) {
			List<ItemStack> l = roll(table, world, piglin, r);
			if (want.test(l)) return l;
		}
		throw new IllegalStateException("Barter loot table never produced the wanted item (modified by a datapack?)");
	}

	private static int randomIndex(List<List<ItemStack>> block, Random r, Predicate<List<ItemStack>> match) {
		List<Integer> idx = new ArrayList<>();
		for (int i = 0; i < block.size(); i++) if (match.test(block.get(i))) idx.add(i);
		return idx.get(r.nextInt(idx.size()));
	}

	private static boolean has(List<ItemStack> l, Item item) {
		for (ItemStack s : l) if (s.getItem() == item) return true;
		return false;
	}

	private static int count(List<List<ItemStack>> block, Item item) {
		int n = 0;
		for (List<ItemStack> l : block) if (has(l, item)) n++;
		return n;
	}
}
