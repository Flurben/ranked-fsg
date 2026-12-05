package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import net.minecraft.structure.StrongholdGenerator;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked: the filled end portal frames are the same in every stronghold of a filtered world. */
@Mixin(StrongholdGenerator.PortalRoom.class)
public abstract class PortalRoomMixin {
	private static final ThreadLocal<Random> rankedfsg$eyes = new ThreadLocal<>();

	@Inject(method = "generate", at = @At("HEAD"))
	private void rankedfsg$startEyes(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random,
			BlockBox box, ChunkPos chunkPos, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		rankedfsg$eyes.set(WorldPlans.get(world.getSeed()) != null ? new Random(world.getSeed() ^ 0xE7E5L) : null);
	}

	@Redirect(method = "generate", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$eye(Random random) {
		float vanilla = random.nextFloat(); // keep the piece's own random advancing exactly as in vanilla
		Random eyes = rankedfsg$eyes.get();
		return eyes == null ? vanilla : eyes.nextFloat();
	}
}
