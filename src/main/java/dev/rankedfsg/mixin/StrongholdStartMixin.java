package dev.rankedfsg.mixin;

import dev.rankedfsg.WorldPlans;
import net.minecraft.world.gen.ChunkRandom;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ranked: every stronghold in a filtered world has the same rooms and layout (seeded as if at chunk 0,0). */
@Mixin(net.minecraft.world.gen.feature.StrongholdFeature.Start.class)
public abstract class StrongholdStartMixin {
	@Shadow @Final private long field_24559; // the world seed this start was created with

	@Redirect(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/ChunkRandom;setCarverSeed(JII)J"))
	private long rankedfsg$sameLayout(ChunkRandom random, long seed, int chunkX, int chunkZ) {
		boolean filtered = WorldPlans.get(this.field_24559) != null;
		return filtered ? random.setCarverSeed(seed, 0, 0) : random.setCarverSeed(seed, chunkX, chunkZ);
	}
}
