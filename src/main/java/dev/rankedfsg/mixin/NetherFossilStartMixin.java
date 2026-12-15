package dev.rankedfsg.mixin;

import net.minecraft.structure.StructureManager;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.NetherFossilFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ranked: no nether fossil at chunk 0,0 (the start has no world to check, so like Ranked this applies everywhere). */
@Mixin(NetherFossilFeature.Start.class)
public abstract class NetherFossilStartMixin {
	@Inject(method = "init(Lnet/minecraft/world/gen/chunk/ChunkGenerator;Lnet/minecraft/structure/StructureManager;IILnet/minecraft/world/biome/Biome;Lnet/minecraft/world/gen/feature/DefaultFeatureConfig;)V", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$notAtOrigin(ChunkGenerator generator, StructureManager manager, int chunkX, int chunkZ, Biome biome, DefaultFeatureConfig config, CallbackInfo ci) {
		if (chunkX == 0 && chunkZ == 0) ci.cancel();
	}
}
