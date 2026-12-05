package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.DungeonFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked "Remove Block Entities From Spawn": no dungeons near spawn. */
@Mixin(DungeonFeature.class)
public abstract class DungeonFeatureMixin {
	@Inject(method = "generate", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$noDungeonNearSpawn(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator,
			Random random, BlockPos pos, DefaultFeatureConfig config, CallbackInfoReturnable<Boolean> cir) {
		WorldPlans.Plan plan = WorldPlans.get(world.getSeed());
		if (plan != null && plan.nearSpawn(pos.getX() >> 4, pos.getZ() >> 4)) cir.setReturnValue(false);
	}
}
