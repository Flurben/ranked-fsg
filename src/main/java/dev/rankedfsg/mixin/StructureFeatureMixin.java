package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import net.minecraft.structure.StructureManager;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.ChunkRandom;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.StructureConfig;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.StructureFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ranked "Remove Block Entities From Spawn": no ocean ruins or mineshafts start near spawn. */
@Mixin(StructureFeature.class)
public abstract class StructureFeatureMixin<C extends FeatureConfig> {
	@Inject(method = "method_28657", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$clearSpawn(ChunkGenerator generator, BiomeSource biomeSource, StructureManager manager, long seed,
			ChunkPos pos, Biome biome, int references, ChunkRandom random, StructureConfig config, C featureConfig,
			CallbackInfoReturnable<StructureStart<?>> cir) {
		Object self = this;
		if (self != StructureFeature.OCEAN_RUIN && self != StructureFeature.MINESHAFT) return;
		WorldPlans.Plan plan = WorldPlans.get(seed);
		if (plan != null && plan.nearSpawn(pos.x, pos.z)) cir.setReturnValue(StructureStart.DEFAULT);
	}
}
