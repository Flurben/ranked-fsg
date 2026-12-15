package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Bastions;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.RankedWorld;
import net.minecraft.block.DoorBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Ranked: monsters don't spawn naturally in bastions, never inside desert or jungle temples, and never with a door
 * right above the spawn spot.
 */
@Mixin(HostileEntity.class)
public abstract class HostileEntityMixin {
	@Inject(method = "canSpawnInDark", at = @At("RETURN"), cancellable = true)
	private static void rankedfsg$noSpawn(EntityType<? extends HostileEntity> type, WorldAccess world, SpawnReason reason, BlockPos pos, Random random,
			CallbackInfoReturnable<Boolean> cir) {
		if (Bastions.noSpawn(world, pos, reason)) cir.setReturnValue(false);
		if (cir.getReturnValueZ() && world.getWorld() instanceof ServerWorld && Ranked.filtered(world)) {
			if (RankedWorld.of((ServerWorld) world.getWorld()).inTemple(pos) || world.getBlockState(pos.up()).getBlock() instanceof DoorBlock) {
				cir.setReturnValue(false);
			}
		}
	}
}
