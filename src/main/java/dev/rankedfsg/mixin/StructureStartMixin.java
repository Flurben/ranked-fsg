package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Bastions;
import dev.rankedfsg.ranked.LavaLakes;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.RankedWorld;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.FlatChunkGenerator;
import net.minecraft.world.gen.feature.StructureFeature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Random;

/**
 * When a structure's start chunk generates: a bastion records the area zombified piglins avoid; a village inside the
 * 500-block spawn square queues its artificial lava pools.
 */
@Mixin(StructureStart.class)
public abstract class StructureStartMixin {
	@Shadow @Final private StructureFeature<?> feature;

	@Shadow public abstract List<StructurePiece> getChildren();

	@Shadow public abstract int getChunkX();

	@Shadow public abstract int getChunkZ();

	@Shadow public abstract boolean hasChildren();

	@Inject(method = "generateStructure", at = @At(value = "INVOKE", target = "Lnet/minecraft/structure/StructureStart;setBoundingBoxFromChildren()V", shift = At.Shift.AFTER))
	private void rankedfsg$startChunk(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockBox box,
			ChunkPos pos, CallbackInfo ci) {
		if (getChunkX() != pos.x || getChunkZ() != pos.z || !Ranked.filtered(world)) return;
		ServerWorld server = (ServerWorld) world.getWorld();
		if (feature == StructureFeature.BASTION_REMNANT) {
			RankedWorld.of(server).addBastionBoxes(Bastions.areas(getChildren()));
		} else if (feature == StructureFeature.VILLAGE && hasChildren() && Ranked.nearSpawn(pos.getStartX(), pos.getStartZ())
			&& !(generator instanceof FlatChunkGenerator)) {
			LavaLakes.register(server, LavaLakes.village(((StructureStart<?>) (Object) this).getPos(), world.getSeed()));
		}
	}
}
