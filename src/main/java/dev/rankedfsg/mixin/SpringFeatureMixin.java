package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.SpringFeature;
import net.minecraft.world.gen.feature.SpringFeatureConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked: a spring only counts the neighbouring rock and air inside its own chunk (no cross-chunk reads). */
@Mixin(value = SpringFeature.class, priority = 1500)
public abstract class SpringFeatureMixin {
	@Inject(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SpringFeatureConfig;)Z", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$chunkLocal(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockPos pos,
			SpringFeatureConfig config, CallbackInfoReturnable<Boolean> cir) {
		if (!Ranked.filtered(world)) return;
		if (!config.validBlocks.contains(world.getBlockState(pos.up()).getBlock())
			|| config.requiresBlockBelow && !config.validBlocks.contains(world.getBlockState(pos.down()).getBlock())) {
			cir.setReturnValue(false);
			return;
		}
		BlockState here = world.getBlockState(pos);
		if (!here.isAir() && !config.validBlocks.contains(here.getBlock())) {
			cir.setReturnValue(false);
			return;
		}
		int rock = 0, hole = 0;
		ChunkPos chunk = new ChunkPos(pos);
		for (Direction d : Direction.values()) {
			if (d == Direction.UP) continue;
			BlockPos side = pos.offset(d);
			if (!chunk.equals(new ChunkPos(side))) continue;
			BlockState s = world.getBlockState(side);
			if (config.validBlocks.contains(s.getBlock())) rock++;
			else if (s.isAir()) hole++;
		}
		if (rock == config.rockCount && hole == config.holeCount) {
			world.setBlockState(pos, config.state.getBlockState(), 2);
			world.getFluidTickScheduler().schedule(pos, config.state.getFluid(), 0);
			cir.setReturnValue(true);
		} else {
			cir.setReturnValue(false);
		}
	}
}
