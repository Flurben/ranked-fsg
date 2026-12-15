package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Ranked (Any%): no ghast spawns within 80 blocks (5 chunks) of a player, measured horizontally. */
@Mixin(GhastEntity.class)
public abstract class GhastEntityMixin {
	@Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true)
	private static void rankedfsg$notNearPlayers(EntityType<GhastEntity> type, WorldAccess world, SpawnReason reason, BlockPos pos, Random random,
			CallbackInfoReturnable<Boolean> cir) {
		if (!Ranked.filtered(world)) return;
		for (PlayerEntity player : world.getPlayers()) {
			if (player.squaredDistanceTo(pos.getX(), player.getY(), pos.getZ()) < 80.0 * 80.0) cir.setReturnValue(false);
		}
	}
}
