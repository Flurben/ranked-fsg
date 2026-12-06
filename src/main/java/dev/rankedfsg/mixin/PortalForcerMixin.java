package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import dev.rankedfsg.WorldPlans;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.NetherPortalBlock;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PortalForcer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Ranked portal rules for filtered worlds: a new Nether portal is built at the scaled position at Y64 (Y30 if the
 * Nether is solid from Y31 to Y64); the first portal back to the overworld from Nether Y48+ is built on the surface.
 */
@Mixin(PortalForcer.class)
public abstract class PortalForcerMixin {
	@Shadow @Final private ServerWorld world;
	@Shadow @Final private Random random;

	@Inject(method = "createPortal", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$standardPortal(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (!RankedFsg.standardizeRng || WorldPlans.get(this.world.getServer().getSaveProperties().getGeneratorOptions().getSeed()) == null) return;
		int x = MathHelper.floor(entity.getX()), z = MathHelper.floor(entity.getZ());
		int y;
		if (this.world.getRegistryKey() == World.NETHER) {
			y = 64;
			boolean buried = true;
			for (int yy = 31; yy <= 64 && buried; yy++) buried = this.world.getBlockState(new BlockPos(x, yy, z)).isSolidBlock(this.world, new BlockPos(x, yy, z));
			if (buried) y = 30;
		} else if (this.world.getRegistryKey() == World.OVERWORLD && entity.getY() >= 48 && RankedRng.firstOverworldPortal(this.world)) {
			// getChunk loads the chunk first; World.getTopY returns 0 for a chunk that isn't loaded yet (portal at bedrock)
			y = this.world.getChunk(x >> 4, z >> 4).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
		} else {
			return;
		}
		build(x, y, z, this.random.nextInt(4));
		cir.setReturnValue(true);
	}

	/** Vanilla's forced-portal build (platform, air pocket, frame, portal blocks) at a chosen spot. */
	private void build(int x, int y, int z, int orientation) {
		int af = orientation % 2, ag = 1 - af;
		if (orientation % 4 >= 2) { af = -af; ag = -ag; }
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int t = -1; t <= 1; ++t) {
			for (int u = 1; u < 3; ++u) {
				for (int v = -1; v < 3; ++v) {
					m.set(x + (u - 1) * af + t * ag, y + v, z + (u - 1) * ag - t * af);
					this.world.setBlockState(m, v < 0 ? Blocks.OBSIDIAN.getDefaultState() : Blocks.AIR.getDefaultState());
				}
			}
		}
		for (int t = -1; t < 3; ++t) {
			for (int u = -1; u < 4; ++u) {
				if (t == -1 || t == 2 || u == -1 || u == 3) {
					m.set(x + t * af, y + u, z + t * ag);
					this.world.setBlockState(m, Blocks.OBSIDIAN.getDefaultState(), 3);
				}
			}
		}
		BlockState portal = Blocks.NETHER_PORTAL.getDefaultState().with(NetherPortalBlock.AXIS, af == 0 ? Direction.Axis.Z : Direction.Axis.X);
		for (int u = 0; u < 2; ++u) {
			for (int v = 0; v < 3; ++v) {
				m.set(x + u * af, y + v, z + u * ag);
				this.world.setBlockState(m, portal, 18);
			}
		}
	}
}
