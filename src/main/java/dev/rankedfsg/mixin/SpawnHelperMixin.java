package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.StructureFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

@Mixin(SpawnHelper.class)
public abstract class SpawnHelperMixin {
	/** The standardized random for the spawn pass in progress (server thread only). */
	private static Random rankedfsg$current;

	/** Ranked: natural spawns standardized by position (chunk, spawn group, tick). */
	@Redirect(method = "spawnEntitiesInChunk(Lnet/minecraft/entity/SpawnGroup;Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/SpawnHelper$Checker;Lnet/minecraft/world/SpawnHelper$Runner;)V",
		at = @At(value = "FIELD", target = "Lnet/minecraft/server/world/ServerWorld;random:Ljava/util/Random;"))
	private static Random rankedfsg$spawnRandom(ServerWorld world, SpawnGroup group, ServerWorld world2, Chunk chunk, BlockPos pos,
			SpawnHelper.Checker checker, SpawnHelper.Runner runner) {
		if (!RankedFsg.standardizeRng) return world.random;
		if (rankedfsg$current == null) rankedfsg$current = RankedRng.naturalSpawn(world, chunk.getPos().x, chunk.getPos().z, group.ordinal());
		return rankedfsg$current;
	}

	@Redirect(method = "getSpawnPos", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;"))
	private static Random rankedfsg$spawnPosRandom(World world, World world2, WorldChunk chunk) {
		if (!RankedFsg.standardizeRng || !(world instanceof ServerWorld)) return world.random;
		rankedfsg$current = null; // a new spawn pass starts with picking its position
		return RankedRng.naturalSpawn((ServerWorld) world, chunk.getPos().x, chunk.getPos().z, -1);
	}

	/**
	 * Ranked: ghasts never spawn within 5 chunks of a player; no monsters or bats in desert temples; no monsters
	 * in bastions besides the ones generated with them (this also keeps zombified piglins out).
	 */
	@Inject(method = "canSpawn(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/SpawnGroup;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Lnet/minecraft/world/biome/Biome$SpawnEntry;Lnet/minecraft/util/math/BlockPos$Mutable;D)Z",
		at = @At("HEAD"), cancellable = true)
	private static void rankedfsg$rankedSpawnRules(ServerWorld world, SpawnGroup group, StructureAccessor structures, ChunkGenerator generator,
			Biome.SpawnEntry entry, BlockPos.Mutable pos, double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
		if (!RankedFsg.standardizeRng) return;
		EntityType<?> type = entry.type;
		if (type == EntityType.GHAST && world.getClosestPlayer(pos.getX(), pos.getY(), pos.getZ(), 80, false) != null) {
			cir.setReturnValue(false);
		} else if ((group == SpawnGroup.MONSTER || type == EntityType.BAT)
			&& structures.method_28388(pos, true, StructureFeature.DESERT_PYRAMID).hasChildren()) {
			cir.setReturnValue(false);
		} else if (group == SpawnGroup.MONSTER && structures.method_28388(pos, true, StructureFeature.BASTION_REMNANT).hasChildren()) {
			cir.setReturnValue(false);
		}
	}
}
