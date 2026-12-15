package dev.rankedfsg.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rankedfsg.ranked.LavaLakes;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Spawners;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.AbstractPlantPartBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.Material;
import net.minecraft.block.MaterialColor;
import net.minecraft.block.PillarBlock;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.LakeFeature;
import net.minecraft.world.gen.feature.SingleStateFeatureConfig;
import net.minecraft.world.gen.feature.StructureFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;
import java.util.stream.Stream;

/**
 * Ranked's lake changes. Every lake: instead of vanilla's "no lakes in village chunks", no lake whose area touches a
 * village or ruined portal piece; lakes don't overwrite end portal frames or silverfish spawners (MC-198957). Ranked's
 * artificial lava pools ({@link LavaLakes}) also: settle through plants, snow and other soft blocks, accept any
 * non-liquid edge, clear ice, logs, leaves and plants above them, and only count as placed if lava was placed.
 */
@Mixin(LakeFeature.class)
public abstract class LakeFeatureMixin {
	@Inject(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SingleStateFeatureConfig;)Z", at = @At("HEAD"))
	private void rankedfsg$start(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockPos pos,
			SingleStateFeatureConfig config, CallbackInfoReturnable<Boolean> cir) {
		LavaLakes.LAVA_PLACED.get()[0] = 0;
		LavaLakes.FIRE_SET.get()[0] = false;
	}

	@WrapOperation(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SingleStateFeatureConfig;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/StructureAccessor;getStructuresWithChildren(Lnet/minecraft/util/math/ChunkSectionPos;Lnet/minecraft/world/gen/feature/StructureFeature;)Ljava/util/stream/Stream;"))
	private Stream<? extends StructureStart<?>> rankedfsg$structures(StructureAccessor accessor, ChunkSectionPos section, StructureFeature<?> feature,
			Operation<Stream<? extends StructureStart<?>>> original, @Local(argsOnly = true) ServerWorldAccess world, @Local(argsOnly = true) BlockPos pos) {
		if (!Ranked.filtered(world)) return original.call(accessor, section, feature);
		boolean blocked = touches(accessor, pos, StructureFeature.RUINED_PORTAL) || touches(accessor, pos, StructureFeature.VILLAGE);
		return blocked ? Stream.of(StructureStart.DEFAULT) : Stream.empty();
	}

	@Unique
	private static boolean touches(StructureAccessor accessor, BlockPos pos, StructureFeature<?> feature) {
		BlockBox lake = new BlockBox(pos.getX(), pos.getY() - 2, pos.getZ(), pos.getX() + 16, pos.getY() + 4 + 2, pos.getZ() + 16);
		Stream<? extends StructureStart<?>> starts = Stream.empty();
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) {
				starts = Stream.concat(starts, accessor.getStructuresWithChildren(ChunkSectionPos.from(pos.add(16 * (x - 1), 0, 16 * (z - 1))), feature));
			}
		}
		return starts.filter(s -> s.getBoundingBox().intersects(lake))
			.anyMatch(s -> s.getChildren().stream().anyMatch(child -> child.getBoundingBox().intersects(lake)));
	}

	/** Ranked pools: any edge that isn't air or liquid holds the pool. */
	@WrapOperation(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SingleStateFeatureConfig;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Material;isSolid()Z", ordinal = 0))
	private boolean rankedfsg$edge(Material material, Operation<Boolean> original, @Local(argsOnly = true) SingleStateFeatureConfig config) {
		return LavaLakes.isRanked(config) ? material != Material.AIR && !material.isLiquid() : original.call(material);
	}

	/** Ranked pools: settle down through air and soft blocks, but not through liquid. */
	@WrapOperation(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SingleStateFeatureConfig;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/ServerWorldAccess;isAir(Lnet/minecraft/util/math/BlockPos;)Z"))
	private boolean rankedfsg$settle(ServerWorldAccess world, BlockPos pos, Operation<Boolean> original, @Local(argsOnly = true) SingleStateFeatureConfig config) {
		if (!LavaLakes.isRanked(config)) return original.call(world, pos);
		BlockState state = world.getBlockState(pos);
		Material material = state.getMaterial();
		if (material.isLiquid()) return false;
		if (state.isAir() || material.getColor() == MaterialColor.ICE || material.getColor() == MaterialColor.FOLIAGE || state.isOf(Blocks.SNOW)) return true;
		return material.isBurnable() || material.isReplaceable() || !material.blocksLight();
	}

	@WrapOperation(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SingleStateFeatureConfig;)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/ServerWorldAccess;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"))
	private boolean rankedfsg$place(ServerWorldAccess world, BlockPos pos, BlockState state, int flags, Operation<Boolean> original,
			@Local(argsOnly = true) SingleStateFeatureConfig config) {
		if (Ranked.filtered(world) && Spawners.protectedBlock(world, pos)) return false;
		if (!LavaLakes.isRanked(config)) return original.call(world, pos, state, flags);
		if (state.isOf(Blocks.CAVE_AIR)) {
			for (int up = 1; up < 16; up++) { // clear what would float over the pool
				BlockPos above = pos.up(up);
				BlockState s = world.getBlockState(above);
				if (s.getBlock().getSoundGroup(s) == BlockSoundGroup.GRAVEL || s.isToolRequired() || s.getMaterial() == Material.AGGREGATE) break;
				if (s.getMaterial().getColor() == MaterialColor.ICE || s.getBlock() instanceof PillarBlock || s.getBlock() instanceof LeavesBlock
					|| s.getBlock() instanceof AbstractPlantPartBlock) {
					world.setBlockState(above, Blocks.AIR.getDefaultState(), 3);
				}
			}
		}
		if (state.isOf(Blocks.STONE) && config == LavaLakes.LAVA_FIRE && !LavaLakes.FIRE_SET.get()[0]) {
			for (int x = -1; x <= 1; x++) {
				for (int y = -1; y <= 1; y++) {
					for (int z = -1; z <= 1; z++) {
						BlockPos leaves = pos.add(x, y, z);
						if (!(world.getBlockState(leaves).getBlock() instanceof LeavesBlock)) continue;
						for (int x1 = -1; x1 <= 1; x1++) {
							for (int y1 = -1; y1 <= 1; y1++) {
								for (int z1 = -1; z1 <= 1; z1++) {
									BlockPos air = pos.add(x1, y1, z1);
									if (world.getBlockState(air).isOf(Blocks.AIR)) {
										world.setBlockState(air, AbstractFireBlock.getState(world, leaves), 3);
										LavaLakes.FIRE_SET.get()[0] = true;
										break;
									}
								}
							}
						}
					}
				}
			}
		}
		boolean placed = original.call(world, pos, state, 2);
		if (state.isOf(Blocks.LAVA)) LavaLakes.LAVA_PLACED.get()[0]++;
		return placed;
	}

	@Inject(method = "generate(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/feature/SingleStateFeatureConfig;)Z", at = @At("RETURN"), cancellable = true)
	private void rankedfsg$placedLava(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockPos pos,
			SingleStateFeatureConfig config, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && LavaLakes.isRanked(config)) cir.setReturnValue(LavaLakes.LAVA_PLACED.get()[0] > 0);
	}
}
