package dev.rankedfsg.mixin;

import dev.rankedfsg.LavaPool;
import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.WorldPlans;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/** Ranked's artificial lava pools ({@link LavaPool}), placed before the chunk's other features like vanilla lakes. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
	@Inject(method = "generateFeatures", at = @At("HEAD"))
	private void rankedfsg$lavaPools(ChunkRegion region, StructureAccessor accessor, CallbackInfo ci) {
		WorldPlans.Plan plan = WorldPlans.get(region.getSeed());
		if (plan == null || region.getWorld().getRegistryKey() != net.minecraft.world.World.OVERWORLD) return;
		int cx = region.getCenterChunkX(), cz = region.getCenterChunkZ();
		ChunkPos[] pools = WorldPlans.lavaPoolChunks(region.getSeed(), plan, (ChunkGenerator) (Object) this);
		for (int i = 0; i < pools.length; i++) {
			if (pools[i].x != cx || pools[i].z != cz) continue;
			Random random = new Random(region.getSeed() ^ (i * 0x9E3779B97F4A7C15L));
			BlockPos placed;
			try {
				placed = LavaPool.place(region, accessor, random);
			} catch (RuntimeException e) { // a failed feature task never completes its chunk, and the server stalls silently
				RankedFsg.LOG.error("lava pool {} in chunk {},{} failed", i, cx, cz, e);
				throw e;
			}
			if (Boolean.getBoolean("rankedfsg.audit")) RankedFsg.LOG.info("lava pool {}: {}", i, "placed at " + placed.getX() + " " + placed.getY() + " " + placed.getZ() + ", " + Math.round(Math.hypot((placed.getX() >> 4) - plan.structureChunkX, (placed.getZ() >> 4) - plan.structureChunkZ)) + " chunks from the structure, " + exposedLava(region, placed) + " lava blocks open to the sky");
		}
	}

	/** Audit only: lava source blocks with air above in the lake that starts at origin. */
	private static int exposedLava(ChunkRegion region, BlockPos origin) {
		int n = 0;
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 4; y++) {
			m.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
			if (region.getFluidState(m).isStill() && region.getBlockState(m).isOf(Blocks.LAVA) && region.isAir(m.up())) n++;
		}
		return n;
	}
}
