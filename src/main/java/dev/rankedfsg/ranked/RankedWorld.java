package dev.rankedfsg.ranked;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Per-dimension Ranked world data, saved with the world: spawner facings, spawn-free temple boxes, bastion boxes; and
 * in the overworld the portal, barter and first-spawn state. Worldgen threads write to it, so it is created on the
 * server thread with the world and cached here.
 */
public final class RankedWorld extends PersistentState {
	private static final String NAME = "rankedfsg_world";
	private static final Map<ServerWorld, RankedWorld> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

	final Map<Long, Direction> spawnerFacing = new ConcurrentHashMap<>();
	final List<BlockBox> templeBoxes = new CopyOnWriteArrayList<>();
	final List<BlockBox> bastionBoxes = new CopyOnWriteArrayList<>();
	/** Artificial lava pools waiting for the end of world setup (not saved, like Ranked's). */
	final List<LavaLakes.Lake> lakes = new CopyOnWriteArrayList<>();

	// overworld only
	BlockPos spawnPos, actualPos, netherPos;
	boolean traveled, blinded, herdDone;
	final List<Integer> pearlSlots = new ArrayList<>(), obsidianSlots = new ArrayList<>();
	int barters = Integer.MAX_VALUE;
	boolean rerolling;

	private RankedWorld() {
		super(NAME);
	}

	public static RankedWorld of(ServerWorld world) {
		RankedWorld state = CACHE.get(world);
		if (state == null) {
			synchronized (CACHE) {
				state = CACHE.computeIfAbsent(world, w -> w.getPersistentStateManager().getOrCreate(RankedWorld::new, NAME));
			}
		}
		return state;
	}

	public Direction spawnerFacing(BlockPos pos) {
		return spawnerFacing.getOrDefault(pos.asLong(), Direction.NORTH);
	}

	public void setSpawnerFacing(BlockPos pos, Direction facing) {
		spawnerFacing.put(pos.asLong(), facing);
	}

	public boolean inTemple(BlockPos pos) {
		return contains(templeBoxes, pos);
	}

	public void addTempleBox(BlockBox box) {
		templeBoxes.add(box);
	}

	public boolean inBastion(BlockPos pos) {
		return contains(bastionBoxes, pos);
	}

	public void addBastionBoxes(List<BlockBox> boxes) {
		bastionBoxes.addAll(boxes);
	}

	private static boolean contains(List<BlockBox> boxes, BlockPos pos) {
		for (BlockBox b : boxes) if (b.contains(pos)) return true;
		return false;
	}

	@Override
	public void fromTag(CompoundTag tag) {
		CompoundTag facing = tag.getCompound("spawnerFacing");
		for (String k : facing.getKeys()) spawnerFacing.put(Long.parseLong(k), Direction.byId(facing.getInt(k)));
		readBoxes(tag.getList("templeBoxes", 11), templeBoxes);
		readBoxes(tag.getList("bastionBoxes", 11), bastionBoxes);
		spawnPos = readPos(tag, "spawnPos");
		actualPos = readPos(tag, "actualPos");
		netherPos = readPos(tag, "netherPos");
		traveled = tag.getBoolean("traveled");
		blinded = tag.getBoolean("blinded");
		herdDone = tag.getBoolean("herdDone");
		for (int i : tag.getIntArray("pearlSlots")) pearlSlots.add(i);
		for (int i : tag.getIntArray("obsidianSlots")) obsidianSlots.add(i);
		barters = tag.contains("barters") ? tag.getInt("barters") : Integer.MAX_VALUE;
		rerolling = tag.getBoolean("rerolling");
	}

	@Override
	public CompoundTag toTag(CompoundTag tag) {
		CompoundTag facing = new CompoundTag();
		spawnerFacing.forEach((pos, dir) -> facing.putInt(String.valueOf(pos), dir.getId()));
		tag.put("spawnerFacing", facing);
		tag.put("templeBoxes", writeBoxes(templeBoxes));
		tag.put("bastionBoxes", writeBoxes(bastionBoxes));
		writePos(tag, "spawnPos", spawnPos);
		writePos(tag, "actualPos", actualPos);
		writePos(tag, "netherPos", netherPos);
		tag.putBoolean("traveled", traveled);
		tag.putBoolean("blinded", blinded);
		tag.putBoolean("herdDone", herdDone);
		tag.putIntArray("pearlSlots", pearlSlots);
		tag.putIntArray("obsidianSlots", obsidianSlots);
		tag.putInt("barters", barters);
		tag.putBoolean("rerolling", rerolling);
		return tag;
	}

	@Override
	public boolean isDirty() {
		return true; // small, and written from worldgen threads that can't safely call markDirty()
	}

	private static void readBoxes(ListTag list, List<BlockBox> into) {
		for (Tag t : list) into.add(new BlockBox(((net.minecraft.nbt.IntArrayTag) t).getIntArray()));
	}

	private static ListTag writeBoxes(List<BlockBox> boxes) {
		ListTag list = new ListTag();
		for (BlockBox b : boxes) list.add(b.toNbt());
		return list;
	}

	private static BlockPos readPos(CompoundTag tag, String key) {
		return tag.contains(key) ? BlockPos.fromLong(tag.getLong(key)) : null;
	}

	private static void writePos(CompoundTag tag, String key, BlockPos pos) {
		if (pos != null) tag.putLong(key, pos.asLong());
	}
}
