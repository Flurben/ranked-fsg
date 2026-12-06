package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.LakeFeature;
import net.minecraft.world.gen.feature.SingleStateFeatureConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** No vanilla water lake where a Ranked lava pool goes (the 3x3 chunks around a pool chunk): water would flood it. */
@Mixin(LakeFeature.class)
public abstract class LakeFeatureMixin {
	@Inject(method = "generate", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$keepPoolsDry(ServerWorldAccess world, StructureAccessor structures, ChunkGenerator generator, Random random,
			BlockPos pos, SingleStateFeatureConfig config, CallbackInfoReturnable<Boolean> cir) {
		if (!config.state.isOf(Blocks.WATER) || world.getWorld().getRegistryKey() != World.OVERWORLD) return;
		WorldPlans.Plan plan = WorldPlans.get(world.getSeed());
		if (plan == null) return;
		// the water lake covers pos to pos+15 in x and z
		int x0 = pos.getX() >> 4, z0 = pos.getZ() >> 4, x1 = (pos.getX() + 15) >> 4, z1 = (pos.getZ() + 15) >> 4;
		for (ChunkPos c : WorldPlans.lavaPoolChunks(world.getSeed(), plan, generator)) {
			if (x1 >= c.x - 1 && x0 <= c.x + 1 && z1 >= c.z - 1 && z0 <= c.z + 1) {
				cir.setReturnValue(false);
				return;
			}
		}
	}
}
