package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.SingleStateFeatureConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/** Ranked's artificial lava pools: vanilla lava lakes, placed before the chunk's other features like vanilla lakes. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
	@Inject(method = "generateFeatures", at = @At("HEAD"))
	private void rankedfsg$lavaPools(ChunkRegion region, StructureAccessor accessor, CallbackInfo ci) {
		WorldPlans.Plan plan = WorldPlans.get(region.getSeed());
		if (plan == null || region.getWorld().getRegistryKey() != net.minecraft.world.World.OVERWORLD) return;
		int cx = region.getCenterChunkX(), cz = region.getCenterChunkZ();
		ChunkPos[] pools = WorldPlans.lavaPoolChunks(region.getSeed(), plan);
		for (int i = 0; i < pools.length; i++) {
			if (pools[i].x != cx || pools[i].z != cz) continue;
			Random random = new Random(region.getSeed() ^ (i * 0x9E3779B97F4A7C15L));
			for (int attempt = 0; attempt < 6; attempt++) { // a few spots in this chunk in case the first touches water
				int x = (cx << 4) + random.nextInt(8), z = (cz << 4) + random.nextInt(8);
				BlockPos pos = new BlockPos(x, region.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z) + 1, z);
				if (Feature.LAKE.generate(region, accessor, (ChunkGenerator) (Object) this, random, pos,
					new SingleStateFeatureConfig(Blocks.LAVA.getDefaultState()))) break;
			}
		}
	}
}
