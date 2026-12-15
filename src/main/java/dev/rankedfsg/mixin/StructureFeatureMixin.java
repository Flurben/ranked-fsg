package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.ChunkRandom;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.StructureConfig;
import net.minecraft.world.gen.feature.StructureFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ranked: locating a structure (treasure maps, /locate) finds the truly nearest one, not the first one found in
 * vanilla's ring order.
 */
@Mixin(StructureFeature.class)
public abstract class StructureFeatureMixin {
	@Inject(method = "locateStructure", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$nearest(WorldView view, StructureAccessor accessor, BlockPos center, int radius, boolean skipExistingChunks, long seed,
			StructureConfig config, CallbackInfoReturnable<BlockPos> cir) {
		if (!(view instanceof World) || !Ranked.filtered((World) view)) return;
		StructureFeature<?> feature = (StructureFeature<?>) (Object) this;
		int spacing = config.getSpacing();
		int cx = center.getX() >> 4, cz = center.getZ() >> 4;
		ChunkRandom random = new ChunkRandom();
		BlockPos closest = null;
		StructureStart<?> closestStart = null;
		double closestDistance = Double.MAX_VALUE;
		for (int ring = 0; ring <= radius; ring++) {
			if (closest != null) {
				double nearestPossible = (ring - 1) * spacing * 16.0;
				if (nearestPossible > 0.0 && nearestPossible * nearestPossible > closestDistance) break;
			}
			for (int ox = -ring; ox <= ring; ox++) {
				boolean edgeX = ox == -ring || ox == ring;
				for (int oz = -ring; oz <= ring; oz++) {
					if (!edgeX && oz != -ring && oz != ring) continue;
					ChunkPos pos = feature.method_27218(config, seed, random, cx + spacing * ox, cz + spacing * oz);
					Chunk chunk = view.getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS);
					StructureStart<?> start = accessor.getStructureStart(ChunkSectionPos.from(chunk.getPos(), 0), feature, chunk);
					if (start != null && start.hasChildren() && (!skipExistingChunks || start.isInExistingChunk())) {
						double distance = start.getPos().getSquaredDistance(center);
						if (distance < closestDistance) {
							closestDistance = distance;
							closest = start.getPos();
							closestStart = start;
						}
					}
				}
			}
		}
		if (closestStart != null && skipExistingChunks) closestStart.incrementReferences();
		cir.setReturnValue(closest);
	}
}
