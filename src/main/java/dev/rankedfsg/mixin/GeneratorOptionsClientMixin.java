package dev.rankedfsg.mixin;

import dev.rankedfsg.NetherSeeds;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Create World screen (and Atum): reseeding the dimensions gives the Nether its own filtered seed. */
@Mixin(GeneratorOptions.class)
public abstract class GeneratorOptionsClientMixin {
	@Redirect(method = "withHardcore", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/chunk/ChunkGenerator;withSeed(J)Lnet/minecraft/world/gen/chunk/ChunkGenerator;"))
	private ChunkGenerator rankedfsg$netherSeed(ChunkGenerator generator, long seed) {
		// the vanilla Nether is the only dimension driven by a multi-noise biome source
		boolean nether = generator.getBiomeSource() instanceof MultiNoiseBiomeSource;
		return generator.withSeed(nether ? NetherSeeds.netherFor(seed) : seed);
	}
}
