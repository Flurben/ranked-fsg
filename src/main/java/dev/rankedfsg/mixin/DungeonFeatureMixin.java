package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.DungeonFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked: no dungeons within the 500-block spawn square; zombie spawners become skeleton or spider spawners. */
@Mixin(DungeonFeature.class)
public abstract class DungeonFeatureMixin {
	@Inject(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/DefaultFeatureConfig;)Z", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$cleanSpawn(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockPos pos,
			DefaultFeatureConfig config, CallbackInfoReturnable<Boolean> cir) {
		if (Ranked.nearSpawn(pos.getX(), pos.getZ()) && Ranked.filtered(world)) cir.setReturnValue(false);
	}

	@Redirect(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/DefaultFeatureConfig;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/feature/DungeonFeature;getMobSpawnerEntity(Ljava/util/Random;)Lnet/minecraft/entity/EntityType;"))
	private EntityType<?> rankedfsg$noZombies(DungeonFeature self, Random random, ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator,
			Random r, BlockPos pos, DefaultFeatureConfig config) {
		return Ranked.filtered(world) ? (random.nextInt(2) == 0 ? EntityType.SKELETON : EntityType.SPIDER) : ((DungeonFeatureInvoker) self).rankedfsg$getMobSpawnerEntity(random);
	}
}
