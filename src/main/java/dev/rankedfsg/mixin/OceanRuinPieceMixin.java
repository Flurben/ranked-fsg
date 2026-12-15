package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.structure.OceanRuinGenerator;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/** Ranked: no ocean ruin chests within the 500-block spawn square. */
@Mixin(OceanRuinGenerator.Piece.class)
public abstract class OceanRuinPieceMixin {
	@Inject(method = "handleMetadata", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$noChest(String metadata, BlockPos pos, WorldAccess world, Random random, BlockBox box, CallbackInfo ci) {
		if ("chest".equals(metadata) && Ranked.nearSpawn(pos.getX(), pos.getZ()) && Ranked.filtered(world)) ci.cancel();
	}
}
