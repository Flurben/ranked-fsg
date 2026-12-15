package dev.rankedfsg.ranked;

import dev.rankedfsg.mixin.SpawnHelperInvoker;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.collection.WeightedPicker;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkRandom;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Ranked: when the first player spawns and no cow, sheep, pig or chicken is within 64 blocks (5 up or down), it tries
 * up to 16 times to spawn a herd of 3+ of them 1-2 chunks away, like vanilla's world-generation animal spawning.
 */
public final class Herd {
	private Herd() {}

	private static boolean farm(EntityType<?> type) {
		return type == EntityType.COW || type == EntityType.SHEEP || type == EntityType.PIG || type == EntityType.CHICKEN;
	}

	public static void firstSpawn(ServerPlayerEntity player) {
		ServerWorld world = player.getServerWorld();
		if (world.getRegistryKey() != World.OVERWORLD) return;
		RankedWorld state = RankedWorld.of(world);
		if (state.herdDone) return;
		state.herdDone = true;
		BlockPos at = player.getBlockPos();
		if (!world.getEntities(player, new Box(at.add(-64, -5, -64), at.add(64, 5, 64)), e -> farm(e.getType())).isEmpty()) return;
		ChunkPos spawn = new ChunkPos(at);
		ChunkRandom random = new ChunkRandom();
		random.setPopulationSeed(world.getSeed(), at.getX(), at.getZ());
		for (int tried = 0; tried < 16; tried++) {
			int sign = random.nextBoolean() ? 1 : -1;
			int x = spawn.x + (random.nextInt(2) + 1) * sign;
			int z = spawn.z + (random.nextInt(2) + 1) * sign;
			if (trySpawn(world, new ChunkPos(x, z), random)) return;
		}
	}

	private static boolean trySpawn(ServerWorld world, ChunkPos chunk, Random random) {
		List<Biome.SpawnEntry> entries = new ArrayList<>();
		for (Biome.SpawnEntry e : world.getBiome(chunk.getCenterBlockPos()).getEntitySpawnList(SpawnGroup.CREATURE)) {
			if (farm(e.type)) entries.add(e);
		}
		if (WeightedPicker.getWeightSum(entries) <= 0) return false;
		Biome.SpawnEntry entry = WeightedPicker.getRandom(random, entries);
		int size = entry.minGroupSize + random.nextInt(1 + entry.maxGroupSize - entry.minGroupSize);
		int spawned = 0;
		EntityData data = null;
		int x0 = chunk.getStartX(), z0 = chunk.getStartZ();
		int x = x0 + random.nextInt(16), z = z0 + random.nextInt(16);
		int firstX = x, firstZ = z;
		for (int n = 0; n < size; n++) {
			boolean ok = false;
			for (int tried = 0; !ok && tried < 4; tried++) {
				BlockPos pos = SpawnHelperInvoker.rankedfsg$getEntitySpawnPos(world, entry.type, x, z);
				if (entry.type.isSummonable() && SpawnHelper.canSpawn(SpawnRestriction.getLocation(entry.type), world, pos, entry.type)) {
					float width = entry.type.getWidth();
					double cx = MathHelper.clamp(x, x0 + width, x0 + 16 - width);
					double cz = MathHelper.clamp(z, z0 + width, z0 + 16 - width);
					if (!world.doesNotCollide(entry.type.createSimpleBoundingBox(cx, pos.getY(), cz))
						|| !SpawnRestriction.canSpawn(entry.type, world, SpawnReason.CHUNK_GENERATION, new BlockPos(cx, pos.getY(), cz), world.getRandom())) {
						continue; // same spot again
					}
					Entity entity;
					try {
						entity = entry.type.create(world);
					} catch (Exception e) {
						continue;
					}
					if (entity == null) continue;
					entity.refreshPositionAndAngles(cx, pos.getY(), cz, random.nextFloat() * 360.0F, 0.0F);
					if (entity instanceof MobEntity) {
						MobEntity mob = (MobEntity) entity;
						if (mob.canSpawn(world, SpawnReason.CHUNK_GENERATION) && mob.canSpawn(world)) {
							data = mob.initialize(world, world.getLocalDifficulty(mob.getBlockPos()), SpawnReason.CHUNK_GENERATION, data, null);
							world.spawnEntity(mob);
							ok = true;
						}
					}
				}
				x += random.nextInt(5) - random.nextInt(5);
				for (z += random.nextInt(5) - random.nextInt(5); x < x0 || x >= x0 + 16 || z < z0 || z >= z0 + 16; z = firstZ + random.nextInt(5) - random.nextInt(5)) {
					x = firstX + random.nextInt(5) - random.nextInt(5);
				}
			}
			if (ok) spawned++;
		}
		return spawned >= 3;
	}
}
