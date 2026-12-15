package dev.rankedfsg.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rankedfsg.ranked.Ranked;
import net.minecraft.structure.MineshaftGenerator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked: no mineshaft chest minecarts or cave spider spawners within the 500-block spawn square. */
@Mixin(MineshaftGenerator.MineshaftCorridor.class)
public abstract class MineshaftCorridorMixin {
	@Inject(method = "addChest", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockBox;contains(Lnet/minecraft/util/math/Vec3i;)Z"), cancellable = true)
	private void rankedfsg$noChest(WorldAccess world, BlockBox box, Random random, int x, int y, int z, Identifier lootTable,
			CallbackInfoReturnable<Boolean> cir, @Local BlockPos pos) {
		if (Ranked.nearSpawn(pos.getX(), pos.getZ()) && Ranked.filtered(world)) cir.setReturnValue(false);
	}

	@WrapOperation(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockBox;contains(Lnet/minecraft/util/math/Vec3i;)Z"))
	private boolean rankedfsg$noSpawner(BlockBox box, Vec3i pos, Operation<Boolean> original, @Local(argsOnly = true) ServerWorldAccess world) {
		if (Ranked.nearSpawn(pos.getX(), pos.getZ()) && Ranked.filtered(world)) return false;
		return original.call(box, pos);
	}
}
