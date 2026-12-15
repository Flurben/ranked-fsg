package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.block.BlockState;
import net.minecraft.block.VineBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/** Ranked (disableVineRandomTick, on by default): vines don't grow or spread. */
@Mixin(VineBlock.class)
public abstract class VineBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$noGrowth(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
		if (Ranked.filtered(world)) ci.cancel();
	}
}
