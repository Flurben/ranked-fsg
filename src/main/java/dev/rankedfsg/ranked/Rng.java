package dev.rankedfsg.ranked;

import net.minecraft.entity.EntityType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * MCSR Ranked's standardized RNG (as of Ranked 6.1.1): one saved state per dimension, seeded from the RNG seed (the
 * overworld seed) plus 100000 per dimension. Each {@link Type} has its own stream; some draws use a stream keyed by
 * entity type, loot table or block position. Every player of a seed gets the same results in the same order.
 */
public final class Rng extends PersistentState {
	private static final String NAME = "rankedfsg_rng";
	private static final long MULT = 0x5DEECE66DL, MASK = (1L << 48) - 1;

	/** Stream order is part of the seeding (each stream takes the next value of one seeded Random), so never reorder. */
	public enum Type {
		BLAZE, BLAZE_SPAWN, MAGMA_CUBE_SPAWN, BARTER, ENDERMAN, FLINT, EYE, SUS_STEW, HOGLIN, FOOD_RANDOM, TRADE,
		DRAGON_STANDARD_UNUSED, DRAGON_PERCH, DRAGON_PATH, DRAGON_HEIGHT, CHICKEN, SHEEP, SHEEP_SHEARS, COW, PIG, ENDER_MITE,
		RAIN_WITH_THUNDER, SPAWN, PHANTOM, LEAVES, DEAD_BUSH, FORTRESS_SPAWN, BLAZE_SPAWN_COOLDOWN, BLAZE_SPAWN_POSITION,
		SKELETON, TRIDENT_DROP, TRIDENT_DURATION, SHULKER, VILLAGE_CURING, WITHER_SKELETON_L0, WITHER_SKELETON_L1,
		WITHER_SKELETON_L2, WITHER_SKELETON_L3, CAT_TAME, WOLF_TAME, HORSE_TAME, GHAST, SILVERFISH_SPAWN, DRAGON_ANGLE,
		DRAGON_STRAFE_PATH, DRAGON_STRAFE_HEIGHT, DRAGON_STRAFE, PORTAL_ORIENTATION, MAGMA_CUBE_SIZE, ETC_MOBS_SPAWNER,
		ITEM_DROP_VELOCITY, ITEM_DROP_OFFSET, TNT_PRIME_VELOCITY, EXPLOSION, MELONS_DROP, GLOWSTONES_DROP, SLIME_SPLIT_BIG,
		SLIME_SPLIT_MID
	}

	/** java.util.Random's LCG with its state readable, so streams can be saved and restored exactly. */
	public static final class Stream extends Random {
		long state; // set through setSeed() by Random's constructor, then by the constructor below

		Stream(long state) {
			super(0);
			this.state = state & MASK;
		}

		@Override
		public synchronized void setSeed(long seed) {
			state = (seed ^ MULT) & MASK;
		}

		@Override
		protected synchronized int next(int bits) {
			state = (state * MULT + 0xBL) & MASK;
			return (int) (state >>> (48 - bits));
		}
	}

	private final long base;
	private final Stream[] streams = new Stream[Type.values().length];
	private final Map<String, Stream> keyed = new HashMap<>();
	private int eyeThrows;

	private Rng(long base) {
		super(NAME);
		this.base = base;
		Random seeds = new Random(base + 4262064045L);
		for (Type t : Type.values()) streams[t.ordinal()] = new Stream(seeds.nextLong() ^ MULT); // = new Random(nextLong())
	}

	/** A saveable stream in the same state as {@code new Random(seed)}. */
	public static Random seeded(long seed) {
		return new Stream(seed ^ MULT);
	}

	/** This dimension's state. */
	public static Rng of(ServerWorld world) {
		long seed = world.getServer().getSaveProperties().getGeneratorOptions().getSeed();
		long base = seed + dimension(world) * 100000L;
		return world.getPersistentStateManager().getOrCreate(() -> new Rng(base), NAME);
	}

	/** The overworld's state, which Ranked uses for everything not tied to a dimension. */
	public static Rng of(MinecraftServer server) {
		ServerWorld overworld = server.getOverworld();
		// before the overworld exists only the seed probe runs: give it a throwaway state so it can't use up real draws
		return overworld != null ? of(overworld) : new Rng(server.getSaveProperties().getGeneratorOptions().getSeed());
	}

	public static int dimension(World world) {
		return world.getDimension().hasEnderDragonFight() ? 2 : world.getDimension().hasCeiling() ? 1 : 0;
	}

	public synchronized Random get(Type type) {
		return streams[type.ordinal()];
	}

	/** A stream per stream type and entity type. */
	public synchronized Random get(Type type, EntityType<?> entity) {
		return keyed.computeIfAbsent("e" + type.ordinal() + ":" + entity.getTranslationKey(),
			k -> new Stream(mix(base, type.ordinal(), entity.getTranslationKey().hashCode(), -84700947)));
	}

	/** A stream per loot table. */
	public synchronized Random get(Identifier lootTable) {
		return keyed.computeIfAbsent("l" + lootTable, k -> new Stream(mix(base, lootTable.toString().hashCode(), -90967827)));
	}

	/** A stream per stream type and block position (in {@code world}'s dimension). */
	public synchronized Random get(Type type, BlockPos pos, World world) {
		int dim = dimension(world);
		return keyed.computeIfAbsent("b" + type.ordinal() + ":" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + "," + dim,
			k -> new Stream(mix(base, type.ordinal(), pos.getX(), pos.getY(), pos.getZ(), dim, -621571857)));
	}

	/** An entity's roll from a server-wide stream, or the vanilla roll when standardization is off. */
	public static int nextInt(net.minecraft.entity.Entity entity, Type type, Random vanilla, int bound) {
		return Ranked.rng() && entity.getServer() != null ? of(entity.getServer()).get(type).nextInt(bound) : vanilla.nextInt(bound);
	}

	/** Counts an eye of ender throw. @return the number of throws so far, this one included */
	public synchronized int eyeThrow() {
		return ++eyeThrows;
	}

	static long mix(long seed, int... salts) {
		for (int salt : salts) {
			seed ^= salt;
			seed = (seed ^ seed >>> 30) * -4658895280553007687L;
			seed = (seed ^ seed >>> 27) * -7723592293110705685L;
			seed ^= seed >>> 31;
		}
		return seed;
	}

	@Override
	public synchronized void fromTag(CompoundTag tag) {
		long[] saved = tag.getLongArray("streams");
		for (int i = 0; i < saved.length && i < streams.length; i++) streams[i].state = saved[i];
		CompoundTag k = tag.getCompound("keyed");
		for (String key : k.getKeys()) keyed.put(key, new Stream(k.getLong(key)));
		eyeThrows = tag.getInt("eyeThrows");
	}

	@Override
	public synchronized CompoundTag toTag(CompoundTag tag) {
		long[] saved = new long[streams.length];
		for (int i = 0; i < saved.length; i++) saved[i] = streams[i].state;
		tag.putLongArray("streams", saved);
		CompoundTag k = new CompoundTag();
		keyed.forEach((key, s) -> k.putLong(key, s.state));
		tag.put("keyed", k);
		tag.putInt("eyeThrows", eyeThrows);
		return tag;
	}

	@Override
	public boolean isDirty() {
		return true; // stream states change on every draw
	}
}
