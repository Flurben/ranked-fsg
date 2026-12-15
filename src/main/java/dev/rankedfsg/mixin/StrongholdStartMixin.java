package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.WorldPlans;
import net.minecraft.world.gen.ChunkRandom;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/**
 * Ranked: every stronghold in a world has the same rooms and layout. The layout random is seeded as if the stronghold
 * were at one chunk drawn from the world seed (each chunk coordinate in -160..159).
 */
@Mixin(net.minecraft.world.gen.feature.StrongholdFeature.Start.class)
public abstract class StrongholdStartMixin {
	@Shadow @Final private long field_24559; // the world seed this start was created with

	@Redirect(method = "init(Lnet/minecraft/world/gen/chunk/ChunkGenerator;Lnet/minecraft/structure/StructureManager;IILnet/minecraft/world/biome/Biome;Lnet/minecraft/world/gen/feature/DefaultFeatureConfig;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/ChunkRandom;setCarverSeed(JII)J"))
	private long rankedfsg$sameLayout(ChunkRandom random, long seed, int chunkX, int chunkZ) {
		if (!RankedFsg.standardizeRng || WorldPlans.get(this.field_24559) == null) return random.setCarverSeed(seed, chunkX, chunkZ);
		Random layout = new Random(seed);
		layout.nextInt(12000);
		int x = layout.nextInt(320) - 160;
		int z = layout.nextInt(320) - 160;
		return random.setCarverSeed(seed, x, z);
	}
}
