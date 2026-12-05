package dev.rankedfsg.mixin;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.gen.chunk.SurfaceChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Structure starts, features and carvers read the world seed from ServerWorld.getSeed(); in the Nether, use the
 * Nether generator's own seed so its structures follow the independent Nether seed.
 */
@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {
	@Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$netherSeed(CallbackInfoReturnable<Long> cir) {
		ServerWorld self = (ServerWorld) (Object) this;
		if (self.getRegistryKey() == World.NETHER && self.getChunkManager() != null
			&& self.getChunkManager().getChunkGenerator() instanceof SurfaceChunkGenerator) {
			cir.setReturnValue(((SurfaceChunkGeneratorAccessor) self.getChunkManager().getChunkGenerator()).rankedfsg$getSeed());
		}
	}
}
