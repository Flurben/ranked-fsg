package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.block.entity.EndGatewayBlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ranked fix: when the gateway exit search finds nothing better than its start, exit 2 blocks higher. */
@Mixin(EndGatewayBlockEntity.class)
public abstract class EndGatewayBlockEntityMixin {
	@Inject(method = "findExitPortalPos", at = @At("RETURN"), cancellable = true)
	private static void rankedfsg$abovePlatform(BlockView world, BlockPos pos, int searchRadius, boolean force, CallbackInfoReturnable<BlockPos> cir) {
		if (world instanceof World && Ranked.filtered((World) world) && cir.getReturnValue().equals(pos)) cir.setReturnValue(pos.add(0, 2, 0));
	}
}
