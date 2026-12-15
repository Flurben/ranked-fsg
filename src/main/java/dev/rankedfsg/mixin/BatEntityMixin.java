package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.RankedWorld;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.BatEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: bats don't spawn inside desert or jungle temples (after vanilla's own rolls). */
@Mixin(BatEntity.class)
public abstract class BatEntityMixin {
	@Redirect(method = "canSpawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/passive/BatEntity;canMobSpawn(Lnet/minecraft/entity/EntityType;Lnet/minecraft/world/WorldAccess;Lnet/minecraft/entity/SpawnReason;Lnet/minecraft/util/math/BlockPos;Ljava/util/Random;)Z"))
	private static boolean rankedfsg$temple(EntityType<? extends net.minecraft.entity.mob.MobEntity> type, WorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
		if (Ranked.filtered(world) && world.getWorld() instanceof ServerWorld && RankedWorld.of((ServerWorld) world.getWorld()).inTemple(pos)) return false;
		return BatEntity.canMobSpawn(type, world, reason, pos, random);
	}
}
