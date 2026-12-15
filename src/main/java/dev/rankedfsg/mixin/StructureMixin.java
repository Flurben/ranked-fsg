package dev.rankedfsg.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rankedfsg.ranked.ChunkLootSeeds;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Spawners;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.structure.Structure;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Ranked: village chest loot seeds come from a random per chunk (seeded from the world seed and the chunk), not from
 * the structure's random; templates don't overwrite end portal frames or silverfish spawners (MC-198957).
 */
@Mixin(Structure.class)
public abstract class StructureMixin {
	@WrapOperation(method = "place(Lnet/minecraft/world/WorldAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/structure/StructurePlacementData;Ljava/util/Random;I)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;putLong(Ljava/lang/String;J)V"))
	private void rankedfsg$villageLoot(CompoundTag tag, String key, long seed, Operation<Void> original,
			@Local(argsOnly = true) WorldAccess world, @Local(ordinal = 2) BlockPos pos) {
		if (world instanceof ChunkRegion && tag.getString("LootTable").contains("/village/") && Ranked.filtered(world)) {
			ChunkPos chunk = new ChunkPos(pos);
			seed = ((ChunkLootSeeds) world).rankedfsg$lootRandom(chunk.getStartX(), chunk.getStartZ()).nextLong();
		}
		original.call(tag, key, seed);
	}

	@WrapOperation(method = "place(Lnet/minecraft/world/WorldAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/structure/StructurePlacementData;Ljava/util/Random;I)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldAccess;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"))
	private boolean rankedfsg$keepFrames(WorldAccess world, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
		if (Ranked.filtered(world) && Spawners.protectedBlock(world, pos)) return false;
		return original.call(world, pos, state, flags);
	}
}
