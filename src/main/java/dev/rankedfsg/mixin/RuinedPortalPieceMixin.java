package dev.rankedfsg.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Spawners;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.structure.RuinedPortalStructurePiece;
import net.minecraft.structure.SimpleStructurePiece;
import net.minecraft.structure.Structure;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Ranked's ruined portal fixes: the piece's box always includes its own position (portals that vanilla failed to
 * place now generate; no world is known here, so like Ranked this applies everywhere); netherrack never replaces the
 * chest (MC-182652) or end portal frames and silverfish spawners (MC-198957).
 */
@Mixin(RuinedPortalStructurePiece.class)
public abstract class RuinedPortalPieceMixin extends SimpleStructurePiece {
	@Shadow private RuinedPortalStructurePiece.VerticalPlacement verticalPlacement;

	protected RuinedPortalPieceMixin(StructurePieceType type, int length) {
		super(type, length);
	}

	@Inject(method = "processProperties", at = @At("TAIL"))
	private void rankedfsg$boxIncludesPos(Structure structure, BlockPos center, CallbackInfo ci) {
		this.boundingBox.encompass(new BlockBox(this.pos, this.pos));
	}

	@Inject(method = "canFillNetherrack", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$keepChest(WorldAccess world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!Ranked.filtered(world)) return;
		BlockState state = world.getBlockState(pos);
		cir.setReturnValue(!state.isOf(Blocks.AIR) && !state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.CHEST)
			&& (verticalPlacement == RuinedPortalStructurePiece.VerticalPlacement.IN_NETHER || !state.isOf(Blocks.LAVA)));
	}

	@Inject(method = "placeNetherrackBottom", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F", shift = At.Shift.AFTER), cancellable = true)
	private void rankedfsg$keepChestBottom(Random random, WorldAccess world, BlockPos pos, CallbackInfo ci) {
		if (!Ranked.filtered(world)) return;
		BlockState state = world.getBlockState(pos);
		if (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.CHEST)
			|| verticalPlacement != RuinedPortalStructurePiece.VerticalPlacement.IN_NETHER && state.isOf(Blocks.LAVA)) ci.cancel();
	}

	@WrapOperation(method = "placeNetherrackBottom", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldAccess;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"))
	private boolean rankedfsg$keepFrames(WorldAccess world, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
		if (Ranked.filtered(world) && Spawners.protectedBlock(world, pos)) return false;
		return original.call(world, pos, state, flags);
	}
}
