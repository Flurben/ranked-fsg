package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.LavaLakes;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.RankedWorld;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.JungleTempleGenerator;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked jungle temple: no monster or bat spawns inside; inside the 500-block spawn square, 4 artificial lava pools that also set nearby leaves alight. */
@Mixin(JungleTempleGenerator.class)
public abstract class JungleTempleGeneratorMixin {
	@Inject(method = "generate", at = @At("RETURN"))
	private void rankedfsg$generated(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockBox box,
			ChunkPos chunkPos, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!Ranked.filtered(world)) return;
		ServerWorld server = (ServerWorld) world.getWorld();
		RankedWorld state = RankedWorld.of(server);
		synchronized (state) { // the temple's chunks can generate on several threads at once
			if (state.inTemple(pos)) return; // already handled from another chunk of the temple
			if (Ranked.nearSpawn(pos.getX(), pos.getZ())) LavaLakes.register(server, LavaLakes.jungleTemple(new BlockPos(pos), world.getSeed()));
			state.addTempleBox(BlockBox.create(pos.getX() -16, pos.getY() - 10, pos.getZ() - 16, pos.getX() + 16, pos.getY() + 14, pos.getZ() + 16));
		}
	}
}
